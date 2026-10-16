package com.trackerheart.ui.license

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.trackerheart.R
import com.trackerheart.ui.components.TrackerScaffold
import com.trackerheart.ui.theme.BrandGoldLight
import com.trackerheart.ui.theme.BrandTeal
import com.trackerheart.ui.theme.BrandTealLight
import com.trackerheart.ui.theme.TrackerHeartTheme

/**
 * The License & Credits screen: the Daggerheart banner and logo, the
 * Darrington Press Community Gaming License credit, and the MIT License for
 * the rest of the software. Ported from web/src/pages/license.tsx. It has no
 * License & Credits link of its own.
 */
@Composable
fun LicenseScreen(onUp: () -> Unit) {
    TrackerScaffold(subtitle = stringResource(R.string.license_and_credits), onUp = onUp) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Image(
                painter = painterResource(R.drawable.daggerheart_compatible_logo),
                contentDescription = stringResource(R.string.daggerheart_compatible_description),
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
            )
            // The logo's width on the web, widened as the font scale grows.
            val fontScale = LocalDensity.current.fontScale
            val logo = @Composable {
                Image(
                    painter = painterResource(R.drawable.daggerheart_logo_small),
                    contentDescription = stringResource(R.string.daggerheart_logo_description),
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.width(50.dp * fontScale.coerceAtLeast(1f)),
                )
            }
            val credits = @Composable {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(srdCredit(), color = BrandTealLight)
                    Text(moreInformation(), color = BrandTealLight)
                }
            }
            // Beside the credits as on the web, or above them at large font
            // sizes, where the column beside the logo gets too narrow to read.
            if (fontScale < LargeFontScale) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    logo()
                    credits()
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    logo()
                    credits()
                }
            }
            HorizontalDivider(
                thickness = 2.dp,
                color = BrandTeal,
                modifier = Modifier.padding(top = 24.dp),
            )
            Text(mitIntro())
            Text(stringResource(R.string.license_mit_copyright))
            Text(stringResource(R.string.license_mit_permission))
            Text(stringResource(R.string.license_mit_notice))
            Text(stringResource(R.string.license_mit_warranty))
        }
    }
}

/** The font scale from which the logo moves above the credits. */
private const val LargeFontScale = 1.5f

/**
 * Underlined, like the web page's links, and gold-light while pressed, like
 * its hover color. LinkAnnotation.Url opens the address in the browser.
 */
private val linkStyles = TextLinkStyles(
    style = SpanStyle(textDecoration = TextDecoration.Underline),
    pressedStyle = SpanStyle(color = BrandGoldLight, textDecoration = TextDecoration.Underline),
)

/** The SRD credit, with the license name linking to the license. */
@Composable
private fun srdCredit() = buildAnnotatedString {
    append(stringResource(R.string.license_srd_credit_prefix))
    append(' ')
    withLink(LinkAnnotation.Url(stringResource(R.string.license_srd_credit_url), linkStyles)) {
        append(stringResource(R.string.license_srd_credit_link))
    }
    append(stringResource(R.string.license_srd_credit_suffix))
}

@Composable
private fun moreInformation() = buildAnnotatedString {
    val url = stringResource(R.string.license_daggerheart_url)
    append(stringResource(R.string.license_more_information))
    append('\n')
    withLink(LinkAnnotation.Url(url, linkStyles)) { append(url) }
}

/** The MIT License intro, with "MIT License" in bold as on the web page. */
@Composable
private fun mitIntro() = buildAnnotatedString {
    append(stringResource(R.string.license_mit_intro_prefix))
    append(' ')
    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
        append(stringResource(R.string.license_mit_name))
    }
    append(stringResource(R.string.license_mit_intro_suffix))
}

@Preview(showSystemUi = true)
@Composable
private fun LicenseScreenPreview() {
    TrackerHeartTheme {
        LicenseScreen(onUp = {})
    }
}

@Preview(name = "Large font", showSystemUi = true, fontScale = 2f)
@Composable
private fun LicenseScreenLargeFontPreview() {
    TrackerHeartTheme {
        LicenseScreen(onUp = {})
    }
}
