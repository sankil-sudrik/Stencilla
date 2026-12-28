package com.stencilla.app.ui.profile.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.ui.components.mainShade
import com.stencilla.app.ui.components.needsOutline
import com.stencilla.app.ui.components.pinkedEdge
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.profile.colorShares
import com.stencilla.app.ui.theme.BodyText

private val Strip = pinkedEdge(12.dp, 10.dp)

/** The closet as one strip of cloth, each colour as wide as it is worn, and a line that says so. */
@Composable
fun ColorBar(items: List<ClothingItemEntity>) {
    val shares = colorShares(items)
    val lead = shares.firstOrNull()
    val outline = if (shares.any { it.piece.mainShade.needsOutline() }) Modifier.border(1.dp, SColors.G5, Strip) else Modifier
    Row(Modifier.fillMaxWidth().height(150.dp).clip(Strip).background(SColors.G7).then(outline).clearAndSetSemantics {}) {
        shares.forEach { Box(Modifier.weight(it.weight.toFloat()).fillMaxHeight().background(it.piece.mainShade ?: SColors.G5)) }
    }
    Text(
        when {
            lead == null -> "Add pieces to your closet and your colours show up here."
            lead.piece.wearCount == 0 -> "Your colours, sized by how many pieces you have. Once you wear your looks, they follow your wears."
            else -> "Your colours, sized by how often you wear them. ${lead.name.replaceFirstChar { it.uppercase() }} leads with ${lead.weight} ${if (lead.weight == 1) "wear" else "wears"}."
        },
        style = BodyText, color = SColors.G3, modifier = Modifier.padding(start = SSpace.ScreenH, end = SSpace.ScreenH, top = 12.dp, bottom = 14.dp),
    )
}
