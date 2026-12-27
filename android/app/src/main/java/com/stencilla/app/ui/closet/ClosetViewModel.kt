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
import kotlinx.coroutines.Job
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
    val isLoadingItems: Boolean = false,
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

    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            clothingDao.observeAll().collect { items ->
                _uiState.update {
                    it.copy(
                        allItems = items,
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
        searchJob?.cancel()
        if (query.isBlank()) {
            applyFilterAndSearch()
            return
        }
        searchJob = viewModelScope.launch {
            delay(350) // debounce
            try {
                val matchingIds = analyticsRepo.search(query).toSet()
                val filtered = _uiState.value.allItems.filter { it.id in matchingIds }
                _uiState.update { it.copy(filteredItems = filtered) }
            } catch (_: Exception) {
                // Fallback to local text match
                val q = query.lowercase()
                val local = _uiState.value.allItems.filter { item ->
                    listOfNotNull(item.category, item.subcategory, item.colorPrimary,
                        item.colorSecondary, item.brand, item.pattern, item.formality)
                        .any { it.lowercase().contains(q) }
                }
                _uiState.update { it.copy(filteredItems = local) }
            }
        }
    }

    fun selectFilter(filter: String) {
        _uiState.update { it.copy(activeFilter = filter) }
        viewModelScope.launch {
            if (filter == "All") {
                applyFilterAndSearch()
            } else {
                try {
                    val matchingIds = analyticsRepo.filter(category = filter.lowercase()).toSet()
                    val filtered = _uiState.value.allItems.filter { it.id in matchingIds }
                    _uiState.update { it.copy(filteredItems = filtered) }
                } catch (_: Exception) {
                    applyFilterAndSearch()
                }
            }
        }
    }

    fun selectSmartCategory(label: String) {
        viewModelScope.launch {
            val smartCat = _uiState.value.smartCategories.firstOrNull { it.label == label }
            if (smartCat != null) {
                val ids = smartCat.itemIds.toSet()
                val filtered = _uiState.value.allItems.filter { it.id in ids }
                _uiState.update { it.copy(filteredItems = filtered, activeFilter = label) }
            }
        }
    }

    private fun applyFilterAndSearch() {
        val state = _uiState.value
        var items = state.allItems
        if (state.activeFilter != "All") {
            val categories = FILTER_CATEGORIES[state.activeFilter].orEmpty()
            items = items.filter { it.category?.lowercase() in categories }
        }
        if (state.searchQuery.isNotBlank()) {
            val q = state.searchQuery.lowercase()
            items = items.filter { item ->
                listOfNotNull(item.category, item.subcategory, item.colorPrimary,
                    item.colorSecondary, item.brand, item.pattern, item.formality)
                    .any { it.lowercase().contains(q) }
            }
        }
        _uiState.update { it.copy(filteredItems = items) }
    }

    fun clearSnack() = _uiState.update { it.copy(snackMessage = null) }
}

/** Offline version of the server's filter: closet chip to the item categories it shows. */
private val FILTER_CATEGORIES = mapOf(
    "Tops" to setOf("top"),
    "Bottoms" to setOf("bottom"),
    "Dresses" to setOf("dress"),
    "Outers" to setOf("outerwear"),
    "Shoes" to setOf("shoes"),
    "Bags" to setOf("bag"),
    "Accessories" to setOf("watch", "jewelry", "belt", "eyewear", "headwear", "scarf", "accessory"),
)
