package com.stencilla.app.ui.profile.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.stencilla.app.ui.designsystem.SElevation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.pressEffect
import com.stencilla.app.ui.designsystem.rememberPressSource
import com.stencilla.app.ui.designsystem.tapTarget

/** Initial, name, subtitle and an outlined Edit pill. */
@Composable
fun UserCard(name: String, subtitle: String, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SSpace.ScreenH)
            .shadow(SElevation.Level1, SShapes.Sheet)
            .clip(SShapes.Sheet)
            .background(SColors.Surface)
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(SColors.ProfileLavender), contentAlignment = Alignment.Center) {
                Text(
                    name.take(1).uppercase(), fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                    color = SColors.ProfileLavenderText, modifier = Modifier.clearAndSetSemantics {},
                )
            }
            Column {
                Text(name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = SColors.G1)
                Text(subtitle, fontSize = 11.sp, color = SColors.G3)
            }
        }
        EditPill(onEdit)
    }
}

@Composable
private fun EditPill(onClick: () -> Unit) {
    val source = rememberPressSource()
    Box(
        modifier = Modifier
            .pressEffect(source, SShapes.Pill)
            .border(1.dp, SColors.G5, SShapes.Pill)
            .tapTarget(source, onClick)
            .padding(horizontal = 14.dp, vertical = 5.dp),
    ) { Text("Edit", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = SColors.G2) }
}
