package com.stencilla.app.ui.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.stencilla.app.ui.designsystem.SColors

/** Pager indicator. The first dot is active. */
@Composable
fun PageDots(count: Int, modifier: Modifier = Modifier, activeIndex: Int = 0) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        repeat(count) { i ->
            Box(
                Modifier.size(5.dp).clip(CircleShape)
                    .background(if (i == activeIndex) SColors.Brand else SColors.G5)
            )
            Spacer(Modifier.width(4.dp))
        }
    }
}
