package com.stencilla.app.ui.closet.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.designsystem.SShapes
import com.stencilla.app.ui.designsystem.SElevation

/** Items / Outfits / Utilized summary. */
@Composable
fun WardrobeOverviewCard(items: Int, outfits: Int, utilizationPct: Int, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(SElevation.Level1, SShapes.Card)
            .clip(SShapes.Card)
            .background(SColors.Surface)
            .border(1.dp, SColors.G6, SShapes.Card)
            .padding(16.dp),
    ) {
        Text(
            "Wardrobe overview", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SColors.G1,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Stat(items.toString(), "Items")
            Divider()
            Stat(outfits.toString(), "Outfits")
            Divider()
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    @Suppress("DEPRECATION")
                    CircularProgressIndicator(
                        progress = utilizationPct / 100f,
                        modifier = Modifier.fillMaxSize(),
                        color = SColors.Success,
                        trackColor = SColors.SuccessLight,
                        strokeWidth = 4.dp,
                    )
                    Text("$utilizationPct%", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = SColors.G1)
                }
                Text("Utilized", fontSize = 10.sp, color = SColors.G3, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = SColors.G1)
        Text(label, fontSize = 10.sp, color = SColors.G3)
    }
}

@Composable
private fun Divider() {
    Box(Modifier.width(1.dp).height(36.dp).background(SColors.G6))
}
