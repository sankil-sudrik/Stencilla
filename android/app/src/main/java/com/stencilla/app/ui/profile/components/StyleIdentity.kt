package com.stencilla.app.ui.profile.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import com.stencilla.app.ui.designsystem.SElevation
import androidx.compose.ui.unit.sp
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.components.SectionHeader
import com.stencilla.app.ui.designsystem.pressEffect
import com.stencilla.app.ui.designsystem.rememberPressSource
import com.stencilla.app.ui.designsystem.tapTarget

/** "Style identity" header plus a horizontally scrolling row of pill chips. */
@Composable
fun StyleIdentity(chips: List<String>, onViewDetails: () -> Unit, onChip: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        SectionHeader("Style identity", actionLabel = "View details", onAction = onViewDetails, actionColor = SColors.G3)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = SSpace.ScreenH),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            chips.forEach { StyleChip(it) { onChip(it) } }
        }
    }
}

@Composable
private fun StyleChip(label: String, onClick: () -> Unit) {
    val source = rememberPressSource()
    Box(
        modifier = Modifier
            .shadow(SElevation.Level1, SShapes.Pill)
            .pressEffect(source, SShapes.Pill)
            .background(SColors.Surface)
            .border(1.dp, SColors.G6, SShapes.Pill)
            .tapTarget(source, onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) { Text(label, fontSize = 11.sp, color = SColors.G1) }
}
