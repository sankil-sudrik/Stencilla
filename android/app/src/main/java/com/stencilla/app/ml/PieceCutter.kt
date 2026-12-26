package com.stencilla.app.ml

import android.content.Context
import android.graphics.Bitmap
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Cuts a piece of clothing out of its photo, on the phone itself. */
@Singleton
class PieceCutter @Inject constructor(@ApplicationContext private val context: Context) {
    private val segmenter by lazy {
        SubjectSegmentation.getClient(SubjectSegmenterOptions.Builder().enableForegroundBitmap().build())
    }

    /** The piece on a transparent background, or null when no clear piece stands out. Throws while the model is still being fetched. */
    suspend fun cut(photo: File): Bitmap? {
        val request = ImageRequest.Builder(context).data(photo).size(1024).allowHardware(false).build()
        val bitmap = context.imageLoader.execute(request).drawable?.toBitmap() ?: return null
        val piece = Tasks.await(segmenter.process(InputImage.fromBitmap(bitmap, 0)), 60, TimeUnit.SECONDS).foregroundBitmap ?: return null
        val pixels = IntArray(piece.width * piece.height)
        piece.getPixels(pixels, 0, piece.width, 0, 0, piece.width, piece.height)
        val box = pieceBounds(pixels, piece.width) ?: return null
        return Bitmap.createBitmap(piece, box.left, box.top, box.width, box.height)
    }
}

internal data class Box(val left: Int, val top: Int, val width: Int, val height: Int)

/** The part of the picture that is not transparent; null when that is nearly nothing. */
internal fun pieceBounds(pixels: IntArray, width: Int): Box? {
    var left = width; var right = -1; var top = -1; var bottom = -1; var filled = 0
    pixels.forEachIndexed { i, pixel ->
        if (pixel ushr 24 > 40) {
            val x = i % width; val y = i / width
            if (x < left) left = x
            if (x > right) right = x
            if (top < 0) top = y
            bottom = y; filled++
        }
    }
    return if (filled < pixels.size / 40) null else Box(left, top, right - left + 1, bottom - top + 1)
}
