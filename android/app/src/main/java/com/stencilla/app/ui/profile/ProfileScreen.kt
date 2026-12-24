package com.stencilla.app.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.components.TabHeader
import com.stencilla.app.ui.profile.components.*
import com.stencilla.app.ui.theme.StencillaIcons

/** Where each Profile control leads. */
data class ProfileNavigation(
    val onOpenSection: (String) -> Unit = {},
    val toSettings: () -> Unit = {},
    val toCloset: () -> Unit = {},
)

/** Stateful entry point: loads the profile and refreshes it whenever the tab resumes. */
@Composable
fun ProfileScreen(
    onNavigateToSettings: () -> Unit = {},
    onOpenSection: (String) -> Unit = {},
    onNavigateToCloset: () -> Unit = {},
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    ProfileContent(
        state = state,
        nav = ProfileNavigation(onOpenSection, onNavigateToSettings, onNavigateToCloset),
    )
}

/** Stateless layout of the Profile tab. */
@Composable
fun ProfileContent(state: ProfileUiState, nav: ProfileNavigation, modifier: Modifier = Modifier) {
    val preferences = listOf(
        ProfileRowItem(StencillaIcons.Ruler, "Body & Fit") { nav.onOpenSection(ProfileSections.BODY) },
        ProfileRowItem(StencillaIcons.Sparkle, "Style Preferences") { nav.onOpenSection(ProfileSections.STYLE) },
        ProfileRowItem(StencillaIcons.Tag, "Occasions") { nav.onOpenSection(ProfileSections.OCCASIONS) },
        ProfileRowItem(StencillaIcons.Droplet, "Color Preferences") { nav.onOpenSection(ProfileSections.COLORS) },
    )
    val settings = listOf(
        ProfileRowItem(StencillaIcons.PersonCircle, "Account") { nav.onOpenSection(ProfileSections.ACCOUNT) },
        ProfileRowItem(StencillaIcons.Sun, "Appearance", nav.toSettings),
        ProfileRowItem(StencillaIcons.Lock, "Privacy", nav.toSettings),
        ProfileRowItem(StencillaIcons.HelpCircle, "Help & Support") { nav.onOpenSection(ProfileSections.HELP) },
    )

    LazyColumn(
        modifier = modifier.fillMaxSize().background(SColors.ProfileBg),
        contentPadding = PaddingValues(bottom = 80.dp),
    ) {
        item {
            TabHeader(
                title = "Profile",
                subtitle = "Your style. Your space.",
                titleColor = SColors.ProfileBrand,
                titleSize = 22.sp,
                subtitleSize = 11.sp,
                subtitleGap = 3,
            )
        }
        item {
            UserCard(
                name = state.fullName?.takeIf { it.isNotBlank() } ?: state.email?.substringBefore("@") ?: "Your profile",
                subtitle = state.email.orEmpty(),
                onEdit = { nav.onOpenSection(ProfileSections.EDIT) },
            )
            Spacer(Modifier.height(16.dp))
        }
        item {
            StyleIdentity(
                chips = state.styleChips().ifEmpty { listOf("Set your style") },
                onViewDetails = { nav.onOpenSection(ProfileSections.STYLE) },
                onChip = { nav.onOpenSection(ProfileSections.STYLE) },
            )
            Spacer(Modifier.height(16.dp))
        }
        item { SettingsGroup("Preferences", preferences); Spacer(Modifier.height(16.dp)) }
        item {
            WardrobeInsightsCard(state.items, onViewAll = nav.toCloset)
            Spacer(Modifier.height(16.dp))
        }
        state.suggestion?.takeIf { state.items.isNotEmpty() }?.let {
            item {
                AiSuggestionCard(it, onClick = nav.toCloset)
                Spacer(Modifier.height(16.dp))
            }
        }
        item { SettingsGroup("Settings", settings) }
    }
}
