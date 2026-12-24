package com.stencilla.app.ui.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.stencilla.app.ui.theme.tone

/** Colour tokens shared by every screen. Light values are the exact ones used in the design. */
object SColors {
    val BgPage      get() = tone(0xFFF8F7F4, 0xFF141312)
    val Brand       = Color(0xFFC26D53)
    val BrandDark   get() = tone(0xFF9E4F3A, 0xFFE0957D)
    val BrandLight  get() = tone(0xFFF2E8E3, 0xFF3A2A24)
    val Lavender    get() = tone(0xFFEBE6F2, 0xFF2E2838)
    val LavenderBtn = Color(0xFF8C7B9E)
    val Sun         = Color(0xFFEAB308)
    val Error       get() = tone(0xFFB3261E, 0xFFF2857D)
    val Surface     get() = tone(0xFFFFFFFF, 0xFF1F1D1B)

    // Neutral ramp (refined)
    val G1 get() = tone(0xFF111827, 0xFFF3F1EE)   // primary text
    val G2 get() = tone(0xFF374151, 0xFFD6D2CD)   // secondary text strong
    val G3 get() = tone(0xFF6B7280, 0xFFA8A29E)   // secondary text
    val G4 get() = tone(0xFF9CA3AF, 0xFF8F8984)   // tertiary text
    val G5 get() = tone(0xFFD1D5DB, 0xFF57524E)   // inactive dot
    val G6 get() = tone(0xFFE5E7EB, 0xFF35312E)   // hairline borders
    val G7 get() = tone(0xFFF3F4F6, 0xFF2A2725)   // surface alt

    // Planner tab uses slightly different base tones
    val PlannerBg       get() = tone(0xFFFAFAFA, 0xFF141312)
    val PlannerHeaderBg get() = tone(0xF2FBFBFA, 0xF21A1817)
    val PlannerBrand    = Color(0xFFC26A5A)
    val PlannerSoft     get() = tone(0xFFF8F6F3, 0xFF2A2725)
    val PlannerPurple   get() = tone(0xFFE9E4F0, 0xFF2E2838)
    val PlannerPurpleBtn = Color(0xFF8A7996)

    // Profile tab tones
    val ProfileBg       get() = tone(0xFFF8F5F1, 0xFF141312)
    val ProfileBrand    = Color(0xFFC87A64)
    val ProfileLavender get() = tone(0xFFEBE5F1, 0xFF2E2838)
    val ProfileLavenderText get() = tone(0xFF6C5B7B, 0xFFC9B9DA)

    // Closet tab
    val ClosetHeaderBg get() = tone(0xEBFAFAFA, 0xEB1A1817)
    val ClosetTile     get() = tone(0xFFF5F5F5, 0xFF2A2725)
    val Success        = Color(0xFF22C55E)
    val SuccessLight   get() = tone(0xFFDCFCE7, 0xFF173A25)

    // Image placeholders
    val Placeholder1 get() = tone(0xFFE8E6DF, 0xFF2E2A27)
    val Placeholder2 get() = tone(0xFFF4F1E9, 0xFF332F2B)
    val Placeholder3 get() = tone(0xFFEAE8E3, 0xFF2B2825)
}

/** Spacing tokens. */
object SSpace {
    val ScreenH = 18.dp
    val Xs = 4.dp
    val Sm = 8.dp
    val Md = 12.dp
    val Lg = 20.dp
    val Xl = 24.dp
}

/** Corner tokens (refined). */
object SShapes {
    val Card  = RoundedCornerShape(16.dp)
    val Tile  = RoundedCornerShape(12.dp)
    val Field = RoundedCornerShape(10.dp)
    val Badge = RoundedCornerShape(8.dp)
    val Thumb = RoundedCornerShape(12.dp)
    val Pill  = RoundedCornerShape(999.dp)
    val Sheet = RoundedCornerShape(24.dp)
}

/** Elevation tokens (cosmetic). */
object SElevation {
    val Level1 = 1.dp   // subtle card
    val Level2 = 4.dp   // raised card
    val Level3 = 8.dp   // modal / FAB
    val Level4 = 16.dp  // overlay
}
