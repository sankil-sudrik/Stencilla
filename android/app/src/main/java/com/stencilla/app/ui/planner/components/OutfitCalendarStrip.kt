package com.stencilla.app.ui.planner.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SElevation
import com.stencilla.app.ui.designsystem.components.RemoteImage
import com.stencilla.app.ui.designsystem.pressEffect
import com.stencilla.app.ui.designsystem.rememberPressSource
import com.stencilla.app.ui.designsystem.tapTarget
import androidx.compose.ui.draw.shadow

/** Horizontally scrolling month of days, each with its outfit picture. */
@Composable
fun OutfitCalendarStrip(
    days: List<LocalDate>,
    selected: LocalDate,
    imageFor: (LocalDate) -> Any?,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(selected) { listState.animateScrollToItem((selected.dayOfMonth - 1).coerceAtLeast(0)) }
    LazyRow(state = listState, horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = modifier.fillMaxWidth()) {
        itemsIndexed(days) { _, d ->
            OutfitDayItem(d, d == selected, imageFor(d), { onSelect(d) })
        }
    }
}

@Composable
private fun OutfitDayItem(day: LocalDate, selected: Boolean, image: Any?, onClick: () -> Unit) {
    val source = rememberPressSource()
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = Modifier.tapTarget(source, onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).uppercase(),
            fontSize = 8.sp,
            color = if (selected) SColors.PlannerBrand else SColors.G3,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            letterSpacing = 0.5.sp,
        )
        Text(
            day.dayOfMonth.toString(), fontSize = 11.sp, fontWeight = FontWeight.Medium,
            color = if (selected) SColors.PlannerBrand else SColors.G1,
        )
        RemoteImage(
            model = image,
            shape = shape,
            placeholder = SColors.PlannerSoft,
            modifier = Modifier
                .width(46.dp).height(66.dp)
                .then(if (selected) Modifier.shadow(SElevation.Level2, shape).border(1.5.dp, SColors.PlannerBrand, shape) else Modifier.shadow(SElevation.Level1, shape))
                .pressEffect(source, shape),
        )
    }
}
