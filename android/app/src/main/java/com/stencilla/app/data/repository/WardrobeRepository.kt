package com.stencilla.app.data.repository

import android.content.Context
import android.net.Uri
import com.stencilla.app.data.local.db.ClothingItemDao
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.remote.ApiService
import com.stencilla.app.data.remote.dto.ClothingTagResponse
import com.stencilla.app.ml.OnDeviceLabeler
import com.stencilla.app.util.ImageFileUtil
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.CancellationException
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WardrobeRepository @Inject constructor(
    private val api: ApiService,
    private val onDeviceLabeler: OnDeviceLabeler,
    private val dao: ClothingItemDao,
) {
    fun observeItems(): Flow<List<ClothingItemEntity>> = dao.observeAll()
    fun observeByCategory(category: String): Flow<List<ClothingItemEntity>> = dao.observeByCategory(category)

    suspend fun addItem(
        context: Context,
        imageUri: Uri,
        brand: String?,
        size: String?,
        condition: String?,
        availability: String,
        laundryState: String,
        repairNote: String?,
        purchasePriceCents: Int? = null,
        userTags: ClothingTagResponse = ClothingTagResponse(),
    ): ClothingItemEntity {
        val localFile = ImageFileUtil.copyToInternalStorage(context, imageUri)
        val roughLabel = onDeviceLabeler.labelImage(context, imageUri)

        val id = UUID.randomUUID().toString()
        var entity = ClothingItemEntity(
            id = id,
            localImagePath = localFile.absolutePath,
            onDeviceLabel = roughLabel,
            aiTagged = false,
            brand = brand?.trim()?.takeIf { it.isNotEmpty() },
            size = size?.trim()?.takeIf { it.isNotEmpty() },
            condition = condition?.trim()?.takeIf { it.isNotEmpty() },
            availability = availability,
            laundryState = laundryState,
            repairNote = repairNote?.trim()?.takeIf { it.isNotEmpty() },
            purchasePriceCents = purchasePriceCents,
        )
        dao.insert(entity)

        val tags = try {
            api.tagClothingItem(ImageFileUtil.fileToMultipart(localFile))
        } catch (error: Exception) {
            // With a category from the user the item is usable without AI tags, so keep it.
            if (error is CancellationException || userTags.category.isNullOrBlank()) {
                // A failed one-shot upload must not leave an untracked wardrobe photo behind.
                localFile.delete()
                dao.delete(entity)
                throw error
            }
            null
        }

        entity = entity.copy(
            category = userTags.category.orTag(tags?.category),
            subcategory = userTags.subcategory.orTag(tags?.subcategory),
            colorPrimary = userTags.colorPrimary.orTag(tags?.colorPrimary),
            colorSecondary = userTags.colorSecondary.orTag(tags?.colorSecondary),
            pattern = userTags.pattern.orTag(tags?.pattern),
            formality = userTags.formality.orTag(tags?.formality),
            season = userTags.season.orTag(tags?.season),
            material = userTags.material.orTag(tags?.material),
            fit = userTags.fit.orTag(tags?.fit),
            aiImageDescription = tags?.aiImageDescription,
            needsClarification = tags?.needsClarification ?: false,
            clarificationQuestion = tags?.clarificationQuestion,
            aiTagged = true, // means "has tags": outfits only use items with this set
        )
        dao.update(entity)
        return entity
    }

    /** The user's own value wins over the AI tag. */
    private fun String?.orTag(tag: String?) = this?.trim()?.takeIf { it.isNotEmpty() } ?: tag

    suspend fun saveClarification(id: String, material: String?, fit: String?) {
        val entity = dao.getById(id) ?: return
        dao.update(
            entity.copy(
                material = material ?: entity.material,
                fit = fit ?: entity.fit,
                needsClarification = false,
                clarificationQuestion = null,
            )
        )
    }

    suspend fun deleteItem(item: ClothingItemEntity) {
        File(item.localImagePath).delete()
        dao.delete(item)
    }

    suspend fun setFavorite(item: ClothingItemEntity) = dao.setFavorite(item.id, !item.isFavorite)
}
