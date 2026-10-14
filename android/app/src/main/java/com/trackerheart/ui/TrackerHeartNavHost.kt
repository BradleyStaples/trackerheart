package com.trackerheart.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.trackerheart.R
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
        composable<Route.NewGame> {
            PlaceholderScreen(stringResource(R.string.new_game), onUp = onUp, onLicenseClick = onLicenseClick)
        }
        composable<Route.Game> { entry ->
            val route = entry.toRoute<Route.Game>()
            PlaceholderScreen(
                stringResource(R.string.placeholder_game, route.id),
                onUp = onUp,
                onLicenseClick = onLicenseClick,
            )
        }
        composable<Route.NewCharacter> {
            PlaceholderScreen(stringResource(R.string.new_character), onUp = onUp, onLicenseClick = onLicenseClick)
        }
        composable<Route.Character> { entry ->
            val route = entry.toRoute<Route.Character>()
            PlaceholderScreen(
                stringResource(R.string.placeholder_character, route.id),
                onUp = onUp,
                onLicenseClick = onLicenseClick,
            )
        }
        composable<Route.License> {
            // The License & Credits screen has no link to itself.
            PlaceholderScreen(stringResource(R.string.license_and_credits), onUp = onUp, onLicenseClick = null)
        }
    }
}
