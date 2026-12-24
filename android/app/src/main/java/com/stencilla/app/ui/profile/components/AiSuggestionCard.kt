package com.stencilla.app.ui.profile.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.pressable
import com.stencilla.app.ui.designsystem.SElevation
import com.stencilla.app.ui.theme.StencillaIcons

/** Lavender suggestion card; the whole card is the button. */
@Composable
fun AiSuggestionCard(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ink = SColors.ProfileLavenderText
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SSpace.ScreenH)
            .shadow(SElevation.Level1, SShapes.Sheet)
            .pressable(SShapes.Sheet, onClick)
            .background(SColors.ProfileLavender)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            Icon(StencillaIcons.WandSparkle, null, tint = ink, modifier = Modifier.size(14.dp).padding(top = 1.dp))
            Column {
                Text("AI Suggestion", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ink)
                Text(text, fontSize = 10.sp, color = ink, lineHeight = 14.sp, modifier = Modifier.padding(top = 3.dp))
            }
        }
        Icon(StencillaIcons.ChevronRight, null, tint = ink, modifier = Modifier.size(14.dp))
    }
}
