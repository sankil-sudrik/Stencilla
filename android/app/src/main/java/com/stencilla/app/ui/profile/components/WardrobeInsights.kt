package com.stencilla.app.ui.profile.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.components.FigureStrip
import com.stencilla.app.ui.designsystem.components.SectionHeader
import com.stencilla.app.ui.theme.BodyText
import com.stencilla.app.ui.theme.StencillaIcons

private data class InsightCategory(val icon: ImageVector, val label: String)

private fun insightCategory(category: String?) = when (category) {
    "top" -> InsightCategory(StencillaIcons.Tops, "Tops")
    "bottom" -> InsightCategory(StencillaIcons.Bottoms, "Bottoms")
    "dress" -> InsightCategory(StencillaIcons.Hanger, "Dresses")
    "outerwear" -> InsightCategory(StencillaIcons.Outers, "Outers")
    "shoes" -> InsightCategory(StencillaIcons.Shoes, "Shoes")
    "bag" -> InsightCategory(StencillaIcons.Bag, "Bags")
    else -> InsightCategory(StencillaIcons.Gem, "Accessories")
}

/** What the closet costs and which kinds of clothes are worn most; the colours are in [ColorBar]. */
@Composable
fun WardrobeInsights(items: List<ClothingItemEntity>, onViewAll: () -> Unit) {
    val categories = items.filter { it.wearCount > 0 }.groupBy { insightCategory(it.category) }
        .mapValues { (_, worn) -> worn.sumOf { it.wearCount } }.entries.sortedByDescending { it.value }.take(4)
    val priced = items.filter { it.purchasePriceCents != null }
    val wears = priced.sumOf { it.wearCount }
    val value = priced.sumOf { it.purchasePriceCents!!.toLong() } / 100.0
    SectionHeader("Wardrobe insights", actionLabel = "View all", onAction = onViewAll)
    FigureStrip(
        listOf(
            "${items.count { it.wearCount == 0 }}" to "never worn",
            (if (priced.isEmpty()) "–" else "%,.0f".format(value)) to "closet value",
            (if (wears == 0) "–" else "%,.0f".format(value / wears)) to "cost per wear",
        ),
        Modifier.padding(top = 6.dp),
    )
    if (priced.isEmpty()) Hint("Add what you paid on a piece's page to see closet value and cost per wear.")
    if (categories.isEmpty()) {
        Hint("Mark an outfit as worn and what you wear most shows up here.")
        return
    }
    Text("Most worn", style = BodyText, color = SColors.G3, modifier = Modifier.padding(start = SSpace.ScreenH, top = 14.dp, bottom = 10.dp))
    Row(Modifier.fillMaxWidth().padding(horizontal = SSpace.ScreenH), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        categories.forEach { (category, worn) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(category.icon, null, tint = SColors.G1, modifier = Modifier.size(24.dp))
                Text("${category.label} $worn", style = BodyText, fontSize = 13.sp, lineHeight = 17.sp, color = SColors.G2, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Hint(text: String) =
    Text(text, style = BodyText, color = SColors.G3, modifier = Modifier.padding(start = SSpace.ScreenH, end = SSpace.ScreenH, top = 12.dp))
