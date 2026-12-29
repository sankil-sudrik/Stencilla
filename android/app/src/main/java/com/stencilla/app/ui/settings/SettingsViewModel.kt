package com.stencilla.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stencilla.app.data.remote.dto.MyPlanDto
import com.stencilla.app.data.repository.AuthRepository
import com.stencilla.app.data.repository.BackupProgress
import com.stencilla.app.data.repository.ClosetBackup
import com.stencilla.app.data.repository.SettingsRepository
import com.stencilla.app.data.repository.UserRepository
import com.stencilla.app.util.ApiErrorParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

/** State of the dialogs under Account. */
data class AccountUiState(val isBusy: Boolean = false, val error: String? = null)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepo: SettingsRepository,
    private val authRepo: AuthRepository,
    private val userRepo: UserRepository,
    backup: ClosetBackup,
) : ViewModel() {

    val theme: StateFlow<String> = settingsRepo.themeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "system")

    val figure: StateFlow<String> = settingsRepo.figureFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "mannequin")

    val backedUp: StateFlow<BackupProgress> = backup.progress
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BackupProgress())

    private val _account = MutableStateFlow(AccountUiState())
    val account: StateFlow<AccountUiState> = _account.asStateFlow()

    private val _plan = MutableStateFlow<Result<MyPlanDto>?>(null)
    val plan: StateFlow<Result<MyPlanDto>?> = _plan.asStateFlow()   // null: still loading

    fun loadPlan() {
        viewModelScope.launch {
            _plan.value = null
            _plan.value = userRepo.getPlan()
        }
    }

    fun setTheme(theme: String) {
        viewModelScope.launch { settingsRepo.setTheme(theme) }
    }

    fun setFigure(figure: String) {
        viewModelScope.launch { settingsRepo.setFigure(figure) }
    }

    fun clearError() = _account.update { it.copy(error = null) }

    fun changePassword(current: String, new: String, onDone: () -> Unit) =
        accountCall(onDone) { authRepo.changePassword(current, new) }

    fun sendEmailCode(onSent: () -> Unit) = accountCall(onSent) { authRepo.sendEmailCode() }

    fun confirmEmail(code: String, onDone: () -> Unit) = accountCall(onDone) { authRepo.confirmEmail(code) }

    fun deleteAccount(password: String, onDone: () -> Unit) =
        accountCall(onDone) { authRepo.deleteAccount(password) }

    /** [onDone] leaves the screen, so it runs only after the token is really gone. */
    fun logout(onDone: () -> Unit) {
        viewModelScope.launch { authRepo.logout(); onDone() }
    }

    private fun accountCall(onDone: () -> Unit, call: suspend () -> Result<Unit>) {
        if (_account.value.isBusy) return
        _account.value = AccountUiState(isBusy = true)
        viewModelScope.launch {
            call()
                .onSuccess { _account.value = AccountUiState(); onDone() }
                .onFailure { e -> _account.value = AccountUiState(error = ApiErrorParser.parse(e)) }
        }
    }
}
