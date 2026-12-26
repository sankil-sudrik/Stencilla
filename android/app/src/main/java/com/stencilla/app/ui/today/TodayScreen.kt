package com.stencilla.app.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stencilla.app.data.local.db.lookName
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.components.ActionStrip
import com.stencilla.app.ui.designsystem.components.InkButton
import com.stencilla.app.ui.designsystem.components.InkIconButton
import com.stencilla.app.ui.designsystem.components.SectionHeader
import com.stencilla.app.ui.designsystem.components.StripAction
import com.stencilla.app.ui.theme.BodyText
import com.stencilla.app.ui.theme.StencillaIcons
import com.stencilla.app.ui.theme.heading
import com.stencilla.app.ui.today.components.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/** Navigation callbacks the Today tab can trigger. */
data class TodayNavigation(
    val toStyleNotes: () -> Unit = {},
    val toVerifier: () -> Unit = {},
    val toOutfit: () -> Unit = {},
    val toHistory: () -> Unit = {},
    val toSettings: () -> Unit = {},
)

/** Stateful entry point: owns the ViewModel and the text-field state. */
@Composable
fun TodayScreen(
    onNavigateToStyleNotes: () -> Unit = {},
    onNavigateToVerifier: () -> Unit = {},
    onNavigateToOutfit: () -> Unit = {},
    onNavigateToHistory: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    viewModel: TodayViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    var query by remember { mutableStateOf("") }
    val askFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    TodayContent(
        state = state,
        query = query,
        askFocus = askFocus,
        nav = TodayNavigation(
            toStyleNotes = onNavigateToStyleNotes,
            toVerifier = onNavigateToVerifier,
            toOutfit = onNavigateToOutfit,
            toHistory = onNavigateToHistory,
            toSettings = onNavigateToSettings,
        ),
        onQueryChange = { query = it },
        onSend = {
            if (query.isNotBlank() && !state.isGenerating) {
                viewModel.askStylist(query)
                focusManager.clearFocus()
                query = ""
            }
        },
        onRefreshOutfit = viewModel::refreshOutfit,
        onWearToday = viewModel::wearToday,
    )
}

/** Stateless layout of the tab. Easy to preview and test. */
@Composable
fun TodayContent(
    state: TodayUiState,
    query: String,
    askFocus: FocusRequester,
    nav: TodayNavigation,
    onQueryChange: (String) -> Unit,
    onSend: () -> Unit,
    onRefreshOutfit: () -> Unit,
    onWearToday: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val look = state.look
    val name = look?.let { lookName(it.pieces, it.outfit.occasion) } ?: "No look yet"
    val reason = state.stylistReply ?: state.outfitReasoning ?: look?.outfit?.reasoning
    val ideas = state.looks.filter { it != look }.take(6)

    BoxWithConstraints(modifier.fillMaxSize().background(SColors.BgPage)) {
        // What the title, the text, the buttons and the quick actions need; the picture gets the rest of the first screen.
        val band = (maxHeight - 390.dp).coerceIn(300.dp, 620.dp)
        LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Header(state, name, nav.toSettings) }
            item {
                if (look != null) LookBand(look, name, band)
                else Text(
                    "Add a few clothes to your closet, then tap Create outfit.", style = BodyText, color = SColors.G3, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().background(SColors.Surface).padding(horizontal = 48.dp, vertical = band / 3),
                )
            }
            if (reason != null) item {
                Text(reason, style = BodyText, color = SColors.G3, modifier = Modifier.padding(start = SSpace.ScreenH, end = SSpace.ScreenH, top = 14.dp))
            }
            if (state.error != null) item {
                Text(state.error, style = BodyText, color = SColors.Error, modifier = Modifier.padding(start = SSpace.ScreenH, end = SSpace.ScreenH, top = 14.dp))
            }
            item {
                Row(Modifier.padding(horizontal = SSpace.ScreenH, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (look == null) InkButton("Create outfit", nav.toOutfit, Modifier.weight(1f))
                    else {
                        val planned = look.outfit.itemIds in state.plannedToday
                        InkButton(if (planned) "Planned for today" else "Wear this today", onWearToday, Modifier.weight(1f), enabled = !planned)
                    }
                    InkButton(if (state.isGenerating) "Choosing…" else "New look", onRefreshOutfit, outlined = true, enabled = !state.isGenerating)
                }
            }
            item {
                ActionStrip(
                    listOf(
                        StripAction("Create outfit", StencillaIcons.Shirt, onClick = nav.toOutfit),
                        StripAction("AI stylist", StencillaIcons.Sparkle) { askFocus.requestFocus() },
                        StripAction("Style notes", StencillaIcons.Notepad, onClick = nav.toStyleNotes),
                    ),
                )
            }
            item {
                AskStylistCard(
                    query = query, onQueryChange = onQueryChange, onSend = onSend, isLoading = state.isGenerating, focusRequester = askFocus,
                    modifier = Modifier.padding(top = 24.dp),
                )
            }
            if (ideas.isNotEmpty()) item {
                SectionHeader("More outfit ideas", Modifier.padding(top = 28.dp, bottom = 8.dp), actionLabel = "See all", onAction = nav.toHistory)
                OutfitIdeasRow(ideas, onClick = nav.toHistory)
            }
        }
    }
}

@Composable
private fun Header(state: TodayUiState, title: String, onSettings: () -> Unit) {
    val day = remember { LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM")) }
    val weather = state.weatherTemp?.let { "${it.roundToInt()}°" + state.weatherCondition?.let { c -> " and ${c.lowercase()}" }.orEmpty() } ?: "weather unavailable"
    Row(Modifier.fillMaxWidth().padding(start = SSpace.ScreenH, end = 8.dp, top = 16.dp, bottom = 14.dp)) {
        Column(Modifier.weight(1f).padding(top = 4.dp)) {
            Text(state.greeting + state.userName?.let { ", $it" }.orEmpty(), style = BodyText, color = SColors.G3)
            Text(title, style = heading(38), color = SColors.G1, modifier = Modifier.padding(top = 2.dp).semantics { heading() })
            Text("$day, $weather", style = BodyText, color = SColors.G3, modifier = Modifier.padding(top = 6.dp))
        }
        InkIconButton(Icons.Outlined.Settings, "Settings", onSettings)
    }
}
