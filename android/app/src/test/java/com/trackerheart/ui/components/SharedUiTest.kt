package com.trackerheart.ui.components

import androidx.compose.material3.SnackbarDuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedUiTest {
    @Test
    fun limitLength_keepsShortText() {
        assertEquals("The Sablewood", limitLength("The Sablewood"))
        assertEquals("a".repeat(MAX_NAME_LENGTH), limitLength("a".repeat(MAX_NAME_LENGTH)))
    }

    @Test
    fun limitLength_cutsLongTextToTheLimit() {
        assertEquals("a".repeat(MAX_NAME_LENGTH), limitLength("a".repeat(MAX_NAME_LENGTH + 50)))
        assertEquals("abc", limitLength("abcdef", maxLength = 3))
    }

    @Test
    fun limitLength_doesNotSplitASurrogatePair() {
        // "😀" is two UTF-16 units; cutting at 3 would leave half of it.
        assertEquals("ab", limitLength("ab😀c", maxLength = 3))
        assertEquals("ab😀", limitLength("ab😀c", maxLength = 4))
    }

    @Test
    fun statusSnackbarVisuals_isShortAndDismissible() {
        val visuals = StatusSnackbarVisuals(StatusMessage.error("Error saving, please try again."))
        assertEquals("Error saving, please try again.", visuals.message)
        assertEquals(StatusMessage.Tone.Error, visuals.status.tone)
        assertEquals(SnackbarDuration.Short, visuals.duration)
        assertTrue(visuals.withDismissAction)
        assertNull(visuals.actionLabel)
    }
}
