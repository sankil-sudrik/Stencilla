package com.stencilla.app.ui.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.fillMaxSize
import coil.compose.AsyncImage

/**
 * Image on a coloured placeholder, clipped to a shape.
 * Every image slot in the app goes through this, so swapping in the real
 * image engine later is a one-file change.
 */
@Composable
fun RemoteImage(
    model: Any?,
    shape: Shape,
    placeholder: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
    imageModifier: Modifier = Modifier.fillMaxSize(),
) {
    Box(modifier.clip(shape).background(placeholder)) {
        AsyncImage(
            model = model,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = imageModifier,
        )
    }
}
