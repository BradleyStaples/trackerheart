@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.trackerheart.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.trackerheart.R

// TikTok Sans Variable — headings use SemiBold (weight 600)
private val TikTokSansFamily = FontFamily(
    Font(
        resId = R.font.tiktoksans_variable,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(600)
        )
    )
)

// Geist Variable — body text uses Regular (400), field labels use Bold (700)
private val GeistFamily = FontFamily(
    Font(
        resId = R.font.geist_variable,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(400)
        )
    ),
    Font(
        resId = R.font.geist_variable,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(700)
        )
    )
)

private fun heading(fontSize: TextUnit, lineHeight: TextUnit) =
    TextStyle(
        fontFamily = TikTokSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = fontSize,
        lineHeight = lineHeight,
        letterSpacing = 0.sp
    )

private fun body(
    fontSize: TextUnit,
    lineHeight: TextUnit,
    letterSpacing: TextUnit = 0.sp
) = TextStyle(
    fontFamily = GeistFamily,
    fontWeight = FontWeight.Normal,
    fontSize = fontSize,
    lineHeight = lineHeight,
    letterSpacing = letterSpacing
)

private fun label(
    fontSize: TextUnit,
    lineHeight: TextUnit,
    letterSpacing: TextUnit = 0.sp
) = TextStyle(
    fontFamily = GeistFamily,
    fontWeight = FontWeight.Bold,
    fontSize = fontSize,
    lineHeight = lineHeight,
    letterSpacing = letterSpacing
)

val Typography = Typography(
    displayLarge = heading(57.sp, 64.sp),
    displayMedium = heading(45.sp, 52.sp),
    displaySmall = heading(36.sp, 44.sp),
    headlineLarge = heading(32.sp, 40.sp),
    headlineMedium = heading(28.sp, 36.sp),
    headlineSmall = heading(24.sp, 32.sp),
    titleLarge = heading(22.sp, 28.sp),
    titleMedium = heading(16.sp, 24.sp),
    titleSmall = heading(14.sp, 20.sp),
    bodyLarge = body(16.sp, 24.sp, 0.5.sp),
    bodyMedium = body(14.sp, 20.sp, 0.25.sp),
    bodySmall = body(12.sp, 16.sp, 0.4.sp),
    labelLarge = label(14.sp, 20.sp, 0.1.sp),
    labelMedium = label(12.sp, 16.sp, 0.5.sp),
    labelSmall = label(11.sp, 16.sp, 0.5.sp)
)

/**
 * Links in text: teal-light and underlined, like the web app's links, and
 * gold-light while pressed, like their hover color. LinkAnnotation.Url opens the address in the
 * browser.
 */
val LinkStyles = TextLinkStyles(
    style = SpanStyle(color = BrandTealLight, textDecoration = TextDecoration.Underline),
    pressedStyle = SpanStyle(color = BrandGoldLight, textDecoration = TextDecoration.Underline),
)
