package com.stencilla.app.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stencilla.app.data.local.db.lookName
import com.stencilla.app.data.repository.OutfitLook
import com.stencilla.app.ui.components.LookDialog
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.components.ActionStrip
import com.stencilla.app.ui.designsystem.components.InkButton
import com.stencilla.app.ui.designsystem.components.SectionHeader
import com.stencilla.app.ui.designsystem.components.Skeleton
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
    val toOutfit: () -> Unit = {},
    val toHistory: () -> Unit = {},
)

/** Stateful entry point: owns the ViewModel and the text-field state. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    onNavigateToStyleNotes: () -> Unit = {},
    onNavigateToOutfit: () -> Unit = {},
    onNavigateToHistory: () -> Unit = {},
    viewModel: TodayViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    var query by remember { mutableStateOf("") }
    var asking by remember { mutableStateOf(false) }
    var openIdea by remember { mutableStateOf<OutfitLook?>(null) }

    TodayContent(
        state = state,
        nav = TodayNavigation(
            toStyleNotes = onNavigateToStyleNotes,
            toOutfit = onNavigateToOutfit,
            toHistory = onNavigateToHistory,
        ),
        onAskStylist = { asking = true },
        onRefreshOutfit = viewModel::refreshOutfit,
        onWearToday = viewModel::wearToday,
        onOpenIdea = { openIdea = it },
    )
    openIdea?.let { LookDialog(lookName(it.pieces, it.outfit.occasion), it.picture, it.pieces, onDismiss = { openIdea = null }, reason = it.outfit.reasoning) }
    if (asking) {
        val focus = remember { FocusRequester() }
        ModalBottomSheet(onDismissRequest = { asking = false }, containerColor = SColors.Surface) {
            AskStylistCard(
                query = query, onQueryChange = { query = it }, isLoading = state.isGenerating, focusRequester = focus,
                onSend = {
                    if (query.isNotBlank() && !state.isGenerating) {
                        viewModel.askStylist(query)   // the answer comes as the new look on the page
                        query = ""
                        asking = false
                    }
                },
                modifier = Modifier.padding(bottom = 28.dp),
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        }
    }
}

/** Stateless layout of the tab. Easy to preview and test. */
@Composable
fun TodayContent(
    state: TodayUiState,
    nav: TodayNavigation,
    onAskStylist: () -> Unit,
    onRefreshOutfit: () -> Unit,
    onWearToday: () -> Unit,
    onOpenIdea: (OutfitLook) -> Unit,
    modifier: Modifier = Modifier,
) {
    val look = state.look
    val name = look?.let { lookName(it.pieces, it.outfit.occasion) } ?: if (state.isLoading) " " else "No look yet"
    val reason = state.stylistReply ?: state.outfitReasoning ?: look?.outfit?.reasoning
    val ideas = state.looks.filter { it != look }.take(6)

    BoxWithConstraints(modifier.fillMaxSize().background(SColors.BgPage)) {
        // What the title, the text, the buttons and the quick actions need; the picture gets the rest of the first screen.
        val band = (maxHeight - 390.dp).coerceIn(300.dp, 620.dp)
        LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Header(state, name) }
            if (state.isLoading) {   // nothing below the picture yet: its buttons depend on the look
                item { Skeleton(Modifier.fillMaxWidth().height(band)) }
                return@LazyColumn
            }
            item {
                if (look != null) LookBand(look, name, band)
                else Text(
                    "Add a few pieces, also shoes and accessories, to your closet, then tap Create outfit.", style = BodyText, color = SColors.G3, textAlign = TextAlign.Center,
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
                    listOfNotNull(
                        // Without a look, the big button above already says it.
                        StripAction("Create outfit", StencillaIcons.Shirt, onClick = nav.toOutfit).takeIf { look != null },
                        StripAction("AI stylist", StencillaIcons.Sparkle, onClick = onAskStylist),
                        StripAction("Style notes", StencillaIcons.Notepad, onClick = nav.toStyleNotes),
                    ),
                )
            }
            if (ideas.isNotEmpty()) item {
                SectionHeader("More outfit ideas", Modifier.padding(top = 28.dp, bottom = 8.dp), actionLabel = "See all", onAction = nav.toHistory)
                OutfitIdeasRow(ideas, onClick = onOpenIdea)
            }
        }
    }
}

@Composable
private fun Header(state: TodayUiState, title: String) {
    val day = remember { LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM")) }
    val weather = state.weatherTemp?.let { "${it.roundToInt()}°" + state.weatherCondition?.let { c -> " and ${c.lowercase()}" }.orEmpty() } ?: "weather unavailable"
    Column(Modifier.fillMaxWidth().padding(start = SSpace.ScreenH, end = SSpace.ScreenH, top = 20.dp, bottom = 14.dp)) {
        Text(state.greeting + state.userName?.let { ", $it" }.orEmpty(), style = BodyText, color = SColors.G3)
        Text(title, style = heading(38), color = SColors.G1, modifier = Modifier.padding(top = 2.dp).semantics { heading() })
        Text("$day, $weather", style = BodyText, color = SColors.G3, modifier = Modifier.padding(top = 6.dp))
    }
}
