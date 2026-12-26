package com.stencilla.app.data.repository

import android.content.Context
import android.util.Log
import com.stencilla.app.data.local.db.BackupStateEntity
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.local.db.OutfitEntity
import com.stencilla.app.data.local.db.OutfitFeedbackEntity
import com.stencilla.app.data.local.db.StencillaDatabase
import com.stencilla.app.data.remote.ApiService
import com.stencilla.app.data.remote.dto.ClosetRecordDto
import com.stencilla.app.util.ImageFileUtil
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class BackupProgress(val saved: Int = 0, val total: Int = 0)

/** Backup text of a piece. Paths only mean something on this phone; what is kept is whether the uncut photo is shown. */
internal fun ClothingItemEntity.toBackup(showsOriginal: Boolean): String =
    backupJson.encodeToString(copy(localImagePath = if (showsOriginal) ORIGINAL else "", additionalPhotoPaths = ""))

/** Defaults are written out, unknown fields skipped: older and newer app versions can read each other's backups. */
internal val backupJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }
internal const val ORIGINAL = "original"

/**
 * Keeps a copy of the closet in the account, so it returns after the app was deleted or on another phone.
 * The closet on the phone stays the one the app works with, also without internet.
 */
@Singleton
class ClosetBackup @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: ApiService,
    private val db: StencillaDatabase,
    private val planner: PlannerRepository,
    private val notes: StyleNotesRepository,
) {
    private class Record(val kind: String, val id: String, val data: String, val photo: File?) {
        val key get() = "$kind:$id"
    }

    private val state = db.backupStateDao()
    private val lock = Mutex()   // a wipe must not run while a record is being fetched
    private val _restoring = MutableStateFlow(false)
    val restoring: StateFlow<Boolean> = _restoring.asStateFlow()

    val progress: Flow<BackupProgress> = combine(db.clothingItemDao().observeAll(), state.observeAll()) { items, states ->
        val saved = states.filter { it.photoSent }.mapTo(HashSet()) { it.key }
        BackupProgress(items.count { "item:${it.id}" in saved }, items.size)
    }

    /** Runs as long as the app is open. [account] is the email of whoever is signed in. */
    suspend fun keepBackedUp(account: Flow<String?>) = withContext(Dispatchers.IO) {
        account.distinctUntilChanged().collectLatest { email ->
            if (email == null) return@collectLatest
            val owner = owner()
            if (owner == null) setOwner(email)
            else if (!owner.equals(email, ignoreCase = true)) return@collectLatest   // see prepareFor
            try {
                _restoring.value = true
                retrying { lock.withLock { pull() } }
            } finally {
                _restoring.value = false
            }
            planner.sync()
            notes.sync()
            combine(
                db.clothingItemDao().observeAll(), db.outfitDao().observeAll(), db.outfitFeedbackDao().observeAll(),
            ) { _, _, _ -> }.collectLatest {
                delay(2_000)   // several changes in a row go together
                retrying { lock.withLock { push() } }
            }
        }
    }

    private suspend fun retrying(work: suspend () -> Unit) {
        var wait = 15_000L
        while (true) {
            try {
                return work()
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                Log.w(TAG, "Backup is waiting for the server", error)
            }
            delay(wait)
            wait = (wait * 2).coerceAtMost(300_000)
        }
    }

    // ── Server to phone ──

    private suspend fun pull() {
        val order = listOf("item", "outfit", "feedback")
        val remote = api.listClosetRecords().filter { it.kind in order }.sortedBy { order.indexOf(it.kind) }
        val local = records().associateBy { it.key }
        val known = state.getAll().filter { it.key != OWNER }.associateBy { it.key }
        for (record in remote) {
            try {
                restore(record, local["${record.kind}:${record.id}"], known["${record.kind}:${record.id}"])
            } catch (error: IllegalArgumentException) {   // one unreadable record must not hold up the others
                Log.w(TAG, "Skipped a ${record.kind} that could not be read", error)
            }
        }
        // Gone from the server but still here: forget that it was sent, so it is sent again. Nothing is ever deleted here.
        val there = remote.associateBy { "${it.kind}:${it.id}" }
        known.values.forEach {
            val copy = there[it.key]
            if (copy == null) { if (it.key in local) state.delete(it.key) }
            else if (it.photoSent && !copy.hasPhoto && local[it.key]?.photo != null) state.save(it.copy(photoSent = false))
        }
    }

    private suspend fun restore(record: ClosetRecordDto, local: Record?, known: BackupStateEntity?) {
        if (local == null && known != null) return   // deleted here while offline; push() passes that on
        val photo = photoFile(record)
        if (record.hasPhoto && photo?.exists() == false) {
            photo.parentFile?.mkdirs()
            val partial = File(photo.path + ".part")
            try {
                api.closetPhoto(record.kind, record.id).use { body -> partial.outputStream().use { body.byteStream().copyTo(it) } }
                check(partial.renameTo(photo)) { "Could not store a photo" }
            } catch (error: HttpException) {
                if (error.code() != 404) throw error
            }
        }
        // Changed on another phone and not here. shortcut: when both changed it, this phone wins; needs change times per field to merge.
        val changedElsewhere = local != null && known != null && local.data == known.data && record.data != known.data
        when {
            local == null || changedElsewhere -> {
                insert(record)
                state.save(BackupStateEntity("${record.kind}:${record.id}", record.data, record.hasPhoto))
            }
            record.kind == "item" -> db.clothingItemDao().getById(record.id)?.let { item ->
                val original = File(ImageFileUtil.originalPath(item.localImagePath))
                if (!File(item.localImagePath).exists() && original.exists()) db.clothingItemDao().setPhoto(item.id, original.path)
            }
        }
    }

    private suspend fun insert(record: ClosetRecordDto) = when (record.kind) {
        "item" -> {
            val item = backupJson.decodeFromString<ClothingItemEntity>(record.data)
            val current = db.clothingItemDao().getById(record.id)?.localImagePath
            val path = current ?: File(ImageFileUtil.wardrobeDir(context), "${record.id}.jpg").path
            if (current == null && item.localImagePath == ORIGINAL && File(path).exists()) File(path + ImageFileUtil.CUT).createNewFile()
            db.clothingItemDao().insert(item.copy(id = record.id, localImagePath = path))
        }
        "outfit" -> db.outfitDao().insert(backupJson.decodeFromString<OutfitEntity>(record.data).copy(id = record.id))
        else -> db.outfitFeedbackDao().upsert(backupJson.decodeFromString<OutfitFeedbackEntity>(record.data).copy(outfitId = record.id))
    }

    private suspend fun photoFile(record: ClosetRecordDto): File? = when (record.kind) {
        "item" -> File(db.clothingItemDao().getById(record.id)?.let { ImageFileUtil.originalPath(it.localImagePath) }
            ?: File(ImageFileUtil.wardrobeDir(context), "${record.id}.jpg").path)
        "outfit" -> ImageFileUtil.outfitPicture(context, record.id)
        else -> null
    }

    // ── Phone to server ──

    private suspend fun records(): List<Record> =
        db.clothingItemDao().getAll().map { item ->
            val original = File(ImageFileUtil.originalPath(item.localImagePath))
            val showsOriginal = item.localImagePath == original.path && File(original.path + ImageFileUtil.CUT).exists()
            Record("item", item.id, item.toBackup(showsOriginal), original.takeIf { it.exists() })
        } + db.outfitDao().getAll().map {
            Record("outfit", it.id, backupJson.encodeToString(it), ImageFileUtil.outfitPicture(context, it.id).takeIf { f -> f.exists() })
        } + db.outfitFeedbackDao().getAll().map { Record("feedback", it.outfitId, backupJson.encodeToString(it), null) }

    private fun changed(record: Record, sent: BackupStateEntity?) =
        sent == null || sent.data != record.data || (record.photo != null && !sent.photoSent)

    private suspend fun push() {
        val records = records()
        val sent = state.getAll().filter { it.key != OWNER }.associateBy { it.key }
        for (record in records.filter { changed(it, sent[it.key]) }) {
            val photo = record.photo?.takeIf { sent[record.key]?.photoSent != true }
            val bytes = photo?.let { if (record.kind == "item") ImageFileUtil.smallJpeg(context, it, PHOTO_SIZE) else it.readBytes() }
            val part = bytes?.let { ImageFileUtil.jpegPart("photo", it) }
            val response = api.saveClosetRecord(record.kind, record.id, record.data.toRequestBody("text/plain".toMediaType()), part)
            if (response.isSuccessful) {
                state.save(BackupStateEntity(record.key, record.data, photo != null || sent[record.key]?.photoSent == true))
            } else if (response.code() in REFUSED) {
                Log.w(TAG, "The server refused a ${record.kind}: ${response.code()}")   // tried again with the next change
            } else throw HttpException(response)
        }
        val here = records.mapTo(HashSet()) { it.key }
        for (gone in sent.keys - here) {
            val response = api.deleteClosetRecord(gone.substringBefore(':'), gone.substringAfter(':'))
            if (!response.isSuccessful) throw HttpException(response)
            state.delete(gone)
        }
    }

    // ── Accounts ──

    private suspend fun owner() = state.get(OWNER)?.data
    private suspend fun setOwner(email: String) = state.save(BackupStateEntity(OWNER, email))

    /** Before [email] signs in: refuses when this phone still holds another account's closet that is not saved yet. */
    suspend fun checkSwitch(email: String) {
        val owner = owner() ?: return
        if (owner.equals(email, ignoreCase = true)) return
        val sent = state.getAll().associateBy { it.key }
        val records = records()
        val unsaved = records.any { changed(it, sent[it.key]) } ||
            db.plannerEventDao().getAll().any { it.serverId == null } || db.styleNoteDao().getAll().any { it.serverId == null }
        check(!unsaved) {
            "This phone still has clothes or plans from another account that are not saved online yet. Sign in to that account once with " +
                "internet and wait until Profile, Account says everything is saved. To start fresh instead, clear the app's data in Android's settings."
        }
    }

    /** After the server accepted [email]: another account's closet leaves this phone; it is safe in that account. */
    suspend fun prepareFor(email: String) {
        val owner = owner()
        if (owner != null && !owner.equals(email, ignoreCase = true)) wipe()
        setOwner(email)
    }

    /** Removes everything about the closet from this phone, not from the server. */
    suspend fun wipe() = withContext(Dispatchers.IO + NonCancellable) {
        lock.withLock {
            db.clearAllTables()
            ImageFileUtil.wardrobeDir(context).deleteRecursively()
            File(context.filesDir, "outfits").deleteRecursively()
            File(context.cacheDir, "camera_captures").deleteRecursively()
        }
    }

    private companion object {
        const val TAG = "ClosetBackup"
        const val OWNER = "owner"
        const val PHOTO_SIZE = 1280
        val REFUSED = setOf(409, 413, 415, 422)
    }
}
