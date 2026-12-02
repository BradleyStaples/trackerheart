package com.trackerheart.ui

import androidx.annotation.StringRes
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trackerheart.InMemoryAuthRule
import com.trackerheart.MainActivity
import com.trackerheart.R
import com.trackerheart.data.InMemoryAuthProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Signing in from Home with each provider, starting signed out, then linking
 * the other provider and signing out from Account. The in-memory auth
 * provider signs in at once, without Google's sheet or Apple's Custom Tab.
 */
@RunWith(AndroidJUnit4::class)
class SignInFromHomeTest {

    @get:Rule(order = 0)
    val auth = InMemoryAuthRule(signedOut = true)

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun string(@StringRes id: Int) = compose.activity.getString(id)

    private fun text(@StringRes id: Int) = compose.onNodeWithText(string(id))

    private fun waitForText(text: String) = compose.waitUntil(timeoutMillis = 5_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    /** Home shows the sign-in panel in place of the lists, with no Account link. */
    private fun assertSignedOutHome() {
        text(R.string.sign_in_message).assertExists()
        text(R.string.privacy_policy).performScrollTo().assertExists()
        text(R.string.home_games_heading).assertDoesNotExist()
        text(R.string.home_characters_heading).assertDoesNotExist()
        text(R.string.account).assertDoesNotExist()
    }

    /** Signs in from Home, then opens Account from the footer. */
    private fun signInAndOpenAccount(@StringRes button: Int) {
        assertSignedOutHome()
        text(button).performScrollTo().performClick()

        waitForText(string(R.string.home_games_heading))
        text(R.string.home_characters_heading).performScrollTo().assertExists()
        text(R.string.sign_in_message).assertDoesNotExist()
        text(R.string.account).performScrollTo().performClick()
    }

    private fun signOut() {
        text(R.string.sign_out).performScrollTo().performClick()
        waitForText(string(R.string.sign_in_message))
        assertSignedOutHome()
    }

    @Test
    fun signsInWithApple_linksGoogle_andSignsOut() {
        signInAndOpenAccount(R.string.sign_in_with_apple)
        compose.onNodeWithText("Signed in with Apple as ${InMemoryAuthProvider.APPLE_EMAIL}").assertExists()

        compose.onNodeWithText("Link Google to Apple account").performScrollTo().performClick()
        waitForText("Google linked.")
        compose.onNodeWithText("Signed in with Apple and Google as ${InMemoryAuthProvider.APPLE_EMAIL}")
            .assertExists()
        compose.onNodeWithText("Link Google to Apple account").assertDoesNotExist()

        signOut()
    }

    @Test
    fun signsInWithGoogle_linksApple_andSignsOut() {
        signInAndOpenAccount(R.string.sign_in_with_google)
        compose.onNodeWithText("Signed in with Google as ${InMemoryAuthProvider.GOOGLE_EMAIL}").assertExists()

        compose.onNodeWithText("Link Apple to Google account").performScrollTo().performClick()
        waitForText("Apple linked.")
        compose.onNodeWithText("Signed in with Apple and Google as ${InMemoryAuthProvider.GOOGLE_EMAIL}")
            .assertExists()

        signOut()
    }
}
