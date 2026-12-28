package com.stencilla.app.data.repository

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore.Images.Media
import android.util.Log
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.local.db.StencillaDatabase
import com.stencilla.app.util.ImageFileUtil
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** "item-<id> (1).jpg" to "item-<id>": Android adds the number when a file from an earlier installation has the same name. */
internal fun photoKey(fileName: String) = fileName.substringBefore(' ').substringBefore('.')

/**
 * Keeps a second copy of the photos in Pictures/Stencilla. Android deletes the app's own files with the app, but not these.
 * An app only sees the copies it made itself, so a new installation has to be shown the folder once ([bringBack]).
 */
@Singleton
class PhotoFolder @Inject constructor(@ApplicationContext private val context: Context, private val db: StencillaDatabase) {
    private class Photo(val file: File, val item: ClothingItemEntity? = null)

    private val resolver get() = context.contentResolver
    private val lock = Mutex()

    val missing: Flow<Int> = db.clothingItemDao().observeAll().map { items ->
        items.count { !File(ImageFileUtil.originalPath(it.localImagePath)).exists() }
    }.flowOn(Dispatchers.IO)

    /** Runs as long as the app is open. */
    suspend fun keepPhotos() =
        combine(db.clothingItemDao().observeAll(), db.outfitDao().observeAll()) { _, _ -> }.conflate().collect { sync() }

    /** Copies new photos out and fetches missing ones whose copy this installation made. False when a photo has no copy. */
    suspend fun sync(): Boolean = withContext(Dispatchers.IO) { lock.withLock { copyBothWays() } }

    private suspend fun copyBothWays(): Boolean {
        val photos = photos()
        if (!SUPPORTED) return photos.values.none { it.file.exists() }
        val copies = copies()
        var complete = true
        for ((key, photo) in photos) {
            try {
                val copy = copies[key]
                if (photo.file.exists()) { if (copy == null) copyOut(key, photo.file) }
                else if (copy != null) copyIn(copy, photo)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                Log.w(TAG, "Could not copy a photo", error)
                complete = false
            }
        }
        return complete
    }

    /** Takes the photos of an earlier installation from the [folder] the user opened. Returns how many came back. */
    suspend fun bringBack(folder: Uri): Int = withContext(Dispatchers.IO) {
        lock.withLock {
            val wanted = photos().filterValues { !it.file.exists() }
            val old = HashMap<String, Uri>()
            try {
                val columns = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val folders = mutableListOf(DocumentsContract.getTreeDocumentId(folder))
                while (folders.isNotEmpty()) {
                    val children = DocumentsContract.buildChildDocumentsUriUsingTree(folder, folders.removeAt(0))
                    resolver.query(children, columns, null, null, null)?.use { row ->
                        while (row.moveToNext()) {
                            if (row.getString(1) == FOLDER.substringAfter('/')) folders += row.getString(0)   // Pictures was opened instead
                            val key = photoKey(row.getString(1))
                            val photo = wanted[key] ?: continue
                            val document = DocumentsContract.buildDocumentUriUsingTree(folder, row.getString(0))
                            copyIn(document, photo)
                            old[key] = document
                        }
                    }
                }
                // Replace the old copies with ones this installation may delete. An old one goes only when its new one is there.
                copyBothWays()
                val copies = if (SUPPORTED) copies() else emptyMap()
                old.filterKeys { it in copies }.values.forEach { DocumentsContract.deleteDocument(resolver, it) }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                Log.w(TAG, "Could not finish reading the folder", error)
            }
            old.keys.count { !it.startsWith("worn-") }
        }
    }

    suspend fun keys(): Set<String> = photos().keys

    /** Call it after the records are gone from the database, or the next [sync] makes the copies again. For a piece that
     * stays, its [file] goes in the same step, or [sync] brings one back from the other. */
    suspend fun deleteCopies(keys: Set<String>, file: File? = null) = withContext(Dispatchers.IO) {
        lock.withLock {
            file?.delete()
            if (SUPPORTED) try {
                copies().filterKeys { it in keys }.values.forEach { resolver.delete(it, null, null) }
            } catch (error: Exception) {
                Log.w(TAG, "Could not delete a copy", error)
            }
        }
    }

    private suspend fun photos(): Map<String, Photo> {
        val items = db.clothingItemDao().getAll()
        return items.associate { "item-${it.id}" to Photo(File(ImageFileUtil.originalPath(it.localImagePath)), it) } +
            db.outfitDao().getAll().associate { "outfit-${it.id}" to Photo(ImageFileUtil.outfitPicture(context, it.id)) } +
            items.associate { "worn-${it.id}" to Photo(File(ImageFileUtil.originalPath(it.localImagePath) + ImageFileUtil.WORN), it) }
    }

    private fun copies(): Map<String, Uri> = buildMap {
        resolver.query(Media.EXTERNAL_CONTENT_URI, arrayOf(Media._ID, Media.DISPLAY_NAME), "${Media.RELATIVE_PATH} = ?", arrayOf("$FOLDER/"), null)
            ?.use { row -> while (row.moveToNext()) put(photoKey(row.getString(1)), ContentUris.withAppendedId(Media.EXTERNAL_CONTENT_URI, row.getLong(0))) }
    }

    private suspend fun copyOut(key: String, photo: File) {
        if (photo.length() > LARGE) ImageFileUtil.smallJpeg(context, photo, ImageFileUtil.STORED_SIZE)?.let { small ->   // from before photos were made small
            val partial = File(photo.path + ".part")
            partial.writeBytes(small)
            check(partial.renameTo(photo)) { "Could not store a photo" }
        }
        val values = ContentValues().apply {
            put(Media.DISPLAY_NAME, "$key.jpg")
            put(Media.MIME_TYPE, "image/jpeg")
            put(Media.RELATIVE_PATH, FOLDER)
            put(Media.IS_PENDING, 1)
        }
        val copy = checkNotNull(resolver.insert(Media.EXTERNAL_CONTENT_URI, values)) { "No access to Pictures" }
        try {
            checkNotNull(resolver.openOutputStream(copy)).use { out -> photo.inputStream().use { it.copyTo(out) } }
            resolver.update(copy, ContentValues().apply { put(Media.IS_PENDING, 0) }, null, null)
        } catch (error: Exception) {
            resolver.delete(copy, null, null)
            throw error
        }
    }

    private suspend fun copyIn(copy: Uri, photo: Photo) {
        photo.file.parentFile?.mkdirs()
        val partial = File(photo.file.path + ".part")
        checkNotNull(resolver.openInputStream(copy)).use { input -> partial.outputStream().use { input.copyTo(it) } }
        check(partial.renameTo(photo.file)) { "Could not store a photo" }
        // also tells the screens to look again
        photo.item?.let { db.clothingItemDao().getById(it.id) }?.let { item ->
            val keepsShown = !photo.file.path.endsWith(ImageFileUtil.WORN) && File(item.localImagePath).exists()
            db.clothingItemDao().setPhoto(item.id, if (keepsShown) item.localImagePath else photo.file.path)
        }
    }

    companion object {
        private const val TAG = "PhotoFolder"
        private const val FOLDER = "Pictures/Stencilla"
        private const val LARGE = 600_000L

        // shortcut: Android 8 and 9 need a storage permission for this folder, so there photos go with the app. Add it if those phones matter.
        private val SUPPORTED = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

        val WHERE = if (SUPPORTED) "Photos stay on this phone, also in Pictures, Stencilla. Keep that folder and you can bring them back after a reinstall."
            else "Photos stay on this phone and are deleted together with the app."

        /** Where Android's folder picker opens. */
        val PICKER_START: Uri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:$FOLDER")
    }
}
