package com.stencilla.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.data.repository.mainPiecesFirst
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import java.io.File

/** The drawn picture of an outfit or, without one, its clothes next to each other. */
@Composable
fun OutfitPicture(picture: File?, pieces: List<ClothingItemEntity>, description: String?, modifier: Modifier = Modifier, inset: Dp = 0.dp, back: Color = SColors.PhotoBg) {
    Box(
        modifier.background(back).padding(inset)
            .then(if (description == null) Modifier else Modifier.semantics { contentDescription = description }),
    ) {
        if (picture != null) AsyncImage(picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        else Pieces(pieces)
    }
}

/** One outfit, large, in a popup. */
@Composable
fun LookDialog(title: String, picture: File?, pieces: List<ClothingItemEntity>, onDismiss: () -> Unit, reason: String? = null, otherButton: (@Composable () -> Unit)? = null) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutfitPicture(
                    picture, pieces, "Picture of the full outfit",
                    Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(SShapes.Card), inset = 12.dp, back = SColors.PlannerPhotoBg,
                )
                if (reason != null) Text(reason, modifier = Modifier.padding(top = 12.dp))
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("Close", color = SColors.BrandDark) } },
        dismissButton = otherButton,
    )
}

/** The clothes of an outfit next to each other, each as the closet shows it: clothes on the mannequin, accessories as photographed. */
@Composable
private fun Pieces(pieces: List<ClothingItemEntity>) = Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
    val columns = if (pieces.size < 2) 1 else if (pieces.size < 5) 2 else 3
    pieces.mainPiecesFirst().chunked(columns).forEach { row ->
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            row.forEach { AsyncImage(File(it.localImagePath), null, Modifier.weight(1f).fillMaxHeight(), contentScale = ContentScale.Fit) }
        }
    }
}
