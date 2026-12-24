package com.stencilla.app.ui.designsystem.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.rememberPressSource
import com.stencilla.app.ui.designsystem.tapTarget

/** Section title with an optional trailing text action ("See all"). */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    horizontalPadding: Dp = SSpace.ScreenH,
    actionFontSize: TextUnit = 11.sp,
    actionColor: Color = SColors.G3,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SColors.G1)
        if (actionLabel != null) TextAction(actionLabel, onAction, fontSize = actionFontSize, color = actionColor)
    }
}

/**
 * Small text button. The text sits flush right like the design; the tap target is
 * padded for comfort, and on press only the text dims (no box appears around it).
 */
@Composable
fun TextAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 10.sp,
    color: Color = SColors.G4,
) {
    val source = rememberPressSource()
    val pressed by source.collectIsPressedAsState()
    Box(
        modifier = modifier
            .offset(x = 10.dp)
            .tapTarget(source, onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            label,
            fontSize = fontSize,
            color = if (pressed) SColors.G2 else color,
            modifier = Modifier.graphicsLayer { alpha = if (pressed) 0.7f else 1f },
        )
    }
}
