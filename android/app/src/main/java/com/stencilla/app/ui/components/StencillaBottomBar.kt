package com.stencilla.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.navigation.Routes
import com.stencilla.app.ui.theme.StencillaIcons

/** The four tabs under a thin ink line; the open one is bold and rust. */
@Composable
fun StencillaBottomBar(currentRoute: String?, onNavigate: (String) -> Unit) {
    val tabs = listOf(
        Triple(Routes.TODAY,   StencillaIcons.Sun,      "Today"),
        Triple(Routes.CLOSET,  StencillaIcons.Hanger,   "Closet"),
        Triple(Routes.PLANNER, StencillaIcons.Calendar, "Planner"),
        Triple(Routes.PROFILE, StencillaIcons.Person,   "Profile"),
    )
    Column(Modifier.fillMaxWidth().background(SColors.PlannerBg)) { // white, or pure black in dark mode
        HorizontalDivider(color = SColors.G1)
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(66.dp).padding(horizontal = 10.dp).selectableGroup()) {
            tabs.forEach { (route, icon, label) ->
                val selected = currentRoute == route
                val color = if (selected) SColors.BrandDark else SColors.G3
                Column(
                    Modifier.weight(1f).fillMaxHeight().selectable(selected, role = Role.Tab) { onNavigate(route) },
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(icon, null, tint = color, modifier = Modifier.size(23.dp))
                    Text(label, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 1, color = color, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }
}
