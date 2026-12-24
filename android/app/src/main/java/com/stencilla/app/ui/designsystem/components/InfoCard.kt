package com.stencilla.app.ui.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.SElevation

/** White bordered card: tinted icon badge + title + body ("Why this works"). */
@Composable
fun InfoCard(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = SSpace.ScreenH,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .shadow(SElevation.Level1, SShapes.Card)
            .clip(SShapes.Card)
            .background(SColors.Surface)
            .border(1.dp, SColors.G6, SShapes.Card)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier.size(24.dp).clip(SShapes.Badge).background(SColors.BrandLight),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = SColors.Brand, modifier = Modifier.size(14.dp))
        }
        Column {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SColors.G1)
            Text(
                body,
                fontSize = 10.sp, color = SColors.G3, lineHeight = 15.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
