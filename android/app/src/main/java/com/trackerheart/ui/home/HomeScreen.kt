package com.trackerheart.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trackerheart.R
import com.trackerheart.data.SignInProvider
import com.trackerheart.ui.components.ButtonSize
import com.trackerheart.ui.components.ButtonVariant
import com.trackerheart.ui.components.FooterScreen
import com.trackerheart.ui.components.SignInPanel
import com.trackerheart.ui.components.TrackerButton
import com.trackerheart.ui.components.TrackerScaffold
import com.trackerheart.ui.components.rememberSignInLauncher
import com.trackerheart.ui.components.showStatus
import com.trackerheart.ui.theme.BrandGoldLight
import com.trackerheart.ui.theme.BrandTeal
import com.trackerheart.ui.theme.TrackerheartTheme

/**
 * The start screen: the user's Games as GM and Characters as a player, or,
 * while signed out, the sign-in panel in their place. Ported from
 * web/src/pages/index.tsx and components/Tracker.tsx.
 */
@Composable
fun HomeScreen(
    onGameClick: (id: String) -> Unit,
    onCharacterClick: (id: String) -> Unit,
    onAddGameClick: () -> Unit,
    onAddCharacterClick: () -> Unit,
    onFooterClick: (FooterScreen) -> Unit,
    onAccountClick: () -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val signInLauncher = rememberSignInLauncher()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbarHostState.showStatus(it) }
    }

    // Home's back stack entry starts each time Home becomes visible, including
    // when the user comes back from another screen, so the lists pick up Games
    // and Characters created, renamed or deleted there.
    LifecycleStartEffect(viewModel) {
        viewModel.load()
        onStopOrDispose {}
    }

    HomeContent(
        isSignedIn = uiState.isSignedIn,
        isSigningIn = uiState.isSigningIn,
        games = uiState.games?.map { HomeItem(it.id, it.name) },
        characters = uiState.characters?.map { HomeItem(it.id, it.name) },
        onSignIn = { viewModel.signIn(it, signInLauncher) },
        onGameClick = onGameClick,
        onCharacterClick = onCharacterClick,
        onAddGameClick = onAddGameClick,
        onAddCharacterClick = onAddCharacterClick,
        onFooterClick = onFooterClick,
        onAccountClick = onAccountClick,
        snackbarHostState = snackbarHostState,
    )
}

/** A Game or Character in a Home list. */
private data class HomeItem(val id: String, val name: String)

/** Home's layout, separate from loading so it can be previewed without Firebase. */
@Composable
private fun HomeContent(
    isSignedIn: Boolean,
    isSigningIn: Boolean,
    games: List<HomeItem>?,
    characters: List<HomeItem>?,
    onSignIn: (SignInProvider) -> Unit,
    onGameClick: (id: String) -> Unit,
    onCharacterClick: (id: String) -> Unit,
    onAddGameClick: () -> Unit,
    onAddCharacterClick: () -> Unit,
    onFooterClick: (FooterScreen) -> Unit,
    onAccountClick: () -> Unit,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    TrackerScaffold(
        subtitle = stringResource(R.string.home_subtitle),
        onFooterClick = onFooterClick,
        // Only while signed in, since Account needs a signed-in user.
        onAccountClick = onAccountClick.takeIf { isSignedIn },
        snackbarHostState = snackbarHostState,
    ) {
        if (!isSignedIn) {
            SignInPanel(onSignIn = onSignIn, enabled = !isSigningIn, modifier = Modifier.padding(top = 16.dp))
            return@TrackerScaffold
        }
        HomeSection(
            heading = stringResource(R.string.home_games_heading),
            items = games,
            emptyText = stringResource(R.string.home_games_empty),
            addLabel = stringResource(R.string.add_new_game),
            onItemClick = onGameClick,
            onAddClick = onAddGameClick,
        )
        HorizontalDivider(
            thickness = 2.dp,
            color = BrandTeal,
            modifier = Modifier.padding(top = 40.dp, bottom = 32.dp),
        )
        HomeSection(
            heading = stringResource(R.string.home_characters_heading),
            items = characters,
            emptyText = stringResource(R.string.home_characters_empty),
            addLabel = stringResource(R.string.add_new_character),
            onItemClick = onCharacterClick,
            onAddClick = onAddCharacterClick,
        )
    }
}

/** A heading, its list of buttons (or loading or empty-state text), and an Add button. */
@Composable
private fun HomeSection(
    heading: String,
    /** Null while loading. */
    items: List<HomeItem>?,
    emptyText: String,
    addLabel: String,
    onItemClick: (id: String) -> Unit,
    onAddClick: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = heading,
            style = MaterialTheme.typography.titleLarge,
            color = BrandGoldLight,
            modifier = Modifier.semantics { heading() },
        )
        when {
            items == null -> Text(stringResource(R.string.loading))
            items.isEmpty() -> Text(emptyText)
            else -> items.forEach { item ->
                TrackerButton(
                    label = item.name,
                    onClick = { onItemClick(item.id) },
                    size = ButtonSize.Large,
                )
            }
        }
        TrackerButton(
            label = addLabel,
            onClick = onAddClick,
            variant = ButtonVariant.Tertiary,
            size = ButtonSize.Large,
        )
    }
}

@Composable
private fun HomeContentPreview(games: List<HomeItem>?, characters: List<HomeItem>?, isSignedIn: Boolean = true) {
    TrackerheartTheme {
        HomeContent(
            isSignedIn = isSignedIn,
            isSigningIn = false,
            games = games,
            characters = characters,
            onSignIn = {},
            onGameClick = {},
            onCharacterClick = {},
            onAddGameClick = {},
            onAddCharacterClick = {},
            onFooterClick = {},
            onAccountClick = {},
        )
    }
}

@Preview(name = "With Games and Characters", showSystemUi = true)
@Composable
private fun HomeWithItemsPreview() {
    HomeContentPreview(
        games = listOf(HomeItem("1", "The Sablewood"), HomeItem("2", "Witherwild")),
        characters = listOf(HomeItem("3", "Marlowe Fairwind")),
    )
}

@Preview(name = "Empty", showSystemUi = true)
@Composable
private fun HomeEmptyPreview() {
    HomeContentPreview(games = emptyList(), characters = emptyList())
}

@Preview(name = "Loading", showSystemUi = true)
@Composable
private fun HomeLoadingPreview() {
    HomeContentPreview(games = null, characters = null)
}

@Preview(name = "Signed out", showSystemUi = true)
@Composable
private fun HomeSignedOutPreview() {
    HomeContentPreview(games = null, characters = null, isSignedIn = false)
}
