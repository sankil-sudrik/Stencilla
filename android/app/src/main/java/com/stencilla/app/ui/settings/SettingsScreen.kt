package com.stencilla.app.ui.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stencilla.app.BuildConfig
import com.stencilla.app.ui.profile.ProfileSections
import com.stencilla.app.ui.theme.*

private enum class SettingsDialog { PRIVACY, STORAGE, PASSWORD, DELETE }

private const val MIN_PASSWORD = 8   // same limit as the backend

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onLogout: () -> Unit,
    onOpenSection: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val theme by viewModel.theme.collectAsState()
    val account by viewModel.account.collectAsState()
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }
    val close = { dialog = null; viewModel.clearError() }
    val context = LocalContext.current
    val toast = { text: String -> Toast.makeText(context, text, Toast.LENGTH_LONG).show() }

    when (dialog) {
        SettingsDialog.PRIVACY -> InfoDialog("Privacy", PRIVACY_TEXT, close)
        SettingsDialog.STORAGE -> InfoDialog("Data & storage", STORAGE_TEXT, close)
        SettingsDialog.PASSWORD -> ChangePasswordDialog(
            account,
            onConfirm = { current, new ->
                viewModel.changePassword(current, new) { close(); toast("Password changed. Other devices were signed out.") }
            },
            onDismiss = close,
        )
        SettingsDialog.DELETE -> DeleteAccountDialog(
            account,
            onConfirm = { password ->
                viewModel.deleteAccount(password) { close(); toast("Your account was deleted."); onLogout() }
            },
            onDismiss = close,
        )
        null -> Unit
    }

    Scaffold(
        containerColor = StencillaOffWhite,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Outlined.ArrowBack, contentDescription = "Back", tint = StencillaDarkGray)
                }
                Spacer(Modifier.width(8.dp))
                Text("Settings", style = MaterialTheme.typography.titleLarge, color = StencillaDarkGray)
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 40.dp),
        ) {
            item { SettingsSectionLabel("Appearance") }
            item {
                SettingsCard {
                    val choices = listOf("system" to "System", "light" to "Light", "dark" to "Dark")
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(16.dp)) {
                        choices.forEachIndexed { i, (value, label) ->
                            SegmentedButton(
                                selected = theme == value,
                                onClick = { viewModel.setTheme(value) },
                                shape = SegmentedButtonDefaults.itemShape(i, choices.size),
                            ) { Text(label) }
                        }
                    }
                }
            }

            // ── Privacy ──────────────────────────────────────────────────────
            item { SettingsSectionLabel("Privacy") }
            item {
                SettingsCard {
                    SettingsNavRow(
                        icon = Icons.Outlined.PrivacyTip,
                        title = "Privacy",
                        onClick = { dialog = SettingsDialog.PRIVACY },
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        icon = Icons.Outlined.Security,
                        title = "Data & Storage",
                        subtitle = "Where your photos and details are kept",
                        onClick = { dialog = SettingsDialog.STORAGE },
                    )
                }
            }

            // ── Account ──────────────────────────────────────────────────────
            item { SettingsSectionLabel("Account") }
            item {
                SettingsCard {
                    SettingsNavRow(
                        icon = Icons.Outlined.Person,
                        title = "Edit Profile",
                        onClick = { onOpenSection(ProfileSections.EDIT) },
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        icon = Icons.Outlined.Lock,
                        title = "Change Password",
                        onClick = { dialog = SettingsDialog.PASSWORD },
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        icon = Icons.Outlined.DeleteForever,
                        title = "Delete Account",
                        titleColor = MaterialTheme.colorScheme.error,
                        onClick = { dialog = SettingsDialog.DELETE },
                    )
                }
            }

            // ── Help ─────────────────────────────────────────────────────────
            item { SettingsSectionLabel("Help & Info") }
            item {
                SettingsCard {
                    SettingsNavRow(
                        icon = Icons.Outlined.HelpOutline,
                        title = "Help & Support",
                        onClick = { onOpenSection(ProfileSections.HELP) },
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        icon = Icons.Outlined.Info,
                        title = "About Stencilla",
                        subtitle = "Version ${BuildConfig.VERSION_NAME}",
                    )
                }
            }

            // ── Logout ───────────────────────────────────────────────────────
            item {
                Spacer(Modifier.height(16.dp))
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.logout(onLogout) },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = ButtonDefaults.outlinedButtonBorder.copy(
                            brush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.error)
                        ),
                    ) {
                        Icon(Icons.Outlined.Logout, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

// ──────────────────────────────────────────────────────────────────────────────
// Helper composables
// ──────────────────────────────────────────────────────────────────────────────
@Composable
private fun SettingsSectionLabel(label: String) {
    Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        color = StencillaGray,
        modifier = Modifier.padding(start = 28.dp, top = 20.dp, bottom = 6.dp),
    )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = StencillaCardWhite),
        elevation = CardDefaults.cardElevation(1.dp),
    ) {
        Column(content = content)
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = StencillaLightGray,
        thickness = 0.5.dp,
    )
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    titleColor: androidx.compose.ui.graphics.Color = StencillaDarkGray,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(StencillaTerracottaLight),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = StencillaTerracotta, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = titleColor)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = StencillaGray)
            }
        }
        if (onClick != null) Icon(Icons.Outlined.ChevronRight, null, tint = StencillaGray, modifier = Modifier.size(18.dp))
    }
}

private const val PRIVACY_TEXT =
    "Your clothing photos are stored on this phone. They leave it in two cases:\n\n" +
    "• When you add a piece, its photo goes through our server to Groq, an AI service that recognises the item.\n" +
    "• When you create a full-look picture, small copies of up to four of those photos go through our server to Cloudflare, which draws the picture.\n\n" +
    "For outfit suggestions, Groq receives the description of your clothes and your style profile. " +
    "If you allow location, your position is sent to Open-Meteo to get the weather."

private const val STORAGE_TEXT =
    "On this phone: your clothing photos, closet, outfit history and look pictures. " +
    "Removing the app removes them, unless your phone's own backup has a copy.\n\n" +
    "On our server: your email, profile, plans and style notes.\n\n" +
    "Delete Account removes both."

@Composable
private fun InfoDialog(title: String, text: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text, modifier = Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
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
            ) { Text(if (state.isBusy) "Saving…" else "Change") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !state.isBusy) { Text("Cancel") } },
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
                Text("This permanently deletes your account, plans and notes, and every clothing photo and outfit on this phone. It cannot be undone.")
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
        dismissButton = { TextButton(onClick = onDismiss, enabled = !state.isBusy) { Text("Cancel") } },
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
