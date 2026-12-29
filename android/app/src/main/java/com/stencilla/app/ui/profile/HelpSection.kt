package com.stencilla.app.ui.profile

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import com.stencilla.app.BuildConfig
import com.stencilla.app.ui.components.ExpandableRow
import com.stencilla.app.ui.components.FormCard
import com.stencilla.app.ui.components.Heading
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.components.InkButton

private const val SUPPORT_MAIL = "stencilla.ai@gmail.com"

private const val FEEDBACK_FORM = "https://docs.google.com/forms/d/e/1FAIpQLSfjE5x5n1lcMFQsLM-PUkbpcOiOrZabUkrzZHQ8Gv8dPHs8bg/viewform"

private val QUESTIONS = listOf(
    "How are outfits chosen?" to
        "The AI stylist gets the details of everything in your closet, your style profile, the weather and the occasion, and picks pieces that go together. Those that are in the wash, lent out or need repair are left out.",
    "What does the AI fill in when I add a piece?" to
        "Type, colours with their exact shade, pattern, material, fit, formality and season. Brand, size and price can't be seen in a photo, so you can add those yourself.",
    "The AI got a colour or a type wrong" to
        "Open Closet, tap the piece, then tap the line that is wrong and choose the right one. Tap Save at the end of the page when you are done.",
    "Why is the first request of the day slow?" to
        "Our server goes to sleep when nobody uses it and needs up to a minute to wake up. After that it is much faster.",
    "Why can't I create another picture or outfit?" to
        "Every plan has a number of pictures, photo scans and suggestions. Profile, Plan shows what you have used. There is also a daily number of pictures for everyone together. A new day starts at midnight UTC, 5:30 in the morning in India.",
    "Where are my photos?" to
        "Only on this phone, in the app and as a copy in Documents, Stencilla, which your gallery does not show. Your account keeps the details, never the photos. Profile, Privacy lists when a photo goes to the AI.",
    "Can one photo hold several pieces?" to
        "Yes. The AI finds each piece, also on a person wearing them, and asks which ones to add. A piece you already have is left out unless you tick it.",
    "Why is a piece not on the mannequin yet?" to
        "Clothes are drawn one after the other while the app is open. Until then you see the photo. Each one uses a picture of your plan. When those are used up, the rest follow later. Shoes, bags, watches and other accessories are never drawn.",
    "The mannequin picture looks wrong" to
        "Open the piece in Closet, check the lines under Details from the photo and correct what is wrong. When you tap Save, it is drawn again with your corrections.",
    "How do I delete my data?" to
        "Profile, Account, Delete account and all data. That removes everything on our server and on this phone.",
)

private val PHOTO_TIPS = listOf(
    "One piece laid flat or on a hanger gives the most exact result.",
    "For several at once, lay them side by side or photograph the whole person.",
    "Daylight and a plain background give the truest colour.",
    "Show the whole piece, also the sleeves and the hem, and close enough to see the buttons and the fabric.",
    "Photograph shoes as a pair, from the side.",
)

@Composable
private fun MailButton(text: String, subject: String) {
    val context = LocalContext.current
    InkButton(
        text,
        onClick = {
            val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$SUPPORT_MAIL?subject=" + Uri.encode(subject)))
            runCatching { context.startActivity(mail) }
                .onFailure { Toast.makeText(context, "No mail app found. Write to $SUPPORT_MAIL", Toast.LENGTH_LONG).show() }
        },
        modifier = Modifier.fillMaxWidth(), outlined = true,
    )
}

@Composable
internal fun HelpSection() {
    val context = LocalContext.current
    if (BuildConfig.BETA) FormCard {
        Heading("Beta feedback")
        Text("Used it for a few days? Tell us what works and what doesn't. It takes about 3 minutes.", fontSize = 13.sp, color = SColors.G2)
        InkButton(
            "Send feedback",
            onClick = {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(FEEDBACK_FORM))) }
                    .onFailure { Toast.makeText(context, "No browser found. Write to $SUPPORT_MAIL", Toast.LENGTH_LONG).show() }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    FormCard {
        Heading("Questions")
        QUESTIONS.forEach { (question, answer) ->
            ExpandableRow(question) { Text(answer, fontSize = 13.sp, color = SColors.G3) }
        }
    }
    FormCard {
        Heading("Photos the AI reads well")
        PHOTO_TIPS.forEach { Text("•  $it", fontSize = 13.sp, color = SColors.G2) }
    }
    FormCard {
        Heading("Still stuck?")
        Text("Write to $SUPPORT_MAIL and tell us what went wrong.", fontSize = 13.sp, color = SColors.G2)
        MailButton("Send us an email", subject = "Stencilla ${BuildConfig.VERSION_NAME}")
        Text("Version ${BuildConfig.VERSION_NAME}", fontSize = 11.sp, color = SColors.G3)
    }
}
