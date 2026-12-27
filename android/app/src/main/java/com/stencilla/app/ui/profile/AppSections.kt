package com.stencilla.app.ui.profile

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stencilla.app.data.repository.PhotoFolder
import com.stencilla.app.ui.components.ChipOption
import com.stencilla.app.ui.components.Chips
import com.stencilla.app.ui.components.FormCard
import com.stencilla.app.ui.components.Heading
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.settings.SettingsViewModel

@Composable
internal fun AppearanceSection(viewModel: SettingsViewModel = hiltViewModel()) {
    val theme by viewModel.theme.collectAsState()
    FormCard {
        Chips("Theme", listOf(ChipOption("system", "Same as the phone"), ChipOption("light", "Light"), ChipOption("dark", "Dark")), theme, viewModel::setTheme)
        Note("Dark uses pure black, which saves battery on OLED screens.")
    }
}

@Composable
internal fun PrivacySection() {
    FormCard {
        Heading("Where your photos stay")
        Note("Your clothing photos are stored only on this phone, never on our server. They only pass through it in these cases:")
    }
    FormCard {
        Heading("When you add clothes")
        Note("The photo goes to Groq, an AI service that finds the pieces in it and describes each one.")
    }
    FormCard {
        Heading("When a piece is put on the mannequin")
        Note("A small copy of that piece's photo goes to Cloudflare, which draws it. This happens once for every piece in your closet.")
    }
    FormCard {
        Heading("When you create an outfit picture")
        Note("Small copies of up to four of the chosen pieces go to Cloudflare, which draws the whole look.")
    }
    FormCard {
        Heading("When you use Outfit check")
        Note("The photo you choose goes to Groq, but only after you agree. Our server does not keep it.")
    }
    FormCard {
        Heading("Without photos")
        Note("For outfit suggestions, Groq receives the description of your clothes and your style profile. If you allow location, your position is sent to Open-Meteo to get the weather.")
    }
}

@Composable
internal fun DataSection() {
    FormCard {
        Heading("On this phone")
        Note("Your closet with its photos, mannequin pictures and outfit pictures, made small to save space. ${PhotoFolder.WHERE}")
    }
    FormCard {
        Heading("On our server")
        Note("The tags of your clothes, your outfits, email, profile, plans and style notes. No photos.")
    }
    FormCard {
        Heading("Deleting it")
        Note("Account, Delete account and all data removes both. Account also shows how much of your closet is saved.")
    }
}

@Composable
private fun Note(text: String) = Text(text, fontSize = 13.sp, lineHeight = 19.sp, color = SColors.G2)
