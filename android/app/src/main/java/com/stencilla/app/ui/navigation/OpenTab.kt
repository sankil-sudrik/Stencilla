package com.stencilla.app.ui.navigation

import androidx.navigation.NavController

/** Opens a bottom-bar tab. Today is the root of the stack, so going there means closing what is on top of it. */
fun NavController.openTab(route: String) {
    if (route == Routes.TODAY) {
        // Not navigate() with restoreState: that puts the screens it just closed straight back.
        popBackStack(Routes.TODAY, inclusive = false, saveState = true)
        return
    }
    navigate(route) {
        popUpTo(Routes.TODAY) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
