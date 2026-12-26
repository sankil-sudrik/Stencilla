package com.stencilla.app.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** Set by [StencillaTheme]. Snapshot state, so everything drawn with a [tone] updates when it changes. */
internal var darkColors by mutableStateOf(false)

internal fun tone(light: Long, dark: Long) = Color(if (darkColors) dark else light)

/** Text and icons on a brand-coloured background: white in both themes. */
val OnBrand = Color.White

// The one accent: rust
val StencillaTerracotta    = Color(0xFFB4482A)
val StencillaTerracottaLight get() = tone(0xFFF3E6E1, 0xFF3A251D)
val StencillaTerracottaDark  get() = tone(0xFFB4482A, 0xFFE58A69)

// Neutral base
val StencillaOffWhite      get() = tone(0xFFF2F2F0, 0xFF000000)   // page background
val StencillaCardWhite     get() = tone(0xFFFFFFFF, 0xFF121212)
val StencillaLightGray     get() = tone(0xFFD5D5D0, 0xFF343432)
val StencillaGray          get() = tone(0xFF5A5A57, 0xFFA6A6A1)
val StencillaDarkGray      get() = tone(0xFF3A3A38, 0xFFD2D2CD)
val StencillaBlack         get() = tone(0xFF111111, 0xFFF2F2F0)

// Quiet panel for AI and suggestion sections
val StencillaLavender      get() = tone(0xFFE9E9E5, 0xFF1F1F1E)
val StencillaLavenderDark  get() = tone(0xFFB4482A, 0xFFE58A69)


val StencillaGold          = Color(0xFFB4482A)

// Status
val StencillaError         get() = tone(0xFFB3261E, 0xFFF2857D)
