package com.stencilla.app.ui.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.stencilla.app.ui.theme.tone

/** Colour tokens shared by every screen. One set for the whole app: grey page, near-black ink, one rust accent. */
object SColors {
    val BgPage      get() = tone(0xFFF2F2F0, 0xFF121211)
    val Brand       = Color(0xFFB4482A)
    val BrandDark   get() = tone(0xFFB4482A, 0xFFE58A69)
    val Error       get() = tone(0xFFB3261E, 0xFFF2857D)
    val Surface     get() = tone(0xFFFFFFFF, 0xFF1C1C1A)

    // Neutral ramp (refined)
    val G1 get() = tone(0xFF111111, 0xFFF2F2F0)   // primary text
    val G2 get() = tone(0xFF3A3A38, 0xFFD2D2CD)   // secondary text strong
    val G3 get() = tone(0xFF5A5A57, 0xFFA6A6A1)   // secondary text
    val G4 get() = tone(0xFF5A5A57, 0xFFA6A6A1)   // tertiary text
    val G5 get() = tone(0xFFD5D5D0, 0xFF3A3A37)   // inactive dot
    val G6 get() = tone(0xFFD5D5D0, 0xFF3A3A37)   // hairline borders
    val G7 get() = tone(0xFFE9E9E5, 0xFF2A2A28)   // surface alt

    // Planner tab uses slightly different base tones
    val PlannerBg       get() = tone(0xFFFFFFFF, 0xFF0E0E0E)
    val PlannerBrand    = Color(0xFFB4482A)
    val PlannerSoft     get() = tone(0xFFE9E9E5, 0xFF2A2A28)

    // Profile tab tones
    val ProfileBg       get() = tone(0xFFF2F2F0, 0xFF121211)
    val ProfileBrand    = Color(0xFFB4482A)

    // Closet tab

    /** Behind photos of clothes: stays light in dark mode, or black clothes would vanish. */
    val PhotoBg get() = tone(0xFFFFFFFF, 0xFFD9D9D4)
    /** Behind pictures on the white Planner page. */
    val PlannerPhotoBg get() = tone(0xFFEFEFED, 0xFFD9D9D4)

    // Image placeholders
    val Placeholder1 get() = tone(0xFFE9E9E5, 0xFF2A2A28)
    val Placeholder2 get() = tone(0xFFE9E9E5, 0xFF2A2A28)
    val Placeholder3 get() = tone(0xFFE9E9E5, 0xFF2A2A28)
}

/** Spacing tokens. */
object SSpace {
    val ScreenH = 20.dp
}

/** Corner tokens: everything is cut almost square. */
object SShapes {
    val Card  = RoundedCornerShape(3.dp)
    val Field = RoundedCornerShape(3.dp)
    val Pill  = RoundedCornerShape(3.dp)
    val Sheet = RoundedCornerShape(3.dp)
}
