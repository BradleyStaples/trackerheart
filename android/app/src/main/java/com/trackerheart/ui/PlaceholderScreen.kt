package com.trackerheart.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.trackerheart.R
import com.trackerheart.ui.components.TrackerScaffold
import com.trackerheart.ui.theme.TrackerHeartTheme

/** Stands in for a screen that isn't built yet, so every route can be reached. */
@Composable
fun PlaceholderScreen(
    title: String,
    onUp: () -> Unit,
    onLicenseClick: (() -> Unit)?,
) {
    TrackerScaffold(subtitle = title, onUp = onUp, onLicenseClick = onLicenseClick) {
        Text(stringResource(R.string.placeholder_coming_soon))
    }
}

@Preview(showSystemUi = true)
@Composable
private fun PlaceholderScreenPreview() {
    TrackerHeartTheme {
        PlaceholderScreen("New Game", onUp = {}, onLicenseClick = {})
    }
}
