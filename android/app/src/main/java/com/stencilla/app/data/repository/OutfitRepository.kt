package com.stencilla.app.data.repository

import android.content.Context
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
import com.stencilla.app.util.ImageFileUtil
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

data class OutfitLook(val outfit: OutfitEntity, val picture: File? = null, val pieces: List<ClothingItemEntity> = emptyList()) {
    /** False when its clothes were deleted and there is no picture of them. */
    val canBeShown get() = picture != null || pieces.isNotEmpty()
}

/** The look to show for a day: of the clothes planned for it or, with nothing planned, the newest one made that day. */
fun List<OutfitLook>.lookFor(plannedIds: String?, day: LocalDate): OutfitLook? {
    fun ids(s: String) = s.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    val planned = ids(plannedIds.orEmpty())
    if (planned.isNotEmpty()) return filter { ids(it.outfit.itemIds) == planned }.run { find { it.picture != null } ?: firstOrNull() }
    return find { it.canBeShown && Instant.ofEpochMilli(it.outfit.createdAt).atZone(ZoneId.systemDefault()).toLocalDate() == day }
}

private val PICTURE_ORDER = listOf("dress", "outerwear", "top", "bottom", "shoes", "bag")

/** The pieces that shape the look first: the picture model follows what comes first most closely. */
internal fun List<ClothingItemEntity>.mainPiecesFirst() =
    sortedBy { piece -> PICTURE_ORDER.indexOf(piece.category).let { if (it < 0) PICTURE_ORDER.size else it } }

/** Splits [count] pieces over at most [photos] photos, in order. When they do not all get their own, the last ones share. */
internal fun sharePhotos(count: Int, photos: Int): List<IntRange> {
    val used = minOf(count, photos)
    var next = 0
    return List(used) { n ->
        val size = count / used + if (n >= used - count % used) 1 else 0
        (next until next + size).also { next += size }
    }
}

/**
 * What the picture model reads about a piece. The colour code is only an estimate, so it is left out when a photo shows
 * the colour. What the owner corrected comes first, because there the photo is not to be followed. The model reads about 2,000 characters in all, so each piece of a whole outfit gets the short [limit].
 */
internal fun ClothingItemEntity.pictureText(hasPhoto: Boolean, limit: Int = 300): String {
    fun color(name: String?, hex: String?) = if (hasPhoto || hex == null) name else listOfNotNull(name, "in color $hex").joinToString(" ")
    val corrections = ownerCorrections()
    val corrected = corrections.joinToString(", ") { (label, value) -> "${label.lowercase()} $value" }.take(limit / 2)
        .let { if (it.isEmpty()) "" else "Corrected by the owner: $it. " }
    val tags = corrected + listOfNotNull(
        color(colorPrimary, colorPrimaryHex), color(colorSecondary, colorSecondaryHex)?.let { "with $it" },
        pattern, material, fit?.let { "$it fit" }, subcategory ?: category,
    ).filter { it.isNotBlank() }.joinToString(", ").replace('_', ' ')
    val details = details().filter { (label, value) -> value.isNotBlank() && corrections.none { it.first == label } }.map { (label, value) -> "$label: $value" }
        .ifEmpty { listOfNotNull(aiImageDescription?.ifBlank { null }?.take(limit - tags.length - 2)) }
    // Whole details only: half a sentence would be drawn wrong.
    return details.runningFold(tags) { text, detail -> if (text.isEmpty()) detail else text + (if (text == tags) ". " else "; ") + detail }
        .last { it.length <= limit || it == tags }.ifEmpty { "clothing item" }
}

@Singleton
class OutfitRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: ApiService,
    private val outfitDao: OutfitDao,
    private val feedbackDao: OutfitFeedbackDao,
    private val clothingDao: ClothingItemDao,
    private val settings: SettingsRepository,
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

    /** Every saved outfit, newest first, with its clothes and the full-look picture if there is one. */
    fun observeLooks(): Flow<List<OutfitLook>> = combine(outfitDao.observeAll(), clothingDao.observeAll()) { outfits, items ->
        val closet = items.associateBy { it.id }
        outfits.map { OutfitLook(it, picture(it.id), it.pieces(closet)) }
    }.flowOn(Dispatchers.IO)

    private fun OutfitEntity.pieces(closet: Map<String, ClothingItemEntity>) = itemIds.split(",").mapNotNull { closet[it.trim()] }

    /** The saved full-look picture of an outfit, or null when none was made yet. */
    fun picture(outfitId: String): File? = ImageFileUtil.outfitPicture(context, outfitId).takeIf { it.exists() }

    /** Makes the full-look picture once and keeps it on the phone, because each one uses the shared daily allowance.
     * Runs in the repository's own scope, so leaving the screen while it is being drawn does not lose it. */
    suspend fun createPicture(outfitId: String): File = scope.async { drawPicture(outfitId) }.await()

    private suspend fun drawPicture(outfitId: String): File {
        picture(outfitId)?.let { return it }
        val closet = clothingDao.getAll().associateBy { it.id }
        val outfit = outfitDao.getById(outfitId) ?: error("This outfit is no longer saved.")
        val pieces = outfit.pieces(closet).mainPiecesFirst().take(MAX_PIECES)
        if (pieces.isEmpty()) error("The pieces of this outfit are no longer in your closet.")

        val (withPhoto, withoutPhoto) = pieces.partition { ImageFileUtil.piecePhoto(it.localImagePath).exists() }
        val shared = sharePhotos(withPhoto.size, MAX_PHOTOS)
        val photos = shared.map { group ->
            val files = withPhoto.slice(group).map { ImageFileUtil.piecePhoto(it.localImagePath) }
            ImageFileUtil.jpegPart("images", ImageFileUtil.sideBySide(context, files, PHOTO_SIZE) ?: error("A photo could not be opened."))
        }
        fun slot(piece: ClothingItemEntity, photo: Int?) =
            PictureSlotDto(piece.category?.take(20)?.ifBlank { null } ?: "accessory", piece.pictureText(photo != null), photo)
        val slots = shared.flatMapIndexed { n, group -> withPhoto.slice(group).map { slot(it, n) } } + withoutPhoto.map { slot(it, null) }
        val bytes = pictureTurn.withLock { api.createOutfitPicture(
            json.encodeToString(slots).toRequestBody("text/plain".toMediaType()),
            settings.figureFlow.first().toRequestBody("text/plain".toMediaType()), photos,
        ).use { it.bytes() } }

        val file = ImageFileUtil.outfitPicture(context, outfitId).also { it.parentFile?.mkdirs() }
        val partial = File(file.path + ".part")
        partial.writeBytes(bytes)
        if (!partial.renameTo(file)) error("Could not save the picture.")
        outfitDao.insert(outfit)  // unchanged row: makes observeLooks() emit again with the new picture
        return file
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
     * call so the stylist always sees it as it is now. */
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
        const val MAX_PHOTOS = 3   // the server adds the studio picture as the fourth
        const val MAX_PIECES = 13
        const val PHOTO_SIZE = 500 // the picture model only accepts photos smaller than 512x512
    }
}
