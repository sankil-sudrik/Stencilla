package com.stencilla.app.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stencilla.app.data.remote.ApiService
import com.stencilla.app.data.remote.dto.AdminUsageDto
import com.stencilla.app.data.remote.dto.AdminUserDto
import com.stencilla.app.data.remote.dto.GivePlusDto
import com.stencilla.app.data.remote.dto.StopAccountDto
import com.stencilla.app.ui.components.Field
import com.stencilla.app.ui.components.FormCard
import com.stencilla.app.ui.components.Heading
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.components.InkButton
import com.stencilla.app.ui.designsystem.components.ListSkeleton
import com.stencilla.app.ui.designsystem.components.PageMessage
import com.stencilla.app.util.ApiErrorParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AdminUiState(
    val usage: AdminUsageDto? = null,
    val users: List<AdminUserDto> = emptyList(),
    val searching: Boolean = false,
    val busyWith: Int? = null, // the account that is being changed
    val error: String? = null,
)

@HiltViewModel
class AdminViewModel @Inject constructor(private val api: ApiService) : ViewModel() {
    private val _state = MutableStateFlow(AdminUiState())
    val state: StateFlow<AdminUiState> = _state.asStateFlow()
    private var search: Job? = null

    fun loadUsage() = attempt { val usage = api.adminUsage(); _state.update { it.copy(usage = usage) } }

    fun find(email: String) {
        search?.cancel()
        search = attempt {
            _state.update { it.copy(searching = true) }
            delay(400)   // while the email is still being typed
            val users = api.adminUsers(email.trim())
            _state.update { it.copy(users = users, searching = false) }
        }
    }

    /** 0 days ends Plus. */
    fun givePlus(user: AdminUserDto, days: Int) = change(user) { api.givePlus(user.id, GivePlusDto(days)) }

    fun stop(user: AdminUserDto, stopped: Boolean) = change(user) { api.stopAccount(user.id, StopAccountDto(stopped)) }

    private fun change(user: AdminUserDto, request: suspend () -> AdminUserDto) {
        if (_state.value.busyWith != null) return
        _state.update { it.copy(busyWith = user.id) }
        attempt {
            val changed = request()
            _state.update { state -> state.copy(busyWith = null, users = state.users.map { if (it.id == changed.id) changed else it }) }
            loadUsage()
        }
    }

    private fun attempt(action: suspend () -> Unit) = viewModelScope.launch {
        _state.update { it.copy(error = null) }
        try {
            action()
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            _state.update { it.copy(error = ApiErrorParser.messageFor(error), searching = false, busyWith = null) }
        }
    }
}

/** Only for the Stencilla team: what everybody uses, giving Plus and stopping accounts. The server checks that again on every request. */
@Composable
internal fun AdminSection(viewModel: AdminViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    var email by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { viewModel.loadUsage() }
    LaunchedEffect(email) { viewModel.find(email) }

    val usage = state.usage
    if (usage != null) Usage(usage)
    else if (state.error == null) ListSkeleton(2)
    else PageMessage("The numbers could not be loaded", state.error.orEmpty()) { InkButton("Try again", { viewModel.loadUsage(); viewModel.find(email) }, outlined = true) }

    if (usage != null) {
        FormCard {
            Heading("Accounts")
            Field("Search by email", email, { email = it })
            state.error?.let { Text(it, fontSize = 13.sp, color = SColors.Error) }
            if (state.users.isEmpty()) Note(if (state.searching) "Searching…" else "No account found.")
            else if (email.isBlank()) Note("The newest accounts")
        }
        state.users.forEach { user -> UserCard(user, enabled = state.busyWith == null, { viewModel.givePlus(user, it) }, { viewModel.stop(user, it) }) }
    }
}

@Composable
private fun Usage(usage: AdminUsageDto) = FormCard {
    Heading("Used today by everybody")
    val today = usage.days.firstOrNull()?.used.orEmpty()
    KINDS.forEach { (kind, label) -> Used(label, today[kind] ?: 0, usage.limits[kind]?.takeIf { it > 0 }) }
    Note("${usage.accounts} accounts, ${usage.plusAccounts} on Plus. The day starts at 5:30 in the morning in India.")
    Heading("The days before")
    usage.days.drop(1).forEach { day ->
        val used = KINDS.mapNotNull { (kind, label) -> day.used[kind]?.takeIf { it > 0 }?.let { "$label $it" } }
        Note("${day(day.day, "EEE d MMM")}:  " + used.joinToString(", ").ifEmpty { "nothing" })
    }
}

@Composable
private fun UserCard(user: AdminUserDto, enabled: Boolean, onGive: (days: Int) -> Unit, onStop: (Boolean) -> Unit) = FormCard {
    var confirmEnd by remember { mutableStateOf(false) }
    var confirmStop by remember { mutableStateOf(false) }
    val plusUntil = user.plusUntil?.takeIf { user.plan == PLUS }
    val stopped = user.role == "stopped"
    Heading(user.email)
    if (stopped) Text("Stopped: this person cannot use Stencilla.", fontSize = 13.sp, color = SColors.Error)
    Note(user.plan + (plusUntil?.let { " until ${day(it, "d MMMM yyyy")}" } ?: "") + ". Joined ${day(user.joined, "d MMMM yyyy")}.")
    Note("In 30 days: ${user.pictures} pictures, ${user.scans} photo scans")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        InkButton("+ 30 days", { onGive(30) }, Modifier.weight(1f), outlined = true, enabled = enabled)
        InkButton("Stop trial", { confirmEnd = true }, Modifier.weight(1f), outlined = true, enabled = enabled && plusUntil != null)
    }
    if (stopped) TextButton({ onStop(false) }, enabled = enabled) { Text("Allow account again", fontSize = 13.sp, color = SColors.BrandDark) }
    else if (user.role != "admin") TextButton({ confirmStop = true }, enabled = enabled) { Text("Stop account", fontSize = 13.sp, color = SColors.Error) }
    if (confirmEnd) Confirm("Stop the trial now?", "${user.email} goes back to Free at once and loses the days that are left.", "Stop trial", { confirmEnd = false }) { onGive(0) }
    if (confirmStop) Confirm("Stop this account?", "${user.email} can no longer use Stencilla. Nothing is deleted, and you can allow the account again.", "Stop account", { confirmStop = false }) { onStop(true) }
}

@Composable
private fun Confirm(title: String, text: String, action: String, onClose: () -> Unit, onConfirm: () -> Unit) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = { TextButton({ onClose(); onConfirm() }) { Text(action, color = SColors.Error) } },
    dismissButton = { TextButton(onClose) { Text("Cancel", color = SColors.BrandDark) } },
)

private const val PLUS = "Plus"
private val KINDS = listOf("picture" to "Pictures", "scan" to "Photo scans", "outfit" to "Suggestions", "tip" to "Tips", "sign_up" to "New accounts")
