package com.stencilla.app.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stencilla.app.data.remote.dto.OutfitFactorDto
import com.stencilla.app.data.remote.dto.ProfileDto
import com.stencilla.app.data.repository.ContextRepository
import com.stencilla.app.data.repository.OutfitRepository
import com.stencilla.app.data.repository.PlannerRepository
import com.stencilla.app.data.repository.UserRepository
import com.stencilla.app.data.repository.OutfitLook
import com.stencilla.app.util.ApiErrorParser
import com.stencilla.app.data.local.db.ClothingItemDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar
import java.time.DayOfWeek
import java.time.LocalDate
import javax.inject.Inject

data class TodayUiState(
    val greeting: String = "Good morning",
    val userName: String? = null,
    val looks: List<OutfitLook> = emptyList(),
    val weatherTemp: Double? = null,
    val weatherCondition: String? = null,
    val calendarEvent: String? = null,
    val upcomingEventContext: String? = null,
    val isGenerating: Boolean = false,
    val outfitReasoning: String? = null,
    val outfitFactors: List<OutfitFactorDto> = emptyList(),
    val stylistReply: String? = null,
    val error: String? = null,
)

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val contextRepo: ContextRepository,
    private val outfitRepo: OutfitRepository,
    private val plannerRepo: PlannerRepository,
    private val userRepo: UserRepository,
    private val clothingDao: ClothingItemDao,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TodayUiState(greeting = greeting()))
    val uiState: StateFlow<TodayUiState> = _uiState.asStateFlow()

    private var profile: ProfileDto? = null

    init {
        refreshDeviceContext()
        viewModelScope.launch {
            userRepo.getProfile().onSuccess { p ->
                val first = p.fullName?.trim()?.split(" ")?.firstOrNull()?.takeIf { it.isNotEmpty() }
                    ?: p.email?.substringBefore("@")
                profile = p
                _uiState.update { it.copy(userName = first) }
            }
        }
        viewModelScope.launch {
            outfitRepo.observeLooks().collect { list -> _uiState.update { it.copy(looks = list) } }
        }
        viewModelScope.launch {
            val ctx = plannerRepo.upcomingEventContext()
            _uiState.update { it.copy(upcomingEventContext = ctx) }
        }
    }

    fun refreshDeviceContext() {
        viewModelScope.launch {
            try {
                val ctx = contextRepo.load()
                _uiState.update {
                    it.copy(
                        weatherTemp = ctx.weather?.temperature,
                        weatherCondition = ctx.weather?.condition,
                        calendarEvent = ctx.calendarEvent,
                    )
                }
            } catch (_: Exception) {}
        }
    }

    fun refreshOutfit() {
        viewModelScope.launch {
            _uiState.update { it.copy(isGenerating = true, error = null) }
            try {
                val wardrobe = clothingDao.getAll().filter { it.aiTagged }
                if (wardrobe.isEmpty()) {
                    _uiState.update { it.copy(isGenerating = false, outfitReasoning = "Add some clothes to your closet first!") }
                    return@launch
                }
                val state = _uiState.value
                val calEvent = listOfNotNull(state.calendarEvent, state.upcomingEventContext).firstOrNull()
                val pref = outfitRepo.preferenceSummary()
                // The page stays open for days, so the profile is read again; without a connection the last one is used.
                userRepo.getProfile().onSuccess { profile = it }
                val workDay = profile?.isWorkDay(LocalDate.now().dayOfWeek) == true
                val response = outfitRepo.suggestOutfit(
                    occasion = if (!workDay) "casual" else if (profile?.lifestyle == "college") "college" else "work",
                    dressCode = profile?.workDressCode?.takeIf { workDay },
                    wardrobe = wardrobe,
                    anchorItemId = null,
                    notes = null,
                    weatherTemp = state.weatherTemp,
                    weatherCondition = state.weatherCondition,
                    calendarEvent = calEvent,
                    preferenceSummary = pref,
                )
                outfitRepo.saveOutfit(response)
                _uiState.update {
                    it.copy(isGenerating = false, stylistReply = null, outfitReasoning = response.reasoning, outfitFactors = response.factors)
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isGenerating = false, error = ApiErrorParser.messageFor(e)) }
            }
        }
    }

    fun askStylist(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isGenerating = true, stylistReply = null) }
            try {
                val wardrobe = clothingDao.getAll().filter { it.aiTagged }
                if (wardrobe.isEmpty()) {
                    _uiState.update { it.copy(isGenerating = false, stylistReply = "Add some clothes to your closet first!") }
                    return@launch
                }
                val state = _uiState.value
                val response = outfitRepo.suggestOutfit(
                    occasion = "casual",
                    wardrobe = wardrobe,
                    anchorItemId = null,
                    notes = query,
                    weatherTemp = state.weatherTemp,
                    weatherCondition = state.weatherCondition,
                    calendarEvent = state.calendarEvent,
                    preferenceSummary = null,
                )
                outfitRepo.saveOutfit(response)  // so the look on screen is the one the reply describes
                _uiState.update {
                    it.copy(isGenerating = false, stylistReply = response.reasoning, outfitFactors = response.factors)
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isGenerating = false, stylistReply = ApiErrorParser.messageFor(e)) }
            }
        }
    }

    private fun greeting(): String {
        return when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11  -> "Good morning"
            in 12..16 -> "Good afternoon"
            else      -> "Good evening"
        }
    }
}

/** [ProfileDto.workDays] is a list such as "mon, tue, wed". */
internal fun ProfileDto.isWorkDay(day: DayOfWeek) = workDays.orEmpty().split(',').any { it.trim() == day.name.take(3).lowercase() }
