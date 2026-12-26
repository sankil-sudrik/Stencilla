package com.stencilla.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.stencilla.app.ui.components.StencillaBottomBar
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.navigation.Routes
import com.stencilla.app.ui.navigation.openTab
import com.stencilla.app.ui.navigation.StencillaNavGraph
import com.stencilla.app.ui.theme.StencillaTheme
import dagger.hilt.android.AndroidEntryPoint

private val BOTTOM_NAV_ROUTES = setOf(Routes.TODAY, Routes.CLOSET, Routes.PLANNER, Routes.PROFILE)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val root: RootViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // null until the saved choice is read, so the wrong theme never flashes
            val theme = root.theme.collectAsState(initial = null).value ?: return@setContent
            val dark = if (theme == "system") isSystemInDarkTheme() else theme == "dark"
            LaunchedEffect(dark) {
                val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(bars, bars)
            }
            StencillaTheme(dark) {
                val navController = rememberNavController()
                val currentEntry by navController.currentBackStackEntryAsState()
                val currentRoute = currentEntry?.destination?.route

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    // also the strip behind the clock, so it follows the page
                    containerColor = if (currentRoute == Routes.PLANNER) SColors.PlannerBg else SColors.BgPage,
                    bottomBar = {
                        if (currentRoute in BOTTOM_NAV_ROUTES) {
                            StencillaBottomBar(currentRoute, navController::openTab)
                        }
                    }
                ) { innerPadding ->
                    Box(Modifier.padding(innerPadding)) {
                        StencillaNavGraph(navController = navController)
                    }
                }
            }
        }
    }
}
