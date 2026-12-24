package com.stencilla.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Upgraded typography: Playfair Display (serif) for headlines + Plus Jakarta Sans (sans) for body
// Add font files to app/src/main/res/font/ (download from Google Fonts):
//   PlayfairDisplay-Regular.ttf, PlayfairDisplay-Medium.ttf, PlayfairDisplay-SemiBold.ttf, PlayfairDisplay-Bold.ttf
//   PlusJakartaSans-Light.ttf, PlusJakartaSans-Regular.ttf, PlusJakartaSans-Medium.ttf, PlusJakartaSans-SemiBold.ttf
//
// Then replace FontFamily.Serif/SansSerif below with:
//   val PlayfairDisplay = FontFamily(
//       Font(R.font.playfair_display_regular, FontWeight.Normal),
//       Font(R.font.playfair_display_medium,  FontWeight.Medium),
//       Font(R.font.playfair_display_semi_bold, FontWeight.SemiBold),
//       Font(R.font.playfair_display_bold,    FontWeight.Bold),
//   )
//   val PlusJakartaSans = FontFamily(
//       Font(R.font.plus_jakarta_sans_light,    FontWeight.Light),
//       Font(R.font.plus_jakarta_sans_regular,  FontWeight.Normal),
//       Font(R.font.plus_jakarta_sans_medium,   FontWeight.Medium),
//       Font(R.font.plus_jakarta_sans_semi_bold, FontWeight.SemiBold),
//   )

private val SerifFamily = FontFamily.Serif    // Replace with PlayfairDisplay when fonts added
private val SansFamily  = FontFamily.SansSerif // Replace with PlusJakartaSans when fonts added

val StencillaTypography = Typography(
    headlineLarge  = TextStyle(fontFamily = SerifFamily, fontWeight = FontWeight.Normal,  fontSize = 32.sp, letterSpacing = 0.3.sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontFamily = SerifFamily, fontWeight = FontWeight.Normal,  fontSize = 26.sp, letterSpacing = 0.3.sp, lineHeight = 34.sp),
    headlineSmall  = TextStyle(fontFamily = SerifFamily, fontWeight = FontWeight.Medium,  fontSize = 22.sp, lineHeight = 30.sp),
    titleLarge     = TextStyle(fontFamily = SansFamily,  fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium    = TextStyle(fontFamily = SansFamily,  fontWeight = FontWeight.Medium,  fontSize = 17.sp, lineHeight = 24.sp),
    titleSmall     = TextStyle(fontFamily = SansFamily,  fontWeight = FontWeight.Medium,  fontSize = 15.sp, lineHeight = 22.sp),
    bodyLarge      = TextStyle(fontFamily = SansFamily,  fontWeight = FontWeight.Normal,  fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium     = TextStyle(fontFamily = SansFamily,  fontWeight = FontWeight.Normal,  fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall      = TextStyle(fontFamily = SansFamily,  fontWeight = FontWeight.Normal,  fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge     = TextStyle(fontFamily = SansFamily,  fontWeight = FontWeight.SemiBold, fontSize = 14.sp, letterSpacing = 0.8.sp),
    labelMedium    = TextStyle(fontFamily = SansFamily,  fontWeight = FontWeight.Medium,  fontSize = 12.sp, letterSpacing = 0.6.sp),
    labelSmall     = TextStyle(fontFamily = SansFamily,  fontWeight = FontWeight.Medium,  fontSize = 10.sp, letterSpacing = 0.6.sp),
)
