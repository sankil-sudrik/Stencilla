package com.stencilla.app.ui.closet.components

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.shadow
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.local.db.title
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.pressable
import java.io.File
import com.stencilla.app.ui.designsystem.SElevation
import com.stencilla.app.ui.designsystem.SShapes

/** Three-column grid of clothing pictures. */
@Composable
fun ClothingGrid(items: List<ClothingItemEntity>, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { ClothingTile(it, 6, onOpen, Modifier.weight(1f)) }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** One 3:4 picture tile on the light grey surface; a tap opens the piece. */
@Composable
fun ClothingTile(item: ClothingItemEntity, inset: Int, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.aspectRatio(3f / 4f).shadow(SElevation.Level1, SShapes.Tile).background(SColors.ClosetTile, SShapes.Tile)
            .pressable(SShapes.Tile, { onOpen(item.id) }),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = File(item.localImagePath), contentDescription = item.title, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().padding(inset.dp),
        )
    }
}
