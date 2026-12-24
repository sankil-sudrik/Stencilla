package com.stencilla.app.ui.closet.components

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.stencilla.app.ui.designsystem.SShapes

/** Four small tiles side by side. */
@Composable
fun RecentlyAddedRow(images: List<Any?>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        images.forEach { ClothingTile(it, SShapes.Tile, 4, Modifier.weight(1f)) }
    }
}