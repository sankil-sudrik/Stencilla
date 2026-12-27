package com.stencilla.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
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

    /** Longest side of a stored clothing photo in pixels: enough to read fabric and prints, about 80 to 250 KB. */
    const val STORED_SIZE = 1280

    fun originalPath(path: String) = path.removeSuffix(CUT)
    fun wardrobeDir(context: Context) = File(context.filesDir, "wardrobe")
    fun outfitPicture(context: Context, outfitId: String) = File(context.filesDir, "outfits/$outfitId.jpg")

    /** A JPEG copy of any photo, upright and at most [maxSize] pixels long. Null when the file is not a readable picture. */
    suspend fun smallJpeg(context: Context, file: File, maxSize: Int): ByteArray? = sideBySide(context, listOf(file), maxSize)

    /** The photos next to each other in one JPEG of at most [maxSize] pixels. JPEG has no transparency, so cut-outs go on
     * light grey: white clothes would vanish on white. Null when one of the files is not a readable picture. */
    suspend fun sideBySide(context: Context, files: List<File>, maxSize: Int): ByteArray? {
        val gap = maxSize / 40
        val width = (maxSize - gap * (files.size - 1)) / files.size
        val bitmaps = files.map { file ->
            val request = ImageRequest.Builder(context).data(file).size(width, maxSize).allowHardware(false)
                .memoryCachePolicy(CachePolicy.DISABLED).build()
            context.imageLoader.execute(request).drawable?.toBitmap() ?: return null
        }
        val sheet = Bitmap.createBitmap(bitmaps.sumOf { it.width } + gap * (files.size - 1), bitmaps.maxOf { it.height }, Bitmap.Config.ARGB_8888)
        Canvas(sheet).apply {
            drawColor(0xFFDCDCDC.toInt())
            var left = 0
            bitmaps.forEach { drawBitmap(it, left.toFloat(), (sheet.height - it.height) / 2f, null); left += it.width + gap }
        }
        return ByteArrayOutputStream().also { sheet.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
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

    fun copyToInternalStorage(context: Context, uri: Uri): File {
        val dir = wardrobeDir(context).also { it.mkdirs() }
        val dest = File(dir, "${UUID.randomUUID()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output -> input.copyTo(output) }
        } ?: error("Cannot open URI: $uri")
        return dest
    }

    fun jpegPart(field: String, jpeg: ByteArray): MultipartBody.Part =
        MultipartBody.Part.createFormData(field, "photo.jpg", jpeg.toRequestBody("image/jpeg".toMediaType()))
}
