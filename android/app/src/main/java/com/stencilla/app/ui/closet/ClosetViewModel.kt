package com.stencilla.app.ui.closet

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stencilla.app.data.local.db.ClothingItemDao
import com.stencilla.app.data.local.db.OutfitDao
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.remote.dto.CategoryCountDto
import com.stencilla.app.data.remote.dto.ColorEntryDto
import com.stencilla.app.data.remote.dto.SmartCategoryDto
import com.stencilla.app.data.repository.ClosetBackup
import com.stencilla.app.data.repository.PhotoFolder
import com.stencilla.app.data.repository.WardrobeAnalyticsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ClosetUiState(
    val allItems: List<ClothingItemEntity> = emptyList(),
    val filteredItems: List<ClothingItemEntity> = emptyList(),
    val searchQuery: String = "",
    val activeFilter: String = "All",
    val totalCount: Int = 0,
    val outfitCount: Int = 0,
    val utilizationPct: Int = 0,
    val topColors: List<ColorEntryDto> = emptyList(),
    val categoryBreakdown: List<CategoryCountDto> = emptyList(),
    val smartCategories: List<SmartCategoryDto> = emptyList(),
    val aiSuggestion: String? = null,
    val isLoadingItems: Boolean = true,
    val snackMessage: String? = null,
)

@HiltViewModel
class ClosetViewModel @Inject constructor(
    private val clothingDao: ClothingItemDao,
    private val outfitDao: OutfitDao,
    private val analyticsRepo: WardrobeAnalyticsRepository,
    backup: ClosetBackup,
    private val photoFolder: PhotoFolder,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ClosetUiState())
    val uiState: StateFlow<ClosetUiState> = _uiState.asStateFlow()

    /** True while the closet is being fetched from the account. */
    val restoring: StateFlow<Boolean> = backup.restoring

    /** How many pieces came back without their photo, as after a reinstall. */
    val missingPhotos: StateFlow<Int> = photoFolder.missing.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun bringBackPhotos(folder: Uri, onDone: (Int) -> Unit) {
        viewModelScope.launch { onDone(photoFolder.bringBack(folder)) }
    }

    init {
        viewModelScope.launch {
            clothingDao.observeAll().collect { items ->
                _uiState.update {
                    it.copy(
                        allItems = items, isLoadingItems = false,
                        totalCount = items.size,
                        utilizationPct = if (items.isEmpty()) 0 else items.count { i -> i.wearCount > 0 } * 100 / items.size,
                    )
                }
                applyFilterAndSearch()
            }
        }
        viewModelScope.launch {
            outfitDao.observeAll().collect { outfits -> _uiState.update { it.copy(outfitCount = outfits.size) } }
        }
        viewModelScope.launch {
            clothingDao.observeAll()
                .map { items -> items.filter { it.aiTagged }.map { listOf(it.id, it.category, it.subcategory, it.formality, it.colorPrimary) }.toSet() }
                .distinctUntilChanged()
                .collectLatest {
                    delay(500) // several clothes added in a row make one request
                    refreshAnalytics()
                }
        }
    }

    private suspend fun refreshAnalytics() {
        try {
            val analytics = analyticsRepo.getAnalytics()
            _uiState.update {
                it.copy(
                    topColors = analytics.topColors,
                    categoryBreakdown = analytics.categoryBreakdown,
                    smartCategories = analytics.smartCategories,
                    aiSuggestion = analytics.aiSuggestion.takeIf { s -> s.isNotBlank() },
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) { /* offline — keep local data */ }
    }

    fun onSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        applyFilterAndSearch()
    }

    fun selectFilter(filter: String) {
        _uiState.update { it.copy(activeFilter = filter) }
        applyFilterAndSearch()
    }

    fun selectSmartCategory(label: String) = selectFilter(label)

    private fun applyFilterAndSearch() = _uiState.update { state ->
        val smartIds = state.smartCategories.firstOrNull { it.label == state.activeFilter }?.itemIds
        state.copy(filteredItems = closetSearch(state.allItems, state.activeFilter, smartIds, state.searchQuery))
    }

    fun clearSnack() = _uiState.update { it.copy(snackMessage = null) }
}

/** The pieces of a closet chip, or of a smart category with its [smartIds], that contain every word of [query]. */
internal fun closetSearch(items: List<ClothingItemEntity>, filter: String, smartIds: List<String>?, query: String): List<ClothingItemEntity> {
    val words = query.lowercase().split(' ').filter { it.isNotBlank() }
    return items.filter { item ->
        val shown = filter == "All" || if (smartIds != null) item.id in smartIds else item.category?.lowercase() in FILTER_CATEGORIES[filter].orEmpty()
        val text = with(item) {
            listOfNotNull(category, subcategory, colorPrimary, colorSecondary, pattern, formality, season, material, fit, brand)
        }.joinToString(" ").lowercase()
        shown && words.all { it in text }
    }
}

/** Closet chip to the item categories it shows. */
private val FILTER_CATEGORIES = mapOf(
    "Tops" to setOf("top"),
    "Bottoms" to setOf("bottom"),
    "Dresses" to setOf("dress"),
    "Outers" to setOf("outerwear"),
    "Shoes" to setOf("shoes"),
    "Bags" to setOf("bag"),
    "Watches" to setOf("watch"),
    "Accessories" to setOf("jewelry", "belt", "eyewear", "headwear", "scarf", "accessory"),
)
