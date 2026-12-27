package com.stencilla.app.ui.planner.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.local.db.PlannerEventEntity
import com.stencilla.app.ui.components.OutfitPicture
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.theme.heading
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val MAX_TITLE = 200   // same limit as the backend
private val DAY_FORMAT = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH)

/** Form for a new plan: a title, a day and an optional time (HH:MM). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPlanSheet(
    initialDate: LocalDate,
    isTrip: Boolean,
    onSave: (title: String, date: LocalDate, time: String?) -> Unit,
    onDismiss: () -> Unit,
    initialTitle: String = "",
) {
    var title by remember { mutableStateOf(initialTitle) }
    var date by remember { mutableStateOf(initialDate) }
    var time by remember { mutableStateOf<String?>(null) }
    var pickingDate by remember { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SColors.Surface,
    ) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
            Text(if (isTrip) "New trip" else "New plan", style = heading(24), color = SColors.G1)
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = title, onValueChange = { title = it.take(MAX_TITLE) },
                label = { Text(if (isTrip) "Where are you going?" else "What's the plan?") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), shape = SShapes.Card,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SColors.PlannerBrand,
                    focusedLabelColor = SColors.PlannerBrand,
                ),
            )
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton({ pickingDate = true }, Modifier.weight(1f), shape = SShapes.Card) {
                    Text(date.format(DAY_FORMAT), color = SColors.G2, maxLines = 1)
                }
                OutlinedButton({ pickingTime = true }, Modifier.weight(1f), shape = SShapes.Card) {
                    Text(time ?: "Add time", color = SColors.G2, maxLines = 1)
                }
            }
            Spacer(Modifier.height(24.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onDismiss, Modifier.weight(1f), shape = SShapes.Card) {
                    Text("Cancel", color = SColors.G3)
                }
                Button(
                    onClick = { onSave(title.trim(), date, time) },
                    enabled = title.isNotBlank(),
                    modifier = Modifier.weight(1f), shape = SShapes.Card,
                    colors = ButtonDefaults.buttonColors(containerColor = SColors.PlannerBrand),
                ) { Text("Save") }
            }
        }
    }

    if (pickingDate) {
        PlannerDatePicker(date, onPick = { date = it; pickingDate = false }, onDismiss = { pickingDate = false })
    }
    if (pickingTime) {
        val picker = rememberTimePickerState(
            initialHour = time?.substringBefore(":")?.toInt() ?: 9,
            initialMinute = time?.substringAfter(":")?.toInt() ?: 0,
        )
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            confirmButton = {
                TextButton({
                    time = "%02d:%02d".format(Locale.ROOT, picker.hour, picker.minute)
                    pickingTime = false
                }) { Text("OK", color = SColors.BrandDark) }
            },
            dismissButton = { TextButton({ time = null; pickingTime = false }) { Text("No time", color = SColors.BrandDark) } },
            text = { TimePicker(picker) },
        )
    }
}

/** Month grid in a dialog; the picker counts in UTC, so the conversion must too. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannerDatePicker(initial: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val picker = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    picker.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                },
                enabled = picker.selectedDateMillis != null,
                colors = ButtonDefaults.textButtonColors(contentColor = SColors.BrandDark),
            ) { Text("OK") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = SColors.BrandDark) } },
    ) { DatePicker(picker) }
}

/** Every plan from today on. Tapping one shows its day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpcomingPlansSheet(
    events: List<PlannerEventEntity>,
    pictureOf: (PlannerEventEntity) -> File?,
    piecesOf: (PlannerEventEntity) -> List<ClothingItemEntity>,
    onOpen: (PlannerEventEntity) -> Unit,
    onDelete: (PlannerEventEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SColors.Surface) {
        Text(
            "Upcoming plans", style = heading(24), color = SColors.G1,
            modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 12.dp),
        )
        if (events.isEmpty()) {
            Text(
                "No plans yet. Tap + to add one.", style = MaterialTheme.typography.bodyMedium, color = SColors.G3,
                modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 40.dp),
            )
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            items(events, key = { it.id }) { event -> PlanRow(event, pictureOf(event), piecesOf(event), { onOpen(event) }, { onDelete(event) }) }
        }
    }
}

@Composable
private fun PlanRow(event: PlannerEventEntity, picture: File?, pieces: List<ClothingItemEntity>, onOpen: () -> Unit, onDelete: () -> Unit) {
    var showMenu by remember { mutableStateOf(false) }
    val day = runCatching { LocalDate.parse(event.eventDate).format(DAY_FORMAT) }.getOrDefault(event.eventDate)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(start = 24.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (picture != null || pieces.isNotEmpty()) OutfitPicture(
            picture, pieces, null, Modifier.padding(end = 12.dp).width(42.dp).height(56.dp).clip(SShapes.Card), back = SColors.PlannerSoft,
        )
        Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
            Text(
                event.title, style = MaterialTheme.typography.bodyLarge, color = SColors.G1,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                day + (event.eventTime?.let { " · $it" } ?: ""),
                style = MaterialTheme.typography.bodySmall, color = SColors.G3,
            )
        }
        Box {
            IconButton({ showMenu = true }) {
                Icon(Icons.Outlined.MoreVert, contentDescription = "More for ${event.title}", tint = SColors.G3)
            }
            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }, border = BorderStroke(1.dp, SColors.G6)) {
                DropdownMenuItem(
                    text = { Text("Delete", color = SColors.Error) },
                    onClick = { showMenu = false; onDelete() },
                    leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = SColors.Error) },
                )
            }
        }
    }
}
