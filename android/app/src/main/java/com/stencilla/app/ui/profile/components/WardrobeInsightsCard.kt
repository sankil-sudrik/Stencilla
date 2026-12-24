package com.stencilla.app.ui.profile.components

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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.data.local.db.ClothingItemEntity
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

/** Swatches for the names in StyleOptions.colors. */
private val SWATCHES = mapOf(
    "black" to Color(0xFF1C1C1C), "white" to Color(0xFFFFFFFF), "grey" to Color(0xFF9E9E9E), "gray" to Color(0xFF9E9E9E),
    "navy" to Color(0xFF1F2A44), "blue" to Color(0xFF3B73C4), "green" to Color(0xFF3F8F5B), "olive" to Color(0xFF6B7038),
    "brown" to Color(0xFF7A5237), "beige" to Color(0xFFD9C5A3), "cream" to Color(0xFFF5EBD6), "red" to Color(0xFFC63D3D),
    "maroon" to Color(0xFF6E2233), "pink" to Color(0xFFE79AB4), "purple" to Color(0xFF7D5BA6), "orange" to Color(0xFFE5873A),
    "yellow" to Color(0xFFEBC944), "gold" to Color(0xFFC9A24B), "silver" to Color(0xFFC4C8CC),
)

/** "light blue" and "off-white" are drawn as blue and white; an unknown name gets no swatch. */
private fun swatch(name: String): Color? = name.lowercase().split(' ', '-').firstNotNullOfOrNull { SWATCHES[it] }

/** Keys ordered by how often their clothes were worn; clothes never worn do not count. */
private fun <K> List<ClothingItemEntity>.mostWorn(key: (ClothingItemEntity) -> K?): List<K> =
    filter { it.wearCount > 0 }.groupBy(key).mapNotNull { (k, worn) -> k?.let { it to worn.sumOf { w -> w.wearCount } } }
        .sortedByDescending { it.second }.take(5).map { it.first }

/** Most worn colours and categories. */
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
                Box(
                    Modifier.size(22.dp).clip(CircleShape).background(swatch(name)!!)
                        .border(1.dp, SColors.G5, CircleShape).semantics { contentDescription = name },
                )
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
