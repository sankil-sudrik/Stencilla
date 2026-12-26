package com.stencilla.app.data.repository

import android.content.Context
import android.net.Uri
import com.stencilla.app.data.local.db.ClothingItemDao
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.remote.ApiService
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

    /**
     * The AI fills in the details from the photo. When it cannot, the piece is still saved if the user said
     * what it is ([category]); without that the error is passed on and nothing is kept.
     */
    suspend fun addItem(context: Context, imageUri: Uri, category: String? = null): ClothingItemEntity {
        val localFile = ImageFileUtil.copyToInternalStorage(context, imageUri)
        try {
            val roughLabel = onDeviceLabeler.labelImage(context, imageUri)
            val tags = try {
                api.tagClothingItem(ImageFileUtil.fileToMultipart(localFile))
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

    suspend fun updateItem(item: ClothingItemEntity) = dao.update(item)

    suspend fun deleteItem(item: ClothingItemEntity) {
        File(item.localImagePath).delete()
        dao.delete(item)
    }
}
