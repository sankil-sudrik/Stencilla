package com.stencilla.app.ui.closet

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.stencilla.app.data.StyleOptions
import com.stencilla.app.ui.components.Chips
import com.stencilla.app.ui.components.SubPageHeader
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.theme.OnBrand
import com.stencilla.app.util.ImageFileUtil

/** A photo is all that is asked for; the AI fills in the rest and [onSaved] opens the piece to check it. */
@Composable
fun AddItemScreen(
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
    viewModel: AddItemViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(state.savedItemId) { state.savedItemId?.let(onSaved) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success) pendingCaptureUri?.let(viewModel::onImageSelected)
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val uri = ImageFileUtil.createCaptureUri(context)
            pendingCaptureUri = uri
            cameraLauncher.launch(uri)
        }
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.onImageSelected(uri)
    }

    Column(Modifier.fillMaxSize().background(SColors.ProfileBg).statusBarsPadding()) {
        SubPageHeader("Add to closet", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (state.selectedImageUri == null) {
                Text("Take a photo. That's all.", fontSize = 18.sp, color = SColors.G1)
                Text(
                    "The AI reads the type, colours, pattern, material, fit and season for you. One piece per photo, " +
                        "laid flat or on a hanger against a plain background, works best.",
                    fontSize = 13.sp, color = SColors.G3,
                )
                MainButton("Take photo", onClick = { cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA) }) {
                    Icon(Icons.Filled.CameraAlt, null, tint = OnBrand, modifier = Modifier.size(18.dp))
                }
                SecondButton("Choose from gallery", onClick = {
                    galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Icon(Icons.Filled.PhotoLibrary, null, tint = SColors.G2, modifier = Modifier.size(18.dp)) }
            } else {
                AsyncImage(
                    model = state.selectedImageUri, contentDescription = "Photo of the piece to add", contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(4f / 5f).clip(SShapes.Sheet),
                )
                state.errorMessage?.let {
                    Text(it, fontSize = 13.sp, color = SColors.Error)
                    Text(
                        "Try again, or say what it is to save it without the AI. You can add the rest later.",
                        fontSize = 12.sp, color = SColors.G3,
                    )
                    Chips("What is it?", StyleOptions.itemCategories, state.category, viewModel::onCategoryChange)
                }
                MainButton(
                    if (state.isUploading) "Reading your photo…" else if (state.errorMessage == null || state.category != null) "Save to closet" else "Try again",
                    onClick = viewModel::upload, enabled = !state.isUploading,
                ) { if (state.isUploading) CircularProgressIndicator(Modifier.size(18.dp), color = SColors.G3, strokeWidth = 2.dp) }
                if (state.isUploading) {
                    Text("This can take up to a minute the first time.", fontSize = 12.sp, color = SColors.G3)
                } else {
                    SecondButton("Use another photo", onClick = viewModel::clearSelection) {}
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MainButton(text: String, onClick: () -> Unit, enabled: Boolean = true, icon: @Composable () -> Unit) {
    Button(
        onClick, Modifier.fillMaxWidth().height(50.dp), enabled = enabled, shape = SShapes.Pill,
        colors = ButtonDefaults.buttonColors(containerColor = SColors.ProfileBrand, contentColor = OnBrand),
    ) { ButtonContent(text, icon) }
}

@Composable
private fun SecondButton(text: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    OutlinedButton(
        onClick, Modifier.fillMaxWidth().height(50.dp), shape = SShapes.Pill,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = SColors.G1),
    ) { ButtonContent(text, icon) }
}

@Composable
private fun ButtonContent(text: String, icon: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        icon()
        Text(text, fontSize = 14.sp)
    }
}
