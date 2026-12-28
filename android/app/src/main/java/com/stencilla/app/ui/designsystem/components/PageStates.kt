package com.stencilla.app.ui.designsystem.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.theme.BodyText
import com.stencilla.app.ui.theme.heading

/** A grey block, slowly breathing, where something is about to appear. */
@Composable
fun Skeleton(modifier: Modifier) {
    val alpha by rememberInfiniteTransition(label = "skeleton")
        .animateFloat(1f, 0.45f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "skeletonAlpha")
    Box(modifier.graphicsLayer { this.alpha = alpha }.clip(SShapes.Card).background(SColors.G5))
}

/** [count] blocks under each other, read out as "Loading". */
@Composable
fun ListSkeleton(count: Int, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = SSpace.ScreenH, vertical = 12.dp).semantics { contentDescription = "Loading" },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { repeat(count) { Skeleton(Modifier.fillMaxWidth().height(108.dp)) } }
}

/** What a page says when it has nothing to show, with the way out of that as its [action]. */
@Composable
fun PageMessage(title: String, text: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = SSpace.ScreenH, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = heading(26), color = SColors.G1, textAlign = TextAlign.Center)
        Text(text, style = BodyText, color = SColors.G3, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp))
        action()
    }
}
