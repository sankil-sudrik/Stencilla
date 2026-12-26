package com.stencilla.app.ui.closet.components

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.stencilla.app.data.local.db.ClothingItemEntity

/** Four small tiles side by side. */
@Composable
fun RecentlyAddedRow(items: List<ClothingItemEntity>, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { ClothingTile(it, 4, onOpen, Modifier.weight(1f)) }
    }
}