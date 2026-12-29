package com.stencilla.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.stencilla.app.data.local.db.ClothingItemDao
import com.stencilla.app.data.local.db.OutfitDao
import com.stencilla.app.data.remote.ApiService
import com.stencilla.app.data.remote.dto.WardrobeAnalyticsRequestDto
import com.stencilla.app.data.remote.dto.WardrobeAnalyticsResponseDto
import com.stencilla.app.data.remote.dto.WardrobeItemInputDto
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

internal val KEY_TIP = stringPreferencesKey("last_tip")

@Singleton
class WardrobeAnalyticsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: ApiService,
    private val clothingDao: ClothingItemDao,
    private val outfitDao: OutfitDao,
) {
    /** The last tip that came. The server gives only a few a day, so it stays until the next one. */
    suspend fun lastTip(): String? = context.authDataStore.data.first()[KEY_TIP]

    private suspend fun buildItems(): List<WardrobeItemInputDto> =
        clothingDao.getAll().filter { it.aiTagged }.map {
            WardrobeItemInputDto(
                id = it.id, category = it.category, subcategory = it.subcategory,
                colorPrimary = it.colorPrimary, colorSecondary = it.colorSecondary,
                pattern = it.pattern, formality = it.formality, season = it.season,
                material = it.material, fit = it.fit, brand = it.brand,
                size = it.size, condition = it.condition,
                availability = it.availability, laundryState = it.laundryState,
                repairNote = it.repairNote,
            )
        }

    suspend fun getAnalytics(): WardrobeAnalyticsResponseDto {
        val items = buildItems()
        val outfitCount = try { outfitDao.getAll().size } catch (_: Exception) { 0 }
        return api.getWardrobeAnalytics(
            WardrobeAnalyticsRequestDto(
                items = items,
                outfitCount = outfitCount,
                totalItems = items.size,
            )
        ).let { answer ->
            if (answer.aiSuggestion.isBlank()) return@let answer.copy(aiSuggestion = lastTip().orEmpty())
            context.authDataStore.edit { it[KEY_TIP] = answer.aiSuggestion }
            answer
        }
    }
}
