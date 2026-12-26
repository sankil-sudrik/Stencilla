package com.stencilla.app.ui.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.pressable
import com.stencilla.app.ui.theme.BodyText
import com.stencilla.app.ui.theme.heading

class StripAction(val label: String, val icon: ImageVector, val detail: String? = null, val onClick: () -> Unit)

/** A strip of equal cells between two ink lines. */
@Composable
fun ActionStrip(actions: List<StripAction>, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = SSpace.ScreenH)) {
        HorizontalDivider(color = SColors.G1)
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            actions.forEachIndexed { i, action ->
                if (i > 0) VerticalDivider(color = SColors.G1)
                Column(
                    Modifier.weight(1f).fillMaxHeight().heightIn(min = 80.dp).pressable(SShapes.Card, action.onClick).padding(horizontal = 6.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(action.icon, null, tint = SColors.G1, modifier = Modifier.size(22.dp))
                    Text(action.label, style = BodyText, fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, color = SColors.G1)
                    if (action.detail != null) Text(action.detail, style = BodyText, fontSize = 13.sp, lineHeight = 15.sp, color = SColors.G3)
                }
            }
        }
        HorizontalDivider(color = SColors.G1)
    }
}

/** Large figures side by side between two ink lines, each a number and what it counts. */
@Composable
fun FigureStrip(figures: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = SSpace.ScreenH)) {
        HorizontalDivider(color = SColors.G1)
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            figures.forEachIndexed { i, (number, label) ->
                if (i > 0) VerticalDivider(color = SColors.G1)
                Column(Modifier.weight(1f).padding(start = if (i > 0) 14.dp else 0.dp, top = 14.dp, bottom = 14.dp).semantics(mergeDescendants = true) {}) {
                    // a long number gets smaller type so that it stays in its cell
                    Text(number, style = heading(if (number.length > 4) 28 else 46), color = SColors.G1, maxLines = 1)
                    Text(label, style = BodyText, color = SColors.G3, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        HorizontalDivider(color = SColors.G1)
    }
}
