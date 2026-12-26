package com.stencilla.app.ui.profile.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.data.local.db.ClothingItemEntity
import com.stencilla.app.ui.components.ColorDot
import com.stencilla.app.ui.components.Stat
import com.stencilla.app.ui.components.swatch
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SSpace
import com.stencilla.app.ui.designsystem.components.TextAction
import com.stencilla.app.ui.designsystem.SElevation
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

/** Keys ordered by how often their clothes were worn; clothes never worn do not count. */
private fun <K> List<ClothingItemEntity>.mostWorn(key: (ClothingItemEntity) -> K?): List<K> =
    filter { it.wearCount > 0 }.groupBy(key).mapNotNull { (k, worn) -> k?.let { it to worn.sumOf { w -> w.wearCount } } }
        .sortedByDescending { it.second }.take(5).map { it.first }

/** Closet numbers, then the colours and categories worn most. */
@Composable
fun WardrobeInsightsCard(
    items: List<ClothingItemEntity>,
    onViewAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = items.mostWorn { item -> item.colorPrimary?.takeIf { swatch(it) != null } }
    val categories = items.mostWorn { insightCategory(it.category) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SSpace.ScreenH)
            .shadow(SElevation.Level1, SShapes.Sheet)
            .clip(SShapes.Sheet)
            .background(SColors.Surface)
            .padding(14.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Wardrobe insights", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SColors.G1)
            TextAction("View all", onViewAll, color = SColors.G3)
        }
        val priced = items.filter { it.purchasePriceCents != null }
        val wears = priced.sumOf { it.wearCount }
        val value = priced.sumOf { it.purchasePriceCents!!.toLong() } / 100.0
        Row(Modifier.fillMaxWidth()) {
            Stat("Pieces", "${items.size}", Modifier.weight(1f))
            Stat("Never worn", "${items.count { it.wearCount == 0 }}", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
            Stat("Closet value", if (priced.isEmpty()) "–" else "%,.0f".format(value), Modifier.weight(1f))
            Stat("Cost per wear", if (wears == 0) "–" else "%,.0f".format(value / wears), Modifier.weight(1f))
        }
        if (priced.isEmpty()) Text(
            "Add what you paid on a piece's page to see closet value and cost per wear.", fontSize = 11.sp, color = SColors.G3,
            modifier = Modifier.padding(bottom = 14.dp),
        )
        if (categories.isEmpty()) {
            Text("Mark an outfit as worn and your colors and categories show up here.", fontSize = 11.sp, color = SColors.G3)
            return@Column
        }
        if (colors.isNotEmpty()) Text(
            "Most worn colors", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = SColors.G2,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Row(Modifier.padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            colors.forEach { name ->
                ColorDot(swatch(name)!!, 22.dp, description = name)
            }
        }
        Text(
            "Most worn categories", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = SColors.G2,
            modifier = Modifier.padding(bottom = 10.dp),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            categories.forEach {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(it.icon, null, tint = SColors.G3, modifier = Modifier.size(20.dp))
                    Text(it.label, fontSize = 9.sp, color = SColors.G3)
                }
            }
        }
    }
}
