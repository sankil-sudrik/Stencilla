package com.stencilla.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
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
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.util.ImageFileUtil
import java.io.File

/** The drawn picture of an outfit or, without one, its clothes laid out flat. */
@Composable
fun OutfitPicture(picture: File?, pieces: List<ClothingItemEntity>, description: String?, modifier: Modifier = Modifier, inset: Dp = 0.dp, back: Color = SColors.PhotoBg) {
    Box(
        modifier.background(back).padding(inset)
            .then(if (description == null) Modifier else Modifier.semantics { contentDescription = description }),
    ) {
        if (picture != null) AsyncImage(picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        else FlatLay(pieces)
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

/** Where a piece lies: its share of the width and height, and its place from -1 (left, top) to 1 (right, bottom). */
private class Spot(val w: Float, val h: Float, val x: Float, val y: Float, val align: Alignment = Alignment.Center)

private val EXTRAS = listOf(Spot(.28f, .26f, .98f, .3f), Spot(.24f, .2f, .98f, .95f), Spot(.24f, .2f, -.98f, .2f), Spot(.2f, .16f, .98f, -.35f))

@Composable
private fun FlatLay(pieces: List<ClothingItemEntity>) = Box(Modifier.fillMaxSize()) {
    fun first(category: String) = pieces.firstOrNull { it.category == category }
    val outer = first("outerwear")
    val top = first("top")
    val dress = first("dress")
    val layered = outer != null && (top != null || dress != null)
    val main = listOfNotNull(
        first("bottom")?.let { it to Spot(.48f, .54f, if (layered) .3f else 0f, .96f, Alignment.TopCenter) },
        dress?.let { it to if (layered) Spot(.5f, .8f, -.7f, .1f) else Spot(.66f, .94f, 0f, -.2f) },
        top?.let { it to if (layered) Spot(.5f, .4f, -.9f, -.95f) else Spot(.62f, .44f, 0f, -.96f, Alignment.BottomCenter) },
        outer?.let { it to if (layered) Spot(.62f, .46f, .55f, -.96f, Alignment.BottomCenter) else Spot(.62f, .46f, 0f, -.96f, Alignment.BottomCenter) },
        first("shoes")?.let { it to Spot(.36f, .18f, -.95f, .85f) },
    )
    val extras = pieces.filter { p -> main.none { it.first.id == p.id } }.zip(EXTRAS)
    (main + extras).forEach { (piece, spot) ->
        AsyncImage(
            ImageFileUtil.piecePhoto(piece.localImagePath), null,
            Modifier.align(BiasAlignment(spot.x, spot.y)).fillMaxWidth(spot.w).fillMaxHeight(spot.h),
            contentScale = ContentScale.Fit, alignment = spot.align,
        )
    }
}
