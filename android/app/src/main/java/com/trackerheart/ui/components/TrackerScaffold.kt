@file:OptIn(ExperimentalMaterial3Api::class)

package com.trackerheart.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.trackerheart.R
import com.trackerheart.ui.theme.BrandBlue
import com.trackerheart.ui.theme.BrandGold
import com.trackerheart.ui.theme.BrandGoldLight
import com.trackerheart.ui.theme.BrandGray
import com.trackerheart.ui.theme.BrandPurple
import com.trackerheart.ui.theme.BrandTeal
import com.trackerheart.ui.theme.BrandTealLight
import com.trackerheart.ui.theme.TrackerheartTheme
import kotlinx.coroutines.launch

/**
 * The frame around every screen, ported from web/src/components/Wrapper.tsx: a
 * top app bar with the "Trackerheart" title, an Up arrow when [onUp] is given,
 * and a blue rule under it; the screen's [subtitle] and content in a scrolling,
 * full-width column with 16dp of horizontal padding inside the system bar
 * insets; and links to the [FooterScreen]s at the end, leaving out
 * [footerScreen], the one being shown, when [onFooterClick] is given. Home,
 * while signed in, passes [onAccountClick] to start the footer with an
 * "Account" link.
 *
 * Status messages show through [snackbarHostState] (see [showStatus]).
 */
@Composable
fun TrackerScaffold(
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onUp: (() -> Unit)? = null,
    footerScreen: FooterScreen? = null,
    onFooterClick: ((FooterScreen) -> Unit)? = null,
    onAccountClick: (() -> Unit)? = null,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        modifier = modifier,
        containerColor = BrandPurple,
        contentColor = BrandGray,
        topBar = { TrackerTopAppBar(onUp) },
        snackbarHost = { StatusSnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                // Keeps the focused field above the keyboard.
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 16.dp, bottom = 32.dp),
        ) {
            if (subtitle != null) {
                // Teal only passes contrast as large text, so 24sp at least.
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = BrandTeal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { heading() },
                )
            }
            Column(Modifier.fillMaxWidth(), content = content)
            if (onFooterClick != null) {
                Spacer(Modifier.height(16.dp))
                Footer(footerScreen, onFooterClick, onAccountClick)
            }
        }
    }
}

/** The screens linked from the footer of every screen, in the order shown. */
enum class FooterScreen(@StringRes val title: Int) {
    License(R.string.license_and_credits),
    HowToPlay(R.string.how_to_play),
}

/**
 * The links to the footer screens except [current], separated by a pipe,
 * after an "Account" link when [onAccountClick] is given. They wrap onto more
 * lines at large font sizes, Account first.
 */
@Composable
private fun Footer(current: FooterScreen?, onClick: (FooterScreen) -> Unit, onAccountClick: (() -> Unit)?) {
    val links = buildList {
        if (onAccountClick != null) add(R.string.account to onAccountClick)
        FooterScreen.entries.filter { it != current }.forEach { add(it.title to { onClick(it) }) }
    }
    FlowRow(
        horizontalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        links.forEachIndexed { index, (title, onLinkClick) ->
            if (index > 0) {
                // TalkBack would read the pipe out as "vertical line".
                Text(
                    text = "|",
                    style = MaterialTheme.typography.labelLarge,
                    color = BrandTealLight,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
            TextButton(
                onClick = onLinkClick,
                colors = ButtonDefaults.textButtonColors(contentColor = BrandTealLight),
            ) {
                Text(stringResource(title), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun TrackerTopAppBar(onUp: (() -> Unit)?) {
    Column {
        CenterAlignedTopAppBar(
            title = {
                // Gold only passes contrast as large text, so 24sp at least.
                Text(
                    text = stringResource(R.string.app_title),
                    style = MaterialTheme.typography.headlineMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
            },
            navigationIcon = {
                if (onUp != null) {
                    IconButton(onClick = onUp) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.navigate_up),
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = BrandPurple,
                scrolledContainerColor = BrandPurple,
                titleContentColor = BrandGold,
                navigationIconContentColor = BrandTealLight,
            ),
        )
        // The web header's blue rule.
        HorizontalDivider(thickness = 3.dp, color = BrandBlue)
    }
}

@Preview(name = "Home", showSystemUi = true)
@Composable
private fun TrackerScaffoldHomePreview() {
    TrackerheartTheme {
        TrackerScaffold(
            subtitle = "An app to track GM & Player resources in Daggerheart",
            onFooterClick = {},
        ) {
            Text("As GM, Your Games:", style = MaterialTheme.typography.titleLarge, color = BrandGoldLight)
            Text("You do not have any Games.")
            TrackerButton("Add New Game", onClick = {}, variant = ButtonVariant.Tertiary, size = ButtonSize.Small)
        }
    }
}

/** In interactive mode, the buttons show each kind of status message. */
@Preview(name = "Pushed screen, with status messages", showSystemUi = true)
@Composable
private fun TrackerScaffoldPushedPreview() {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    TrackerheartTheme {
        TrackerScaffold(
            subtitle = "New Game",
            onUp = {},
            onFooterClick = {},
            snackbarHostState = snackbarHostState,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NameTextField("Game name", "The Sablewood", onValueChange = {})
                NameTextField("GM name", "", onValueChange = {})
                TrackerButton(
                    "Save",
                    onClick = { scope.launch { snackbarHostState.showStatus(StatusMessage.success("Game saved.")) } },
                    size = ButtonSize.Full,
                )
                TrackerButton(
                    "Fail",
                    onClick = {
                        scope.launch {
                            snackbarHostState.showStatus(StatusMessage.error("Error saving, please try again."))
                        }
                    },
                    variant = ButtonVariant.Destructive,
                    size = ButtonSize.Full,
                )
                TrackerButton(
                    "Copy",
                    onClick = { scope.launch { snackbarHostState.showStatus(StatusMessage.info("Invite Code copied.")) } },
                    variant = ButtonVariant.Tertiary,
                    size = ButtonSize.Small,
                )
            }
        }
    }
}

@Preview(name = "Tall content, License & Credits screen", showSystemUi = true)
@Composable
private fun TrackerScaffoldTallPreview() {
    TrackerheartTheme {
        TrackerScaffold(
            subtitle = "License & Credits",
            onUp = {},
            footerScreen = FooterScreen.License,
            onFooterClick = {},
        ) {
            repeat(30) { Text("Row ${it + 1}") }
        }
    }
}
