package com.stencilla.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp

/** The Stencilla colours switch with [darkColors] themselves; the base scheme only fills the roles not set here. */
private fun stencillaColors(dark: Boolean) = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary            = StencillaTerracotta,
    onPrimary          = OnBrand,
    primaryContainer   = StencillaTerracottaLight,
    onPrimaryContainer = StencillaTerracottaDark,
    secondary          = StencillaLavenderDark,
    onSecondary        = StencillaCardWhite,
    secondaryContainer = StencillaLavender,
    onSecondaryContainer = StencillaLavenderDark,
    tertiary           = StencillaGold,
    tertiaryContainer  = StencillaTerracottaLight,
    onTertiaryContainer = StencillaTerracottaDark,
    background         = StencillaOffWhite,
    onBackground       = StencillaBlack,
    surface            = StencillaCardWhite,
    onSurface          = StencillaDarkGray,
    surfaceVariant     = StencillaLightGray,
    onSurfaceVariant   = StencillaDarkGray,
    outline            = StencillaLightGray,
    error              = StencillaError,
    onError            = StencillaCardWhite,
    surfaceContainerLowest = StencillaCardWhite,
    surfaceContainerLow    = StencillaOffWhite,
    surfaceContainer       = StencillaCardWhite,   // menus
    surfaceContainerHigh   = StencillaCardWhite,   // dialogs and the date picker
    surfaceContainerHighest = StencillaLavender,   // clock face, switch and slider tracks
)

private val square = RoundedCornerShape(3.dp)
private val stencillaShapes = Shapes(square, square, square, square, square)

@Composable
fun StencillaTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    darkColors = darkTheme   // before the content reads any colour
    MaterialTheme(
        colorScheme = remember(darkTheme) { stencillaColors(darkTheme) },
        typography  = StencillaTypography,
        shapes      = stencillaShapes,
        content     = content,
    )
}
