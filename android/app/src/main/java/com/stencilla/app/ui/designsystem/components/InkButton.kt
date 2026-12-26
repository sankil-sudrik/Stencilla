package com.stencilla.app.ui.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.pressable
import com.stencilla.app.ui.theme.BodyText

/** The big button: solid ink, or white with an ink outline for the second choice. */
@Composable
fun InkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, outlined: Boolean = false, enabled: Boolean = true) {
    Box(
        modifier.heightIn(min = 54.dp).pressable(SShapes.Card, onClick, enabled)
            .background(if (outlined) SColors.Surface else SColors.G1)
            .border(1.dp, SColors.G1, SShapes.Card).padding(horizontal = 20.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = BodyText, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, color = if (outlined) SColors.G1 else SColors.BgPage)
    }
}

/** An icon with a full-size tap area; [filled] draws it on a square of ink. */
@Composable
fun InkIconButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = false) {
    Box(
        modifier.size(48.dp).pressable(SShapes.Card, onClick).then(if (filled) Modifier.background(SColors.G1) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = if (filled) SColors.BgPage else SColors.G1, modifier = Modifier.size(24.dp))
    }
}
