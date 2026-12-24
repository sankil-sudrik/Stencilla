package com.stencilla.app.ui.planner.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import com.stencilla.app.ui.designsystem.SElevation
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.pressEffect
import com.stencilla.app.ui.designsystem.rememberPressSource
import com.stencilla.app.ui.designsystem.tapTarget
import com.stencilla.app.ui.theme.StencillaIcons

/** One row of the "Plan your day" list. */
data class DayPlan(val label: String, val event: String?, val time: String?, val onClick: () -> Unit)

@Composable
fun PlanYourDay(
    plans: List<DayPlan>,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Plan your day", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SColors.G1)
            AddButton(onAdd)
        }
        Text(
            "Get outfit ideas for your plans", fontSize = 11.sp, color = SColors.G3,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
        plans.forEachIndexed { i, plan ->
            DayPlanRow(plan)
            if (i < plans.size - 1) HorizontalDivider(color = SColors.G6, thickness = 1.dp)
        }
    }
}

@Composable
private fun AddButton(onClick: () -> Unit) {
    val source = rememberPressSource()
    Box(
        modifier = Modifier
            .size(24.dp)
            .shadow(SElevation.Level1, CircleShape)
            .pressEffect(source, CircleShape)
            .background(SColors.Surface, CircleShape)
            .border(1.dp, SColors.G5, CircleShape)
            .tapTarget(source, onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "+", fontSize = 12.sp, color = SColors.G3,
            modifier = Modifier.semantics { contentDescription = "Add plan" },
        )
    }
}

@Composable
private fun DayPlanRow(plan: DayPlan) {
    val source = rememberPressSource()
    Row(
        modifier = Modifier.fillMaxWidth().tapTarget(source, plan.onClick).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .pressEffect(source, CircleShape)
                    .background(SColors.PlannerSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(StencillaIcons.CalendarSmall, null, tint = SColors.G3, modifier = Modifier.size(15.dp))
            }
            Column {
                Text(plan.label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = SColors.G1)
                Text(plan.event ?: "No plans yet", fontSize = 10.sp, color = SColors.G3, modifier = Modifier.padding(top = 1.dp))
            }
        }
        if (plan.event != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                plan.time?.let { Text(it, fontSize = 10.sp, color = SColors.G3, fontWeight = FontWeight.Medium) }
                Icon(StencillaIcons.ChevronRight, null, tint = SColors.G4, modifier = Modifier.size(12.dp))
            }
        } else {
            Text("+", fontSize = 14.sp, color = SColors.G4)
        }
    }
}
