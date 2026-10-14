package com.trackerheart.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.trackerheart.ui.theme.BrandPurple
import com.trackerheart.ui.theme.TrackerHeartTheme

/** The theme and purple background, for previews of a single component. */
@Composable
internal fun PreviewSurface(content: @Composable () -> Unit) {
    TrackerHeartTheme {
        Box(
            Modifier
                .background(BrandPurple)
                .padding(16.dp),
        ) {
            content()
        }
    }
}
