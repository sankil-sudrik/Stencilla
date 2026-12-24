package com.stencilla.app.ui.designsystem

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow as composeShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Press system
 * ------------
 * A button has two separate concerns:
 *   1. the TAP TARGET  - which area receives the touch (may include a label)
 *   2. the PRESS LOOK  - what visibly "sinks" (only the button face, never its surroundings)
 * Both share one InteractionSource, so pressing the label also sinks the face.
 */

private const val PRESSED_SCALE = 0.92f
private const val PRESSED_DARKEN = 0.10f

@Composable
fun rememberPressSource(): MutableInteractionSource = remember { MutableInteractionSource() }

/** Receives the touch. Draws nothing: no ripple, no background. */
fun Modifier.tapTarget(
    source: MutableInteractionSource,
    onClick: () -> Unit,
    enabled: Boolean = true,
    role: Role = Role.Button,
): Modifier = clickable(
    interactionSource = source,
    indication = null,
    enabled = enabled,
    role = role,
    onClick = onClick,
)

/**
 * Makes the face of a button look physically pressed while [source] is pressed:
 * it shrinks with a spring, darkens slightly and shows a ripple clipped to [shape].
 * Apply it to the visible face only.
 */
fun Modifier.pressEffect(
    source: InteractionSource,
    shape: Shape,
    pressedScale: Float = PRESSED_SCALE,
): Modifier = composed {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "pressScale",
    )
    val shade by animateFloatAsState(if (pressed) PRESSED_DARKEN else 0f, label = "pressShade")
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clip(shape)
        .indication(source, LocalIndication.current)
        .drawWithContent {
            drawContent()
            if (shade > 0f) drawRect(Color.Black.copy(alpha = shade))
        }
}

/** Shortcut for buttons whose face and tap target are the same shape. */
fun Modifier.pressable(
    shape: Shape,
    onClick: () -> Unit,
    enabled: Boolean = true,
    role: Role = Role.Button,
): Modifier = composed {
    val source = rememberPressSource()
    this
        .pressEffect(source, shape)
        .tapTarget(source, onClick, enabled, role)
}

/** Adds a Material3-style elevation shadow clipped to [shape]. */
fun Modifier.shadow(elevation: Dp, shape: Shape): Modifier =
    this.composeShadow(elevation = elevation, shape = shape)
