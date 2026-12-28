package com.stencilla.app.ui.profile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.data.StyleOptions
import com.stencilla.app.ui.designsystem.SColors

/** A drawn figure for one of StyleOptions.bodyShapes. The widths are half widths, as a part of the figure's height. */
internal class BodyFigure(val shape: String, val hint: String, val shoulders: Float, val chest: Float, val waist: Float, val hips: Float)

private val FEMALE = listOf(
    BodyFigure("hourglass", "Defined waist", .105f, .088f, .064f, .105f),
    BodyFigure("triangle", "Wider hips", .088f, .074f, .070f, .114f),
    BodyFigure("rectangle", "Straight", .095f, .080f, .074f, .088f),
    BodyFigure("inverted_triangle", "Wider shoulders", .122f, .096f, .070f, .080f),
    BodyFigure("oval", "Fuller middle", .100f, .100f, .112f, .104f),
)
private val MALE = listOf(
    BodyFigure("trapezoid", "Broad chest, slim waist", .126f, .102f, .076f, .084f),
    BodyFigure("rectangle", "Straight", .110f, .092f, .086f, .088f),
    BodyFigure("inverted_triangle", "Very broad shoulders", .142f, .112f, .072f, .076f),
    BodyFigure("triangle", "Wider waist and hips", .100f, .088f, .096f, .106f),
    BodyFigure("oval", "Fuller middle", .112f, .106f, .122f, .106f),
)

/** The figures for this gender, or all of them while it is not known. A shape chosen earlier is always there. */
internal fun figuresFor(gender: String?, chosen: String?): List<BodyFigure> {
    val all = (FEMALE + MALE).distinctBy { it.shape }
    val own = when (gender) { "male" -> MALE; "female" -> FEMALE; else -> all }
    return own + all.filter { it.shape == chosen && own.none { f -> f.shape == chosen } }
}

@Composable
internal fun BodyFigures(gender: String?, chosen: String?, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Which figure is closest to yours?", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = SColors.G2)
        figuresFor(gender, chosen).chunked(3).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { Figure(it, it.shape == chosen, Modifier.weight(1f).fillMaxHeight()) { onSelect(it.shape) } }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Figure(figure: BodyFigure, selected: Boolean, modifier: Modifier, onSelect: () -> Unit) {
    val shape = RoundedCornerShape(3.dp)
    Column(
        modifier.clip(shape).background(SColors.Surface)
            .border(if (selected) 2.dp else 1.dp, if (selected) SColors.ProfileBrand else SColors.G6, shape)
            .toggleable(selected) { onSelect() }.padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val color = if (selected) SColors.ProfileBrand else SColors.G4
        Canvas(Modifier.size(56.dp, 124.dp)) {
            val h = size.height
            fun x(half: Float, side: Int) = size.width / 2 + side * half * h
            drawOval(color, Offset(x(.046f, -1), 0f), Size(.092f * h, .125f * h))
            val body = Path()
            for (side in listOf(1, -1)) {
                // Half of the body: neck, shoulder, chest, waist, hip, knee, foot, and back up along the inner leg.
                body.moveTo(x(0f, side), .10f * h)
                body.lineTo(x(.026f, side), .10f * h)
                body.lineTo(x(.028f, side), .150f * h)
                body.quadraticBezierTo(x(figure.shoulders, side), .165f * h, x(figure.shoulders, side), .205f * h)
                val outline = listOf(figure.shoulders to .205f, figure.chest to .285f, figure.waist to .39f, figure.hips to .50f, .056f to .735f, .034f to .96f)
                outline.zipWithNext { (fromX, fromY), (toX, toY) ->
                    val middle = (fromY + toY) / 2 * h
                    body.cubicTo(x(fromX, side), middle, x(toX, side), middle, x(toX, side), toY * h)
                }
                body.lineTo(x(.040f, side), .995f * h)
                body.lineTo(x(.010f, side), .995f * h)
                body.lineTo(x(.007f, side), .56f * h)
                body.lineTo(x(0f, side), .55f * h)
                body.close()
                drawLine(color, Offset(x(figure.shoulders - .014f, side), .205f * h), Offset(x(maxOf(figure.shoulders, figure.hips, figure.waist) + .028f, side), .50f * h), .032f * h, StrokeCap.Round)
            }
            drawPath(body, color)
        }
        Spacer(Modifier.height(8.dp))
        Text(StyleOptions.bodyShapes.first { it.value == figure.shape }.label, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = SColors.G1, textAlign = TextAlign.Center)
        Text(figure.hint, fontSize = 10.sp, lineHeight = 13.sp, color = SColors.G3, textAlign = TextAlign.Center)
    }
}
