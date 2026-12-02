package com.trackerheart.ui.components

import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import com.trackerheart.R
import com.trackerheart.ui.theme.BrandTealLight

/**
 * The web app's Privacy Policy page, which Google Play and Google's consent
 * screen link to too. The app has no screen of its own for it.
 */
const val PRIVACY_POLICY_URL = "https://trackerheart.com/privacy"

/** "Privacy Policy", opening the web page in the browser. Shown under the
 *  sign-in buttons and on the Account screen, as on the web and iOS. */
@Composable
fun PrivacyPolicyLink(modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    TextButton(
        onClick = { uriHandler.openUri(PRIVACY_POLICY_URL) },
        colors = ButtonDefaults.textButtonColors(contentColor = BrandTealLight),
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.privacy_policy),
            style = MaterialTheme.typography.labelLarge,
            textDecoration = TextDecoration.Underline,
        )
    }
}
