package com.stencilla.app.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.stencilla.app.RootViewModel
import com.stencilla.app.ui.auth.AuthScreen
import com.stencilla.app.ui.closet.AddItemScreen
import com.stencilla.app.ui.closet.ClosetScreen
import com.stencilla.app.ui.closet.ItemDetailScreen
import com.stencilla.app.ui.history.OutfitHistoryScreen
import com.stencilla.app.ui.outfit.OutfitScreen
import com.stencilla.app.ui.onboarding.ProfileSetupScreen
import com.stencilla.app.ui.planner.PlannerScreen
import com.stencilla.app.ui.profile.ProfileDetailScreen
import com.stencilla.app.ui.profile.ProfileScreen
import com.stencilla.app.ui.stylenotes.StyleNotesScreen
import com.stencilla.app.ui.today.TodayScreen
import com.stencilla.app.ui.verifier.OutfitVerifierScreen

@Composable
fun StencillaNavGraph(navController: NavHostController) {
    val rootVm: RootViewModel = hiltViewModel()
    val isLoggedIn by rootVm.isLoggedIn.collectAsState(initial = null)

    // Decided once, when the stored token has been read: changing the start destination
    // later would reset navigation in the middle of sign-in.
    val startDest = remember(isLoggedIn == null) { if (isLoggedIn == true) Routes.TODAY else Routes.AUTH }
    if (isLoggedIn == null) return

    NavHost(
        navController = navController, startDestination = startDest,
        enterTransition = { fadeIn(tween(220)) }, exitTransition = { fadeOut(tween(120)) },
    ) {

        composable(Routes.AUTH) {
            AuthScreen(
                onAuthSuccess = { isNewAccount ->
                    navController.navigate(if (isNewAccount) Routes.ONBOARDING else Routes.TODAY) {
                        popUpTo(Routes.AUTH) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.ONBOARDING) {
            ProfileSetupScreen(
                onComplete = {
                    navController.navigate(Routes.TODAY) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.TODAY) {
            TodayScreen(
                onNavigateToStyleNotes = { navController.navigate(Routes.STYLE_NOTES) },
                onNavigateToOutfit    = { navController.navigate(Routes.CREATE_OUTFIT) },
                onNavigateToHistory   = { navController.navigate(Routes.HISTORY) },
            )
        }

        composable(Routes.CREATE_OUTFIT) {
            OutfitScreen(
                onBack = { navController.popBackStack() },
                onOpenVerifier = { navController.navigate(Routes.VERIFIER) },
                onOpenHistory = { navController.navigate(Routes.HISTORY) },
            )
        }

        composable(Routes.HISTORY) {
            OutfitHistoryScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.CLOSET) {
            ClosetScreen(
                onAddItem = { navController.navigate(Routes.addItem()) },
                onOpenItem = { navController.navigate(Routes.item(it)) },
            )
        }

        composable(Routes.PLANNER) {
            PlannerScreen()
        }

        composable(Routes.PROFILE) {
            ProfileScreen(
                onOpenSection = { navController.navigate(Routes.profileDetail(it)) },
                onNavigateToCloset = { navController.openTab(Routes.CLOSET) },
            )
        }

        composable(
            Routes.PROFILE_DETAIL,
            arguments = listOf(androidx.navigation.navArgument("section") { type = androidx.navigation.NavType.StringType }),
        ) { entry ->
            ProfileDetailScreen(
                section = entry.arguments?.getString("section") ?: "edit",
                onBack = { navController.popBackStack() },
                onLoggedOut = {
                    navController.navigate(Routes.AUTH) { popUpTo(0) { inclusive = true } }
                },
            )
        }

        composable(
            Routes.ADD_ITEM, // its view model reads the id
            arguments = listOf(androidx.navigation.navArgument("itemId") { type = androidx.navigation.NavType.StringType; nullable = true }),
        ) {
            AddItemScreen(
                onBack = { navController.popBackStack() },
                onSaved = { id ->
                    navController.navigate(Routes.item(id)) { popUpTo(Routes.CLOSET) }   // an item page from before the new photo goes too
                },
            )
        }

        composable(Routes.ITEM) { // its view model reads the id
            ItemDetailScreen(onBack = { navController.popBackStack() }, onAddPhoto = { navController.navigate(Routes.addItem(it)) })
        }

        composable(Routes.VERIFIER) {
            OutfitVerifierScreen(
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.STYLE_NOTES) {
            StyleNotesScreen(
                onBack = { navController.popBackStack() },
            )
        }
    }
}
