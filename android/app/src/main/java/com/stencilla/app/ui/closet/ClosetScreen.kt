package com.stencilla.app.ui.closet

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.repository.PhotoFolder
import com.stencilla.app.ui.closet.components.*
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.components.ActionStrip
import com.stencilla.app.ui.designsystem.components.FigureStrip
import com.stencilla.app.ui.designsystem.components.InkButton
import com.stencilla.app.ui.designsystem.components.ListSkeleton
import com.stencilla.app.ui.designsystem.components.PageMessage
import com.stencilla.app.ui.designsystem.components.SectionHeader
import com.stencilla.app.ui.designsystem.components.StripAction
import com.stencilla.app.ui.theme.StencillaIcons

private val FILTERS = listOf("All", "Tops", "Bottoms", "Dresses", "Outers", "Shoes", "Watches", "Bags", "Accessories")

private class ShelfOf(val name: String, val height: Dp, val items: List<ClothingItemEntity>)

private fun shelves(items: List<ClothingItemEntity>): List<ShelfOf> {
    val upper = items.filter { it.category in setOf("outerwear", "top") }.sortedBy { it.category }
    val dresses = items.filter { it.category == "dress" }
    val bottoms = items.filter { it.category == "bottom" }
    val shoes = items.filter { it.category == "shoes" }
    val watches = items.filter { it.category == "watch" }
    return listOf(
        ShelfOf("Outers and tops", 168.dp, upper),
        ShelfOf("Dresses", 176.dp, dresses),
        ShelfOf("Bottoms", 176.dp, bottoms),
        ShelfOf("Shoes", 110.dp, shoes),
        ShelfOf("Watches", 110.dp, watches),
        ShelfOf("Bags and accessories", 110.dp, items - (upper + dresses + bottoms + shoes + watches).toSet()),
    ).filter { it.items.isNotEmpty() }
}

/** Stateful entry point. */
@Composable
fun ClosetScreen(
    viewModel: ClosetViewModel = hiltViewModel(),
    onAddItem: () -> Unit = {},
    onOpenItem: (String) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsState()
    val restoring by viewModel.restoring.collectAsState()
    val missingPhotos by viewModel.missingPhotos.collectAsState()
    var photosDismissed by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { folder ->
        if (folder != null) viewModel.bringBackPhotos(folder) { found ->
            Toast.makeText(context, if (found == 0) "No photos of your closet in that folder. Open a piece to add its photo again." else "$found photos are back", Toast.LENGTH_LONG).show()
        }
    }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }

    val shelves = remember(state.filteredItems) { shelves(state.filteredItems) }
    val recent = remember(state.allItems) { state.allItems.sortedByDescending { it.createdAt }.take(4) }
    val selected = (state.filteredItems + recent).firstOrNull { it.id == selectedId } ?: shelves.firstOrNull()?.items?.first()
    val select = { item: ClothingItemEntity -> if (item.id == selected?.id) onOpenItem(item.id) else selectedId = item.id }

    val smart = state.smartCategories.takeIf { it.isNotEmpty() }?.map { it.label to it.count } ?: listOf("Workwear" to 0, "Casual" to 0, "Party" to 0, "Ethnic" to 0)
    val reset = { viewModel.onSearchQuery(""); viewModel.selectFilter("All") }

    Column(Modifier.fillMaxSize().background(SColors.BgPage)) {
        ClosetHeader(
            query = state.searchQuery, onQueryChange = viewModel::onSearchQuery,
            filters = FILTERS, activeFilter = state.activeFilter, onFilter = viewModel::selectFilter,
            onAddItem = onAddItem,
        )
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (missingPhotos > 0 && !restoring && !photosDismissed) item {
                PageMessage("Bring back your photos", "$missingPhotos ${if (missingPhotos == 1) "piece has" else "pieces have"} no photo. After a reinstall they are usually still on this phone in Documents, Stencilla (up to version 1.4.0 in Pictures, Stencilla): open that folder and tap \"Use this folder\". If they are not there, open a piece and add its photo again.") {
                    InkButton("Open the folder", { pickFolder.launch(PhotoFolder.PICKER_START) })
                    TextButton(onClick = { photosDismissed = true }) { Text("Not now", color = SColors.G2) }
                }
            }
            when {
                state.isLoadingItems -> item { ListSkeleton(3) }
                state.allItems.isEmpty() && restoring -> item {
                    PageMessage("Getting your closet…", "Looking for pieces saved in your account. This can take a minute.") { InkButton("Add a piece", onAddItem, outlined = true) }
                    ListSkeleton(2)
                }
                state.allItems.isEmpty() -> item {
                    PageMessage("Your closet is empty", "Photograph your first piece. Outfits are built from the clothes, shoes, watches and accessories you add here.") {
                        InkButton("Add a piece", onAddItem)
                    }
                }
                state.filteredItems.isEmpty() -> item {
                    PageMessage("Nothing matches", "Try another word or filter.") { InkButton("Show everything", reset, outlined = true) }
                }
                else -> items(shelves, key = { it.name }) {
                    key(missingPhotos) {   // a photo that came back has the same path, so the pictures only reload when drawn anew
                        Shelf(it.name, it.items, it.height, selected?.id, select, Modifier.padding(bottom = 20.dp))
                    }
                }
            }
            item {
                SectionHeader("Smart categories", Modifier.padding(top = 8.dp, bottom = 8.dp), actionLabel = "View all", onAction = reset)
                ActionStrip(smart.map { (label, count) -> StripAction(label, iconFor(label), count.toString()) { viewModel.selectSmartCategory(label) } })
            }
            item {
                SectionHeader("Wardrobe overview", Modifier.padding(top = 28.dp, bottom = 12.dp))
                FigureStrip(listOf("${state.totalCount}" to "items", "${state.outfitCount}" to "outfits", "${state.utilizationPct}%" to "worn so far"))
            }
            if (recent.isNotEmpty()) item {
                key(missingPhotos) { Shelf("Recently added", recent, 110.dp, selected?.id, select, Modifier.padding(top = 28.dp)) }
            }
        }
        if (selected != null) SelectedPiece(selected, onOpen = { onOpenItem(selected.id) })
    }
}

private fun iconFor(label: String) = when (label.lowercase()) {
    "workwear" -> StencillaIcons.Briefcase
    "casual" -> StencillaIcons.TShirt
    "party" -> StencillaIcons.Star
    "ethnic" -> StencillaIcons.Gem
    else -> StencillaIcons.Tag
}
