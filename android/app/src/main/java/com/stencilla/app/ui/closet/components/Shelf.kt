package com.stencilla.app.ui.closet.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.local.db.title
import com.stencilla.app.data.repository.goesOnMannequin
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.pressable
import com.stencilla.app.ui.theme.BodyText
import com.stencilla.app.ui.theme.StencillaIcons
import com.stencilla.app.ui.theme.heading
import com.stencilla.app.util.ImageFileUtil
import java.io.File

/** Lets the sides and top of a mannequin picture melt into the backdrop: its own backdrop can be a shade off. */
private fun Modifier.fadeIntoStudio() = graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
    drawContent()
    drawRect(Brush.horizontalGradient(0f to Color.Transparent, 0.1f to Color.Black, 0.9f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
    drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.06f to Color.Black), blendMode = BlendMode.DstIn)
}

/** Pieces side by side in one studio, standing on a plank. The chosen one is underlined. */
@Composable
fun Shelf(name: String, items: List<ClothingItemEntity>, height: Dp, selectedId: String?, onSelect: (ClothingItemEntity) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = SSpace.ScreenH)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            Text(name, style = BodyText, color = SColors.G3, modifier = Modifier.weight(1f).semantics { heading() })
            Text(items.size.toString(), style = BodyText, color = SColors.G3)
        }
        LazyRow(
            Modifier.fillMaxWidth().background(SColors.PhotoBg),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(items, key = { it.id }) { item ->
                val on = item.id == selectedId
                Column(Modifier.widthIn(min = 44.dp).semantics { selected = on }.pressable(SShapes.Card, { onSelect(item) }), horizontalAlignment = Alignment.CenterHorizontally) {
                    // The place is as wide before the picture is there as after, so nothing jumps. Mannequin pictures are 3:4.
                    AsyncImage(
                        File(item.localImagePath), item.title, Modifier.height(height).width(if (item.goesOnMannequin) height * 0.75f else height).padding(bottom = 3.dp)
                            .then(if (item.localImagePath.endsWith(ImageFileUtil.WORN)) Modifier.fadeIntoStudio() else Modifier),
                        alignment = Alignment.BottomCenter, contentScale = ContentScale.Fit,
                    )
                    Box(Modifier.height(3.dp).widthIn(min = 44.dp).background(if (on) SColors.Brand else Color.Transparent))
                }
            }
        }
        Box(Modifier.fillMaxWidth().shadow(6.dp, RectangleShape).height(9.dp).background(SColors.G5)) { HorizontalDivider(color = SColors.G1) }
    }
}

/** Names the chosen piece and opens its page. */
@Composable
fun SelectedPiece(item: ClothingItemEntity, onOpen: () -> Unit) {
    Column(Modifier.background(SColors.Surface)) {
        HorizontalDivider(color = SColors.G5)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).pressable(RectangleShape, onOpen).semantics { liveRegion = LiveRegionMode.Polite }
                .padding(horizontal = SSpace.ScreenH, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(item.title, style = heading(20), color = SColors.G1, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (item.needsClarification) Text("Read right?", style = BodyText, color = SColors.BrandDark)
            else Text(if (item.wearCount == 1) "Worn once" else "Worn ${item.wearCount} times", style = BodyText, color = SColors.G3)
            Icon(StencillaIcons.ChevronRight, "Open", tint = SColors.G1)
        }
    }
}
