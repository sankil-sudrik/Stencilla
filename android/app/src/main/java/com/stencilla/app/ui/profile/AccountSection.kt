package com.stencilla.app.ui.profile

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stencilla.app.BuildConfig
import com.stencilla.app.data.remote.dto.ProfileDto
import com.stencilla.app.data.repository.PhotoFolder
import com.stencilla.app.ui.components.EmailCodeDialog
import com.stencilla.app.ui.components.FormCard
import com.stencilla.app.ui.components.Heading
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.settings.AccountUiState
import com.stencilla.app.ui.settings.SettingsViewModel

private enum class AccountDialog { PASSWORD, EMAIL, DELETE }

private const val MIN_PASSWORD = 8   // same limit as the backend

/** Everything about the login itself; name, age and gender are under Edit profile. */
@Composable
internal fun AccountSection(
    profile: ProfileDto, onEmailConfirmed: () -> Unit, onLoggedOut: () -> Unit, viewModel: SettingsViewModel = hiltViewModel(),
) {
    val account by viewModel.account.collectAsState()
    var dialog by rememberSaveable { mutableStateOf<AccountDialog?>(null) }
    val close = { dialog = null; viewModel.clearError() }
    val context = LocalContext.current
    val toast = { text: String -> Toast.makeText(context, text, Toast.LENGTH_LONG).show() }

    FormCard {
        Heading("Sign-in")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Email", fontSize = 13.sp, color = SColors.G2)
            Text(profile.email ?: "–", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = SColors.G1)
        }
        // Tester IDs have no mailbox
        if (!BuildConfig.BETA) when (profile.emailVerified) {
            true -> Text("Email confirmed", fontSize = 12.sp, color = SColors.G3)
            false -> TextButton(onClick = { dialog = AccountDialog.EMAIL }, contentPadding = PaddingValues(0.dp)) {
                Text("Confirm email", fontSize = 13.sp, color = SColors.BrandDark)
            }
            null -> Unit
        }
        TextButton(onClick = { dialog = AccountDialog.PASSWORD }, contentPadding = PaddingValues(0.dp)) {
            Text("Change password", fontSize = 13.sp, color = SColors.BrandDark)
        }
    }
    FormCard {
        Heading("Your data")
        val backup by viewModel.backedUp.collectAsState()
        Text(
            when {
                backup.total == 0 -> "The closet on this phone is empty, so there is nothing to save yet."
                backup.saved == backup.total -> "The details of all ${backup.total} pieces are saved to your account."
                else -> "Details of ${backup.saved} of ${backup.total} pieces saved to your account. Keep the app open with internet until all are saved. Pieces above the limit of your plan stay only on this phone."
            },
            fontSize = 13.sp, fontWeight = FontWeight.Medium, color = SColors.G1,
        )
        Text("Tags, outfits, plans and notes are kept in your account and come back when you sign in. ${PhotoFolder.WHERE}", fontSize = 12.sp, color = SColors.G3)
        TextButton(onClick = { dialog = AccountDialog.DELETE }, contentPadding = PaddingValues(0.dp)) {
            Text("Delete account and all data", fontSize = 13.sp, color = SColors.Error)
        }
    }
    OutlinedButton(
        onClick = { viewModel.logout(onLoggedOut) }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = SShapes.Pill,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = SColors.G1),
    ) { Text("Sign out", fontSize = 14.sp) }

    when (dialog) {
        AccountDialog.PASSWORD -> ChangePasswordDialog(
            account,
            onConfirm = { current, new ->
                viewModel.changePassword(current, new) { close(); toast("Password changed. Other devices were signed out.") }
            },
            onDismiss = close,
        )
        AccountDialog.EMAIL -> EmailCodeDialog(
            title = "Confirm email", knownEmail = profile.email.orEmpty(), forPassword = false, account.isBusy, account.error,
            onSend = { _, onSent -> viewModel.sendEmailCode(onSent) },
            onConfirm = { _, code, _ -> viewModel.confirmEmail(code) { close(); onEmailConfirmed(); toast("Email confirmed.") } },
            onDismiss = close,
        )
        AccountDialog.DELETE -> DeleteAccountDialog(
            account,
            onConfirm = { password ->
                viewModel.deleteAccount(password) { close(); toast("Your account was deleted."); onLoggedOut() }
            },
            onDismiss = close,
        )
        null -> Unit
    }
}

@Composable
private fun ChangePasswordDialog(state: AccountUiState, onConfirm: (String, String) -> Unit, onDismiss: () -> Unit) {
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!state.isBusy) onDismiss() },
        title = { Text("Change password") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PasswordField("Current password", current) { current = it }
                PasswordField("New password (at least $MIN_PASSWORD characters)", new) { new = it }
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(current, new) },
                enabled = !state.isBusy && current.isNotEmpty() && new.length >= MIN_PASSWORD,
                colors = ButtonDefaults.textButtonColors(contentColor = SColors.BrandDark),
            ) { Text(if (state.isBusy) "Saving…" else "Change") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !state.isBusy) { Text("Cancel", color = SColors.BrandDark) } },
    )
}

@Composable
private fun DeleteAccountDialog(state: AccountUiState, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!state.isBusy) onDismiss() },
        title = { Text("Delete account?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("This permanently deletes your account with its plans, notes, closet and outfits, and your closet photos on this phone. It cannot be undone.")
                PasswordField("Password", password) { password = it }
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(password) },
                enabled = !state.isBusy && password.isNotEmpty(),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(if (state.isBusy) "Deleting…" else "Delete") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !state.isBusy) { Text("Cancel", color = SColors.BrandDark) } },
    )
}

@Composable
private fun PasswordField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
    )
}
