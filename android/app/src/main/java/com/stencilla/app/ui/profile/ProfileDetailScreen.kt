package com.stencilla.app.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stencilla.app.data.StyleOptions
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.remote.dto.ProfileDto
import com.stencilla.app.ui.components.*
import com.stencilla.app.ui.designsystem.components.ListSkeleton
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.onboarding.ProfileViewModel as EditVm
import com.stencilla.app.ui.onboarding.asMeasure
import com.stencilla.app.ui.onboarding.asText
import com.stencilla.app.ui.onboarding.measuredShape
import com.stencilla.app.ui.onboarding.unless

object ProfileSections {
    const val EDIT = "edit"
    const val BODY = "body"
    const val STYLE = "style"
    const val OCCASIONS = "occasions"
    const val COLORS = "colors"
    const val APPEARANCE = "appearance"
    const val PRIVACY = "privacy"
    const val DATA = "data"
    const val ACCOUNT = "account"
    const val PLAN = "plan"
    const val HELP = "help"
    const val ADMIN = "admin"
}

@Composable
fun ProfileDetailScreen(
    section: String,
    onBack: () -> Unit,
    onLoggedOut: () -> Unit,
    viewModel: EditVm = hiltViewModel(),
) {
    val s by viewModel.uiState.collectAsState()
    LaunchedEffect(s.saved) { if (s.saved) onBack() }

    val title = when (section) {
        ProfileSections.EDIT -> "Edit profile"
        ProfileSections.BODY -> "Body & Fit"
        ProfileSections.STYLE -> "Style"
        ProfileSections.OCCASIONS -> "Occasions"
        ProfileSections.COLORS -> "Colours"
        ProfileSections.APPEARANCE -> "Appearance"
        ProfileSections.PRIVACY -> "Privacy"
        ProfileSections.DATA -> "Data & storage"
        ProfileSections.ACCOUNT -> "Account"
        ProfileSections.PLAN -> "Plan"
        ProfileSections.ADMIN -> "Stencilla team"
        else -> "Help & Support"
    }
    // The others have nothing to load or save, so they also work without a connection.
    val isForm = section in listOf(ProfileSections.EDIT, ProfileSections.BODY, ProfileSections.STYLE, ProfileSections.OCCASIONS, ProfileSections.COLORS)

    Column(Modifier.fillMaxSize().background(SColors.ProfileBg).statusBarsPadding()) {
        SubPageHeader(title, onBack)

        if (s.isLoading && isForm) {
            ListSkeleton(5)
        }

        // Fields appear once loaded: anything typed earlier would be overwritten by the saved profile.
        if (!s.isLoading || !isForm) Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (section) {
                ProfileSections.EDIT -> EditSection(s.profile, viewModel::edit)
                ProfileSections.BODY -> BodySection(s.profile, viewModel::edit)
                ProfileSections.STYLE -> StyleSection(s.profile, viewModel::edit)
                ProfileSections.OCCASIONS -> OccasionsSection(s.profile, viewModel::edit)
                ProfileSections.COLORS -> {
                    val closet by viewModel.closet.collectAsState()
                    ColorsSection(s.profile, closet, viewModel::edit)
                }
                ProfileSections.APPEARANCE -> AppearanceSection()
                ProfileSections.PRIVACY -> PrivacySection()
                ProfileSections.DATA -> DataSection()
                ProfileSections.ACCOUNT -> AccountSection(s.profile, { viewModel.edit { copy(emailVerified = true) } }, onLoggedOut)
                ProfileSections.PLAN -> PlanSection()
                ProfileSections.ADMIN -> AdminSection()
                else -> HelpSection()
            }
            if (isForm) {
                s.errorMessage?.let { Text(it, color = SColors.Error, fontSize = 12.sp) }
                SaveButton("Save", s.isSaving, viewModel::save)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private typealias Edit = (ProfileDto.() -> ProfileDto) -> Unit

@Composable
private fun EditSection(p: ProfileDto, edit: Edit) = FormCard {
    Field("Full name", p.fullName.orEmpty(), { v -> edit { copy(fullName = v.take(120)) } })
    Field("Age", p.age.asText(), { v -> edit { copy(age = v.asMeasure()) } }, number = true)
    Chips("Gender", StyleOptions.genders, p.gender) { v -> edit { copy(gender = v.unless(gender)) } }
}

@Composable
private fun BodySection(p: ProfileDto, edit: Edit) {
    Text("Fill in what you like. These details are sent to the AI stylist when you ask for an outfit.", fontSize = 12.sp, color = SColors.G3)
    FormCard {
        Heading("Measurements")
        SideBySide(
            { Field("Height (cm)", p.heightCm.asText(), { v -> edit { copy(heightCm = v.asMeasure()) } }, number = true) },
            { Measure("Weight (kg)", 20..350, p.weightKg) { v -> edit { copy(weightKg = v) } } },
        )
        SideBySide(
            { Measure("Chest / bust (cm)", 40..200, p.chestCm) { v -> edit { copy(chestCm = v).withMeasuredShape() } } },
            { Measure("Waist (cm)", 40..200, p.waistCm) { v -> edit { copy(waistCm = v).withMeasuredShape() } } },
        )
        SideBySide(
            { Measure("Hips (cm)", 40..200, p.hipsCm) { v -> edit { copy(hipsCm = v).withMeasuredShape() } } },
            { Measure("Shoulders (cm)", 20..80, p.shoulderCm) { v -> edit { copy(shoulderCm = v) } } },
        )
        Measure("Inseam (cm)", 30..120, p.inseamCm) { v -> edit { copy(inseamCm = v) } }
    }
    FormCard {
        Heading("Your build")
        Chips("Body type", StyleOptions.bodyTypes, p.bodyType) { v -> edit { copy(bodyType = v.unless(bodyType)) } }
        BodyFigures(p.gender, p.bodyShape) { v -> edit { copy(bodyShape = v.unless(bodyShape)) } }
        Text("The stylist picks cuts that suit this figure. Chest, waist and hips above choose it for you; tap another one if it's wrong.", fontSize = 11.sp, color = SColors.G3)
    }
    FormCard {
        Heading("Sizes and fit")
        Chips("Top size", StyleOptions.clothingSizes, p.topSize) { v -> edit { copy(topSize = v.unless(topSize)) } }
        Chips("Bottom size", StyleOptions.clothingSizes, p.bottomSize) { v -> edit { copy(bottomSize = v.unless(bottomSize)) } }
        Field("Shoe size (e.g. UK 8)", p.shoeSize.orEmpty(), { v -> edit { copy(shoeSize = v.take(20)) } })
        Chips("Preferred fit for tops", StyleOptions.preferredFits, p.preferredFits) { v -> edit { copy(preferredFits = v.unless(preferredFits)) } }
        Chips("Preferred fit for bottoms", StyleOptions.bottomFits, p.preferredBottomFit) { v -> edit { copy(preferredBottomFit = v.unless(preferredBottomFit)) } }
    }
    FormCard {
        Heading("Appearance")
        Chips("Skin tone", StyleOptions.skinTones, p.skinTone) { v -> edit { copy(skinTone = v.unless(skinTone)) } }
        Chips("Undertone", StyleOptions.undertones, p.undertone) { v -> edit { copy(undertone = v.unless(undertone)) } }
        Chips("Hair colour", StyleOptions.hairColors, p.hairColor) { v -> edit { copy(hairColor = v.unless(hairColor)) } }
        Chips("Hair length", StyleOptions.hairLengths, p.hairLength) { v -> edit { copy(hairLength = v.unless(hairLength)) } }
    }
}

private fun ProfileDto.withMeasuredShape() = copy(bodyShape = measuredShape(chestCm, waistCm, hipsCm) ?: bodyShape)

@Composable
private fun StyleSection(p: ProfileDto, edit: Edit) {
    FormCard {
        Chips("Style goal", StyleOptions.styleGoals, p.styleGoal) { v -> edit { copy(styleGoal = v.unless(styleGoal)) } }
        Chips("Comfort", StyleOptions.comfortPriorities, p.comfortPriority) { v -> edit { copy(comfortPriority = v.unless(comfortPriority)) } }
        Chips("Coverage", StyleOptions.modestyPreferences, p.modestyPreference) { v -> edit { copy(modestyPreference = v.unless(modestyPreference)) } }
        Field("Style inspirations", p.styleInspirations.orEmpty(), { v -> edit { copy(styleInspirations = v.take(500)) } }, lines = 2)
    }
    FormCard {
        MultiChips("Accessories you wear", StyleOptions.accessories, p.accessoryPreferences) { v -> edit { copy(accessoryPreferences = v) } }
        Chips("Jewellery metal", StyleOptions.metals, p.metalPreference) { v -> edit { copy(metalPreference = v.unless(metalPreference)) } }
        MultiChips("Materials to avoid", StyleOptions.materials, p.avoidMaterials) { v -> edit { copy(avoidMaterials = v) } }
        Chips("Budget", StyleOptions.budgets, p.budgetRange) { v -> edit { copy(budgetRange = v.unless(budgetRange)) } }
        Field("Favourite brands", p.favoriteBrands.orEmpty(), { v -> edit { copy(favoriteBrands = v.take(300)) } })
    }
}

@Composable
private fun OccasionsSection(p: ProfileDto, edit: Edit) {
    FormCard {
        Heading("Work or study")
        Text("On these days the Today page suggests an outfit for work or college.", fontSize = 12.sp, color = SColors.G3)
        MultiChips("Days", StyleOptions.weekdays, p.workDays) { v -> edit { copy(workDays = v) } }
        Chips("Dress code there", StyleOptions.dressCodes.filter { it.value != "unspecified" }, p.workDressCode) { v ->
            edit { copy(workDressCode = v.unless(workDressCode)) }
        }
    }
    FormCard {
        Heading("The rest of your week")
        Chips("Lifestyle", StyleOptions.lifestyles, p.lifestyle) { v -> edit { copy(lifestyle = v.unless(lifestyle)) } }
        MultiChips("Where you usually go", StyleOptions.usualOccasions, p.usualOccasions) { v -> edit { copy(usualOccasions = v) } }
        Chips("Usual formality", StyleOptions.formalityPreferences, p.formalityPreference) { v -> edit { copy(formalityPreference = v.unless(formalityPreference)) } }
        Chips("Climate you live in", StyleOptions.climates, p.climate) { v -> edit { copy(climate = v.unless(climate)) } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorsSection(p: ProfileDto, closet: List<ClothingItemEntity>, edit: Edit) {
    val owned = closet.groupBy { it.colorPrimary }.filterKeys { name -> name != null && StyleOptions.colors.any { it.value == name } }
        .toList().sortedByDescending { it.second.size }.take(8)
    if (owned.isNotEmpty()) FormCard {
        Heading("The colours you own")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            owned.forEach { (name, items) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items.firstNotNullOfOrNull { it.mainShade }?.let { ColorDot(it, 34.dp) }
                    Text("${name!!.replaceFirstChar { it.uppercase() }} ${items.size}", fontSize = 11.sp, color = SColors.G3)
                }
            }
        }
        TextButton(onClick = { edit { copy(preferredColors = owned.take(5).joinToString(", ") { it.first!! }) } }) {
            Text(if (owned.size > 5) "Use the top five as colours I like" else "Use these as colours I like", color = SColors.BrandDark, fontSize = 13.sp)
        }
    }
    FormCard {
        MultiChips("Colours you like", StyleOptions.colors, p.preferredColors) { v -> edit { copy(preferredColors = v) } }
        MultiChips("Colours to avoid", StyleOptions.colors, p.avoidColors) { v -> edit { copy(avoidColors = v) } }
        MultiChips("Patterns you like", StyleOptions.patterns, p.preferredPatterns) { v -> edit { copy(preferredPatterns = v) } }
    }
}

/** Whole-number field that says so when the value is outside the range the server accepts. */
@Composable
private fun Measure(label: String, range: IntRange, value: Int?, onChange: (Int) -> Unit) {
    val wrong = value != null && value != 0 && value !in range
    Field(label, value.asText(), { onChange(it.asMeasure()) }, number = true,
        error = if (wrong) "Use ${range.first} to ${range.last}" else null)
}
