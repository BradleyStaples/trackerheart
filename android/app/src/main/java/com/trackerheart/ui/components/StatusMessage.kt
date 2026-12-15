package com.trackerheart.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/**
 * A short-lived message such as "Game saved.", "Error saving, please try
 * again." or "Invite Code copied." Ported from web/src/components/Toast.tsx.
 */
data class StatusMessage(val text: String, val tone: Tone) {
    enum class Tone {
        /** For confirmations such as "Invite Code copied." */
        Info,

        /** For completed saves, such as "Game saved." */
        Success,

        /** For failures, such as "Error saving, please try again." */
        Error,
    }

    companion object {
        fun info(text: String) = StatusMessage(text, Tone.Info)
        fun success(text: String) = StatusMessage(text, Tone.Success)
        fun error(text: String) = StatusMessage(text, Tone.Error)
    }
}

/**
 * Carries a [StatusMessage]'s tone to [StatusSnackbarHost], which colors the
 * Snackbar by it. Every status message is short and can be dismissed early.
 */
class StatusSnackbarVisuals(val status: StatusMessage) : SnackbarVisuals {
    override val message: String get() = status.text
    override val actionLabel: String? get() = null
    override val withDismissAction: Boolean get() = true
    override val duration: SnackbarDuration get() = SnackbarDuration.Short
}

/**
 * Shows [status] as a Snackbar, replacing any message already showing, and
 * suspends until it hides. TalkBack announces it.
 */
suspend fun SnackbarHostState.showStatus(status: StatusMessage) {
    currentSnackbarData?.dismiss()
    showSnackbar(StatusSnackbarVisuals(status))
}

/**
 * The SnackbarHost for a screen's Scaffold, at Material's default position at
 * the bottom of the screen above the system bars.
 */
@Composable
fun StatusSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(hostState, modifier) { data -> StatusSnackbar(data) }
}

@Composable
private fun StatusSnackbar(data: SnackbarData) {
    val tone = (data.visuals as? StatusSnackbarVisuals)?.status?.tone ?: StatusMessage.Tone.Info
    Snackbar(
        snackbarData = data,
        containerColor = tone.containerColor,
        contentColor = tone.contentColor,
        dismissActionContentColor = tone.contentColor,
    )
}

// The web app's Tailwind 4 colors: blue-200 with blue-700 text (4.8:1) and
// Flowbite's white toast with gray-500 (4.84:1). Errors use red-200 with red-800
// (5.75:1) rather than the web's red-700, which is only 4.42:1.
private val StatusMessage.Tone.containerColor: Color
    get() = when (this) {
        StatusMessage.Tone.Info -> Color.White
        StatusMessage.Tone.Success -> Color(0xFFBEDBFF)
        StatusMessage.Tone.Error -> Color(0xFFFFC9C9)
    }

private val StatusMessage.Tone.contentColor: Color
    get() = when (this) {
        StatusMessage.Tone.Info -> Color(0xFF6A7282)
        StatusMessage.Tone.Success -> Color(0xFF1447E6)
        StatusMessage.Tone.Error -> Color(0xFF9F0712)
    }

/** A Snackbar that stays put, for previews. */
private class PreviewSnackbarData(status: StatusMessage) : SnackbarData {
    override val visuals = StatusSnackbarVisuals(status)
    override fun performAction() {}
    override fun dismiss() {}
}

@Preview(widthDp = 360)
@Composable
private fun StatusSnackbarPreview() {
    PreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                StatusMessage.success("Game saved."),
                StatusMessage.error("Error saving, please try again."),
                StatusMessage.info("Invite Code copied."),
            ).forEach { status ->
                Text(status.tone.name, color = Color.White, style = MaterialTheme.typography.labelMedium)
                StatusSnackbar(PreviewSnackbarData(status))
            }
        }
    }
}
