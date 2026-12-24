package com.stencilla.app.ui.closet.components

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import coil.compose.AsyncImage
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SElevation
import com.stencilla.app.ui.designsystem.SShapes

/** Three-column grid of clothing pictures (local files or placeholder links). */
@Composable
fun ClothingGrid(images: List<Any?>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        images.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { ClothingTile(it, SShapes.Tile, 6, Modifier.weight(1f)) }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** One 3:4 picture tile on the light grey surface. */
@Composable
fun ClothingTile(image: Any?, shape: androidx.compose.ui.graphics.Shape, inset: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.aspectRatio(3f / 4f).shadow(SElevation.Level1, shape).clip(shape).background(SColors.ClosetTile),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = image, contentDescription = null, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().padding(inset.dp),
        )
    }
}
