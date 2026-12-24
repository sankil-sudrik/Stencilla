package com.stencilla.app.ui.planner.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import com.stencilla.app.ui.theme.OnBrand
import com.stencilla.app.ui.designsystem.SElevation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.pressEffect
import com.stencilla.app.ui.designsystem.rememberPressSource
import com.stencilla.app.ui.designsystem.tapTarget

private val WeekdayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

/** Month title, weekday labels and the seven dates of the selected week. */
@Composable
fun WeekCalendar(
    monthTitle: String,
    weekDates: List<LocalDate>,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(
            monthTitle, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SColors.G1,
            modifier = Modifier.padding(bottom = 10.dp),
        )
        Row(Modifier.fillMaxWidth()) {
            WeekdayLabels.forEach {
                Text(
                    it, fontSize = 10.sp, color = SColors.G3, fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            weekDates.forEach { d ->
                DateCell(d.dayOfMonth, selected = d == selected, onClick = { onSelect(d) }, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** One date. The tap target is the whole cell; only the 32dp face presses. */
@Composable
private fun DateCell(day: Int, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = rememberPressSource()
    Box(modifier.tapTarget(source, onClick), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .pressEffect(source, CircleShape)
                .then(if (selected) Modifier.shadow(SElevation.Level1, CircleShape).background(SColors.PlannerBrand) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                day.toString(),
                fontSize = 12.sp,
                color = if (selected) OnBrand else SColors.G1,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            )
        }
    }
}
