package com.stencilla.app.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.components.InfoCard
import com.stencilla.app.ui.designsystem.components.SectionHeader
import com.stencilla.app.ui.theme.StencillaIcons
import com.stencilla.app.ui.today.components.*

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
    modifier: Modifier = Modifier,
) {
    val quickActions = listOf(
        QuickAction("Create\nOutfit", StencillaIcons.Shirt, nav.toOutfit, primary = true),
        QuickAction("AI Stylist", StencillaIcons.Sparkle, { askFocus.requestFocus() }),
        QuickAction("Style\nNotes", StencillaIcons.Notepad, nav.toStyleNotes),
        QuickAction("Weather\nAware", StencillaIcons.CloudRain, onRefreshOutfit, loading = state.isGenerating),
    )
    val latest = state.looks.firstOrNull()
    val placeholders = listOf(SColors.Placeholder1, SColors.Placeholder2, SColors.Placeholder3)
    val ideaCards = state.looks.drop(1).take(6).mapIndexed { i, look ->
        OutfitIdea(look.images.firstOrNull(), placeholders[i % placeholders.size], look.outfit.occasion.replaceFirstChar { it.uppercase() })
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(SColors.BgPage).imePadding(),
        contentPadding = PaddingValues(bottom = 80.dp),
    ) {
        item {
            TodayHeader(
                greeting = state.greeting,
                name = state.userName ?: "there",
                temperature = state.weatherTemp?.let { "${it.toInt()}°" } ?: "--°",
                condition = state.weatherCondition ?: "Weather unavailable",
                onBellClick = nav.toSettings,
            )
        }
        item {
            Spacer(Modifier.height(20.dp))
            SectionHeader("Your look for today")
            Spacer(Modifier.height(10.dp))
            if (latest != null) {
                OutfitShowcase(latest.images.firstOrNull(), latest.images.drop(1).take(2))
            } else {
                InfoCard(
                    icon = StencillaIcons.Shirt,
                    title = "No look yet",
                    body = "Add a few clothes to your closet, then tap Create Outfit.",
                )
            }
        }
        (state.stylistReply ?: state.outfitReasoning ?: latest?.outfit?.reasoning)?.let { reason ->
            item {
                Spacer(Modifier.height(12.dp))
                InfoCard(icon = StencillaIcons.WandSparkle, title = "Why this works", body = reason)
            }
        }
        item {
            Spacer(Modifier.height(20.dp))
            SectionHeader("Quick actions")
            Spacer(Modifier.height(10.dp))
            QuickActionsRow(quickActions)
        }
        item {
            Spacer(Modifier.height(20.dp))
            AskStylistCard(
                query = query,
                onQueryChange = onQueryChange,
                onSend = onSend,
                isLoading = state.isGenerating,
                error = state.error,
                focusRequester = askFocus,
            )
        }
        if (ideaCards.isNotEmpty()) item {
            Spacer(Modifier.height(20.dp))
            SectionHeader("More outfit ideas", actionLabel = "See all", onAction = nav.toHistory)
            Spacer(Modifier.height(10.dp))
            OutfitIdeasRow(ideaCards, onIdeaClick = { nav.toHistory() })
        }
    }
}
