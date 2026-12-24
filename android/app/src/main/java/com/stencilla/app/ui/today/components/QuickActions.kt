package com.stencilla.app.ui.today.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.ui.theme.OnBrand
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.pressEffect
import com.stencilla.app.ui.designsystem.rememberPressSource
import com.stencilla.app.ui.designsystem.tapTarget
import com.stencilla.app.ui.designsystem.SElevation

/** One entry of the quick-action row. */
data class QuickAction(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
    val primary: Boolean = false,
    val loading: Boolean = false,
)

/** Row of equally weighted quick-action tiles. */
@Composable
fun QuickActionsRow(actions: List<QuickAction>, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = SSpace.ScreenH),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        actions.forEach { QuickActionTile(it, Modifier.weight(1f)) }
    }
}

@Composable
fun QuickActionTile(action: QuickAction, modifier: Modifier = Modifier) {
    val primary = action.primary
    val source = rememberPressSource()
    // Tap target = tile + label. Only the tile face visibly presses.
    Column(
        modifier = modifier.tapTarget(source, action.onClick, enabled = !action.loading),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .shadow(SElevation.Level1, SShapes.Tile)
                .pressEffect(source, SShapes.Tile)
                .background(if (primary) SColors.Brand else SColors.Surface)
                .then(if (!primary) Modifier.border(1.dp, SColors.G6, SShapes.Tile) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (action.loading) {
                CircularProgressIndicator(Modifier.size(18.dp), color = SColors.Brand, strokeWidth = 2.dp)
            } else {
                Icon(
                    action.icon, null,
                    tint = if (primary) OnBrand else SColors.G2,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            action.label,
            fontSize = 9.sp,
            fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium,
            color = if (primary) SColors.G2 else SColors.G3,
            textAlign = TextAlign.Center,
            lineHeight = 12.sp,
        )
    }
}
