package com.stencilla.app.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.stencilla.app.ui.theme.HeadingFont
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stencilla.app.data.StyleOptions
import com.stencilla.app.ui.components.Chips
import com.stencilla.app.ui.components.Field
import com.stencilla.app.ui.components.FormCard
import com.stencilla.app.ui.components.MultiChips
import com.stencilla.app.ui.components.SaveButton
import com.stencilla.app.ui.designsystem.components.Skeleton
import com.stencilla.app.ui.designsystem.SColors

/** First-run questions: only the five that change the first outfit most. Everything else waits in Profile. */
@Composable
fun ProfileSetupScreen(onComplete: () -> Unit, viewModel: ProfileViewModel = hiltViewModel()) {
    val s by viewModel.uiState.collectAsState()
    val p = s.profile
    val edit = viewModel::edit
    LaunchedEffect(s.saved) { if (s.saved) onComplete() }

    Column(
        Modifier.fillMaxSize().background(SColors.ProfileBg).systemBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Five quick questions", fontFamily = HeadingFont, fontSize = 24.sp, color = SColors.G1, modifier = Modifier.weight(1f))
            TextButton(onClick = onComplete) { Text("Skip", color = SColors.BrandDark) }
        }
        Text("Leave out any you like. You can change these and add more in Profile.", fontSize = 13.sp, color = SColors.G3)
        if (s.isLoading) {
            repeat(4) { Skeleton(Modifier.fillMaxWidth().height(132.dp)) }
        } else {
            FormCard {
                Field("Your name", p.fullName.orEmpty(), { v -> edit { copy(fullName = v.take(120)) } })
                Chips("Gender", StyleOptions.genders, p.gender) { v -> edit { copy(gender = v.unless(gender)) } }
            }
            FormCard { Chips("The style you want", StyleOptions.styleGoals, p.styleGoal) { v -> edit { copy(styleGoal = v.unless(styleGoal)) } } }
            FormCard { MultiChips("Colours you like to wear", StyleOptions.colors, p.preferredColors) { v -> edit { copy(preferredColors = v) } } }
            FormCard { MultiChips("Where you usually go", StyleOptions.usualOccasions, p.usualOccasions) { v -> edit { copy(usualOccasions = v) } } }
            s.errorMessage?.let { Text(it, color = SColors.Error, fontSize = 12.sp) }
            SaveButton("Start", s.isSaving, viewModel::save)
        }
        Spacer(Modifier.height(10.dp))
    }
}
