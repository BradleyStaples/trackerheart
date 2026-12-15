package com.trackerheart.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trackerheart.R
import com.trackerheart.TrackerheartApplication
import com.trackerheart.data.SignInLauncher
import com.trackerheart.data.SignInProvider

/**
 * Shown on Home in place of the lists while signed out: the signed-out
 * message, "Sign in with Apple" and "Sign in with Google", and the Privacy
 * Policy link. Ported from web/src/components/SignIn.tsx.
 *
 * Both buttons are the same size, Apple first (see Sign-in in
 * docs/requirements.md). Each follows its provider's branding guidelines
 * rather than [TrackerButton]: Apple's white style (white fill, black logo and
 * text) for a dark background, and Google's light theme (white fill, #747775
 * border, #1f1f1f Roboto Medium text, the four-color G). Both use the system
 * font, which is Roboto, as Google's requires; Apple's has no font for
 * Android.
 */
@Composable
fun SignInPanel(
    onSignIn: (SignInProvider) -> Unit,
    modifier: Modifier = Modifier,
    /** False while a sign-in is in progress. */
    enabled: Boolean = true,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.sign_in_message), textAlign = TextAlign.Center)
        ProviderButton(
            label = stringResource(R.string.sign_in_with_apple),
            logo = R.drawable.ic_apple_logo,
            textStyle = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 16.sp),
            contentColor = Color.Black,
            border = null,
            enabled = enabled,
            onClick = { onSignIn(SignInProvider.APPLE) },
        )
        ProviderButton(
            label = stringResource(R.string.sign_in_with_google),
            logo = R.drawable.ic_google_logo,
            textStyle = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 14.sp),
            contentColor = Color(0xFF1F1F1F),
            border = BorderStroke(1.dp, Color(0xFF747775)),
            enabled = enabled,
            onClick = { onSignIn(SignInProvider.GOOGLE) },
        )
        PrivacyPolicyLink()
    }
}

/**
 * A full-width sign-in button with the provider's [logo] before its [label].
 * 48dp tall, Android's minimum touch target, which both providers allow. It
 * stays white while disabled, since neither provider has a disabled style.
 */
@Composable
private fun ProviderButton(
    label: String,
    @DrawableRes logo: Int,
    textStyle: TextStyle,
    contentColor: Color,
    border: BorderStroke?,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        // The web's rounded-md.
        shape = RoundedCornerShape(6.dp),
        border = border,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.White,
            contentColor = contentColor,
            disabledContainerColor = Color.White,
            disabledContentColor = contentColor,
        ),
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
    ) {
        // The logo is decorative: the label names the provider.
        Image(painter = painterResource(logo), contentDescription = null)
        Spacer(Modifier.width(10.dp))
        Text(label, style = textStyle, textAlign = TextAlign.Center)
    }
}

/**
 * A [SignInLauncher] for the screen's Activity, which Google's sheet and
 * Apple's Custom Tab open from, made by the [com.trackerheart.AppContainer].
 */
@Composable
fun rememberSignInLauncher(): SignInLauncher {
    val context = LocalContext.current
    return remember(context) {
        val activity = context.findActivity()
        (activity.application as TrackerheartApplication).container.signInLauncher(activity)
    }
}

private tailrec fun Context.findActivity(): Activity = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> error("No Activity for $this")
}

@Preview(widthDp = 360)
@Composable
private fun SignInPanelPreview() {
    PreviewSurface {
        SignInPanel(onSignIn = {})
    }
}
