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
    FormCard {
        FigureChips(viewModel)
        Note("Used for every new picture. To change a piece you already have, open it and tap \"Draw again\".")
    }
}

/** Who wears the clothes in every new picture. */
@Composable
internal fun FigureChips(viewModel: SettingsViewModel = hiltViewModel()) {
    val figure by viewModel.figure.collectAsState()
    Chips("Show clothes on", listOf(ChipOption("mannequin", "Mannequin"), ChipOption("male", "Male model"), ChipOption("female", "Female model")), figure, viewModel::setFigure)
}

@Composable
internal fun PrivacySection() {
    FormCard {
        Heading("Where your photos stay")
        Note("Your photos are stored only on this phone, never on our server. They only pass through it in these cases:")
    }
    FormCard {
        Heading("When you add a piece")
        Note("The photo goes to our AI service, which finds the pieces in it and describes each one.")
    }
    FormCard {
        Heading("When a piece is put on the mannequin")
        Note("A small copy of that piece's photo goes to our picture service, which draws it. This happens once for every top, bottom, dress and jacket. Shoes, bags, watches and accessories are not drawn.")
    }
    FormCard {
        Heading("When you create an outfit picture")
        Note("Small copies of the photos of the chosen pieces go to our picture service, which draws the whole look.")
    }
    FormCard {
        Heading("When you use Outfit check")
        Note("The photo you choose goes to our AI service, but only after you agree. Our server does not keep it.")
    }
    FormCard {
        Heading("Without photos")
        Note("For outfit suggestions, our AI service receives the description of your closet and your style profile. If you allow location, your position is sent to a weather service to get the forecast. If you ask for a code by email, your address goes to our email service, which sends it.")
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
        Note("The tags of your pieces, your outfits, email, profile, plans and style notes. No photos.")
    }
    FormCard {
        Heading("Deleting it")
        Note("Account, Delete account and all data removes both. Account also shows how much of your closet is saved.")
    }
}

@Composable
internal fun Note(text: String) = Text(text, fontSize = 13.sp, color = SColors.G2)
