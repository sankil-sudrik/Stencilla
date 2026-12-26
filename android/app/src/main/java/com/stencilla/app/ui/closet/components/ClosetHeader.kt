package com.stencilla.app.ui.closet.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.components.InkIconButton
import com.stencilla.app.ui.designsystem.pressable
import com.stencilla.app.ui.theme.BodyText
import com.stencilla.app.ui.theme.StencillaIcons
import com.stencilla.app.ui.theme.heading

/** Title with search, settings and the add button; below it the search field, once opened, and the filters. */
@Composable
fun ClosetHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    filters: List<String>,
    activeFilter: String,
    onFilter: (String) -> Unit,
    onSettings: () -> Unit,
    onAddItem: () -> Unit,
) {
    var searching by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(bottom = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = SSpace.ScreenH, end = SSpace.ScreenH, top = 20.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Closet", style = heading(36), color = SColors.G1, modifier = Modifier.weight(1f).semantics { heading() })
            InkIconButton(StencillaIcons.Search, "Search your closet", { searching = true })
            InkIconButton(Icons.Outlined.Settings, "Settings", onSettings)
            InkIconButton(StencillaIcons.Plus, "Add clothes", onAddItem, Modifier.padding(start = 8.dp), filled = true)
        }
        if (searching || query.isNotEmpty()) SearchField(query, onQueryChange, onClose = { onQueryChange(""); searching = false })
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = SSpace.ScreenH), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // A smart category is not one of the filters: show it next to All while it is on.
            val shown = if (activeFilter in filters) filters else filters.take(1) + activeFilter + filters.drop(1)
            shown.forEach { f -> FilterChip(f, f == activeFilter) { onFilter(f) } }
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, onClose: () -> Unit) {
    val focus = LocalFocusManager.current
    val field = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (query.isEmpty()) field.requestFocus() }
    Row(
        Modifier.padding(start = SSpace.ScreenH, end = SSpace.ScreenH, bottom = 12.dp).fillMaxWidth()
            .background(SColors.Surface, SShapes.Field).border(1.dp, SColors.G1, SShapes.Field).padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text("Search your closet", style = BodyText, color = SColors.G3)
            BasicTextField(
                value = query, onValueChange = onChange, singleLine = true,
                textStyle = BodyText.copy(color = SColors.G1), cursorBrush = SolidColor(SColors.G1),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().focusRequester(field).semantics { contentDescription = "Search your closet" },
            )
        }
        InkIconButton(Icons.Outlined.Close, "Close search", onClose)
    }
}

@Composable
private fun FilterChip(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 44.dp).semantics { selected = on }.pressable(SShapes.Pill, onClick)
            .background(if (on) SColors.G1 else SColors.Surface).border(1.dp, if (on) SColors.G1 else SColors.G5, SShapes.Pill).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = BodyText, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (on) SColors.BgPage else SColors.G1)
    }
}
