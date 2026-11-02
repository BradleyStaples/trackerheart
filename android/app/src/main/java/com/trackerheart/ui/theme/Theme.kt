@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.trackerheart.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsControllerCompat

// The app uses a fixed purple background in both light and dark system appearances,
// so one color scheme covers both. The same approach as the iOS asset catalog, which
// uses identical color values for light and dark variants.
private val TrackerheartColorScheme = darkColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = BrandBlueDark,
    onPrimaryContainer = Color.White,
    secondary = BrandTeal,
    onSecondary = BrandPurple,
    tertiary = BrandGold,
    onTertiary = BrandPurple,
    background = BrandPurple,
    onBackground = BrandGray,
    surface = BrandPurple,
    onSurface = BrandGray,
    // Input field backgrounds sit on a slightly lighter purple
    surfaceVariant = Color(0xFF7B57B8),
    // Input field text uses blue-dark per docs/requirements.md § "Visual design"
    onSurfaceVariant = BrandBlueDark,
    outline = BrandTeal,
    outlineVariant = BrandTeal.copy(alpha = 0.4f),
    error = Color(0xFFFF6B6B),
    onError = Color.White,
)

@Composable
fun TrackerheartTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            // Background is always dark purple, so status and navigation bar icons
            // must be light (white) in both light and dark system appearances.
            WindowInsetsControllerCompat(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = TrackerheartColorScheme,
        typography = Typography,
        content = content
    )
}
