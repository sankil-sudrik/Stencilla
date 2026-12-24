package com.stencilla.app.ui.closet.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import com.stencilla.app.ui.designsystem.SElevation
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.pressEffect
import com.stencilla.app.ui.designsystem.pressable
import com.stencilla.app.ui.designsystem.rememberPressSource
import com.stencilla.app.ui.designsystem.tapTarget
import com.stencilla.app.ui.theme.StencillaIcons

/** Sticky header: title, filter and bell, search pill, category pills. */
@Composable
fun ClosetHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    filters: List<String>,
    activeFilter: String,
    onFilter: (String) -> Unit,
    filterActive: Boolean,
    onResetFilters: () -> Unit,
    onBell: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(SColors.ClosetHeaderBg)
            .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TitleRow(filterActive, onResetFilters, onBell)
        SearchPill(query, onQueryChange)
        CategoryPills(filters, activeFilter, onFilter)
    }
}

@Composable
private fun TitleRow(filterActive: Boolean, onFilter: () -> Unit, onBell: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // 36dp buttons would make the row taller than the design; report the original height
            .layout { m, c ->
                val p = m.measure(c)
                val trim = 10.dp.roundToPx()
                layout(p.width, p.height - trim) { p.place(0, -trim / 2) }
            },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("My Closet", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = SColors.G1)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconAction(StencillaIcons.SlidersHorizontal, "Reset filters", if (filterActive) SColors.Brand else SColors.G2, onFilter)
            IconAction(Icons.Outlined.Settings, "Settings", SColors.G3, onBell)
        }
    }
}

@Composable
private fun IconAction(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, tint: Color, onClick: () -> Unit) {
    Box(Modifier.size(36.dp).pressable(CircleShape, onClick), contentAlignment = Alignment.Center) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SearchPill(query: String, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(SElevation.Level1, SShapes.Pill)
            .clip(SShapes.Pill)
            .background(SColors.Surface)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(StencillaIcons.Search, null, tint = SColors.G4, modifier = Modifier.size(14.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text("Search your closet", fontSize = 12.sp, color = SColors.G3)
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(fontSize = 12.sp, color = SColors.G1),
                cursorBrush = SolidColor(SColors.G1),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun CategoryPills(filters: List<String>, active: String, onSelect: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        filters.forEach { f -> FilterPill(f, f == active) { onSelect(f) } }
    }
}

@Composable
private fun FilterPill(label: String, on: Boolean, onClick: () -> Unit) {
    val source = rememberPressSource()
    Box(
        modifier = Modifier
            .shadow(SElevation.Level1, SShapes.Pill)
            .pressEffect(source, SShapes.Pill)
            .background(if (on) SColors.G1 else SColors.Surface)
            .then(if (!on) Modifier.border(1.dp, SColors.G6, SShapes.Pill) else Modifier)
            .tapTarget(source, onClick)
            .padding(horizontal = 14.dp, vertical = 5.dp),
    ) {
        Text(
            label, fontSize = 11.sp,
            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
            color = if (on) SColors.Surface else SColors.G2,
        )
    }
}
