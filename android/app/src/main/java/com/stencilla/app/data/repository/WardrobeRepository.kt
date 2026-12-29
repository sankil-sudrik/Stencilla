package com.stencilla.app.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.stencilla.app.data.local.db.ClothingItemDao
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.remote.ApiService
import com.stencilla.app.data.remote.dto.ClothingTagResponse
import com.stencilla.app.ml.OnDeviceLabeler
import com.stencilla.app.ml.PieceCutter
import com.stencilla.app.util.ImageFileUtil
import com.stencilla.app.util.ImageFileUtil.BOX
import com.stencilla.app.util.ImageFileUtil.CUT
import com.stencilla.app.util.ImageFileUtil.WORN
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/** Why [adding] pieces to the [have] in the closet is too many for a plan with [most]; null when they fit. */
internal fun noRoom(plan: String, most: Int?, have: Int, adding: Int): String? = when {
    most == null || adding == 0 || have + adding <= most -> null
    have >= most -> "Your closet is full: the $plan plan holds $most pieces. Remove one you no longer wear to add another."
    else -> "The $plan plan holds $most pieces and you have $have. Choose only ${most - have} of these."
}

/** The pieces of one photo. [watchLeftOut]: a watch in it is too small to be shown well, so it needs a photo of its own. */
data class PhotoPieces(val pieces: List<ClothingItemEntity>, val watchLeftOut: Boolean)

/** [found] without a watch that is only a small part of the photo: its dial and strap would be blurred. */
internal fun withoutSmallWatches(found: List<ClothingTagResponse>): List<ClothingTagResponse> {
    if (found.all { it.category == "watch" }) return found
    fun isLarge(box: List<Int>?) = box != null && maxOf(box[2] - box[0], box[3] - box[1]) >= 350
    return found.filterIndexed { i, piece -> piece.category != "watch" || i == 0 && isLarge(piece.box) }
}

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
     * The clothes in a photo, each with a picture of its own and the details the AI saw. Nothing is in the closet
     * until [save]. When the AI cannot help, there is still one piece if the user said what it is ([category]).
     */
    suspend fun findPieces(context: Context, imageUri: Uri, category: String? = null): PhotoPieces = withContext(Dispatchers.IO) {
        val source = ImageFileUtil.copyToCache(context, imageUri)
        val pictures = mutableListOf<File>()
        try {
            val photo = ImageFileUtil.smallJpeg(context, source, ImageFileUtil.STORED_SIZE)
                ?: error("This photo could not be opened. Please choose another one.")
            val found = try {
                api.findPieces(ImageFileUtil.jpegPart("image", photo)).pieces
            } catch (error: Exception) {
                if (error is CancellationException || category == null) throw error
                emptyList()
            }
            val pieces = if (category == null) withoutSmallWatches(found) else listOf(
                found.find { it.category == category } ?: (found.firstOrNull() ?: ClothingTagResponse()).let { it.copy(category = it.category ?: category) }
            )
            var canCut = true   // not while the phone is still fetching the model
            val items = pieces.map { tags ->
                val picture = File(source.parentFile, "${UUID.randomUUID()}.jpg").also(pictures::add)
                val part = tags.box?.takeIf { found.size > 1 }?.let { ImageFileUtil.crop(context, source, it, ImageFileUtil.STORED_SIZE, ImageFileUtil.PIECE_MARGIN) }
                picture.writeBytes(part ?: photo)
                // Cut out now, while its place is known and so that the user sees the picture before saving it.
                val box = tags.box?.let { if (part == null) it else ImageFileUtil.boxInCrop(it, ImageFileUtil.PIECE_MARGIN) }
                if (box != null) File(picture.path + BOX).writeText(box.joinToString(","))
                canCut = canCut && writeCut(picture, tags.category == "shoes")
                ClothingItemEntity(
                    id = UUID.randomUUID().toString(),
                    localImagePath = shownPhoto(picture).path,
                    onDeviceLabel = onDeviceLabeler.labelImage(context, Uri.fromFile(picture)),
                    condition = "good",
                    aiTagged = true, // means "has tags": outfits only use items with this set
                ).withTags(tags).copy(needsClarification = found.isNotEmpty())
            }
            PhotoPieces(items, watchLeftOut = category == null && pieces.size < found.size)
        } catch (error: Exception) {
            pictures.forEach(::deleteFiles)
            throw error
        } finally {
            source.delete()
        }
    }

    /**
     * Throws when the plan has no room for [adding] more pieces. Without an answer from the server they are let in:
     * it counts them again when their details are saved to the account.
     */
    suspend fun checkRoom(adding: Int) {
        val plan = runCatching { withTimeoutOrNull(5_000) { api.getPlan() } }.getOrNull()?.plan ?: return
        noRoom(plan.name, plan.pieces, dao.getAll().size, adding)?.let { error(it) }
    }

    /** Puts pieces from [findPieces] into the closet. Their pictures leave the cache, which Android may empty. */
    suspend fun save(context: Context, pieces: List<ClothingItemEntity>) = withContext(Dispatchers.IO + NonCancellable) {
        val folder = ImageFileUtil.wardrobeDir(context)
        pieces.forEach { piece ->
            val picture = File(ImageFileUtil.originalPath(piece.localImagePath))
            val kept = File(folder, picture.name)
            copyFiles(picture, kept)
            dao.insert(piece.copy(localImagePath = shownPhoto(kept).path))
            deleteFiles(picture)
        }
    }

    /** Gives [item], whose photo is gone, the picture of [piece] from [findPieces]. Tags, outfits and history stay. */
    suspend fun refill(item: ClothingItemEntity, piece: ClothingItemEntity) = withContext(Dispatchers.IO + NonCancellable) {
        val picture = File(ImageFileUtil.originalPath(piece.localImagePath))
        val photo = File(ImageFileUtil.originalPath(item.localImagePath))
        copyFiles(picture, photo)
        val shown = item.localImagePath.takeIf { it.endsWith(WORN) && File(it).exists() } ?: shownPhoto(photo).path
        dao.update(item.copy(localImagePath = shown, aiImageDescription = piece.aiImageDescription ?: item.aiImageDescription))
        deleteFiles(picture)
    }

    fun discard(pieces: List<ClothingItemEntity>) = pieces.forEach { deleteFiles(File(ImageFileUtil.originalPath(it.localImagePath))) }

    /** The cut-out of a photo, or the photo itself when there is none. */
    private fun shownPhoto(photo: File) = File(photo.path + CUT).takeIf { it.length() > 0 } ?: photo

    /** A photo with what belongs to it. What [to] had before does not fit the new photo and goes. */
    private fun copyFiles(from: File, to: File) {
        from.copyTo(to, overwrite = true)
        for (extra in listOf(CUT, BOX)) {
            val file = File(from.path + extra)
            if (file.exists()) file.copyTo(File(to.path + extra), overwrite = true) else File(to.path + extra).delete()
        }
    }

    private fun deleteFiles(photo: File) = listOf("", CUT, BOX, WORN).forEach { File(photo.path + it).delete() }

    /** The piece in the closet that [piece] seems to be, if any. */
    suspend fun twinOf(piece: ClothingItemEntity): ClothingItemEntity? = dao.getAll().find { looksLikeSame(piece, it) }

    /** Looks at the stored photo of [item] again. [correction] tells the AI what it got wrong; the piece may then be of another category. */
    suspend fun readAgain(context: Context, item: ClothingItemEntity, correction: String? = null): ClothingTagResponse = withContext(Dispatchers.IO) {
        val photo = ImageFileUtil.smallJpeg(context, File(ImageFileUtil.originalPath(item.localImagePath)), ImageFileUtil.STORED_SIZE)
            ?: error("The photo of this piece could not be opened.")
        val found = api.findPieces(ImageFileUtil.jpegPart("image", photo), correction?.toRequestBody("text/plain".toMediaType())).pieces
        found.find { correction == null && it.category == item.category } ?: found.firstOrNull() ?: error("No details could be read from this photo.")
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
        val photo = File(ImageFileUtil.originalPath(item.localImagePath))
        val cut = File(photo.path + CUT)
        if (cut.exists() || !photo.exists()) return true
        if (!writeCut(photo, item.category == "shoes")) return false
        // The mannequin picture may already be there: it stays.
        withContext(NonCancellable) { if (cut.length() > 0 && dao.getById(item.id)?.localImagePath == photo.path) dao.setPhoto(item.id, cut.path) }
        return true
    }

    /** Cuts the piece out of [photo] into a file beside it, empty when it is better shown as photographed. False when it should be tried again later. */
    private suspend fun writeCut(photo: File, shoes: Boolean): Boolean {
        val cut = File(photo.path + CUT)
        val place = File(photo.path + BOX)
        val piece = try {
            cutter.cut(photo, place.takeIf { it.exists() }?.readText()?.split(",")?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 4 }, shoes)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            Log.w("Wardrobe", "Could not cut out a photo yet", error)
            return false
        }
        withContext(NonCancellable) {
            if (piece == null) {
                cut.createNewFile()
            } else {
                val partial = File(cut.path + ".part")
                @Suppress("DEPRECATION")   // its replacement needs Android 11
                partial.outputStream().use { piece.compress(Bitmap.CompressFormat.WEBP, 90, it) }
                partial.renameTo(cut)
            }
            place.delete()
        }
        return true
    }

    /** The other picture of an accessory: cut out or as photographed. Null for clothes, which are shown on the mannequin. */
    fun nextPhoto(item: ClothingItemEntity): File? {
        val photo = ImageFileUtil.originalPath(item.localImagePath)
        val versions = listOf(photo + CUT, photo).map(::File).filter { it.length() > 0 }
        return if (item.goesOnMannequin || versions.size < 2) null else versions.first { it.path != item.localImagePath }
    }

    suspend fun setPhoto(id: String, photo: File) = dao.setPhoto(id, photo.path)

    suspend fun deleteItem(item: ClothingItemEntity) {
        val photo = File(ImageFileUtil.originalPath((dao.getById(item.id) ?: item).localImagePath))
        dao.delete(item)
        photos.deleteCopies(setOf("item-${item.id}", "worn-${item.id}"))
        deleteFiles(photo)
    }

    private companion object {
        const val CUT_TRIES = 10
    }
}

/** Everything the AI reads from a photo, and the question whether it is right. What only the owner knows stays. */
internal fun ClothingItemEntity.withTags(tags: ClothingTagResponse) = copy(
    category = tags.category ?: category,
    subcategory = tags.subcategory,
    colorPrimary = tags.colorPrimary,
    colorSecondary = tags.colorSecondary,
    colorPrimaryHex = tags.colorPrimaryHex,
    colorSecondaryHex = tags.colorSecondaryHex,
    pattern = tags.pattern,
    formality = tags.formality,
    season = tags.season,
    material = tags.material,
    fit = tags.fit,
    aiImageDescription = tags.aiImageDescription,
    corrections = null,
    needsClarification = true,
    clarificationQuestion = tags.clarificationQuestion,
)

/** Goes by the details the AI saw, so it is only a reason to ask the user. */
internal fun looksLikeSame(a: ClothingItemEntity, b: ClothingItemEntity): Boolean {
    // What it is comes last: "crew neck T-shirt", "slim joggers".
    fun kind(text: String?) = text.orEmpty().lowercase().replace("-", "").split(Regex("[^a-z]+")).lastOrNull { it.length > 2 }?.trimEnd('s')
    // What is not known is no reason to think of the same piece.
    fun same(x: String?, y: String?) = !x.isNullOrBlank() && x.trim().equals(y?.trim(), ignoreCase = true)
    fun rgb(hex: String?) = hex?.removePrefix("#")?.takeIf { it.length == 6 }?.toIntOrNull(16)?.let { listOf(it shr 16, it shr 8 and 255, it and 255) }
    val colorA = rgb(a.colorPrimaryHex)
    val colorB = rgb(b.colorPrimaryHex)
    val sameName = same(a.colorPrimary, b.colorPrimary)
    // Two photos of one piece differ in light; light blue and dark blue are both "blue".
    val sameColor = if (colorA == null || colorB == null) sameName
        else colorA.zip(colorB).all { (x, y) -> abs(x - y) <= if (sameName) 60 else 28 }
    return same(a.category, b.category) && same(a.pattern, b.pattern) && sameColor && same(kind(a.subcategory), kind(b.subcategory))
}
