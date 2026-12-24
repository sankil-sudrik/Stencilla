package com.stencilla.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stencilla.app.ui.components.ChipOption
import com.stencilla.app.data.StyleOptions
import com.stencilla.app.data.local.db.ClothingItemDao
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.remote.ApiService
import com.stencilla.app.data.repository.WardrobeAnalyticsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

data class ProfileUiState(
    val email: String? = null,
    val fullName: String? = null,
    val styleGoal: String? = null,
    val styleInspirations: String? = null,
    val bodyType: String? = null,
    val heightCm: Int? = null,
    val preferredColors: String? = null,
    val preferredFits: String? = null,
    val formalityPreference: String? = null,
    val comfortPriority: String? = null,
    val lifestyle: String? = null,
    val items: List<ClothingItemEntity> = emptyList(),
    val suggestion: String? = null,
    val isLoading: Boolean = false,
) {
    /** What the user picked in their style profile, as chip labels. */
    fun styleChips(): List<String> =
        labels(styleGoal, StyleOptions.styleGoals) + labels(preferredFits, StyleOptions.preferredFits) +
            labels(formalityPreference, StyleOptions.formalityPreferences) + labels(comfortPriority, StyleOptions.comfortPriorities) +
            labels(lifestyle, StyleOptions.lifestyles) + labels(preferredColors, StyleOptions.colors)

    private fun labels(saved: String?, options: List<ChipOption>): List<String> {
        val values = saved.orEmpty().split(",").map { it.trim() }
        return options.filter { it.value in values }.map { it.label }
    }
}

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val api: ApiService,
    clothingDao: ClothingItemDao,
    private val analytics: WardrobeAnalyticsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState(isLoading = true))
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        refresh()
        viewModelScope.launch { clothingDao.observeAll().collect { items -> _uiState.update { it.copy(items = items) } } }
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
            try {
                val profile = withTimeoutOrNull(8000L) { api.getProfile() }
                if (profile != null) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            email = profile.email,
                            fullName = profile.fullName,
                            styleGoal = profile.styleGoal,
                            styleInspirations = profile.styleInspirations,
                            bodyType = profile.bodyType,
                            heightCm = profile.heightCm,
                            preferredColors = profile.preferredColors,
                            preferredFits = profile.preferredFits,
                            formalityPreference = profile.formalityPreference,
                            comfortPriority = profile.comfortPriority,
                            lifestyle = profile.lifestyle,
                        )
                    }
                } else {
                    _uiState.update { it.copy(isLoading = false) }
                }
            } catch (_: Exception) {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }
}
