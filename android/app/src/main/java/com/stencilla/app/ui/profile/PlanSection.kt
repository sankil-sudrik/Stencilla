package com.stencilla.app.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stencilla.app.data.remote.dto.MyPlanDto
import com.stencilla.app.data.remote.dto.PlanDto
import com.stencilla.app.ui.components.FormCard
import com.stencilla.app.ui.components.Heading
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.components.InkButton
import com.stencilla.app.ui.designsystem.components.ListSkeleton
import com.stencilla.app.ui.designsystem.components.PageMessage
import com.stencilla.app.ui.settings.SettingsViewModel
import com.stencilla.app.util.ApiErrorParser
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What this person has used of their plan, and what the plans give and cost. All numbers come from the server. */
@Composable
internal fun PlanSection(viewModel: SettingsViewModel = hiltViewModel()) {
    val answer by viewModel.plan.collectAsState()
    LaunchedEffect(Unit) { viewModel.loadPlan() }
    when (val loaded = answer) {
        null -> ListSkeleton(3)
        else -> loaded.fold({ Plans(it) }) {
            PageMessage("Your plan could not be loaded", ApiErrorParser.messageFor(it)) { InkButton("Try again", viewModel::loadPlan, outlined = true) }
        }
    }
}

@Composable
private fun Plans(mine: MyPlanDto) {
    val plan = mine.plan
    FormCard {
        Heading("You are on ${plan.name}")
        mine.plusUntil?.let { until ->
            Note("Until ${day(until, "d MMMM yyyy")}")
        }
        Used("Pieces saved to your account", mine.pieces, plan.pieces)
        Used("Pictures this month", mine.picturesMonth, plan.picturesMonth)
        plan.picturesDay?.let { Used("Pictures today", mine.picturesToday, it) }
        Used("Photo scans this month", mine.scansMonth, plan.scansMonth)
        Used("Outfit suggestions today", mine.suggestionsToday, plan.suggestionsDay)
        Note("Your next month starts on ${day(mine.monthEnds, "d MMMM")}.")
        Note("A picture is one piece drawn on the mannequin or one outfit picture. A photo scan reads the clothes in one photo or checks one outfit.")
    }
    mine.plans.forEach { PlanCard(it, comingLater = it.priceMonth > 0 && it.name != plan.name) }
}

internal fun day(date: String, pattern: String) = LocalDate.parse(date.take(10)).format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))

@Composable
internal fun Used(label: String, used: Int, most: Int?) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 13.sp, color = SColors.G2)
        Text(if (most == null) "$used" else "$used of $most", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = SColors.G1)
    }
    if (most != null) LinearProgressIndicator(
        progress = { (used.toFloat() / most).coerceAtMost(1f) },
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},   // the line above says the same
        color = SColors.G1, trackColor = SColors.G5, drawStopIndicator = {},
    )
}

@Composable
private fun PlanCard(plan: PlanDto, comingLater: Boolean) = FormCard {
    Heading(plan.name)
    Text(
        if (plan.priceMonth == 0) "₹0" else "₹${plan.priceMonth} a month or ₹${"%,d".format(Locale.ENGLISH, plan.priceYear)} a year",
        fontSize = 15.sp, fontWeight = FontWeight.Medium, color = SColors.G1,
    )
    if (comingLater) Note("Coming later. Upgrades are not open yet.")
    Note("•  " + (plan.pieces?.let { "Up to $it pieces" } ?: "Any number of pieces"))
    Note("•  " + monthly("pictures", plan.picturesMonth, plan.picturesFirstMonth) + (plan.picturesDay?.let { ", up to $it a day" } ?: ""))
    Note("•  " + monthly("photo scans", plan.scansMonth, plan.scansFirstMonth))
    Note("•  ${plan.suggestionsDay} outfit suggestions a day")
    Note("•  " + if (plan.tipsDay == 1) "A closet tip every day" else "${plan.tipsDay} closet tips a day")
}

private fun monthly(what: String, most: Int, firstMonth: Int?) =
    if (firstMonth == null) "$most $what a month" else "$firstMonth $what in the first month, then $most a month"
