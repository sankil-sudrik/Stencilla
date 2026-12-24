package com.stencilla.app.ui.planner

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.stencilla.app.data.repository.pictureFor
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.components.TabHeader
import com.stencilla.app.ui.designsystem.components.SectionHeader
import com.stencilla.app.ui.planner.components.*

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
    fun pictureOn(day: LocalDate): File? = state.looks.pictureFor(eventOn(day)?.plannedOutfitIds, day)
    val selectedEvent = eventOn(selected)
    val picture = pictureOn(selected)
    val isPlanningOutfit = selectedEvent != null && state.outfitPlanningEventId == selectedEvent.id

    var addPlanOn by remember { mutableStateOf<LocalDate?>(null) }
    var planningTrip by remember { mutableStateOf(false) }
    var showUpcoming by remember { mutableStateOf(false) }
    var showCalendar by remember { mutableStateOf(false) }
    var showPicture by remember { mutableStateOf(false) }

    val context = LocalContext.current
    LaunchedEffect(state.snackMessage) {
        state.snackMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearSnack()
        }
    }

    // The full-look picture of a day, then the photos of the clothes planned for it in the order they were chosen
    fun photosOn(day: LocalDate): List<File> = listOfNotNull(pictureOn(day)) +
        eventOn(day)?.plannedOutfitIds.orEmpty().split(",").mapNotNull { state.photos[it.trim()] }

    val weekStart = selected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val dayPlans = (0..3).map { i ->
        val d = today.plusDays(i.toLong())
        val ev = eventOn(d)
        DayPlan(
            label = when (d) {
                today -> "Today"
                today.plusDays(1) -> "Tomorrow"
                else -> d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
            },
            event = ev?.title,
            time = ev?.eventTime,
            onClick = {
                viewModel.selectDate(d.toString())
                if (ev == null) addPlanOn = d
            },
        )
    }

    PlannerContent(
        monthTitle = selected.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + selected.year,
        weekDates = (0..6).map { weekStart.plusDays(it.toLong()) },
        monthDays = (1..selected.lengthOfMonth()).map { selected.withDayOfMonth(it) },
        selected = selected,
        photosOn = ::photosOn,
        eventTitle = selectedEvent?.title ?: if (picture != null) "Your look" else "No plans yet",
        eventSubtitle = if (isPlanningOutfit) "Planning your outfit…" else selected.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH) +
            (selectedEvent?.eventTime?.let { " · $it" } ?: ""),
        hasEvent = (selectedEvent != null || picture != null) && !isPlanningOutfit,
        dayPlans = dayPlans,
        onSelectDate = { viewModel.selectDate(it.toString()) },
        onEventClick = { if (picture != null) showPicture = true else selectedEvent?.let { viewModel.planOutfitForEvent(it.id) } },
        onPlanTrip = { planningTrip = true; addPlanOn = selected },
        onViewAllEvents = { showUpcoming = true },
        onViewCalendar = { showCalendar = true },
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
            pictureOf = { state.looks.pictureFor(it.plannedOutfitIds ?: return@UpcomingPlansSheet null, LocalDate.now()) },
            onOpen = { viewModel.selectDate(it.eventDate); showUpcoming = false },
            onDelete = viewModel::deleteEvent,
            onDismiss = { showUpcoming = false },
        )
    }
    if (showPicture && picture != null) {
        AlertDialog(
            onDismissRequest = { showPicture = false },
            title = { Text(selectedEvent?.title ?: "Your look") },
            text = {
                AsyncImage(
                    model = picture, contentDescription = "Picture of the full outfit", contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(SShapes.Card),
                )
            },
            confirmButton = { TextButton({ showPicture = false }) { Text("Close") } },
            dismissButton = selectedEvent?.let { event ->
                { TextButton({ showPicture = false; viewModel.planOutfitForEvent(event.id) }) { Text("Choose other clothes") } }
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
@Composable
fun PlannerContent(
    monthTitle: String,
    weekDates: List<LocalDate>,
    monthDays: List<LocalDate>,
    selected: LocalDate,
    photosOn: (LocalDate) -> List<File>,
    eventTitle: String,
    eventSubtitle: String,
    hasEvent: Boolean,
    dayPlans: List<DayPlan>,
    onSelectDate: (LocalDate) -> Unit,
    onEventClick: () -> Unit,
    onPlanTrip: () -> Unit,
    onViewAllEvents: () -> Unit,
    onViewCalendar: () -> Unit,
    onAddPlan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().background(SColors.PlannerBg)) {
        TabHeader(
            title = "Planner",
            subtitle = "Plan ahead. Look effortless.",
            titleColor = SColors.PlannerBrand,
            titleSize = 24.sp,
            subtitleSize = 12.sp,
            subtitleGap = 4,
            modifier = Modifier.background(SColors.PlannerHeaderBg),
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 80.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item { WeekCalendar(monthTitle, weekDates, selected, onSelectDate) }
            item {
                // SectionHeader carries its own 18dp side padding; the list already has 20dp
                SectionHeader(
                    "Upcoming", actionLabel = "View all", onAction = onViewAllEvents,
                    horizontalPadding = 0.dp, actionFontSize = 11.sp, actionColor = SColors.G3,
                )
                Spacer(Modifier.height(10.dp))
                UpcomingEventCard(
                    title = eventTitle,
                    subtitle = eventSubtitle,
                    outfitImage = photosOn(selected).firstOrNull(),
                    accessoryImages = photosOn(selected).drop(1).take(4),
                    onClick = onEventClick,
                    enabled = hasEvent,
                )
            }
            item { PlanYourDay(dayPlans, onAdd = onAddPlan) }
            item { TripPlannerBanner(onPlanTrip) }
            item {
                SectionHeader(
                    "Outfit calendar", actionLabel = "View all", onAction = onViewCalendar,
                    horizontalPadding = 0.dp, actionFontSize = 11.sp, actionColor = SColors.G3,
                )
                Text(
                    "See your looks", fontSize = 11.sp, color = SColors.G3,
                    modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
                )
                OutfitCalendarStrip(monthDays, selected, { photosOn(it).firstOrNull() }, onSelectDate)
            }
        }
    }
}
