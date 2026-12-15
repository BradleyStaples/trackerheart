package com.trackerheart.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.trackerheart.R
import com.trackerheart.ui.theme.BrandTealLight

// The pieces the Game and Character screens share: both edit a draft that's
// saved with a Save button, can be deleted, and ask before discarding edits.

/** A line of text across the screen, such as "Loading…". */
@Composable
fun CenteredText(text: String, modifier: Modifier = Modifier) {
    Text(text, textAlign = TextAlign.Center, modifier = modifier.fillMaxWidth())
}

/**
 * "Loading…", shown in place of the form until the Game or Character first
 * arrives, with a hint about the connection once [isSlow] is true. TalkBack
 * reads the hint when it appears.
 */
@Composable
fun LoadingMessage(isSlow: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        CenteredText(stringResource(R.string.loading))
        if (isSlow) {
            Text(
                text = stringResource(R.string.loading_slow),
                color = BrandTealLight,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

/** Shown when there's nothing to edit, such as "Game not found.", with a way Home. */
@Composable
fun UnavailableMessage(message: String, onGoHome: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        CenteredText(message)
        TrackerButton(
            label = stringResource(R.string.home),
            onClick = onGoHome,
            variant = ButtonVariant.Secondary,
            size = ButtonSize.Full,
        )
    }
}

/**
 * Delete and Save side by side and equally wide, or, when [deleteMessage] is
 * null (a new Game or Character), Save alone at the same width in the middle
 * (the web's four-column grid). Delete asks [deleteMessage] first.
 */
@Composable
fun SaveDeleteButtons(
    deleteMessage: String?,
    isSaving: Boolean,
    isDeleting: Boolean,
    canSave: Boolean,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val buttonWidth = (maxWidth - ActionSpacing) / 2
        Row(
            horizontalArrangement = Arrangement.spacedBy(ActionSpacing, Alignment.CenterHorizontally),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (deleteMessage != null) {
                ConfirmButton(
                    label = stringResource(if (isDeleting) R.string.deleting else R.string.delete),
                    message = deleteMessage,
                    onConfirm = onDelete,
                    size = ButtonSize.Full,
                    enabled = !isDeleting && !isSaving,
                    confirmLabel = stringResource(R.string.delete),
                    modifier = Modifier.width(buttonWidth),
                )
            }
            TrackerButton(
                label = stringResource(if (isSaving) R.string.saving else R.string.save),
                onClick = onSave,
                size = ButtonSize.Full,
                enabled = canSave,
                modifier = Modifier.width(buttonWidth),
            )
        }
    }
}

private val ActionSpacing = 16.dp

/**
 * Where the user was going when asked "Discard changes?": Back, or a footer
 * screen. An enum, so rememberSaveable can keep it.
 */
private enum class PendingExit(val footerScreen: FooterScreen?) {
    Back(null),
    License(FooterScreen.License),
    HowToPlay(FooterScreen.HowToPlay),
    ;

    companion object {
        fun to(screen: FooterScreen) = entries.first { it.footerScreen == screen }
    }
}

/**
 * Asks "Discard changes?", with Discard and Keep Editing, before leaving a
 * form with unsaved edits by Back, the Up arrow or a footer link. [content]
 * gets the guarded Up and footer actions to pass to the scaffold; the system
 * Back gesture is guarded here.
 */
@Composable
fun DiscardChangesGuard(
    hasUnsavedChanges: Boolean,
    onBack: () -> Unit,
    onFooterClick: (FooterScreen) -> Unit,
    content: @Composable (onUp: () -> Unit, onFooterClick: (FooterScreen) -> Unit) -> Unit,
) {
    var pendingExit by rememberSaveable { mutableStateOf<PendingExit?>(null) }

    fun go(exit: PendingExit) = exit.footerScreen?.let(onFooterClick) ?: onBack()

    fun leave(exit: PendingExit) {
        if (hasUnsavedChanges) pendingExit = exit else go(exit)
    }

    BackHandler(enabled = hasUnsavedChanges) { pendingExit = PendingExit.Back }

    content({ leave(PendingExit.Back) }, { leave(PendingExit.to(it)) })

    pendingExit?.let { exit ->
        ConfirmDialog(
            message = stringResource(R.string.discard_changes),
            onConfirm = {
                pendingExit = null
                go(exit)
            },
            onDismiss = { pendingExit = null },
            confirmLabel = stringResource(R.string.discard),
            cancelLabel = stringResource(R.string.keep_editing),
        )
    }
}

@Preview(widthDp = 360)
@Composable
private fun SaveDeleteButtonsPreview() {
    PreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SaveDeleteButtons(null, isSaving = false, isDeleting = false, canSave = true, onSave = {}, onDelete = {})
            SaveDeleteButtons("Delete?", isSaving = false, isDeleting = false, canSave = false, onSave = {}, onDelete = {})
            SaveDeleteButtons("Delete?", isSaving = true, isDeleting = false, canSave = false, onSave = {}, onDelete = {})
        }
    }
}
