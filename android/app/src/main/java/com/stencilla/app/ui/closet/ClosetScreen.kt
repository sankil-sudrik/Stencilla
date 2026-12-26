package com.stencilla.app.ui.closet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stencilla.app.ui.closet.components.*
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.components.InfoCard
import com.stencilla.app.ui.designsystem.components.SectionHeader
import com.stencilla.app.ui.theme.StencillaIcons

private val FILTERS = listOf("All", "Tops", "Bottoms", "Dresses", "Outers", "Shoes", "Bags", "Accessories")

/** Stateful entry point. */
@Composable
fun ClosetScreen(
    viewModel: ClosetViewModel = hiltViewModel(),
    onAddItem: () -> Unit = {},
    onOpenItem: (String) -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsState()

    val recent = state.allItems.sortedByDescending { it.createdAt }.take(4)

    val smart = (state.smartCategories.takeIf { it.isNotEmpty() }?.map { it.label to it.count }
        ?: listOf("Workwear" to 0, "Casual" to 0, "Party" to 0, "Ethnic" to 0))
        .map { (label, count) -> SmartCategoryItem(iconFor(label), label, count) }

    val filterActive = state.activeFilter != "All" || state.searchQuery.isNotBlank()
    val reset = { viewModel.onSearchQuery(""); viewModel.selectFilter("All") }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().background(SColors.PlannerBg)) {
            ClosetHeader(
                query = state.searchQuery,
                onQueryChange = viewModel::onSearchQuery,
                filters = FILTERS,
                activeFilter = state.activeFilter,
                onFilter = viewModel::selectFilter,
                filterActive = filterActive,
                onResetFilters = reset,
                onBell = onNavigateToSettings,
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item {
                    when {
                        state.allItems.isEmpty() -> InfoCard(
                            StencillaIcons.Hanger, "Your closet is empty",
                            "Tap + to photograph your first piece. Outfits are built from the clothes you add here.",
                            horizontalPadding = 0.dp,
                        )
                        state.filteredItems.isEmpty() -> InfoCard(
                            StencillaIcons.Search, "Nothing matches", "Try another word or filter.", horizontalPadding = 0.dp,
                        )
                        else -> ClothingGrid(state.filteredItems, onOpenItem)
                    }
                }
                item { WardrobeOverviewCard(state.totalCount, state.outfitCount, state.utilizationPct) }
                item {
                    SectionHeader(
                        "Smart categories", actionLabel = "View all", onAction = reset,
                        horizontalPadding = 0.dp, actionFontSize = 11.sp, actionColor = SColors.G3,
                    )
                    Spacer(Modifier.height(10.dp))
                    SmartCategoriesRow(smart, onClick = { viewModel.selectSmartCategory(it.label) })
                }
                if (recent.isNotEmpty()) item {
                    SectionHeader(
                        "Recently added", actionLabel = "View all", onAction = reset,
                        horizontalPadding = 0.dp, actionFontSize = 11.sp, actionColor = SColors.G3,
                    )
                    Spacer(Modifier.height(10.dp))
                    RecentlyAddedRow(recent, onOpenItem)
                }
            }
        }
        AddItemFab(onAddItem, Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 90.dp))
    }
}

private fun iconFor(label: String) = when (label.lowercase()) {
    "workwear" -> StencillaIcons.Briefcase
    "casual" -> StencillaIcons.TShirt
    "party" -> StencillaIcons.Star
    "ethnic" -> StencillaIcons.Gem
    else -> StencillaIcons.Tag
}
