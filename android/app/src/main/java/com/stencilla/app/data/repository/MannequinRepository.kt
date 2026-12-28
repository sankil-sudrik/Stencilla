package com.stencilla.app.data.repository

import android.content.Context
import android.util.Log
import com.stencilla.app.data.local.db.ClothingItemDao
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.remote.ApiService
import com.stencilla.app.data.remote.dto.PictureSlotDto
import com.stencilla.app.util.ImageFileUtil
import com.stencilla.app.util.ImageFileUtil.CUT
import com.stencilla.app.util.ImageFileUtil.WORN
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import java.io.File
import java.net.ConnectException
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** The server makes one picture at a time per person: a piece and a full look wait for each other. */
internal val pictureTurn = Mutex()

/** Shows the clothes in the closet on the mannequin: draws one picture after the other and keeps them on the phone. */
@Singleton
class MannequinRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: ApiService,
    private val dao: ClothingItemDao,
    private val photos: PhotoFolder,
    private val settings: SettingsRepository,
) {
    /** [usedUp]: no free pictures left for now. [failures]: how often a piece did not work since the app was opened. [redraws] tells the item page that a picture was removed. */
    data class State(val usedUp: Boolean = false, val failures: Map<String, Int> = emptyMap(), val redraws: Int = 0)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    /** Pieces that were changed while their picture was being drawn. */
    private val outdated: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Runs as long as the app is open. */
    suspend fun drawAll() = withContext(Dispatchers.IO) {
        launch { dao.observeAll().collect { items -> items.forEach { showRightPicture(it) } } }
        dao.observeAll().conflate().collect {
            while (true) {
                val waiting = dao.getAll().filter(::needsPicture)
                if (waiting.isEmpty()) break
                // A new photo is cut out first: without the background it is drawn more exactly.
                val item = waiting.find {
                    val photo = File(ImageFileUtil.originalPath(it.localImagePath))
                    File(photo.path + CUT).exists() || System.currentTimeMillis() - photo.lastModified() > CUT_TIME
                }
                if (item == null) {
                    delay(5_000)
                    continue
                }
                photos.sync()   // the picture may still be in the photo folder after a reinstall
                if (needsPicture(item)) delay(draw(item))
            }
        }
    }

    /** Once there is a mannequin picture it is the only one shown, but never for accessories, which older versions drew too. */
    private suspend fun showRightPicture(item: ClothingItemEntity) {
        val worn = File(ImageFileUtil.originalPath(item.localImagePath) + WORN)
        val right = if (!item.goesOnMannequin) ImageFileUtil.piecePhoto(item.localImagePath) else if (worn.exists()) worn else return
        if (right.path != item.localImagePath) dao.setPhoto(item.id, right.path)
    }

    private fun needsPicture(item: ClothingItemEntity): Boolean {
        val photo = ImageFileUtil.originalPath(item.localImagePath)
        return item.goesOnMannequin && !File(photo + WORN).exists() && File(photo).exists() && (_state.value.failures[item.id] ?: 0) < MAX_FAILURES
    }

    /** Returns how long to wait before the next one. */
    private suspend fun draw(item: ClothingItemEntity): Long = try {
        withContext(NonCancellable) { drawPicture(item) }   // it counts against the free allowance, so it is not thrown away
        _state.update { it.copy(usedUp = false) }
        0
    } catch (error: Exception) {
        if (error is CancellationException) throw error
        Log.w("Mannequin", "Could not draw a piece", error)
        val code = (error as? HttpException)?.code()
        when {
            code == 429 || code == 503 -> {
                _state.update { it.copy(usedUp = true) }
                3_600_000
            }
            code == 401 || code == 403 || code == 409 || error is UnknownHostException || error is ConnectException -> 60_000
            else -> {
                _state.update { it.copy(failures = it.failures + (item.id to (it.failures[item.id] ?: 0) + 1)) }
                15_000
            }
        }
    }

    private suspend fun drawPicture(waiting: ClothingItemEntity) {
        outdated -= waiting.id
        val item = dao.getById(waiting.id) ?: return
        val piece = ImageFileUtil.piecePhoto(item.localImagePath)
        val images = listOf(ImageFileUtil.smallJpeg(context, piece, PHOTO_SIZE), ImageFileUtil.crop(context, piece, closeUp(item.category), PHOTO_SIZE))
            .map { ImageFileUtil.jpegPart("images", it ?: error("A photo could not be opened.")) }
        val slot = PictureSlotDto(item.category?.take(20)?.ifBlank { null } ?: "accessory", item.pictureText(hasPhoto = true, limit = MAX_TEXT), 0)
        val bytes = pictureTurn.withLock { api.createOutfitPicture(
            Json.encodeToString(listOf(slot)).toRequestBody("text/plain".toMediaType()),
            settings.figureFlow.first().toRequestBody("text/plain".toMediaType()), images,
        ).use { it.bytes() } }
        if (item.id in outdated) return   // read again meanwhile: this shows the wrong design

        val worn = File(ImageFileUtil.originalPath(item.localImagePath) + WORN)
        val partial = File(worn.path + ".part")
        partial.writeBytes(bytes)
        check(partial.renameTo(worn)) { "Could not save the picture." }
        if (dao.getById(item.id) == null) worn.delete() else dao.setPhoto(item.id, worn.path)
    }

    /** Where the fabric shows best, in thousandths of the picture. */
    private fun closeUp(category: String?) = when (category) {
        "bottom" -> listOf(120, 200, 500, 550)   // one leg, not the gap between them
        else -> listOf(275, 220, 725, 620)
    }

    suspend fun drawAgain(item: ClothingItemEntity) {
        val shown = dao.getById(item.id)?.localImagePath ?: return
        outdated += item.id
        photos.deleteCopies(setOf("worn-${item.id}"), File(ImageFileUtil.originalPath(shown) + WORN))
        _state.update { it.copy(failures = it.failures - item.id, redraws = it.redraws + 1) }
        dao.setPhoto(item.id, ImageFileUtil.piecePhoto(shown).path)   // also wakes drawAll()
    }

    companion object {
        const val MAX_FAILURES = 3
        private const val CUT_TIME = 120_000L
        private const val MAX_TEXT = 1100   // with the server's own text this is about what the picture model reads
        private const val PHOTO_SIZE = 500   // the picture model only accepts photos smaller than 512x512
    }
}
