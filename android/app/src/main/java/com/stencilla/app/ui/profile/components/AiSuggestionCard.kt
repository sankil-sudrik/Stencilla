package com.stencilla.app.ui.profile.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.pressable
import com.stencilla.app.ui.theme.BodyText
import com.stencilla.app.ui.theme.StencillaIcons

@Composable
fun AiSuggestionCard(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.padding(horizontal = SSpace.ScreenH).fillMaxWidth().pressable(SShapes.Card, onClick).background(SColors.G7).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(StencillaIcons.WandSparkle, null, tint = SColors.G1, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text("AI suggestion", style = BodyText, fontWeight = FontWeight.SemiBold, color = SColors.G1)
            Text(text, style = BodyText, color = SColors.G2, modifier = Modifier.padding(top = 2.dp))
        }
        Icon(StencillaIcons.ChevronRight, null, tint = SColors.G3, modifier = Modifier.size(18.dp).align(Alignment.CenterVertically))
    }
}
