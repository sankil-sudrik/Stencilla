package com.stencilla.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stencilla.app.ui.components.ChipOption
import com.stencilla.app.data.StyleOptions
import com.stencilla.app.data.local.db.ClothingItemDao
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.remote.ApiService
import com.stencilla.app.data.remote.dto.ProfileDto
import com.stencilla.app.data.repository.SettingsRepository
import com.stencilla.app.data.repository.WardrobeAnalyticsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

data class ProfileUiState(
    val profile: ProfileDto = ProfileDto(),
    val items: List<ClothingItemEntity> = emptyList(),
    val suggestion: String? = null,
    val theme: String? = null,
)

/** What a Profile row says about the answers behind it; empty while there are none. */
fun ProfileDto.bodyAnswer() = answer(
    labels(preferredFits, StyleOptions.preferredFits).map { "$it fit" } + listOfNotNull(heightCm?.let { "$it cm" }) + labels(bodyType, StyleOptions.bodyTypes),
)

fun ProfileDto.styleAnswer() = answer(labels(styleGoal, StyleOptions.styleGoals) + labels(comfortPriority, StyleOptions.comfortPriorities))

fun ProfileDto.occasionsAnswer() = answer(
    labels(lifestyle, StyleOptions.lifestyles) + labels(formalityPreference, StyleOptions.formalityPreferences) + labels(workDays, StyleOptions.weekdays).map { day -> day.replaceFirstChar { it.uppercase() } },
)

fun ProfileDto.colorsAnswer() = answer(
    labels(preferredColors, StyleOptions.colors) + labels(avoidColors, StyleOptions.colors).mapIndexed { i, it -> if (i == 0) "avoids $it" else it },
)

private fun answer(parts: List<String>) = parts.joinToString(", ").replaceFirstChar { it.uppercase() }

private fun labels(saved: String?, options: List<ChipOption>): List<String> {
    val values = saved.orEmpty().split(",").map { it.trim() }
    return options.filter { it.value in values }.map { it.label.lowercase() }
}

/** One colour of the closet: [weight] is how often it was worn or, before anything was worn, how many pieces have it. */
data class ColorShare(val name: String, val piece: ClothingItemEntity, val weight: Int)

/** The closet's colours, most worn first. */
fun colorShares(items: List<ClothingItemEntity>): List<ColorShare> {
    val anyWorn = items.any { it.wearCount > 0 }
    return items.filter { !it.colorPrimary.isNullOrBlank() }.groupBy { it.colorPrimary!!.trim().lowercase() }
        .map { (name, same) -> ColorShare(name, same.maxBy { it.wearCount }, if (anyWorn) same.sumOf { it.wearCount } else same.size) }
        .filter { it.weight > 0 }.sortedByDescending { it.weight }
}

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val api: ApiService,
    clothingDao: ClothingItemDao,
    private val analytics: WardrobeAnalyticsRepository,
    settings: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        refresh()
        viewModelScope.launch { clothingDao.observeAll().collect { items -> _uiState.update { it.copy(items = items) } } }
        viewModelScope.launch { settings.themeFlow.collect { theme -> _uiState.update { it.copy(theme = theme) } } }
        viewModelScope.launch {
            // Reuse the closet's suggestion: every new one costs an AI request
            val text = analytics.lastSuggestion ?: runCatching {
                if (clothingDao.getAll().isEmpty()) null else analytics.getAnalytics().aiSuggestion
            }.getOrNull()
            _uiState.update { it.copy(suggestion = text?.takeIf(String::isNotBlank)) }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            // without a connection the last answers stay
            val profile = runCatching { withTimeoutOrNull(8000L) { api.getProfile() } }.getOrNull() ?: return@launch
            _uiState.update { it.copy(profile = profile) }
        }
    }
}
