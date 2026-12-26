package com.stencilla.app.ui.profile

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp
import com.stencilla.app.BuildConfig
import com.stencilla.app.ui.components.ExpandableRow
import com.stencilla.app.ui.components.FormCard
import com.stencilla.app.ui.components.Heading
import com.stencilla.app.ui.designsystem.SColors

private val QUESTIONS = listOf(
    "How are outfits chosen?" to
        "The AI stylist gets the details of the clothes in your closet, your style profile, the weather and the occasion, and picks pieces that go together. Clothes that are in the wash, lent out or need repair are left out.",
    "What does the AI fill in when I add clothes?" to
        "Type, colours with their exact shade, pattern, material, fit, formality and season. Brand, size and price can't be seen in a photo, so you can add those yourself.",
    "The AI got a colour or a type wrong" to
        "Open Closet, tap the piece, then tap the line that is wrong and choose the right one. It is saved straight away.",
    "Why is the first request of the day slow?" to
        "Our server goes to sleep when nobody uses it and needs up to a minute to wake up. After that it is much faster.",
    "Why can't I create another outfit picture today?" to
        "The number of pictures per day is limited for everyone together. It starts again the next day.",
    "Where are my photos?" to
        "On this phone, with a copy in your account so they come back after a reinstall. They go to the AI only to recognise a piece or to draw an outfit picture. Settings, Privacy has the details.",
    "How do I delete my data?" to
        "Profile, Account, Delete account and all data. That removes everything on our server and on this phone.",
)

private val PHOTO_TIPS = listOf(
    "One piece per photo, laid flat or on a hanger.",
    "Daylight and a plain background give the truest colour.",
    "Show the whole piece, also the sleeves and the hem.",
    "Photograph shoes as a pair, from the side.",
)

@Composable
internal fun HelpSection() {
    FormCard {
        Heading("Questions")
        QUESTIONS.forEach { (question, answer) ->
            ExpandableRow(question) { Text(answer, fontSize = 13.sp, lineHeight = 19.sp, color = SColors.G3) }
        }
    }
    FormCard {
        Heading("Photos the AI reads well")
        PHOTO_TIPS.forEach { Text("•  $it", fontSize = 13.sp, color = SColors.G2) }
    }
    FormCard {
        Heading("Still stuck?")
        Text("Email us at support@stencilla.app.", fontSize = 13.sp, color = SColors.G2)
        Text("Version ${BuildConfig.VERSION_NAME}", fontSize = 11.sp, color = SColors.G3)
    }
}
