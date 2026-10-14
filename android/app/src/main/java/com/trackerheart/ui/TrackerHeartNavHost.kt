package com.trackerheart.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.trackerheart.R
import com.trackerheart.ui.character.CharacterScreen
import com.trackerheart.ui.game.GameScreen
import com.trackerheart.ui.home.HomeScreen

/**
 * The app's navigation graph, starting at Home. The system Back gesture pops
 * the back stack, and every screen but Home shows an Up arrow that does the
 * same.
 */
@Composable
fun TrackerHeartNavHost(navController: NavHostController = rememberNavController()) {
    val onUp: () -> Unit = { navController.navigateUp() }
    val onLicenseClick: () -> Unit = { navController.navigate(Route.License) }
    // Pops everything above Home, so Back can't return to a deleted Game or
    // Character.
    val onGoHome: () -> Unit = { navController.popBackStack(Route.Home, inclusive = false) }

    NavHost(navController = navController, startDestination = Route.Home) {
        composable<Route.Home> {
            HomeScreen(
                onGameClick = { navController.navigate(Route.Game(it)) },
                onCharacterClick = { navController.navigate(Route.Character(it)) },
                onAddGameClick = { navController.navigate(Route.NewGame) },
                onAddCharacterClick = { navController.navigate(Route.NewCharacter) },
                onLicenseClick = onLicenseClick,
            )
        }
        // New Game and Game share one screen; GameViewModel reads the Game's
        // ID, if any, from the route.
        composable<Route.NewGame> {
            GameScreen(
                onBack = onUp,
                onLicenseClick = onLicenseClick,
                // Back from the new Game goes where New Game was opened from,
                // not to an empty form.
                onCreated = { id ->
                    navController.navigate(Route.Game(id, saved = true)) {
                        popUpTo<Route.NewGame> { inclusive = true }
                    }
                },
                onGoHome = onGoHome,
            )
        }
        composable<Route.Game> {
            GameScreen(
                onBack = onUp,
                onLicenseClick = onLicenseClick,
                onCreated = {},
                onGoHome = onGoHome,
            )
        }
        // New Character and Character share one screen, as New Game and
        // Game do.
        composable<Route.NewCharacter> {
            CharacterScreen(
                onBack = onUp,
                onLicenseClick = onLicenseClick,
                onCreated = { id ->
                    navController.navigate(Route.Character(id, saved = true)) {
                        popUpTo<Route.NewCharacter> { inclusive = true }
                    }
                },
                onGoHome = onGoHome,
            )
        }
        composable<Route.Character> {
            CharacterScreen(
                onBack = onUp,
                onLicenseClick = onLicenseClick,
                onCreated = {},
                onGoHome = onGoHome,
            )
        }
        composable<Route.License> {
            // The License & Credits screen has no link to itself.
            PlaceholderScreen(stringResource(R.string.license_and_credits), onUp = onUp, onLicenseClick = null)
        }
    }
}
