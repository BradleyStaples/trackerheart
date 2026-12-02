package com.trackerheart.ui

import androidx.annotation.StringRes
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trackerheart.InMemoryAuthRule
import com.trackerheart.MainActivity
import com.trackerheart.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Creating a Game or Character and finding it listed on Home, signed in.
 * Runs on the InMemoryRepository (see TrackerheartTestRunner), which starts
 * empty. The tests share it, since there's one application per test run, so
 * each test checks a different list.
 */
@RunWith(AndroidJUnit4::class)
class CreateAndListTest {

    @get:Rule(order = 0)
    val auth = InMemoryAuthRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun string(@StringRes id: Int, vararg args: Any) = compose.activity.getString(id, *args)

    private fun requiredField(@StringRes label: Int) =
        compose.onNodeWithContentDescription(string(R.string.field_required_label, string(label)))

    private fun click(@StringRes label: Int) = compose.onNodeWithText(string(label)).performScrollTo().performClick()

    /** Saves the form, waits for the saved screen to say so, then goes Back. */
    private fun saveAndGoBack(@StringRes savedMessage: Int) {
        click(R.string.save)
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText(string(savedMessage)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription(string(R.string.navigate_up)).performClick()
    }

    @Test
    fun aNewCharacterIsListedOnHome() {
        compose.onNodeWithText(string(R.string.home_characters_empty)).assertExists()
        click(R.string.add_new_character)

        requiredField(R.string.character_name).performTextInput("Marlowe Fairwind")
        requiredField(R.string.player_name).performTextInput("Sam")
        saveAndGoBack(R.string.character_saved)

        compose.onNodeWithText("Marlowe Fairwind").performScrollTo().assertExists()
        compose.onNodeWithText(string(R.string.home_characters_empty)).assertDoesNotExist()
    }

    @Test
    fun aNewGameIsListedOnHome() {
        compose.onNodeWithText(string(R.string.home_games_empty)).assertExists()
        click(R.string.add_new_game)

        requiredField(R.string.game_name).performTextInput("The Sablewood")
        requiredField(R.string.gm_name).performTextInput("Rowan")
        saveAndGoBack(R.string.game_saved)

        compose.onNodeWithText("The Sablewood").performScrollTo().assertExists()
        compose.onNodeWithText(string(R.string.home_games_empty)).assertDoesNotExist()
    }
}
