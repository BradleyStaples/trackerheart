package com.trackerheart.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.trackerheart.data.AuthState
import com.trackerheart.ui.account.AccountScreen
import com.trackerheart.ui.character.CharacterScreen
import com.trackerheart.ui.components.FooterScreen
import com.trackerheart.ui.game.GameScreen
import com.trackerheart.ui.home.HomeScreen
import com.trackerheart.ui.howtoplay.HowToPlayScreen
import com.trackerheart.ui.license.LicenseScreen
import kotlinx.coroutines.flow.StateFlow

/**
 * The app's navigation graph, starting at Home. The system Back gesture pops
 * the back stack, and every screen but Home shows an Up arrow that does the
 * same.
 *
 * Every screen but Home, License & Credits and How To Play needs a signed-in
 * user, so when the user in [authState] changes, as on signing out, the back
 * stack pops to Home.
 */
@Composable
fun TrackerheartNavHost(
    authState: StateFlow<AuthState>,
    navController: NavHostController = rememberNavController(),
) {
    val onUp: () -> Unit = { navController.navigateUp() }
    val onFooterClick: (FooterScreen) -> Unit = { screen ->
        navController.navigate(
            when (screen) {
                FooterScreen.License -> Route.License
                FooterScreen.HowToPlay -> Route.HowToPlay
            },
        )
    }
    // Pops everything above Home, so Back can't return to a deleted Game or
    // Character.
    val onGoHome: () -> Unit = { navController.popBackStack(Route.Home, inclusive = false) }

    // Compared with the user the back stack was built for, which survives
    // the Activity being recreated, so restoring the same user's back stack
    // doesn't pop it.
    val uid = authState.collectAsStateWithLifecycle().value.let { (it as? AuthState.SignedIn)?.uid }
    var backStackUid by rememberSaveable { mutableStateOf(uid) }
    LaunchedEffect(uid) {
        if (uid != backStackUid) {
            backStackUid = uid
            onGoHome()
        }
    }

    NavHost(navController = navController, startDestination = Route.Home) {
        composable<Route.Home> {
            HomeScreen(
                onGameClick = { navController.navigate(Route.Game(it)) },
                onCharacterClick = { navController.navigate(Route.Character(it)) },
                onAddGameClick = { navController.navigate(Route.NewGame) },
                onAddCharacterClick = { navController.navigate(Route.NewCharacter) },
                onFooterClick = onFooterClick,
                onAccountClick = { navController.navigate(Route.Account) },
            )
        }
        // New Game and Game share one screen; GameViewModel reads the Game's
        // ID, if any, from the route.
        composable<Route.NewGame> {
            GameScreen(
                onBack = onUp,
                onFooterClick = onFooterClick,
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
                onFooterClick = onFooterClick,
                onCreated = {},
                onGoHome = onGoHome,
            )
        }
        // New Character and Character share one screen, as New Game and
        // Game do.
        composable<Route.NewCharacter> {
            CharacterScreen(
                onBack = onUp,
                onFooterClick = onFooterClick,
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
                onFooterClick = onFooterClick,
                onCreated = {},
                onGoHome = onGoHome,
            )
        }
        // Signing out or deleting the account changes the user, which pops
        // back to Home.
        composable<Route.Account> {
            AccountScreen(onUp = onUp, onFooterClick = onFooterClick)
        }
        composable<Route.License> {
            LicenseScreen(onUp = onUp, onFooterClick = onFooterClick)
        }
        composable<Route.HowToPlay> {
            HowToPlayScreen(onUp = onUp, onFooterClick = onFooterClick)
        }
    }
}
