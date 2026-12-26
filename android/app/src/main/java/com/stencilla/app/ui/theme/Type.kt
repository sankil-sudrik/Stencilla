package com.stencilla.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.stencilla.app.R

private val provider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs,
)

/** Google Play services loads the font once and keeps it. Until then, or without it, the phone's own font is shown. */
private fun family(name: String, fallback: String, vararg weights: FontWeight) = FontFamily(
    weights.map { Font(GoogleFont(name), provider, it) } + weights.map { Font(DeviceFontFamilyName(fallback), it) },
)

val HeadingFont = family("Bodoni Moda", "serif", FontWeight.Normal, FontWeight.Medium)
val TextFont = family("Hanken Grotesk", "sans-serif", FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)

/** The big page titles: Bodoni set tight, as in a magazine. */
fun heading(size: Int) = TextStyle(
    fontFamily = HeadingFont, fontWeight = FontWeight.Normal, fontSize = size.sp, lineHeight = (size * 1.08f).sp, letterSpacing = (-0.035).em,
    // Bodoni Moda is taller than its line: without this the space above grows and tight boxes cut the letters off
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

/** Running text and button labels. */
val BodyText = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp)

val StencillaTypography = Typography(
    headlineLarge  = heading(32),
    headlineMedium = heading(26),
    headlineSmall  = heading(22),
    titleLarge     = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium    = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Medium,  fontSize = 17.sp, lineHeight = 24.sp),
    titleSmall     = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Medium,  fontSize = 15.sp, lineHeight = 22.sp),
    bodyLarge      = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Normal,  fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium     = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Normal,  fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall      = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Normal,  fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge     = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    labelMedium    = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Medium,  fontSize = 12.sp),
    labelSmall     = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Medium,  fontSize = 11.sp),
)
