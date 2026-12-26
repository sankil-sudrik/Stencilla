package com.stencilla.app.ui.planner

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stencilla.app.data.local.db.lookName
import com.stencilla.app.data.repository.lookFor
import com.stencilla.app.ui.components.OutfitPicture
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.theme.StencillaIcons
import com.stencilla.app.ui.designsystem.components.ActionStrip
import com.stencilla.app.ui.designsystem.components.InkIconButton
import com.stencilla.app.ui.designsystem.components.SectionHeader
import com.stencilla.app.ui.designsystem.components.StripAction
import com.stencilla.app.ui.designsystem.pressable
import com.stencilla.app.ui.planner.components.*
import com.stencilla.app.ui.theme.BodyText
import com.stencilla.app.ui.theme.heading
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Stateful entry point. */
@Composable
fun PlannerScreen(
    viewModel: PlannerViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val today = remember { LocalDate.now() }
    val selected = state.selectedDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: today
    val allEvents = (state.calendarEvents + state.upcomingEvents).distinctBy { it.id }
    // A day shows one plan: the first one that has an outfit, if any
    fun eventOn(day: LocalDate) = allEvents.filter { it.eventDate == day.toString() }
        .let { onDay -> onDay.firstOrNull { !it.plannedOutfitIds.isNullOrBlank() } ?: onDay.firstOrNull() }

    // The clothes planned for a day, drawn if there is a picture of them; without a plan, the look made that day
    fun dayLook(day: LocalDate): DayLook {
        val event = eventOn(day)
        val look = state.looks.lookFor(event?.plannedOutfitIds, day)
        val pieces = event?.plannedOutfitIds.orEmpty().split(",").mapNotNull { state.pieces[it.trim()] }.ifEmpty { look?.pieces.orEmpty() }
        return DayLook(
            date = day,
            label = dayLabel(day, today),
            look = if (look != null || pieces.isNotEmpty()) lookName(pieces, event?.occasion ?: look?.outfit?.occasion) else null,
            plan = event?.let { listOfNotNull(it.title, it.eventTime).joinToString(", ") },
            isPlanning = event != null && state.outfitPlanningEventId == event.id,
            picture = look?.picture,
            pieces = pieces,
        )
    }

    var addPlanOn by remember { mutableStateOf<LocalDate?>(null) }
    var planningTrip by remember { mutableStateOf(false) }
    var showUpcoming by remember { mutableStateOf(false) }
    var showCalendar by remember { mutableStateOf(false) }
    var showLook by remember { mutableStateOf(false) }

    val context = LocalContext.current
    LaunchedEffect(state.snackMessage) {
        state.snackMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearSnack()
        }
    }

    // The coming seven days or, for a day outside them, the week it is in
    val weekStart = if (selected in today..today.plusDays(6)) today else selected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    PlannerContent(
        week = (0..6L).map { dayLook(weekStart.plusDays(it)) },
        month = (1..selected.lengthOfMonth()).map { dayLook(selected.withDayOfMonth(it)) },
        selected = selected,
        planCount = state.upcomingEvents.size,
        onSelectDate = { viewModel.selectDate(it.toString()) },
        onOpenDay = { day ->
            val event = eventOn(day.date)
            when {
                day.hasLook -> showLook = true
                event != null -> viewModel.planOutfitForEvent(event.id)
                else -> addPlanOn = day.date
            }
        },
        onPlanTrip = { planningTrip = true; addPlanOn = selected },
        onViewAllPlans = { showUpcoming = true },
        onPickDate = { showCalendar = true },
        onAddPlan = { addPlanOn = selected },
    )

    addPlanOn?.let { day ->
        val closeSheet = { addPlanOn = null; planningTrip = false }
        AddPlanSheet(
            initialDate = day,
            isTrip = planningTrip,
            onSave = { title, date, time ->
                viewModel.createEvent(title, date.toString(), time, null, null, null, planningTrip, null)
                viewModel.selectDate(date.toString())
                closeSheet()
            },
            onDismiss = closeSheet,
        )
    }
    if (showUpcoming) {
        UpcomingPlansSheet(
            events = state.upcomingEvents,
            pictureOf = { state.looks.lookFor(it.plannedOutfitIds ?: return@UpcomingPlansSheet null, today)?.picture },
            onOpen = { viewModel.selectDate(it.eventDate); showUpcoming = false },
            onDelete = viewModel::deleteEvent,
            onDismiss = { showUpcoming = false },
        )
    }
    val openDay = dayLook(selected)
    if (showLook && openDay.hasLook) {
        AlertDialog(
            onDismissRequest = { showLook = false },
            title = { Text(openDay.plan ?: openDay.look ?: "Your look") },
            text = {
                OutfitPicture(
                    openDay.picture, openDay.pieces, "Picture of the full outfit",
                    Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(SShapes.Card), inset = 12.dp, back = SColors.PlannerPhotoBg,
                )
            },
            confirmButton = { TextButton({ showLook = false }) { Text("Close") } },
            dismissButton = eventOn(selected)?.let { event ->
                { TextButton({ showLook = false; viewModel.planOutfitForEvent(event.id) }) { Text("Choose other clothes") } }
            },
        )
    }
    if (showCalendar) {
        PlannerDatePicker(
            initial = selected,
            onPick = { viewModel.selectDate(it.toString()); showCalendar = false },
            onDismiss = { showCalendar = false },
        )
    }
}

/** Stateless layout of the Planner tab. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlannerContent(
    week: List<DayLook>,
    month: List<DayLook>,
    selected: LocalDate,
    planCount: Int,
    onSelectDate: (LocalDate) -> Unit,
    onOpenDay: (DayLook) -> Unit,
    onPlanTrip: () -> Unit,
    onViewAllPlans: () -> Unit,
    onPickDate: () -> Unit,
    onAddPlan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier.fillMaxSize().background(SColors.PlannerBg), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            // wraps on a narrow screen or with large text
            FlowRow(
                Modifier.fillMaxWidth().padding(start = SSpace.ScreenH, end = 8.dp, top = 14.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Week", style = heading(78).copy(lineHeight = 78.sp, letterSpacing = (-.05).em), color = SColors.G1,
                    maxLines = 1, softWrap = false, modifier = Modifier.semantics { heading() },
                )
                Row(Modifier.align(Alignment.Bottom), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.heightIn(min = 48.dp).pressable(SShapes.Card, onPlanTrip), contentAlignment = Alignment.Center) {
                        Text("Pack for a trip", style = BodyText, color = SColors.G1, textDecoration = TextDecoration.Underline)
                    }
                    InkIconButton(StencillaIcons.Plus, "Add a plan", onAddPlan)
                }
            }
        }
        item { WeekRows(week, selected, onSelectDate, onOpenDay) }
        item {
            ActionStrip(
                listOf(
                    StripAction("Add a plan", StencillaIcons.Plus, onClick = onAddPlan),
                    StripAction("All plans", StencillaIcons.Notepad, if (planCount == 0) "None yet" else "$planCount coming up", onViewAllPlans),
                    StripAction("Pick a date", StencillaIcons.Calendar, onClick = onPickDate),
                ),
                Modifier.padding(vertical = 24.dp),
            )
        }
        item {
            SectionHeader("Your looks in " + selected.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + selected.year, Modifier.padding(bottom = 12.dp))
            OutfitCalendarStrip(month, selected, onSelectDate)
        }
    }
}
