package com.stencilla.app.ui.planner.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.ui.components.OutfitPicture
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.theme.BodyText
import com.stencilla.app.ui.theme.heading
import java.io.File
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** What the Planner shows for one day. */
class DayLook(
    val date: LocalDate,
    /** "Today", "Tomorrow" or the weekday. */
    val label: String,
    /** What to wear: "Olive over white". */
    val look: String? = null,
    /** What is on: "Dinner, 19:30". */
    val plan: String? = null,
    val isPlanning: Boolean = false,
    val picture: File? = null,
    val pieces: List<ClothingItemEntity> = emptyList(),
) {
    val hasLook get() = picture != null || pieces.isNotEmpty()

    /** The closed row has one line, so the plan goes before the look. */
    val summary get() = if (isPlanning) "Planning your outfit…" else plan ?: look ?: "Nothing planned"
    val title get() = if (isPlanning || look == null) summary else look
    val detail get() = when {
        isPlanning -> null
        look != null -> plan.takeIf { it != look }
        plan != null -> "Tap to choose the clothes"
        else -> "Tap to add a plan"
    }
}

/** The seven days of a week under each other; the chosen one opens up. */
@Composable
fun WeekRows(days: List<DayLook>, selected: LocalDate, onSelect: (LocalDate) -> Unit, onOpen: (DayLook) -> Unit) {
    Column {
        days.forEach { day -> DayRow(day, day.date == selected) { if (day.date == selected) onOpen(day) else onSelect(day.date) } }
        HorizontalDivider(color = SColors.G1)
    }
}

@Composable
private fun DayRow(day: DayLook, open: Boolean, onClick: () -> Unit) {
    val height by animateDpAsState(if (open) 216.dp else 76.dp, tween(280), label = "height")
    // large text on a narrow phone takes its room from the picture
    val room = (LocalConfiguration.current.screenWidthDp / 393f / LocalDensity.current.fontScale).coerceIn(.55f, 1f)
    val pictureWidth by animateDpAsState(if (open) 150.dp * room else 52.dp, tween(280), label = "picture")
    val number by animateFloatAsState(if (open) 92f * room.coerceAtLeast(.7f) else 56f, tween(280), label = "number")
    val back by animateColorAsState(if (open) SColors.G1 else SColors.PlannerBg, tween(280), label = "back")
    val ink = if (open) SColors.PlannerBg else SColors.G1
    val soft: Color = if (open) ink.copy(alpha = .82f) else SColors.G3
    HorizontalDivider(color = SColors.G1)
    Row(
        // larger text needs a taller row
        Modifier.fillMaxWidth().height(height * LocalDensity.current.fontScale.coerceAtLeast(1f)).background(back)
            .clickable(enabled = !day.isPlanning, onClickLabel = if (open) "Open" else "Show", role = Role.Button, onClick = onClick)
            .semantics { selected = open }
            .padding(horizontal = SSpace.ScreenH, vertical = if (open) 14.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            day.date.dayOfMonth.toString(), style = heading(56).copy(fontSize = number.sp, lineHeight = number.sp, letterSpacing = (-.06).em),
            color = ink, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible, modifier = Modifier.widthIn(min = 72.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(day.label, style = BodyText, fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (open) day.title else day.summary, style = BodyText, color = soft, maxLines = if (open) 3 else 1, overflow = TextOverflow.Ellipsis)
            day.detail?.takeIf { open }?.let {
                Text(it, style = BodyText, color = soft, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
            }
        }
        if (day.hasLook) {
            OutfitPicture(day.picture, day.pieces, null, Modifier.width(pictureWidth).fillMaxHeight(), inset = 4.dp, back = SColors.PlannerPhotoBg)
        }
    }
}

/** The day's name as the Planner says it. */
fun dayLabel(day: LocalDate, today: LocalDate): String = when (day) {
    today -> "Today"
    today.plusDays(1) -> "Tomorrow"
    else -> day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
}
