package com.stencilla.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.navigation.Routes
import com.stencilla.app.ui.theme.StencillaIcons

/**
 * Bottom navigation bar styled to exactly match the Stitch design:
 * - Active tab uses terracotta icon + label
 * - Inactive tabs use grey icon + label
 * - Clean white surface, no Material3 indicator pill
 */
@Composable
fun StencillaBottomBar(currentRoute: String, onNavigate: (String) -> Unit) {

    val items = listOf(
        Triple(Routes.TODAY,   StencillaIcons.Sun,      "Today"),
        Triple(Routes.CLOSET,  StencillaIcons.Hanger,   "Closet"),
        Triple(Routes.PLANNER, StencillaIcons.Calendar, "Planner"),
        Triple(Routes.PROFILE, StencillaIcons.Person,   "Profile")
    )

    NavigationBar(
        containerColor = SColors.Surface,
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .background(SColors.Surface)
    ) {
        items.forEach { (route, icon, label) ->
            val selected = currentRoute == route
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigate(route) },
                icon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (selected) SColors.Brand else SColors.G4,
                        modifier = Modifier.size(22.dp)
                    )
                },
                label = {
                    Text(
                        label,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) SColors.Brand else SColors.G4
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor   = SColors.Brand,
                    unselectedIconColor = SColors.G4,
                    indicatorColor      = androidx.compose.ui.graphics.Color.Transparent  // removes the pill highlight
                )
            )
        }
    }
}
