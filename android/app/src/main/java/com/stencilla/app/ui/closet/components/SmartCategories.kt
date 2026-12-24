package com.stencilla.app.ui.closet.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.shadow
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SElevation
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.pressable

data class SmartCategoryItem(val icon: ImageVector, val label: String, val count: Int)

/** Four equal cards, each a button that filters the closet. */
@Composable
fun SmartCategoriesRow(
    categories: List<SmartCategoryItem>,
    onClick: (SmartCategoryItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        categories.forEach { cat ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .shadow(SElevation.Level1, SShapes.Thumb)
                    .pressable(SShapes.Thumb, { onClick(cat) })
                    .background(SColors.Surface)
                    .border(1.dp, SColors.G6, SShapes.Thumb)
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(SColors.G7), contentAlignment = Alignment.Center) {
                    Icon(cat.icon, cat.label, tint = SColors.G2, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.height(6.dp))
                Text(cat.label, fontSize = 10.sp, fontWeight = FontWeight.Medium, color = SColors.G1)
                Text(cat.count.toString(), fontSize = 9.sp, color = SColors.G3)
            }
        }
    }
}
