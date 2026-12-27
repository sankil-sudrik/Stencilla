package com.stencilla.app.ui.verifier

import android.Manifest
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.stencilla.app.ui.components.FormCard
import com.stencilla.app.ui.components.Heading
import com.stencilla.app.ui.components.SubPageHeader
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.components.InkButton
import com.stencilla.app.ui.designsystem.components.RemoteImage

@Composable
fun OutfitVerifierScreen(onBack: () -> Unit, viewModel: OutfitVerifierViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { viewModel.selectImage(context, it, context.contentResolver.getType(it)) }
    }
    val cameraUri = androidx.compose.runtime.remember { mutableListOf<Uri>() }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        cameraUri.removeLastOrNull()?.let { uri ->
            if (success) viewModel.selectImage(context, uri, "image/jpeg") else context.contentResolver.delete(uri, null, null)
        }
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val uri = com.stencilla.app.util.ImageFileUtil.createCaptureUri(context)
            cameraUri.add(uri)
            cameraLauncher.launch(uri)
        }
    }

    val leave = { viewModel.clearSelection(context); onBack() }
    BackHandler(onBack = leave)

    Column(Modifier.fillMaxSize().background(SColors.BgPage).statusBarsPadding()) {
        SubPageHeader("Outfit check", leave)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = SSpace.ScreenH).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FormCard {
                Heading("Optional, one-time feedback")
                Note("Your photo is sent only after you opt in. It is used for fit, colour and proportion feedback, not identity or health judgments. The server does not store it.")
                state.selectedUri?.let {
                    RemoteImage(it, SShapes.Card, SColors.PhotoBg, Modifier.fillMaxWidth().aspectRatio(3f / 4f), "Selected photo", ContentScale.Fit)
                }
                InkButton("Choose a photo", { picker.launch("image/*") }, Modifier.fillMaxWidth(), outlined = true)
                InkButton("Take a photo", { cameraPermission.launch(Manifest.permission.CAMERA) }, Modifier.fillMaxWidth(), outlined = true)
                if (state.selectedUri != null) {
                    InkButton("Delete selected photo", { viewModel.clearSelection(context) }, Modifier.fillMaxWidth(), outlined = true)
                }
            }
            FormCard {
                CheckRow("I agree to send this photo for this analysis", state.consentGiven, viewModel::setConsent)
                CheckRow("Keep the photo on this device after analysis", state.keepOnDevice, viewModel::setKeepOnDevice)
                Note("The photo is uploaded only for this analysis and is never retained on the server. It is deleted from the app cache after analysis unless you opt to keep it on this device. Analysis text is not saved to history.")
            }
            InkButton(
                if (state.isAnalyzing) "Looking at your outfit…" else "Analyze my outfit",
                { viewModel.analyze(context) }, Modifier.fillMaxWidth(),
                enabled = state.selectedUri != null && state.consentGiven && !state.isAnalyzing,
            )
            state.errorMessage?.let { Text(it, fontSize = 13.sp, color = SColors.Error) }
            state.result?.let { result ->
                FormCard {
                    Heading("Fit"); Note(result.fitFeedback)
                    Heading("Colour"); Note(result.colorFeedback)
                    Heading("Proportion"); Note(result.proportionFeedback)
                    Heading("Overall"); Note(result.overallFeedback)
                    result.cautions.forEach { Note("Note: $it") }
                    if (state.retainedFilePath != null) {
                        InkButton("Delete retained photo", viewModel::deleteRetainedImage, Modifier.fillMaxWidth(), outlined = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun Note(text: String) = Text(text, fontSize = 13.sp, lineHeight = 19.sp, color = SColors.G2)

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox, onValueChange = onChange),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(label, fontSize = 14.sp, color = SColors.G1)
    }
}
