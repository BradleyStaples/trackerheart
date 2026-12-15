package com.trackerheart.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.trackerheart.R
import com.trackerheart.ui.theme.BrandBlueDark

/**
 * Asks [message], such as "Leave The Sablewood?", with a confirm and a cancel
 * button. Ported from web/src/components/ConfirmDialog.tsx. TalkBack announces
 * the dialog with its text.
 *
 * Cancel, Back, and tapping outside the dialog all call [onDismiss]. Confirm
 * calls only [onConfirm], so the caller hides the dialog in both.
 */
@Composable
fun ConfirmDialog(
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmLabel: String = stringResource(R.string.confirm),
    cancelLabel: String = stringResource(R.string.cancel),
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = DestructiveText),
            ) {
                Text(confirmLabel, style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = BrandBlueDark),
            ) {
                Text(cancelLabel, style = MaterialTheme.typography.labelLarge)
            }
        },
        text = { Text(message, style = MaterialTheme.typography.bodyLarge) },
        // The web's white dialog with gray-500 text (4.83:1). The app's dark
        // color scheme would otherwise give it a dark gray surface.
        containerColor = Color.White,
        textContentColor = DialogText,
    )
}

/**
 * A [TrackerButton] that asks [message] in a [ConfirmDialog] before calling
 * [onConfirm]. Ported from web/src/components/ConfirmModal.tsx. Defaults to a
 * large destructive button, as on the web.
 */
@Composable
fun ConfirmButton(
    label: String,
    message: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Destructive,
    size: ButtonSize = ButtonSize.Large,
    enabled: Boolean = true,
    detail: String? = null,
    confirmLabel: String = stringResource(R.string.confirm),
    cancelLabel: String = stringResource(R.string.cancel),
) {
    var confirming by rememberSaveable { mutableStateOf(false) }

    TrackerButton(
        label = label,
        onClick = { confirming = true },
        modifier = modifier,
        variant = variant,
        size = size,
        enabled = enabled,
        detail = detail,
    )
    if (confirming) {
        ConfirmDialog(
            message = message,
            onConfirm = {
                confirming = false
                onConfirm()
            },
            onDismiss = { confirming = false },
            confirmLabel = confirmLabel,
            cancelLabel = cancelLabel,
        )
    }
}

// Tailwind's red-700 (6.42:1 on white) and gray-500 (4.84:1).
private val DestructiveText = Color(0xFFC10007)
private val DialogText = Color(0xFF6A7282)

@Preview(widthDp = 360, heightDp = 300)
@Composable
private fun ConfirmDialogPreview() {
    PreviewSurface {
        ConfirmDialog(
            message = "Are you sure you want to delete The Sablewood? This cannot be undone.",
            onConfirm = {},
            onDismiss = {},
        )
    }
}

@Preview(widthDp = 360)
@Composable
private fun ConfirmButtonPreview() {
    PreviewSurface {
        ConfirmButton(
            label = "Leave Game",
            message = "Leave The Sablewood?",
            onConfirm = {},
            variant = ButtonVariant.Tertiary,
            size = ButtonSize.Small,
        )
    }
}
