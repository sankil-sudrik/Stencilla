package com.stencilla.app.ui.closet.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import com.stencilla.app.ui.theme.OnBrand
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SElevation
import com.stencilla.app.ui.designsystem.pressable
import com.stencilla.app.ui.theme.StencillaIcons

/** Floating terracotta "+" button. The shadow sits outside the press effect so it shrinks with the button. */
@Composable
fun AddItemFab(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(52.dp)
            .shadow(SElevation.Level3, CircleShape)
            .pressable(CircleShape, onClick)
            .background(SColors.Brand),
        contentAlignment = Alignment.Center,
    ) {
        Icon(StencillaIcons.Plus, "Add item", tint = OnBrand, modifier = Modifier.size(22.dp))
    }
}
