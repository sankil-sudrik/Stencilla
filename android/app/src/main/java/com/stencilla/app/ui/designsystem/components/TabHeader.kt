package com.stencilla.app.ui.designsystem.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.ui.designsystem.SColors

/** Centered serif tab title with a one-line subtitle (Planner, Profile). */
@Composable
fun TabHeader(
    title: String,
    subtitle: String,
    titleColor: Color,
    titleSize: TextUnit,
    subtitleSize: TextUnit,
    subtitleGap: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            title,
            fontFamily = FontFamily.Serif,
            fontSize = titleSize,
            fontWeight = FontWeight.Medium,
            color = titleColor,
            letterSpacing = 1.sp,
        )
        Text(subtitle, fontSize = subtitleSize, color = SColors.G3, modifier = Modifier.padding(top = subtitleGap.dp))
    }
}
