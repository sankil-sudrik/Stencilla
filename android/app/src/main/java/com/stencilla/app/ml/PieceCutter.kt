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
import com.stencilla.app.util.ImageFileUtil
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Cuts a piece of clothing out of its photo, on the phone itself. */
@Singleton
class PieceCutter @Inject constructor(@ApplicationContext private val context: Context) {
    private val segmenter by lazy {
        val subjects = SubjectSegmenterOptions.SubjectResultOptions.Builder().enableSubjectBitmap().build()
        SubjectSegmentation.getClient(SubjectSegmenterOptions.Builder().enableMultipleSubjects(subjects).build())
    }

    /**
     * The piece on a transparent background, with parts the model missed patched from the photo, or null when no clear
     * piece stands out. The pixels stay those of the photo. With its place, a [box] in thousandths of the photo, nothing
     * beside the piece is kept ([shoes] get more room), and null also means that too much of the piece would be lost. Throws while the model is
     * still being fetched.
     */
    suspend fun cut(photo: File, box: List<Int>? = null, shoes: Boolean = false): Bitmap? {
        val request = ImageRequest.Builder(context).data(photo).size(ImageFileUtil.STORED_SIZE).allowHardware(false).build()
        val bitmap = context.imageLoader.execute(request).drawable?.toBitmap() ?: return null
        val width = bitmap.width
        val height = bitmap.height
        val subjects = Tasks.await(segmenter.process(InputImage.fromBitmap(bitmap, 0)), 60, TimeUnit.SECONDS).subjects.filter { it.bitmap != null }
        val pixels = IntArray(width * height)
        val own = if (box != null) subjects else subjects.filterNot { isNeighbour(Box(it.startX, it.startY, it.width, it.height), width, height) }.ifEmpty { subjects }
        for (subject in own) {
            val part = IntArray(subject.width * subject.height)
            subject.bitmap!!.getPixels(part, 0, subject.width, 0, 0, subject.width, subject.height)
            part.forEachIndexed { i, pixel ->
                val at = (subject.startY + i / subject.width) * width + subject.startX + i % subject.width
                if (pixel ushr 24 > pixels[at] ushr 24) pixels[at] = pixel
            }
        }
        if (box != null) keepOnly(ImageFileUtil.pieceEdges(box, width, height, shoes), pixels, width)
        val piece = BooleanArray(pixels.size) { pixels[it] ushr 24 > SEEN }
        val photoPixels = IntArray(pixels.size).also { bitmap.getPixels(it, 0, width, 0, 0, width, height) }
        patched(piece, width).forEachIndexed { i, inside -> if (inside && !piece[i]) pixels[i] = photoPixels[i] }
        val bounds = pieceBounds(pixels, width) ?: return null
        if (box != null && !isWhole(pixels, width, ImageFileUtil.cropEdges(box, width, height, 0), bounds)) return null
        return Bitmap.createBitmap(pixels, bounds.top * width + bounds.left, width, bounds.width, bounds.height, Bitmap.Config.ARGB_8888)
    }
}

/** Pixels less opaque than this do not count as part of the piece. */
private const val SEEN = 40

/** Clears everything outside [edges] (left, top, right, bottom). */
internal fun keepOnly(edges: List<Int>, pixels: IntArray, width: Int) {
    val (left, top, right, bottom) = edges
    for (i in pixels.indices) if (i % width !in left until right || i / width !in top until bottom) pixels[i] = 0
}

/** Whether what was cut out can be the whole piece at [edges]: nearly as wide and as high, and not just a few scraps of it. */
internal fun isWhole(pixels: IntArray, width: Int, edges: List<Int>, bounds: Box): Boolean {
    val (left, top, right, bottom) = edges
    val filled = pixels.count { it ushr 24 > SEEN }
    return bounds.width >= (right - left) * 0.8f && bounds.height >= (bottom - top) * 0.8f && filled >= (right - left) * (bottom - top) / 4
}

/** Another piece that reaches into the picture from the side: it touches the edge and its middle is far out. */
internal fun isNeighbour(subject: Box, width: Int, height: Int): Boolean {
    val touches = subject.left <= 2 || subject.top <= 2 || subject.left + subject.width >= width - 2 || subject.top + subject.height >= height - 2
    val x = (subject.left + subject.width / 2f) / width
    val y = (subject.top + subject.height / 2f) / height
    return touches && (x !in 0.15f..0.85f || y !in 0.15f..0.85f)
}

/** [piece] without the notches at its edge and the small holes in it. Large holes, such as inside a bag's handle, stay open. */
internal fun patched(piece: BooleanArray, width: Int): BooleanArray {
    val reach = maxOf(width, piece.size / width) / 100
    fun BooleanArray.inverted() = BooleanArray(size) { !this[it] }
    val closed = grown(grown(piece, width, reach).inverted(), width, reach).inverted()
    val largestHole = closed.count { it } / 50
    val seen = closed.copyOf()
    val gap = IntArray(piece.size)
    for (start in seen.indices) {
        if (seen[start]) continue
        var end = 0; var next = 0; var open = false
        fun add(i: Int) { if (!seen[i]) { seen[i] = true; gap[end++] = i } }
        add(start)
        while (next < end) {
            val i = gap[next++]; val x = i % width
            if (x > 0) add(i - 1) else open = true
            if (x < width - 1) add(i + 1) else open = true
            if (i >= width) add(i - width) else open = true
            if (i < seen.size - width) add(i + width) else open = true
        }
        if (!open && end <= largestHole) for (i in 0 until end) closed[gap[i]] = true
    }
    return closed
}

/** [area] made larger by [reach] pixels on every side. */
private fun grown(area: BooleanArray, width: Int, reach: Int): BooleanArray {
    fun pass(from: BooleanArray, lines: Int, length: Int, at: (line: Int, i: Int) -> Int) = BooleanArray(from.size).also { to ->
        for (line in 0 until lines) {
            var until = -1
            for (i in 0 until length + reach) {
                if (i < length && from[at(line, i)]) until = i + 2 * reach
                if (i >= reach && i <= until) to[at(line, i - reach)] = true
            }
        }
    }
    val height = area.size / width
    val wide = pass(area, height, width) { y, x -> y * width + x }
    return pass(wide, width, height) { x, y -> y * width + x }
}

internal data class Box(val left: Int, val top: Int, val width: Int, val height: Int)

/** The part of the picture that is not transparent; null when that is nearly nothing. */
internal fun pieceBounds(pixels: IntArray, width: Int): Box? {
    var left = width; var right = -1; var top = -1; var bottom = -1; var filled = 0
    pixels.forEachIndexed { i, pixel ->
        if (pixel ushr 24 > SEEN) {
            val x = i % width; val y = i / width
            if (x < left) left = x
            if (x > right) right = x
            if (top < 0) top = y
            bottom = y; filled++
        }
    }
    return if (filled < pixels.size / 40) null else Box(left, top, right - left + 1, bottom - top + 1)
}
