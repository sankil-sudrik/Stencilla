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
 * Keeps the details of the closet in the account, so they return after the app was deleted or on another phone.
 * Photos are not sent; [PhotoFolder] keeps those on the phone.
 * The closet on the phone stays the one the app works with, also without internet.
 */
@Singleton
class ClosetBackup @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: ApiService,
    private val db: StencillaDatabase,
    private val planner: PlannerRepository,
    private val notes: StyleNotesRepository,
    private val photos: PhotoFolder,
) {
    private class Record(val kind: String, val id: String, val data: String) {
        val key get() = "$kind:$id"
    }

    private val state = db.backupStateDao()
    private val lock = Mutex()   // a wipe must not run while a record is being fetched
    private val _restoring = MutableStateFlow(false)
    val restoring: StateFlow<Boolean> = _restoring.asStateFlow()

    val progress: Flow<BackupProgress> = combine(db.clothingItemDao().observeAll(), state.observeAll()) { items, states ->
        val saved = states.mapTo(HashSet()) { it.key }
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

    private suspend fun allRecords(): List<ClosetRecordDto> = buildList {
        do {
            val page = api.listClosetRecords(PAGE, lastOrNull()?.let { "${it.kind}/${it.id}" })
            addAll(page)
        } while (page.size == PAGE)
    }

    private suspend fun pull() {
        val order = listOf("item", "outfit", "feedback")
        val remote = allRecords().filter { it.kind in order }.sortedBy { order.indexOf(it.kind) }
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
        val there = remote.mapTo(HashSet()) { "${it.kind}:${it.id}" }
        known.values.forEach {
            if (it.key !in there && it.key in local) state.delete(it.key)
        }
    }

    private suspend fun restore(record: ClosetRecordDto, local: Record?, known: BackupStateEntity?) {
        if (local == null && known != null) return   // deleted here while offline; push() passes that on
        // Changed on another phone and not here. shortcut: when both changed it, this phone wins; needs change times per field to merge.
        val changedElsewhere = local != null && known != null && local.data == known.data && record.data != known.data
        when {
            local == null || changedElsewhere -> {
                insert(record)
                state.save(BackupStateEntity("${record.kind}:${record.id}", record.data))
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
            if (current == null && item.localImagePath == ORIGINAL) {   // the photo itself may come back later
                File(path).parentFile?.mkdirs()
                File(path + ImageFileUtil.CUT).createNewFile()
            }
            db.clothingItemDao().insert(item.copy(id = record.id, localImagePath = path))
        }
        "outfit" -> db.outfitDao().insert(backupJson.decodeFromString<OutfitEntity>(record.data).copy(id = record.id))
        else -> db.outfitFeedbackDao().upsert(backupJson.decodeFromString<OutfitFeedbackEntity>(record.data).copy(outfitId = record.id))
    }

    // ── Phone to server ──

    private suspend fun records(): List<Record> =
        db.clothingItemDao().getAll().map { item ->
            val original = File(ImageFileUtil.originalPath(item.localImagePath))
            val showsOriginal = item.localImagePath == original.path && File(original.path + ImageFileUtil.CUT).exists()
            Record("item", item.id, item.toBackup(showsOriginal))
        } + db.outfitDao().getAll().map {
            Record("outfit", it.id, backupJson.encodeToString(it))
        } + db.outfitFeedbackDao().getAll().map { Record("feedback", it.outfitId, backupJson.encodeToString(it)) }

    private fun changed(record: Record, sent: BackupStateEntity?) = sent?.data != record.data

    private suspend fun push() {
        val records = records()
        val sent = state.getAll().filter { it.key != OWNER }.associateBy { it.key }
        val here = records.mapTo(HashSet()) { it.key }
        for (gone in sent.keys - here) {   // first, so a new piece can take the place of a removed one when the plan is full
            val response = api.deleteClosetRecord(gone.substringBefore(':'), gone.substringAfter(':'))
            if (!response.isSuccessful) throw HttpException(response)
            state.delete(gone)
        }
        for (record in records.filter { changed(it, sent[it.key]) }) {
            val response = api.saveClosetRecord(record.kind, record.id, record.data.toRequestBody("text/plain".toMediaType()))
            if (response.isSuccessful) {
                state.save(BackupStateEntity(record.key, record.data))
            } else if (response.code() in REFUSED) {
                Log.w(TAG, "The server refused a ${record.kind}: ${response.code()}")   // tried again with the next change
            } else throw HttpException(response)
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
            "This phone still has pieces or plans from another account that are not saved online yet. Sign in to that account once with " +
                "internet and wait until Profile, Account says everything is saved. To start fresh instead, clear the app's data in Android's settings."
        }
        check(photos.sync()) {
            "The photos of the other account could not be copied to this phone's Documents folder, and switching would delete them. " +
                "Free some space and try again. To start fresh instead, clear the app's data in Android's settings."
        }
    }

    /** After the server accepted [email]: another account's closet leaves the app; its details are in that account, its photos in [PhotoFolder]. */
    suspend fun prepareFor(email: String) {
        val owner = owner()
        if (owner != null && !owner.equals(email, ignoreCase = true)) wipe()
        setOwner(email)
    }

    /** Empties the app, not the server. [alsoPhotoFolder] removes the copies outside the app too. */
    suspend fun wipe(alsoPhotoFolder: Boolean = false) = withContext(Dispatchers.IO + NonCancellable) {
        lock.withLock {
            val copies = photos.keys()
            db.clearAllTables()
            if (alsoPhotoFolder) photos.deleteCopies(copies)
            ImageFileUtil.wardrobeDir(context).deleteRecursively()
            File(context.filesDir, "outfits").deleteRecursively()
            File(context.cacheDir, "camera_captures").deleteRecursively()
        }
    }

    private companion object {
        const val TAG = "ClosetBackup"
        const val OWNER = "owner"
        const val PAGE = 200   // records per request
        val REFUSED = setOf(409, 413, 415, 422)
    }
}
