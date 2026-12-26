package com.stencilla.app.ui.planner.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.ui.components.OutfitPicture
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.pressable
import com.stencilla.app.ui.theme.BodyText
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Horizontally scrolling month of days, each with its look. */
@Composable
fun OutfitCalendarStrip(days: List<DayLook>, selected: LocalDate, onSelect: (LocalDate) -> Unit) {
    val listState = rememberLazyListState()
    LaunchedEffect(selected) { listState.animateScrollToItem((selected.dayOfMonth - 1).coerceAtLeast(0)) }
    LazyRow(
        state = listState, contentPadding = PaddingValues(horizontal = SSpace.ScreenH), horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(days, key = { it.date.toEpochDay() }) { day ->
            val isSelected = day.date == selected
            Column(
                Modifier.pressable(SShapes.Card, { onSelect(day.date) }).semantics { this.selected = isSelected },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutfitPicture(
                    day.picture, day.pieces, null,
                    Modifier.width(60.dp).height(84.dp).then(if (isSelected) Modifier.border(2.dp, SColors.G1) else Modifier),
                    inset = 5.dp, back = SColors.PlannerPhotoBg,
                )
                Text(
                    day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + day.date.dayOfMonth,
                    style = BodyText, fontSize = 13.sp, lineHeight = 17.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal, color = if (isSelected) SColors.G1 else SColors.G3,
                )
            }
        }
    }
}
