package com.stencilla.app.ui.planner.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import com.stencilla.app.ui.designsystem.SElevation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.components.RemoteImage
import com.stencilla.app.ui.designsystem.pressable
import com.stencilla.app.ui.theme.StencillaIcons

/**
 * Outfit of the selected day: large outfit image, accessory thumbnails,
 * event title and time, trailing chevron.
 */
@Composable
fun UpcomingEventCard(
    title: String,
    subtitle: String,
    outfitImage: Any?,
    accessoryImages: List<Any?>,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(SElevation.Level1, SShapes.Card)
            .pressable(SShapes.Card, onClick, enabled)
            .background(SColors.Surface)
            .border(1.dp, SColors.G6, SShapes.Card)
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RemoteImage(
                model = outfitImage,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                placeholder = SColors.PlannerSoft,
                modifier = Modifier.width(52.dp).height(66.dp),
            )
            Column {
                Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = SColors.G1)
                Text(
                    subtitle, fontSize = 10.sp, color = SColors.G3,
                    modifier = Modifier.padding(top = 3.dp, bottom = 8.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    accessoryImages.forEach {
                        RemoteImage(
                            model = it,
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
                            placeholder = SColors.PlannerSoft,
                            modifier = Modifier.width(20.dp).height(28.dp),
                        )
                    }
                }
            }
        }
        Icon(StencillaIcons.ChevronRight, null, tint = SColors.G4, modifier = Modifier.size(16.dp))
    }
}
