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

// Primary brand — terracotta/rust tone matching the design
val StencillaTerracotta    = Color(0xFFC26D53)
val StencillaTerracottaLight get() = tone(0xFFF2E8E3, 0xFF3A2A24)
val StencillaTerracottaDark  get() = tone(0xFF9E4F3A, 0xFFE0957D)

// Neutral base
val StencillaOffWhite      get() = tone(0xFFF8F7F4, 0xFF141312)   // page background
val StencillaCardWhite     get() = tone(0xFFFFFFFF, 0xFF1F1D1B)
val StencillaLightBeige    get() = tone(0xFFE8E6DF, 0xFF35312E)
val StencillaLightGray     get() = tone(0xFFE4E1DC, 0xFF35312E)
val StencillaGray          get() = tone(0xFF8A8A8A, 0xFF9C9691)
val StencillaDarkGray      get() = tone(0xFF333333, 0xFFE2DED9)
val StencillaBlack         get() = tone(0xFF111111, 0xFFF3F1EE)

// Accent — lavender for AI/suggestion sections
val StencillaLavender      get() = tone(0xFFEBE6F2, 0xFF2E2838)
val StencillaLavenderDark  get() = tone(0xFF7C5A96, 0xFFC3A9DA)

// Gold for secondary highlights
val StencillaGold          = Color(0xFFEAB308)

// Status
val StencillaSuccess       = Color(0xFF22C55E)
val StencillaError         get() = tone(0xFFB3261E, 0xFFF2857D)
val StencillaWarning       = Color(0xFFF5A623)

// Planner tab tones
val StencillaPlannerBg       get() = tone(0xFFFAFAFA, 0xFF141312)
val StencillaPlannerHeaderBg get() = tone(0xF2FBFBFA, 0xF21A1817)
val StencillaPlannerBrand    = Color(0xFFC26A5A)
val StencillaPlannerSoft     get() = tone(0xFFF8F6F3, 0xFF2A2725)
val StencillaPlannerPurple   get() = tone(0xFFE9E4F0, 0xFF2E2838)
val StencillaPlannerPurpleBtn = Color(0xFF8A7996)

// Profile tab tones
val StencillaProfileBg       get() = tone(0xFFF8F5F1, 0xFF141312)
val StencillaProfileBrand    = Color(0xFFC87A64)
val StencillaProfileLavender get() = tone(0xFFEBE5F1, 0xFF2E2838)
val StencillaProfileLavenderText get() = tone(0xFF6C5B7B, 0xFFC9B9DA)

// Closet tab tones
val StencillaClosetHeaderBg get() = tone(0xEBFAFAFA, 0xEB1A1817)
val StencillaClosetTile     get() = tone(0xFFF5F5F5, 0xFF2A2725)

// Image placeholders
val StencillaPlaceholder1 get() = tone(0xFFE8E6DF, 0xFF2E2A27)
val StencillaPlaceholder2 get() = tone(0xFFF4F1E9, 0xFF332F2B)
val StencillaPlaceholder3 get() = tone(0xFFEAE8E3, 0xFF2B2825)
