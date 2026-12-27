package com.stencilla.app.ui.today.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.data.local.db.lookName
import com.stencilla.app.data.repository.OutfitLook
import com.stencilla.app.ui.components.OutfitPicture
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.pressable
import com.stencilla.app.ui.theme.BodyText

/** Earlier looks, sideways. */
@Composable
fun OutfitIdeasRow(looks: List<OutfitLook>, onClick: (OutfitLook) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = SSpace.ScreenH), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(looks, key = { it.outfit.id }) { look ->
            Column(Modifier.width(124.dp).pressable(SShapes.Card, { onClick(look) })) {
                OutfitPicture(look.picture, look.pieces, null, Modifier.width(124.dp).height(164.dp), inset = 8.dp)
                Text(
                    lookName(look.pieces, look.outfit.occasion), style = BodyText, fontSize = 14.sp, lineHeight = 17.5.sp, fontWeight = FontWeight.SemiBold,
                    color = SColors.G1, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp),
                )
                Text(look.outfit.occasion.replace('_', ' ').replaceFirstChar { it.uppercase() }, style = BodyText, fontSize = 13.sp, lineHeight = 17.sp, color = SColors.G3, maxLines = 1)
            }
        }
    }
}
