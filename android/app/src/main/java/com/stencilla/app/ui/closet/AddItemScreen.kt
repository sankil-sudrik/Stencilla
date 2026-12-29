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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.stencilla.app.data.StyleOptions
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.local.db.title
import com.stencilla.app.ui.components.Chips
import com.stencilla.app.ui.components.FormCard
import com.stencilla.app.ui.components.SubPageHeader
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.components.InkButton
import com.stencilla.app.ui.designsystem.components.RemoteImage
import com.stencilla.app.ui.theme.OnBrand
import com.stencilla.app.util.ImageFileUtil
import java.io.File

/** A photo is all that is asked for; the AI fills in the rest. [onSaved] opens a single piece to check it. */
@Composable
fun AddItemScreen(
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
    viewModel: AddItemViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(state.done) { if (state.done) state.savedItemId?.let(onSaved) ?: onBack() }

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
        SubPageHeader(if (viewModel.photoFor == null) "Add to closet" else "Add its photo", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (state.selectedImageUri == null) {
                Text("Take a photo. That's all.", fontSize = 18.sp, color = SColors.G1)
                Text(
                    "The AI notes every detail once: colours, pattern, fabric, collar, sleeves, buttons, stitching, wash, sole and heel. " +
                        "Clothes, shoes, watches, bags, jewelry and other accessories all work. Clothes are then drawn on the mannequin; the rest is shown as it is. " +
                        "Several pieces in one photo, or a photo of you wearing them, are split up. Keep each piece fully in the picture. " +
                        "Photograph a watch on its own and close up: its details are too small in a photo with other things.",
                    fontSize = 13.sp, color = SColors.G3,
                )
                MainButton("Take photo", onClick = { cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA) }) {
                    Icon(Icons.Filled.CameraAlt, null, tint = OnBrand, modifier = Modifier.size(18.dp))
                }
                SecondButton("Choose from gallery", onClick = {
                    galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Icon(Icons.Filled.PhotoLibrary, null, tint = SColors.G2, modifier = Modifier.size(18.dp)) }
                Text("Plain background, good light and the whole piece in view give the most exact picture.", fontSize = 12.sp, color = SColors.G3)
            } else if (state.found.isNotEmpty()) {
                val picked = state.found.count { it.picked }
                val sameOne = state.found.singleOrNull()?.twin != null
                Text(if (sameOne) "Is it the same piece?" else if (state.found.size == 1) "1 piece in this photo" else "${state.found.size} pieces in this photo", fontSize = 18.sp, color = SColors.G1)
                if (state.watchLeftOut) Text(
                    "There is a watch in this photo too. It is left out: add it with a close-up photo of its own, so that the dial and strap stay exact.",
                    fontSize = 13.sp, color = SColors.G2,
                )
                state.found.forEach { piece ->
                    if (sameOne) SamePieceCard(piece) { viewModel.pick(piece.item.id, it) }
                    else FoundPieceCard(piece) { viewModel.pick(piece.item.id, it) }
                }
                state.errorMessage?.let { Text(it, fontSize = 13.sp, color = SColors.Error) }
                MainButton(
                    when (picked) { 0 -> if (state.found.any { it.refills }) "Save photo" else "Add nothing"; 1 -> "Add 1 piece"; else -> "Add $picked pieces" },
                    onClick = viewModel::add, enabled = !state.isUploading,
                ) {}
                SecondButton("Use another photo", onClick = viewModel::clearSelection) {}
            } else {
                AsyncImage(
                    model = state.selectedImageUri, contentDescription = "Photo of the piece to add", contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().aspectRatio(4f / 5f).clip(SShapes.Sheet).background(SColors.PhotoBg),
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
                    when {
                        state.isUploading -> "Reading your photo…"
                        state.errorMessage != null && state.category == null -> "Try again"
                        viewModel.photoFor != null -> "Use this photo"
                        else -> "Find the pieces"
                    },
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

/** One of several pieces in a photo. One that is in the closet already is left out unless the user ticks it: nothing to ask. */
@Composable
private fun FoundPieceCard(piece: FoundPiece, onPick: (Boolean) -> Unit) = FormCard {
    PieceRow(piece.twin?.takeIf { !piece.twinLostPhoto } ?: piece.item) {
        Checkbox(
            piece.picked, onPick, Modifier.semantics { contentDescription = "Add ${piece.item.title}" },
            colors = CheckboxDefaults.colors(checkedColor = SColors.ProfileBrand, checkmarkColor = OnBrand, uncheckedColor = SColors.G3),
        )
    }
    if (piece.twin != null) Text(
        when {
            piece.picked -> "Added as another piece."
            piece.twinLostPhoto -> "Already in your closet without a photo, so it gets this one. Tick it to add it as another piece instead."
            else -> "Also in this photo. You already have one like it, so it is left out. Tick it to add it anyway."
        },
        fontSize = 12.sp, color = SColors.G3,
    )
}

/** The only piece in the photo looks like [FoundPiece.twin], or is of another kind than the piece the photo is meant for. */
@Composable
private fun SamePieceCard(piece: FoundPiece, onPick: (Boolean) -> Unit) = FormCard {
    val twin = piece.twin ?: return@FormCard
    Text("In your photo", fontSize = 12.sp, color = SColors.G3)
    PieceRow(piece.item)
    HorizontalDivider(color = SColors.G6)
    Text(if (piece.twinLostPhoto) "In your closet, without its photo" else "In your closet", fontSize = 12.sp, color = SColors.G3)
    PieceRow(twin)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        InkButton(if (piece.twinLostPhoto) "Yes, use it" else "Yes, skip it", { onPick(false) }, Modifier.weight(1f), outlined = piece.picked)
        InkButton("No, add it", { onPick(true) }, Modifier.weight(1f), outlined = !piece.picked)
    }
}

@Composable
private fun PieceRow(item: ClothingItemEntity, end: @Composable () -> Unit = {}) = Row(
    horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
) {
    RemoteImage(File(item.localImagePath), SShapes.Sheet, SColors.PhotoBg, modifier = Modifier.width(84.dp).height(104.dp), contentDescription = item.title, contentScale = ContentScale.Fit)
    PieceText(item, Modifier.weight(1f))
    end()
}

@Composable
private fun PieceText(item: ClothingItemEntity, modifier: Modifier) = Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
    Text(item.title, fontSize = 15.sp, color = SColors.G1)
    val details = listOfNotNull(item.pattern, item.material, item.fit).filter { it.isNotBlank() }.joinToString(", ").replace('_', ' ')
    if (details.isNotEmpty()) Text(details, fontSize = 12.sp, color = SColors.G3)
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
