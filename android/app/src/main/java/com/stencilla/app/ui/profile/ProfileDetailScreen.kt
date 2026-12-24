package com.stencilla.app.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.theme.OnBrand
import com.stencilla.app.data.StyleOptions
import com.stencilla.app.ui.components.ChipOption
import com.stencilla.app.ui.onboarding.ProfileViewModel as EditVm
import com.stencilla.app.ui.onboarding.asMeasure
import com.stencilla.app.ui.onboarding.asText
import com.stencilla.app.ui.theme.StencillaIcons

// Same tokens as ProfileScreen

object ProfileSections {
    const val EDIT = "edit"
    const val BODY = "body"
    const val STYLE = "style"
    const val OCCASIONS = "occasions"
    const val COLORS = "colors"
    const val ACCOUNT = "account"
    const val HELP = "help"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileDetailScreen(
    section: String,
    onBack: () -> Unit,
    onLoggedOut: () -> Unit,
    viewModel: EditVm = hiltViewModel(),
) {
    val s by viewModel.uiState.collectAsState()
    val d = s.details
    val edit = viewModel::edit
    LaunchedEffect(s.saved) { if (s.saved) onBack() }
    LaunchedEffect(s.loggedOut) { if (s.loggedOut) onLoggedOut() }

    val title = when (section) {
        ProfileSections.EDIT -> "Edit profile"
        ProfileSections.BODY -> "Body & Fit"
        ProfileSections.STYLE -> "Style Preferences"
        ProfileSections.OCCASIONS -> "Occasions"
        ProfileSections.COLORS -> "Color Preferences"
        ProfileSections.ACCOUNT -> "Account"
        else -> "Help & Support"
    }

    Column(Modifier.fillMaxSize().background(SColors.ProfileBg).statusBarsPadding()) {
        // Header: back + serif title, same look as the Profile tab header
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(StencillaIcons.ChevronRight, "Back", tint = SColors.G3, modifier = Modifier.size(18.dp).rotateBack())
            }
            Text(title.uppercase(), fontFamily = FontFamily.Serif, fontSize = 18.sp, fontWeight = FontWeight.Medium,
                color = SColors.ProfileBrand, letterSpacing = 1.sp)
        }

        if (s.isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = SColors.ProfileBrand)
        }

        // Fields appear once loaded: anything typed earlier would be overwritten by the saved profile.
        if (!s.isLoading) Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (section) {
                ProfileSections.EDIT -> {
                    Card {
                        Field("Full name", s.fullName, viewModel::onFullNameChange)
                        Field("Age", s.age, viewModel::onAgeChange, number = true)
                        Chips("Gender", StyleOptions.genders, s.gender, viewModel::onGenderSelect)
                    }
                }
                ProfileSections.BODY -> {
                Text("Fill in what you like. These details are sent to the AI stylist when you ask for an outfit.", fontSize = 12.sp, color = SColors.G3)
                Card {
                    Heading("Measurements")
                    SideBySide(
                        { Field("Height (cm)", s.heightCm, viewModel::onHeightChange, number = true) },
                        { Measure("Weight (kg)", 20..350, d.weightKg) { v -> edit { copy(weightKg = v) } } },
                    )
                    SideBySide(
                        { Measure("Chest / bust (cm)", 40..200, d.chestCm) { v -> edit { copy(chestCm = v) } } },
                        { Measure("Waist (cm)", 40..200, d.waistCm) { v -> edit { copy(waistCm = v) } } },
                    )
                    SideBySide(
                        { Measure("Hips (cm)", 40..200, d.hipsCm) { v -> edit { copy(hipsCm = v) } } },
                        { Measure("Shoulders (cm)", 20..80, d.shoulderCm) { v -> edit { copy(shoulderCm = v) } } },
                    )
                    SideBySide(
                        { Measure("Inseam (cm)", 30..120, d.inseamCm) { v -> edit { copy(inseamCm = v) } } },
                        { Field("Shoe size (e.g. UK 8)", d.shoeSize.orEmpty(), { v -> edit { copy(shoeSize = v.take(20)) } }) },
                    )
                }
                Card {
                    Heading("Body and sizes")
                    Chips("Body type", StyleOptions.bodyTypes, s.bodyType, viewModel::onBodyTypeSelect)
                    Chips("Body shape", StyleOptions.bodyShapes, d.bodyShape) { v -> edit { copy(bodyShape = v.unless(bodyShape)) } }
                    Chips("Top size", StyleOptions.clothingSizes, d.topSize) { v -> edit { copy(topSize = v.unless(topSize)) } }
                    Chips("Bottom size", StyleOptions.clothingSizes, d.bottomSize) { v -> edit { copy(bottomSize = v.unless(bottomSize)) } }
                    Chips("Preferred fit for tops", StyleOptions.preferredFits, s.preferredFits, viewModel::onPreferredFitsSelect)
                    Chips("Preferred fit for bottoms", StyleOptions.bottomFits, d.preferredBottomFit) { v -> edit { copy(preferredBottomFit = v.unless(preferredBottomFit)) } }
                    Chips("Silhouette", StyleOptions.silhouettes, s.preferredSilhouettes, viewModel::onPreferredSilhouettesSelect)
                }
                Card {
                    Heading("Appearance")
                    Chips("Skin tone", StyleOptions.skinTones, s.skinTone, viewModel::onSkinToneSelect)
                    Chips("Undertone", StyleOptions.undertones, d.undertone) { v -> edit { copy(undertone = v.unless(undertone)) } }
                    Chips("Hair colour", StyleOptions.hairColors, d.hairColor) { v -> edit { copy(hairColor = v.unless(hairColor)) } }
                    Chips("Hair length", StyleOptions.hairLengths, d.hairLength) { v -> edit { copy(hairLength = v.unless(hairLength)) } }
                }
                }
                ProfileSections.STYLE -> {
                Card {
                    Chips("Style goal", StyleOptions.styleGoals, s.styleGoal, viewModel::onStyleGoalSelect)
                    Chips("Comfort", StyleOptions.comfortPriorities, s.comfortPriority, viewModel::onComfortPrioritySelect)
                    Chips("Coverage", StyleOptions.modestyPreferences, s.modestyPreference, viewModel::onModestyPreferenceSelect)
                    Field("Style inspirations", s.styleInspirations, viewModel::onStyleInspirationsChange, lines = 2)
                    Field("What makes you feel confident?", s.confidenceSignals, viewModel::onConfidenceSignalsChange, lines = 2)
                }
                Card {
                    MultiChips("Accessories you wear", StyleOptions.accessories, d.accessoryPreferences) { v -> edit { copy(accessoryPreferences = v) } }
                    Chips("Jewellery metal", StyleOptions.metals, d.metalPreference) { v -> edit { copy(metalPreference = v.unless(metalPreference)) } }
                    MultiChips("Materials to avoid", StyleOptions.materials, d.avoidMaterials) { v -> edit { copy(avoidMaterials = v) } }
                    Chips("Budget", StyleOptions.budgets, d.budgetRange) { v -> edit { copy(budgetRange = v.unless(budgetRange)) } }
                    Field("Favourite brands", d.favoriteBrands.orEmpty(), { v -> edit { copy(favoriteBrands = v.take(300)) } })
                }
                }
                ProfileSections.OCCASIONS -> Card {
                    Chips("Lifestyle", StyleOptions.lifestyles, s.lifestyle, viewModel::onLifestyleSelect)
                    Chips("Usual formality", StyleOptions.formalityPreferences, s.formalityPreference, viewModel::onFormalityPreferenceSelect)
                    MultiChips("Where you usually go", StyleOptions.usualOccasions, d.usualOccasions) { v -> edit { copy(usualOccasions = v) } }
                    Chips("Climate you live in", StyleOptions.climates, d.climate) { v -> edit { copy(climate = v.unless(climate)) } }
                }
                ProfileSections.COLORS -> Card {
                    MultiChips("Colours you like", StyleOptions.colors, d.preferredColors) { v -> edit { copy(preferredColors = v) } }
                    MultiChips("Colours to avoid", StyleOptions.colors, d.avoidColors) { v -> edit { copy(avoidColors = v) } }
                    MultiChips("Patterns you like", StyleOptions.patterns, d.preferredPatterns) { v -> edit { copy(preferredPatterns = v) } }
                }
                ProfileSections.ACCOUNT -> {
                    Card {
                        Field("Full name", s.fullName, viewModel::onFullNameChange)
                    }
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp)).border(1.dp, SColors.G5, RoundedCornerShape(999.dp))
                            .clickable { viewModel.logout() }.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) { Text("Log out", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = SColors.G2) }
                }
                else -> Card {
                    Text("Need a hand?", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SColors.G1)
                    Text("Email us at support@stencilla.app and we'll get back to you within 2 days.", fontSize = 12.sp, color = SColors.G3)
                    Text("Tip: add clothes in Closet first. Outfit ideas and the AI Stylist use the items you add there.", fontSize = 12.sp, color = SColors.G3)
                }
            }

            s.errorMessage?.let { Text(it, color = SColors.Error, fontSize = 12.sp) }

            if (section != ProfileSections.HELP) {
                Button(
                    onClick = viewModel::save,
                    enabled = !s.isSaving,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SColors.ProfileBrand),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    if (s.isSaving) CircularProgressIndicator(Modifier.size(18.dp), color = OnBrand, strokeWidth = 2.dp)
                    else Text("Save", fontSize = 14.sp, color = OnBrand)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun Modifier.rotateBack(): Modifier = this.rotate(180f)

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(SColors.Surface).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

@Composable
private fun Heading(text: String) =
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SColors.G1)

@Composable
private fun SideBySide(first: @Composable () -> Unit, second: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.weight(1f)) { first() }
        Box(Modifier.weight(1f)) { second() }
    }
}

/** Whole-number field that says so when the value is outside the range the server accepts. */
@Composable
private fun Measure(label: String, range: IntRange, value: Int?, onChange: (Int) -> Unit) {
    val wrong = value != null && value != 0 && value !in range
    Field(label, value.asText(), { onChange(it.asMeasure()) }, number = true,
        error = if (wrong) "Use ${range.first} to ${range.last}" else null)
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit, number: Boolean = false, lines: Int = 1, error: String? = null) {
    OutlinedTextField(
        value = value, onValueChange = onChange,
        label = { Text(label, fontSize = 12.sp) },
        singleLine = lines == 1, minLines = lines,
        isError = error != null,
        supportingText = error?.let { { Text(it, fontSize = 11.sp) } },
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SColors.ProfileBrand, focusedLabelColor = SColors.ProfileBrand, unfocusedBorderColor = SColors.G6, cursorColor = SColors.ProfileBrand),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Tapping the selected chip again clears it ("" tells the server to clear the field). */
private fun String.unless(current: String?) = if (this == current) "" else this

/** Several choices in one comma-separated field. Words the user typed before chips existed stay as extra chips. */
@Composable
private fun MultiChips(title: String, options: List<ChipOption>, value: String?, onChange: (String) -> Unit) {
    val chosen = value.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
    val extra = chosen.filter { c -> options.none { it.value.equals(c, ignoreCase = true) } }.map { ChipOption(it, it) }
    Chips(title, options + extra, { o -> chosen.any { it.equals(o, ignoreCase = true) } }) { o ->
        val rest = chosen.filterNot { it.equals(o, ignoreCase = true) }
        onChange((if (rest.size == chosen.size) chosen + o else rest).joinToString(", "))
    }
}

@Composable
private fun Chips(title: String, options: List<ChipOption>, selected: String?, onSelect: (String) -> Unit) =
    Chips(title, options, { it == selected }, onSelect)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(title: String, options: List<ChipOption>, isSelected: (String) -> Boolean, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = SColors.G2)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { o ->
                val sel = isSelected(o.value)
                Box(
                    Modifier.clip(RoundedCornerShape(999.dp))
                        .background(if (sel) SColors.ProfileBrand else SColors.Surface)
                        .border(1.dp, if (sel) SColors.ProfileBrand else SColors.G6, RoundedCornerShape(999.dp))
                        .toggleable(sel) { onSelect(o.value) }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) { Text(o.label, fontSize = 11.sp, color = if (sel) OnBrand else SColors.G1) }
            }
        }
    }
}
