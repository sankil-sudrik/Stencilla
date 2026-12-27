package com.stencilla.app.ui.outfit

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stencilla.app.data.StyleOptions
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.ui.components.ChipOption
import com.stencilla.app.ui.components.Chips
import com.stencilla.app.ui.components.Field
import com.stencilla.app.ui.components.FormCard
import com.stencilla.app.ui.components.Heading
import com.stencilla.app.ui.components.SaveButton
import com.stencilla.app.ui.components.SubPageHeader
import com.stencilla.app.ui.theme.BodyText
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.components.InkButton
import com.stencilla.app.ui.designsystem.components.RemoteImage
import com.stencilla.app.ui.theme.heading
import com.stencilla.app.ui.planner.components.AddPlanSheet
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Outcomes = listOf(ChipOption("worn", "Wore it"), ChipOption("skipped", "Skipped it"))
private val Ratings = (1..5).map { ChipOption("$it", "$it / 5") }

@Composable
fun OutfitScreen(
    onBack: () -> Unit,
    onOpenVerifier: () -> Unit,
    onOpenHistory: () -> Unit,
    viewModel: OutfitViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val wardrobe by viewModel.wardrobeItems.collectAsState()
    val scroll = rememberScrollState()
    var resultY by remember { mutableIntStateOf(0) }
    var addingPlan by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { viewModel.refreshDeviceContext() }

    Column(Modifier.fillMaxSize().background(SColors.BgPage).statusBarsPadding().imePadding()) {
        SubPageHeader("Create outfit", onBack) {
            TextButton(onClick = onOpenHistory) { Text("Outfit ideas", color = SColors.G1) }
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = SSpace.ScreenH).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            FormCard {
                Heading("${state.weatherTemp.toInt()}°C · ${state.weatherCondition.replaceFirstChar { it.uppercase() }}")
                Note(state.contextMessage ?: "Weather and your next calendar event will shape today's look.")
                InkButton(
                    if (state.showDetails) "Close" else "Not right? Change it",
                    viewModel::toggleDetails, Modifier.fillMaxWidth(), outlined = true,
                )
                if (state.showDetails) {
                    Slider(
                        value = state.weatherTemp.toFloat(),
                        onValueChange = { viewModel.onWeatherTempChange(it.toDouble()) },
                        valueRange = 0f..45f,
                    )
                    Chips("Conditions", StyleOptions.weatherConditions, state.weatherCondition, viewModel::onWeatherConditionSelect)
                    Field(
                        "Calendar event, e.g. client dinner (optional)",
                        if (state.calendarEvent == "None") "" else state.calendarEvent,
                        viewModel::onCalendarEventChange,
                    )
                    InkButton("Refresh weather & calendar", {
                        permissionLauncher.launch(
                            arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.READ_CALENDAR),
                        )
                    }, Modifier.fillMaxWidth(), outlined = true)
                }
            }

            FormCard {
                Heading("What are you dressing for?")
                Chips("Occasion", StyleOptions.occasions, state.occasion, viewModel::onOccasionSelect)
                Chips("Dress code (optional)", StyleOptions.dressCodes, state.dressCode, viewModel::onDressCodeSelect)
            }

            if (wardrobe.isNotEmpty()) {
                FormCard {
                    Heading("Build the look around one piece (optional)")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(wardrobe, key = { it.id }) { item ->
                            val selected = state.anchorItemId == item.id
                            PieceThumbnail(
                                item,
                                Modifier.width(72.dp)
                                    .border(2.dp, if (selected) SColors.Brand else SColors.G6, SShapes.Card)
                                    .toggleable(selected) { viewModel.onAnchorSelect(if (selected) null else item.id) },
                            )
                        }
                    }
                }
            }

            Field("Anything else? e.g. “it's raining”", state.notes, viewModel::onNotesChange, lines = 2)
            state.errorMessage?.let { ErrorNote(it) }
            SaveButton("Create my look", state.isGenerating, viewModel::generateOutfit)
            InkButton("Check an outfit photo with AI", onOpenVerifier, Modifier.fillMaxWidth(), outlined = true)

            state.result?.let { result ->
                Text(
                    "Today’s look", style = heading(24), color = SColors.G1,
                    modifier = Modifier.padding(top = 8.dp).onGloballyPositioned { resultY = it.positionInParent().y.toInt() },
                )
                // The result starts below the button that made it, so bring it on screen
                LaunchedEffect(result) {
                    withFrameNanos { }   // wait until it has been laid out
                    scroll.animateScrollTo(resultY)
                }

                state.picture?.let {
                    RemoteImage(
                        it, SShapes.Card, SColors.PhotoBg, Modifier.fillMaxWidth().aspectRatio(3f / 4f),
                        contentDescription = result.avatarDescription ?: "Picture of the full outfit",
                    )
                } ?: Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SaveButton("Show the full look", state.isDrawing, viewModel::drawFullLook)
                    Note("Sends the photos of these clothes to an AI picture service.")
                    state.pictureError?.let { ErrorNote(it) }
                }

                state.plannedFor?.let {
                    Note("In your planner for ${it.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH))}.")
                } ?: InkButton("Add to planner", { addingPlan = true }, Modifier.fillMaxWidth(), outlined = true)
                if (addingPlan) {
                    AddPlanSheet(
                        initialDate = LocalDate.now(),
                        isTrip = false,
                        onSave = { title, date, time -> viewModel.addToPlanner(title, date, time); addingPlan = false },
                        onDismiss = { addingPlan = false },
                        initialTitle = StyleOptions.occasions.firstOrNull { it.value == result.occasion }?.let { "${it.label} look" } ?: "My look",
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(viewModel.resolveResultItems(), key = { it.id }) { item ->
                        Column(Modifier.width(110.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            PieceThumbnail(item, Modifier.fillMaxWidth())
                            Text((item.category ?: "Item").replaceFirstChar { it.uppercase() }, fontSize = 12.sp, color = SColors.G2)
                        }
                    }
                }

                result.reasoning?.let { Text(it, style = BodyText, color = SColors.G1) }
                if (result.factors.isNotEmpty()) {
                    Reasons("Why this works", result.factors.map { "${it.label} · ${it.score}%" to it.explanation })
                }
                if (result.alternatives.isNotEmpty()) {
                    Reasons("Try another direction", result.alternatives.map { it.label to it.reason })
                }

                FormCard {
                    Heading("How did this suggestion work?")
                    Note("Your private feedback helps future suggestions improve.")
                    Chips("Outcome", Outcomes, state.feedbackOutcome, viewModel::onFeedbackOutcome)
                    Chips("Rating (optional)", Ratings, state.feedbackRating?.toString()) { viewModel.onFeedbackRating(it.toInt()) }
                    Field("Why? (optional)", state.feedbackReason, viewModel::onFeedbackReason)
                    InkButton(
                        if (state.feedbackSaved) "Feedback saved" else "Save feedback",
                        viewModel::saveFeedback, Modifier.fillMaxWidth(),
                        enabled = state.feedbackOutcome != null && !state.feedbackSaved,
                    )
                }

                if (result.shoppingSuggestions.isNotEmpty()) {
                    Reasons("Worth adding to your wardrobe", result.shoppingSuggestions.map { it.item to it.reason })
                }
            }
        }
    }
}

@Composable
private fun Note(text: String) = Text(text, fontSize = 13.sp, lineHeight = 19.sp, color = SColors.G2)

@Composable
private fun ErrorNote(text: String) = Text(text, fontSize = 13.sp, lineHeight = 19.sp, color = SColors.Error)

@Composable
private fun Reasons(title: String, lines: List<Pair<String, String>>) = FormCard {
    Heading(title)
    lines.forEach { (label, reason) ->
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = SColors.G1)
            Note(reason)
        }
    }
}

@Composable
private fun PieceThumbnail(item: ClothingItemEntity, modifier: Modifier) = RemoteImage(
    File(item.localImagePath), SShapes.Card, SColors.PhotoBg, modifier.aspectRatio(3f / 4f),
    contentDescription = item.subcategory ?: item.category, contentScale = ContentScale.Fit,
)
