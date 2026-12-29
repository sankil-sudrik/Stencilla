package com.stencilla.app

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.stencilla.app.ui.components.StencillaBottomBar
import com.stencilla.app.ui.components.StencillaSideBar
import com.stencilla.app.ui.designsystem.SColors
import com.stencilla.app.ui.navigation.Routes
import com.stencilla.app.ui.navigation.openTab
import com.stencilla.app.ui.navigation.StencillaNavGraph
import com.stencilla.app.ui.theme.StencillaTheme
import dagger.hilt.android.AndroidEntryPoint

/** All text is shown this much larger than the sizes in the code, on top of the phone's own text size (together at most double). */
private const val TEXT_SCALE = 1.25f

private val BOTTOM_NAV_ROUTES = setOf(Routes.TODAY, Routes.CLOSET, Routes.PLANNER, Routes.PROFILE)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val root: RootViewModel by viewModels()

    /** Set here and not in the theme, because dialogs and menus take their text size from the activity. */
    override fun attachBaseContext(base: Context) {
        val chosen = base.resources.configuration.fontScale
        val larger = Configuration().apply { fontScale = maxOf(chosen, minOf(chosen * TEXT_SCALE, 2f)) }
        super.attachBaseContext(base.createConfigurationContext(larger))
    }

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
                val onTab = currentRoute in BOTTOM_NAV_ROUTES
                val wide = LocalConfiguration.current.screenWidthDp >= 600   // a tablet or a phone on its side

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    // also the strip behind the clock, so it follows the page
                    containerColor = if (currentRoute == Routes.PLANNER) SColors.PlannerBg else SColors.BgPage,
                    bottomBar = {
                        if (onTab && !wide) {
                            StencillaBottomBar(currentRoute, navController::openTab)
                        }
                    }
                ) { innerPadding ->
                    Row(Modifier.fillMaxSize()) {
                        if (onTab && wide) StencillaSideBar(currentRoute, navController::openTab)
                        // On a wide screen the page stays a readable column in the middle.
                        Box(Modifier.weight(1f).fillMaxHeight().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
                            Box(Modifier.widthIn(max = if (onTab) 840.dp else 640.dp)) { StencillaNavGraph(navController = navController) }
                        }
                    }
                }
            }
        }
    }
}
