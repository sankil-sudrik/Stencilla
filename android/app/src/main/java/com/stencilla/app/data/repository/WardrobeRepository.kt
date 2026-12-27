package com.stencilla.app.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.stencilla.app.data.local.db.ClothingItemDao
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.remote.ApiService
import com.stencilla.app.ml.OnDeviceLabeler
import com.stencilla.app.ml.PieceCutter
import com.stencilla.app.util.ImageFileUtil
import com.stencilla.app.util.ImageFileUtil.CUT
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WardrobeRepository @Inject constructor(
    private val api: ApiService,
    private val onDeviceLabeler: OnDeviceLabeler,
    private val dao: ClothingItemDao,
    private val cutter: PieceCutter,
    private val photos: PhotoFolder,
) {
    fun observeItems(): Flow<List<ClothingItemEntity>> = dao.observeAll()
    fun observeByCategory(category: String): Flow<List<ClothingItemEntity>> = dao.observeByCategory(category)

    /**
     * The AI fills in the details from the photo. When it cannot, the piece is still saved if the user said
     * what it is ([category]); without that the error is passed on and nothing is kept.
     */
    suspend fun addItem(context: Context, imageUri: Uri, category: String? = null): ClothingItemEntity {
        val localFile = ImageFileUtil.copyToInternalStorage(context, imageUri)
        try {
            val roughLabel = onDeviceLabeler.labelImage(context, imageUri)
            val tags = try {
                val photo = withContext(Dispatchers.IO) { ImageFileUtil.smallJpeg(context, localFile, ImageFileUtil.STORED_SIZE) }
                    ?: error("This photo could not be opened. Please choose another one.")
                localFile.writeBytes(photo)   // only the small copy is kept
                api.tagClothingItem(ImageFileUtil.jpegPart("image", photo))
            } catch (error: Exception) {
                if (error is CancellationException || category == null) throw error
                null
            }
            val entity = ClothingItemEntity(
                id = UUID.randomUUID().toString(),
                localImagePath = localFile.absolutePath,
                onDeviceLabel = roughLabel,
                category = category ?: tags?.category,
                subcategory = tags?.subcategory,
                colorPrimary = tags?.colorPrimary,
                colorSecondary = tags?.colorSecondary,
                colorPrimaryHex = tags?.colorPrimaryHex,
                colorSecondaryHex = tags?.colorSecondaryHex,
                pattern = tags?.pattern,
                formality = tags?.formality,
                season = tags?.season,
                material = tags?.material,
                fit = tags?.fit,
                condition = "good",
                aiImageDescription = tags?.aiImageDescription,
                needsClarification = tags?.needsClarification ?: false,
                clarificationQuestion = tags?.clarificationQuestion,
                aiTagged = true, // means "has tags": outfits only use items with this set
            )
            dao.insert(entity)
            return entity
        } catch (error: Exception) {
            localFile.delete() // a failed upload must not leave an untracked wardrobe photo behind
            throw error
        }
    }

    suspend fun getItem(id: String): ClothingItemEntity? = dao.getById(id)

    /** The photo is kept as stored: it may have been cut out since [item] was read. */
    suspend fun updateItem(item: ClothingItemEntity) =
        dao.update(item.copy(localImagePath = dao.getById(item.id)?.localImagePath ?: item.localImagePath))

    /** Shows the piece cut out of its photo, one after the other, for old and new photos. Runs as long as the app is open. */
    suspend fun cutOutPhotos() = withContext(Dispatchers.IO) {
        dao.observeAll().collectLatest { items ->
            repeat(CUT_TRIES) {
                if (items.all { cutOut(it) }) return@collectLatest
                delay(30_000)   // Google Play services fetches the model on first use
            }
        }
    }

    /** False when it should be tried again later. */
    private suspend fun cutOut(item: ClothingItemEntity): Boolean {
        val photo = File(item.localImagePath)
        val cut = File(photo.path + CUT)
        if (photo.path.endsWith(CUT) || cut.exists() || !photo.exists()) return true
        val piece = try {
            cutter.cut(photo)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            Log.w("Wardrobe", "Could not cut out a photo yet", error)
            return false
        }
        withContext(NonCancellable) {
            if (piece == null) {
                cut.createNewFile()   // empty: looked at, nothing to cut
            } else {
                val partial = File(cut.path + ".part")
                @Suppress("DEPRECATION")   // its replacement needs Android 11
                partial.outputStream().use { piece.compress(Bitmap.CompressFormat.WEBP, 90, it) }
                if (partial.renameTo(cut)) dao.setPhoto(item.id, cut.path)
            }
        }
        return true
    }

    /** The other version of the photo, if there is one: the original for a cut-out, the cut-out for an original. */
    fun otherPhoto(item: ClothingItemEntity): File? {
        val path = item.localImagePath
        return File(if (path.endsWith(CUT)) path.removeSuffix(CUT) else path + CUT).takeIf { it.length() > 0 }
    }

    suspend fun setPhoto(id: String, photo: File) = dao.setPhoto(id, photo.path)

    suspend fun deleteItem(item: ClothingItemEntity) {
        val photo = (dao.getById(item.id) ?: item).localImagePath.removeSuffix(CUT)
        dao.delete(item)
        photos.deleteCopies(setOf("item-${item.id}"))
        File(photo).delete()
        File(photo + CUT).delete()
    }

    private companion object {
        const val CUT_TRIES = 10
    }
}
