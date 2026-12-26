package com.stencilla.app.ui.today.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.local.db.title
import com.stencilla.app.data.repository.OutfitLook
import com.stencilla.app.ui.components.OutfitPicture
import com.stencilla.app.ui.components.mainShade
import com.stencilla.app.ui.components.pinkedEdge
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.theme.BodyText

/** The outfit on the left, a cut of each cloth on the right. */
@Composable
fun LookBand(look: OutfitLook, name: String, height: Dp) {
    Column(Modifier.background(SColors.Surface)) {
        HorizontalDivider(color = SColors.G1)
        // Every swatch needs room for its name, so an outfit of many pieces makes the band taller.
        Row(Modifier.fillMaxWidth().height(maxOf(height, 104.dp * look.pieces.size))) {
            OutfitPicture(look.picture, look.pieces, "Outfit: $name", Modifier.weight(1f).fillMaxHeight(), inset = 14.dp)
            if (look.pieces.isNotEmpty()) {
                VerticalDivider(color = SColors.G1)
                Column(Modifier.width(142.dp)) {
                    look.pieces.forEachIndexed { i, piece ->
                        if (i > 0) HorizontalDivider(color = SColors.G5)
                        Swatch(piece, Modifier.weight(1f))
                    }
                }
            }
        }
        HorizontalDivider(color = SColors.G1)
    }
}

private val Cloth = pinkedEdge(tooth = 10.dp, depth = 5.dp)

@Composable
private fun Swatch(piece: ClothingItemEntity, modifier: Modifier) {
    val color = piece.mainShade
    Column(modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 8.dp)) {
        Box(
            Modifier.weight(1f).fillMaxWidth().heightIn(min = 12.dp).clip(Cloth).background(color ?: SColors.G7)
                // a shade close to the page would have no edge
                .then(if (color == null || (color.luminance() > .85f) == (SColors.Surface.luminance() > .5f)) Modifier.border(1.dp, SColors.G5, Cloth) else Modifier),
        )
        Text(
            piece.title, style = BodyText, fontSize = 14.sp, lineHeight = 17.5.sp, fontWeight = FontWeight.SemiBold, color = SColors.G1,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 7.dp),
        )
        (piece.colorPrimaryHex ?: piece.colorPrimary)?.let { Text(it, style = BodyText, fontSize = 13.sp, lineHeight = 17.sp, color = SColors.G3) }
    }
}
