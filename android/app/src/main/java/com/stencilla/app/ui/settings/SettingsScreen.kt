package com.stencilla.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stencilla.app.BuildConfig
import com.stencilla.app.ui.profile.ProfileSections
import com.stencilla.app.ui.theme.*

private enum class SettingsDialog { PRIVACY, STORAGE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenSection: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val theme by viewModel.theme.collectAsState()
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }
    val close = { dialog = null }

    when (dialog) {
        SettingsDialog.PRIVACY -> InfoDialog("Privacy", PRIVACY_TEXT, close)
        SettingsDialog.STORAGE -> InfoDialog("Data & storage", STORAGE_TEXT, close)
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
                        title = "Account",
                        subtitle = "Password, sign out, delete account",
                        onClick = { onOpenSection(ProfileSections.ACCOUNT) },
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
        shape = RoundedCornerShape(3.dp),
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
                .clip(RoundedCornerShape(3.dp))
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
    "Your clothing photos are stored on this phone, with a copy in your account on our server so you don't lose them. Other users cannot see it. " +
    "They go to other companies in two cases:\n\n" +
    "• When you add a piece, its photo goes through our server to Groq, an AI service that recognises the item.\n" +
    "• When you create a full-look picture, small copies of up to four of those photos go through our server to Cloudflare, which draws the picture.\n\n" +
    "For outfit suggestions, Groq receives the description of your clothes and your style profile. " +
    "If you allow location, your position is sent to Open-Meteo to get the weather."

private const val STORAGE_TEXT =
    "On this phone: your clothing photos, closet, outfit history and look pictures.\n\n" +
    "On our server: a copy of all that, and your email, profile, plans and style notes. " +
    "After removing the app, sign in again and everything comes back. Account in your profile shows how much is saved.\n\n" +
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
