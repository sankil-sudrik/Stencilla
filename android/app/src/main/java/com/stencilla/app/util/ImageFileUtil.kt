package com.stencilla.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object ImageFileUtil {
    /** Added to a photo's path for the piece cut out of it; an empty file means there is nothing to cut or the original is preferred. */
    const val CUT = ".cut.webp"

    /** Added to a photo's path for the picture of the piece on the mannequin. JPEG up to 1.8.0, now WebP: readers look at the
     * content, and with one name for both the older pictures and copies keep working. */
    const val WORN = ".worn.jpg"

    /** Added to a photo's path for the place of its piece, until that is cut out. */
    const val BOX = ".box"

    /** Longest side of a stored clothing photo in pixels: enough to read fabric and prints, about 80 to 250 KB. */
    const val STORED_SIZE = 1280

    /** Percent kept around a piece from a photo of several: what is cut off here is lost for good, extra background is not a problem. */
    const val PIECE_MARGIN = 20

    /** Pieces are cut from a larger version of the photo, so that a small piece stays sharp. */
    private const val CROP_SOURCE = 2560

    fun originalPath(path: String) = path.removeSuffix(CUT).removeSuffix(WORN)

    /** The real piece behind a shown picture: what is shown, or for a mannequin picture the cut-out or the photo it was drawn from. */
    fun piecePhoto(path: String): File {
        if (!path.endsWith(WORN)) return File(path)
        val photo = originalPath(path)
        return File(photo + CUT).takeIf { it.length() > 0 } ?: File(photo)
    }

    fun wardrobeDir(context: Context) = File(context.filesDir, "wardrobe")
    fun outfitPicture(context: Context, outfitId: String) = File(context.filesDir, "outfits/$outfitId.jpg")

    /** A JPEG copy of any photo, upright and at most [maxSize] pixels long. Null when the file is not a readable picture. */
    suspend fun smallJpeg(context: Context, file: File, maxSize: Int): ByteArray? = sideBySide(context, listOf(file), maxSize)

    /** The photos next to each other in one JPEG of at most [maxSize] pixels. JPEG has no transparency, so cut-outs go on
     * light grey: white clothes would vanish on white. Null when one of the files is not a readable picture. */
    suspend fun sideBySide(context: Context, files: List<File>, maxSize: Int): ByteArray? {
        val gap = maxSize / 40
        val width = (maxSize - gap * (files.size - 1)) / files.size
        val bitmaps = files.map { decode(context, it, width, maxSize) ?: return null }
        val sheet = Bitmap.createBitmap(bitmaps.sumOf { it.width } + gap * (files.size - 1), bitmaps.maxOf { it.height }, Bitmap.Config.ARGB_8888)
        Canvas(sheet).apply {
            drawColor(0xFFDCDCDC.toInt())
            var left = 0
            bitmaps.forEach { drawBitmap(it, left.toFloat(), (sheet.height - it.height) / 2f, null); left += it.width + gap }
        }
        return ByteArrayOutputStream().also { sheet.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
    }

    /** The same picture as WebP, or as it came when that is not smaller. */
    fun smaller(picture: ByteArray): ByteArray {
        val bitmap = BitmapFactory.decodeByteArray(picture, 0, picture.size) ?: error("The picture could not be read.")
        @Suppress("DEPRECATION")   // its replacement needs Android 11
        val webp = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.WEBP, 85, it) }.toByteArray()
        return if (webp.size in 1 until picture.size) webp else picture
    }

    /** A part of a photo as a JPEG of at most [maxSize] pixels. [box] and [margin] as in [cropEdges]. Null when the file is not a readable picture. */
    suspend fun crop(context: Context, file: File, box: List<Int>, maxSize: Int, margin: Int = 5): ByteArray? {
        val photo = decode(context, file, CROP_SOURCE, CROP_SOURCE) ?: return null
        val (left, top, right, bottom) = cropEdges(box, photo.width, photo.height, margin)
        val scale = minOf(1f, maxSize.toFloat() / maxOf(right - left, bottom - top))
        val part = Bitmap.createBitmap(((right - left) * scale).toInt().coerceAtLeast(1), ((bottom - top) * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        Canvas(part).apply {
            drawColor(0xFFDCDCDC.toInt())
            drawBitmap(photo, Rect(left, top, right, bottom), Rect(0, 0, part.width, part.height), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        return ByteArrayOutputStream().also { part.compress(Bitmap.CompressFormat.JPEG, 88, it) }.toByteArray()
    }

    /** Left, top, right and bottom in pixels for a [box] in thousandths of the photo, with a [margin] in percent on every side: the AI's edges are rough. */
    fun cropEdges(box: List<Int>, width: Int, height: Int, margin: Int = 5): List<Int> {
        val (left, top, right, bottom) = box
        val marginX = (right - left) * margin / 100
        val marginY = (bottom - top) * margin / 100
        return listOf(
            (left - marginX).coerceAtLeast(0) * width / 1000,
            (top - marginY).coerceAtLeast(0) * height / 1000,
            (right + marginX).coerceAtMost(1000) * width / 1000,
            (bottom + marginY).coerceAtMost(1000) * height / 1000,
        )
    }

    /** As [cropEdges]. Shoes have only floor beside and below them, so a box that is too small there does not cost them their toes. */
    fun pieceEdges(box: List<Int>, width: Int, height: Int, shoes: Boolean): List<Int> {
        val near = cropEdges(box, width, height)
        return if (shoes) cropEdges(box, width, height, PIECE_MARGIN).toMutableList().also { it[1] = near[1] } else near
    }

    /** Where a [box] is once its photo is cropped to it with a [margin], in thousandths of the crop. */
    fun boxInCrop(box: List<Int>, margin: Int): List<Int> {
        val (left, top, right, bottom) = cropEdges(box, 1000, 1000, margin)
        fun inside(at: Int, from: Int, to: Int) = (at - from) * 1000 / (to - from).coerceAtLeast(1)
        return listOf(inside(box[0], left, right), inside(box[1], top, bottom), inside(box[2], left, right), inside(box[3], top, bottom))
    }

    /** Coil turns the photo upright. */
    private suspend fun decode(context: Context, file: File, width: Int, height: Int): Bitmap? {
        val request = ImageRequest.Builder(context).data(file).size(width, height).allowHardware(false)
            .memoryCachePolicy(CachePolicy.DISABLED).build()
        return context.imageLoader.execute(request).drawable?.toBitmap()
    }

    fun createCaptureUri(context: Context): Uri {
        val cacheDir = File(context.cacheDir, "camera_captures").also { it.mkdirs() }
        val file = File(cacheDir, "${UUID.randomUUID()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun copyToCache(context: Context, uri: Uri): File {
        val cacheDir = File(context.cacheDir, "camera_captures").also { it.mkdirs() }
        val dest = File(cacheDir, "${UUID.randomUUID()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output -> input.copyTo(output) }
        } ?: error("Cannot open URI: $uri")
        return dest
    }

    fun jpegPart(field: String, jpeg: ByteArray): MultipartBody.Part =
        MultipartBody.Part.createFormData(field, "photo.jpg", jpeg.toRequestBody("image/jpeg".toMediaType()))
}
