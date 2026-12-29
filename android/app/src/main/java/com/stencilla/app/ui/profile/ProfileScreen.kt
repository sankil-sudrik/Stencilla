package com.stencilla.app.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.components.FigureStrip
import com.stencilla.app.ui.designsystem.components.SectionHeader
import com.stencilla.app.ui.designsystem.pressable
import com.stencilla.app.ui.profile.components.*
import com.stencilla.app.ui.theme.BodyText
import com.stencilla.app.ui.theme.heading

/** Where each Profile control leads. */
data class ProfileNavigation(
    val onOpenSection: (String) -> Unit = {},
    val toCloset: () -> Unit = {},
)

/** Stateful entry point: loads the profile and refreshes it whenever the tab resumes. */
@Composable
fun ProfileScreen(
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
        nav = ProfileNavigation(onOpenSection, onNavigateToCloset),
    )
}

/** Stateless layout of the Profile tab. */
@Composable
fun ProfileContent(state: ProfileUiState, nav: ProfileNavigation, modifier: Modifier = Modifier) {
    val profile = state.profile
    val preferences = listOf(
        ProfileRowItem("Body & Fit", profile.bodyAnswer()) { nav.onOpenSection(ProfileSections.BODY) },
        ProfileRowItem("Style", profile.styleAnswer()) { nav.onOpenSection(ProfileSections.STYLE) },
        ProfileRowItem("Occasions", profile.occasionsAnswer()) { nav.onOpenSection(ProfileSections.OCCASIONS) },
        ProfileRowItem("Colours", profile.colorsAnswer()) { nav.onOpenSection(ProfileSections.COLORS) },
    )
    val settings = listOfNotNull(
        ProfileRowItem("Account", "Password, sign out, delete") { nav.onOpenSection(ProfileSections.ACCOUNT) },
        ProfileRowItem("Plan", "Limits and prices") { nav.onOpenSection(ProfileSections.PLAN) },
        ProfileRowItem("Appearance", when (state.theme) { "light" -> "Light"; "dark" -> "Dark"; else -> "Same as the phone" }) { nav.onOpenSection(ProfileSections.APPEARANCE) },
        ProfileRowItem("Privacy", "Who sees your photos") { nav.onOpenSection(ProfileSections.PRIVACY) },
        ProfileRowItem("Data & storage", "What is kept, and where") { nav.onOpenSection(ProfileSections.DATA) },
        ProfileRowItem("Help & Support", "Photo tips, contact") { nav.onOpenSection(ProfileSections.HELP) },
        if (profile.role == "admin") ProfileRowItem("Stencilla team", "Usage and Plus") { nav.onOpenSection(ProfileSections.ADMIN) } else null,
    )
    val name = profile.fullName?.takeIf { it.isNotBlank() } ?: profile.email?.substringBefore("@") ?: "Your profile"
    // the longest word has to fit on the line
    val nameSize = (72 * 9 / name.split(" ").maxOf { it.length }.coerceAtLeast(1)).coerceIn(30, 72)
    val wears = state.items.sumOf { it.wearCount }

    LazyColumn(modifier.fillMaxSize().background(SColors.BgPage), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            Text(
                name, style = heading(nameSize).copy(lineHeight = (nameSize * .95f).sp, letterSpacing = (-.055).em), color = SColors.G1,
                maxLines = 3, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 30.dp).semantics { heading() },
            )
            Row(
                Modifier.fillMaxWidth().padding(start = SSpace.ScreenH, bottom = 6.dp, end = SSpace.ScreenH),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(profile.email.orEmpty(), style = BodyText, color = SColors.G3, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Box(Modifier.heightIn(min = 48.dp).pressable(SShapes.Card, { nav.onOpenSection(ProfileSections.EDIT) }), contentAlignment = Alignment.Center) {
                    Text("Edit profile", style = BodyText, color = SColors.G1, textDecoration = TextDecoration.Underline)
                }
            }
        }
        item {
            ColorBar(state.items)
            FigureStrip(
                listOf(
                    "${state.items.size}" to "pieces",
                    "$wears" to "times worn",
                    (if (state.items.isEmpty()) "–" else "%.1f".format(wears.toFloat() / state.items.size)) to "wears each",
                ),
            )
        }
        item { ProfileRows(preferences, Modifier.padding(bottom = 24.dp)) }
        item { WardrobeInsights(state.items) }
        state.suggestion?.takeIf { state.items.isNotEmpty() }?.let {
            item { AiSuggestionCard(it, onClick = nav.toCloset, Modifier.padding(top = 24.dp)) }
        }
        item {
            SectionHeader("Settings", Modifier.padding(top = 28.dp, bottom = 8.dp))
            HorizontalDivider(Modifier.padding(horizontal = SSpace.ScreenH), color = SColors.G1)
            ProfileRows(settings)
        }
    }
}
