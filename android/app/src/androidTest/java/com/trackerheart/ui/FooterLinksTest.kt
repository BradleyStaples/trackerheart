package com.trackerheart.ui

import androidx.annotation.StringRes
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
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
 * The License & Credits and How To Play links at the end of every screen, and
 * the Account link that starts Home's while signed in. Each footer leaves out
 * the link to the screen it's on.
 */
@RunWith(AndroidJUnit4::class)
class FooterLinksTest {

    @get:Rule(order = 0)
    val auth = InMemoryAuthRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun string(@StringRes id: Int) = compose.activity.getString(id)

    private fun link(@StringRes id: Int) = compose.onNodeWithText(string(id))

    @Test
    fun homeLinksToHowToPlay_whichLinksToLicenseButNotItself() {
        link(R.string.license_and_credits).performScrollTo().assertExists()
        link(R.string.how_to_play).performScrollTo().performClick()

        compose.onNodeWithText(string(R.string.how_to_play_getting_started)).performScrollTo().assertExists()
        compose.onNodeWithContentDescription(string(R.string.how_to_play_home_empty_description))
            .performScrollTo()
            .assertExists()
        // The subtitle is the only How To Play text left.
        link(R.string.how_to_play).assertExists()
        link(R.string.license_and_credits).performScrollTo().performClick()

        compose.onNodeWithText(string(R.string.license_mit_copyright)).performScrollTo().assertExists()
        link(R.string.how_to_play).performScrollTo().assertExists()
    }

    @Test
    fun homeLinksToAccount_whoseFooterHasNoAccountLink() {
        link(R.string.account).performScrollTo().performClick()

        compose.onNodeWithText("Signed in with Google as ${InMemoryAuthProvider.GOOGLE_EMAIL}").assertExists()
        link(R.string.privacy_policy).performScrollTo().assertExists()
        link(R.string.license_and_credits).performScrollTo().assertExists()
        link(R.string.account).assertExists() // the subtitle
        compose.onAllNodesWithText(string(R.string.account)).assertCountEquals(1)
    }

    @Test
    fun upFromHowToPlayReturnsHome() {
        link(R.string.how_to_play).performScrollTo().performClick()
        compose.onNodeWithContentDescription(string(R.string.navigate_up)).performClick()

        compose.onNodeWithText(string(R.string.home_subtitle)).assertExists()
    }
}
