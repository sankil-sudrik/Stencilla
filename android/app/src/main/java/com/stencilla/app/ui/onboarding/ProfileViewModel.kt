package com.stencilla.app.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.remote.dto.ProfileDto
import com.stencilla.app.data.repository.ProfileRepository
import com.stencilla.app.data.repository.WardrobeRepository
import com.stencilla.app.util.ApiErrorParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val profile: ProfileDto = ProfileDto(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val saved: Boolean = false,
)

/** Loads and saves the style profile, for the first-run questions and for the Profile sections. */
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    wardrobeRepository: WardrobeRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    val closet: StateFlow<List<ClothingItemEntity>> = wardrobeRepository.observeItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            val loaded = profileRepository.getProfile().getOrNull()
            _uiState.update {
                if (loaded != null) it.copy(isLoading = false, profile = loaded)
                else it.copy(isLoading = false, errorMessage = "Could not load your saved profile. Check your connection and open this page again.")
            }
        }
    }

    fun edit(change: ProfileDto.() -> ProfileDto) = _uiState.update { it.copy(profile = it.profile.change()) }

    fun save() {
        val profile = _uiState.value.profile
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            profileRepository.saveProfile(profile)
                .onSuccess { _uiState.update { it.copy(isSaving = false, saved = true) } }
                .onFailure { e -> _uiState.update { it.copy(isSaving = false, errorMessage = ApiErrorParser.messageFor(e)) } }
        }
    }
}

/** Measurements are whole numbers; 0 tells the server to clear the field. */
internal fun Int?.asText(): String = this?.takeIf { it > 0 }?.toString().orEmpty()
internal fun String.asMeasure(): Int = filter { it.isDigit() }.take(3).toIntOrNull() ?: 0

/** Tapping the selected chip again clears it ("" tells the server to clear the field). */
internal fun String.unless(current: String?) = if (this == current) "" else this

/**
 * Body shape from chest, waist and hips, with the values of StyleOptions.bodyShapes; null until all three are known.
 * The 5% and 25% limits are the usual rules of thumb, so the user can still pick another shape.
 */
internal fun measuredShape(chest: Int?, waist: Int?, hips: Int?): String? {
    if (chest == null || waist == null || hips == null || minOf(chest, waist, hips) <= 0) return null
    return when {
        waist >= maxOf(chest, hips) -> "oval"
        hips > chest * 1.05 -> "triangle"
        chest > hips * 1.05 -> "inverted_triangle"
        waist <= minOf(chest, hips) * 0.75 -> "hourglass"
        else -> "rectangle"
    }
}
