package com.stencilla.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.ui.designsystem.SColors
import kotlin.math.roundToInt

/** Swatches for the names in StyleOptions.colors. */
private val SWATCHES = mapOf(
    "black" to Color(0xFF1C1C1C), "white" to Color(0xFFFFFFFF), "grey" to Color(0xFF9E9E9E), "gray" to Color(0xFF9E9E9E),
    "navy" to Color(0xFF1F2A44), "blue" to Color(0xFF3B73C4), "green" to Color(0xFF3F8F5B), "olive" to Color(0xFF6B7038),
    "brown" to Color(0xFF7A5237), "beige" to Color(0xFFD9C5A3), "cream" to Color(0xFFF5EBD6), "red" to Color(0xFFC63D3D),
    "maroon" to Color(0xFF6E2233), "pink" to Color(0xFFE79AB4), "purple" to Color(0xFF7D5BA6), "orange" to Color(0xFFE5873A),
    "yellow" to Color(0xFFEBC944), "gold" to Color(0xFFC9A24B), "silver" to Color(0xFFC4C8CC),
)

/** "light blue" and "off-white" are drawn as blue and white; an unknown name gets no swatch. */
fun swatch(name: String): Color? = name.lowercase().split(' ', '-').firstNotNullOfOrNull { SWATCHES[it] }

/** The exact shade the AI read from the photo; clothes tagged before that existed only have the colour's name. */
fun shade(hex: String?, name: String?): Color? =
    hex?.removePrefix("#")?.takeIf { it.length == 6 }?.toLongOrNull(16)?.let { Color(0xFF000000 or it) } ?: name?.let(::swatch)

val ClothingItemEntity.mainShade: Color? get() = shade(colorPrimaryHex, colorPrimary)

/** A shade close to the page would have no edge of its own. */
fun Color?.needsOutline() = this == null || (luminance() > .85f) == (SColors.Surface.luminance() > .5f)

@Composable
fun ColorDot(color: Color, size: Dp, description: String? = null, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(CircleShape).background(color).border(1.dp, SColors.G5, CircleShape)
            .then(if (description == null) Modifier else Modifier.semantics { contentDescription = description }),
    )
}

/** A rectangle whose bottom edge is cut in small teeth, like a sample of cloth. */
fun pinkedEdge(tooth: Dp, depth: Dp): Shape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val teeth = (size.width / tooth.toPx()).roundToInt().coerceAtLeast(1)
        val step = size.width / teeth
        val edge = size.height - depth.toPx()
        Outline.Generic(Path().apply {
            lineTo(size.width, 0f)
            lineTo(size.width, edge)
            for (i in teeth downTo 1) {
                lineTo((i - .5f) * step, size.height)
                lineTo((i - 1) * step, edge)
            }
            close()
        })
    }
}
