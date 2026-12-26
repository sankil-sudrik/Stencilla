package com.stencilla.app.ui.profile.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.pressable
import com.stencilla.app.ui.theme.BodyText
import com.stencilla.app.ui.theme.StencillaIcons

/** A row of the Profile: its name, what is set there now, and the page it opens. */
data class ProfileRowItem(val label: String, val answer: String, val onClick: () -> Unit)

@Composable
fun ProfileRows(rows: List<ProfileRowItem>, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = SSpace.ScreenH)) {
        rows.forEachIndexed { i, row ->
            if (i > 0) HorizontalDivider(color = SColors.G5)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).pressable(SShapes.Card, row.onClick).padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(row.label, style = BodyText, fontWeight = FontWeight.SemiBold, color = SColors.G1, modifier = Modifier.width(112.dp))
                Text(
                    row.answer.ifEmpty { "Not set yet" }, style = BodyText, color = SColors.G3,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                Icon(StencillaIcons.ChevronRight, null, tint = SColors.G3, modifier = Modifier.size(18.dp))
            }
        }
    }
}
