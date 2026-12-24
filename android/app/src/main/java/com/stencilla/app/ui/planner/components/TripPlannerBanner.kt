package com.stencilla.app.ui.planner.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import com.stencilla.app.ui.theme.OnBrand
import com.stencilla.app.ui.theme.StencillaIcons
import com.stencilla.app.ui.designsystem.SElevation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.pressEffect
import com.stencilla.app.ui.designsystem.rememberPressSource
import com.stencilla.app.ui.designsystem.tapTarget

/** Purple promo card with a pill button. */
@Composable
fun TripPlannerBanner(onPlanTrip: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth().shadow(SElevation.Level1, SShapes.Card).clip(SShapes.Card).background(SColors.PlannerPurple).padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Trip planner", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SColors.G1)
                Text(
                    "Pack smart. Travel light.", fontSize = 10.sp, color = SColors.G3,
                    modifier = Modifier.padding(top = 3.dp, bottom = 10.dp),
                )
                PillButton("Plan a trip", onPlanTrip)
            }
            Icon(StencillaIcons.Luggage, null, tint = SColors.PlannerPurpleBtn, modifier = Modifier.padding(end = 12.dp).size(56.dp))
        }
    }
}

@Composable
private fun PillButton(label: String, onClick: () -> Unit) {
    val source = rememberPressSource()
    Box(
        modifier = Modifier
            .pressEffect(source, SShapes.Pill)
            .background(SColors.PlannerPurpleBtn)
            .tapTarget(source, onClick)
            .padding(horizontal = 14.dp, vertical = 5.dp),
    ) {
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Medium, color = OnBrand)
    }
}
