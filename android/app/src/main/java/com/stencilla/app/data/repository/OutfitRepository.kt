package com.stencilla.app.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.size.Precision
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.local.db.OutfitDao
import com.stencilla.app.data.local.db.OutfitEntity
import com.stencilla.app.data.local.db.OutfitFeedbackDao
import com.stencilla.app.data.local.db.OutfitFeedbackEntity
import com.stencilla.app.data.local.db.ClothingItemDao
import com.stencilla.app.data.remote.ApiService
import com.stencilla.app.data.remote.dto.OutfitRequest
import com.stencilla.app.data.remote.dto.PictureSlotDto
import com.stencilla.app.data.remote.dto.OutfitResponse
import com.stencilla.app.data.remote.dto.ShoppingSuggestionDto
import com.stencilla.app.data.remote.dto.WardrobeItemInputDto
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

data class OutfitLook(val outfit: OutfitEntity, val images: List<File>, val picture: File? = null, val pieces: List<ClothingItemEntity> = emptyList())

/** The look with a picture to show for a day: of the clothes planned for it or, with nothing planned, the newest one made that day. */
fun List<OutfitLook>.lookFor(plannedIds: String?, day: LocalDate): OutfitLook? {
    fun ids(s: String) = s.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    val planned = ids(plannedIds.orEmpty())
    return firstOrNull { look ->
        look.picture != null && if (planned.isNotEmpty()) ids(look.outfit.itemIds) == planned
        else Instant.ofEpochMilli(look.outfit.createdAt).atZone(ZoneId.systemDefault()).toLocalDate() == day
    }
}

@Singleton
class OutfitRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: ApiService,
    private val outfitDao: OutfitDao,
    private val feedbackDao: OutfitFeedbackDao,
    private val clothingDao: ClothingItemDao,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }

    fun observeHistory(): Flow<List<OutfitEntity>> = outfitDao.observeAll()

    suspend fun saveOutfit(response: OutfitResponse): OutfitEntity {
        val outfit = OutfitEntity(
                occasion = response.occasion,
                itemIds = response.itemIds.joinToString(","),
                reasoning = response.reasoning,
                shoppingSuggestionsJson = json.encodeToString(response.shoppingSuggestions),
                avatarDescription = response.avatarDescription,
            )
        outfitDao.insert(outfit)
        return outfit
    }

    /** Every saved outfit, newest first, with its images: the full-look picture if there is one, then the item photos. */
    fun observeLooks(): Flow<List<OutfitLook>> = combine(outfitDao.observeAll(), clothingDao.observeAll()) { outfits, items ->
        val closet = items.associateBy { it.id }
        outfits.map { outfit ->
            val picture = picture(outfit.id)
            val pieces = outfit.pieces(closet)
            OutfitLook(outfit, listOfNotNull(picture) + pieces.map { File(it.localImagePath) }.filter { it.exists() }, picture, pieces)
        }
    }.flowOn(Dispatchers.IO)

    private fun OutfitEntity.pieces(closet: Map<String, ClothingItemEntity>) = itemIds.split(",").mapNotNull { closet[it.trim()] }

    /** The saved full-look picture of an outfit, or null when none was made yet. */
    fun picture(outfitId: String): File? = pictureFile(outfitId).takeIf { it.exists() }

    private fun pictureFile(outfitId: String) = File(context.filesDir, "outfits/$outfitId.jpg")

    /** Makes the full-look picture once and keeps it on the phone, because each one uses the shared daily allowance.
     * Runs in the repository's own scope, so leaving the screen while it is being drawn does not lose it. */
    suspend fun createPicture(outfitId: String): File = scope.async { drawPicture(outfitId) }.await()

    private suspend fun drawPicture(outfitId: String): File {
        picture(outfitId)?.let { return it }
        val closet = clothingDao.getAll().associateBy { it.id }
        val outfit = outfitDao.getById(outfitId) ?: error("This outfit is no longer saved.")
        val pieces = outfit.pieces(closet).take(MAX_PIECES)
        if (pieces.isEmpty()) error("The clothes in this outfit are no longer in your closet.")

        // The server matches the photos to the first pieces in the list, so those with a photo go first.
        val (withPhoto, withoutPhoto) = pieces.partition { File(it.localImagePath).exists() }
        val photos = withPhoto.take(MAX_PHOTOS).map { smallPhoto(it) }
        val slots = (withPhoto + withoutPhoto).map { PictureSlotDto(slot = it.category?.take(20)?.ifBlank { null } ?: "accessory", description = describe(it)) }
        val bytes = api.createOutfitPicture(json.encodeToString(slots).toRequestBody("text/plain".toMediaType()), photos).use { it.bytes() }

        val file = pictureFile(outfitId).also { it.parentFile?.mkdirs() }
        val partial = File(file.path + ".part")
        partial.writeBytes(bytes)
        if (!partial.renameTo(file)) error("Could not save the picture.")
        outfitDao.insert(outfit)  // unchanged row: makes observeLooks() emit again with the new picture
        return file
    }

    private fun describe(item: ClothingItemEntity): String =
        listOfNotNull(item.colorPrimary, item.pattern, item.material, item.fit, item.subcategory ?: item.category)
            .filter { it.isNotBlank() }.joinToString(" ").take(160).ifEmpty { "clothing item" }

    /** The picture model only accepts photos smaller than 512x512. */
    private suspend fun smallPhoto(item: ClothingItemEntity): MultipartBody.Part {
        val request = ImageRequest.Builder(context).data(File(item.localImagePath))
            .size(500).precision(Precision.EXACT).allowHardware(false).build()
        val bitmap = context.imageLoader.execute(request).drawable?.toBitmap() ?: error("A clothing photo could not be opened.")
        val out = ByteArrayOutputStream()
        // JPEG has no transparency: a cut-out piece would get a black background.
        val onWhite = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        Canvas(onWhite).apply { drawColor(Color.WHITE); drawBitmap(bitmap, 0f, 0f, null) }
        onWhite.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return MultipartBody.Part.createFormData("images", "${item.id}.jpg", out.toByteArray().toRequestBody("image/jpeg".toMediaType()))
    }

    suspend fun saveFeedback(outfitId: String, outcome: String, rating: Int?, reason: String?) {
        val previous = feedbackDao.getByOutfitId(outfitId)
        feedbackDao.upsert(OutfitFeedbackEntity(outfitId, outcome, rating, reason?.trim()?.takeIf { it.isNotEmpty() }))
        if (outcome == "worn" && previous?.outcome != "worn") {
            val outfit = outfitDao.getById(outfitId)
            val wornAt = System.currentTimeMillis()
            outfit?.itemIds?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.forEach {
                clothingDao.recordWear(it, wornAt)
            }
        }
    }

    suspend fun preferenceSummary(): String? {
        val feedback = feedbackDao.recent(30)
        if (feedback.isEmpty()) return null
        val worn = feedback.count { it.outcome == "worn" }
        val skipped = feedback.count { it.outcome == "skipped" }
        val rated = feedback.mapNotNull { it.rating }
        val average = rated.takeIf { it.isNotEmpty() }?.average()?.let { "%.1f".format(it) }
        val reasons = feedback.mapNotNull { it.reason }.distinct().take(5)
        val rotation = clothingDao.getAllForAnalytics()
        val neglected = rotation.count { it.wearCount == 0 && it.availability == "available" }
        val recentlyWorn = rotation.count { it.lastWornAt != null && it.lastWornAt > System.currentTimeMillis() - 7 * 86_400_000L }
        return buildString {
            append("Recent feedback: worn=$worn, skipped=$skipped")
            average?.let { append(", average_rating=$it/5") }
            if (reasons.isNotEmpty()) append(", reasons=${reasons.joinToString("; ")}")
            append(", rotation: neglected=$neglected, recently_worn=$recentlyWorn")
            val avoid = rotation.filter { it.lastWornAt != null && it.lastWornAt > System.currentTimeMillis() - 2 * 86_400_000L }
            if (avoid.isNotEmpty()) append(", avoid_repeat_ids=${avoid.joinToString { it.id }}")
        }.take(500)
    }

    fun shoppingSuggestions(outfit: OutfitEntity): List<ShoppingSuggestionDto> =
        runCatching {
            json.decodeFromString<List<ShoppingSuggestionDto>>(outfit.shoppingSuggestionsJson)
        }.getOrDefault(emptyList())

    /** [wardrobe] is the caller's current local closet (from Room) - sent fresh on every
     * call since the backend keeps no wardrobe state of its own. */
    suspend fun suggestOutfit(
        occasion: String,
        dressCode: String? = null,
        wardrobe: List<ClothingItemEntity>,
        anchorItemId: String?,
        notes: String?,
        weatherTemp: Double? = null,
        weatherCondition: String? = null,
        calendarEvent: String? = null,
        preferenceSummary: String? = null,
    ): OutfitResponse {
        val items = wardrobe.map {
            WardrobeItemInputDto(
                id = it.id,
                category = it.category,
                subcategory = it.subcategory,
                colorPrimary = it.colorPrimary,
                colorSecondary = it.colorSecondary,
                pattern = it.pattern,
                formality = it.formality,
                season = it.season,
                material = it.material,
                fit = it.fit,
                brand = it.brand,
                size = it.size,
                condition = it.condition,
                availability = it.availability,
                laundryState = it.laundryState,
                repairNote = it.repairNote,
            )
        }
        return api.suggestOutfit(
            OutfitRequest(
                occasion = occasion,
                dressCode = dressCode,
                wardrobeItems = items,
                anchorItemId = anchorItemId,
                notes = notes,
                weatherTemp = weatherTemp,
                weatherCondition = weatherCondition,
                calendarEvent = calendarEvent,
                preferenceSummary = preferenceSummary,
            ),
        )
    }

    private companion object {
        const val MAX_PHOTOS = 4   // same limits as POST /outfits/image
        const val MAX_PIECES = 13
    }
}
