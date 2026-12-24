package com.stencilla.app.ui.today.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.components.RemoteImage
import com.stencilla.app.ui.designsystem.SElevation

/** Hero outfit photo (slot 1) with the accessory cards (slots 2 and 3) beside it. */
@Composable
fun OutfitShowcase(
    heroImage: Any?,
    accessoryImages: List<Any?>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SSpace.ScreenH)
            .height(230.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RemoteImage(
            model = heroImage,
            shape = SShapes.Card,
            placeholder = SColors.Placeholder1,
            contentDescription = "Outfit",
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        Column(
            modifier = Modifier.width(88.dp).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            accessoryImages.forEach { AccessoryCard(it, Modifier.fillMaxWidth().weight(1f)) }
        }
    }
}

/** White bordered square showing one accessory (bag, shoes, watch...). */
@Composable
fun AccessoryCard(image: Any?, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .shadow(SElevation.Level1, SShapes.Card)
            .clip(SShapes.Card)
            .background(SColors.Surface)
            .border(1.dp, SColors.G6, SShapes.Card),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = image,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().padding(6.dp),
        )
    }
}
