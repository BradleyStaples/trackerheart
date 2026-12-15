package com.trackerheart.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trackerheart.R
import com.trackerheart.data.SignInProvider
import com.trackerheart.ui.components.ButtonSize
import com.trackerheart.ui.components.ButtonVariant
import com.trackerheart.ui.components.ConfirmButton
import com.trackerheart.ui.components.FooterScreen
import com.trackerheart.ui.components.PrivacyPolicyLink
import com.trackerheart.ui.components.TrackerButton
import com.trackerheart.ui.components.TrackerScaffold
import com.trackerheart.ui.components.rememberSignInLauncher
import com.trackerheart.ui.components.showStatus
import com.trackerheart.ui.theme.TrackerheartTheme

/**
 * The Account screen: how the user is signed in, a button to link the
 * provider not yet linked, Sign Out, Delete Account and the Privacy Policy
 * link. Ported from web/src/pages/account.tsx. It needs a signed-in user: the
 * navigation graph returns Home once the user signs out or deletes the
 * account.
 */
@Composable
fun AccountScreen(
    onUp: () -> Unit,
    onFooterClick: (FooterScreen) -> Unit,
    viewModel: AccountViewModel = viewModel(factory = AccountViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val signInLauncher = rememberSignInLauncher()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbarHostState.showStatus(it) }
    }

    AccountContent(
        uiState = uiState,
        onLink = { viewModel.link(it, signInLauncher) },
        onSignOut = viewModel::signOut,
        onDeleteAccount = { viewModel.deleteAccount(signInLauncher) },
        onUp = onUp,
        onFooterClick = onFooterClick,
        snackbarHostState = snackbarHostState,
    )
}

/** The Account screen's layout, separate from the ViewModel so it can be
 *  previewed without Firebase. */
@Composable
private fun AccountContent(
    uiState: AccountUiState,
    onLink: (SignInProvider) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onUp: () -> Unit,
    onFooterClick: (FooterScreen) -> Unit,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    TrackerScaffold(
        subtitle = stringResource(R.string.account),
        onUp = onUp,
        onFooterClick = onFooterClick,
        snackbarHostState = snackbarHostState,
    ) {
        val signedInText = uiState.signedInText ?: return@TrackerScaffold
        val isDeleting = uiState.activity == AccountActivity.Deleting
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(signedInText, textAlign = TextAlign.Center)
            if (uiState.linkLabel != null && uiState.unlinkedProvider != null) {
                TrackerButton(
                    label = uiState.linkLabel,
                    onClick = { onLink(uiState.unlinkedProvider) },
                    variant = ButtonVariant.Tertiary,
                    size = ButtonSize.Full,
                    enabled = uiState.activity == null,
                )
            }
            TrackerButton(
                label = stringResource(R.string.sign_out),
                onClick = onSignOut,
                variant = ButtonVariant.Tertiary,
                size = ButtonSize.Full,
                enabled = !isDeleting,
            )
            ConfirmButton(
                label = stringResource(if (isDeleting) R.string.deleting else R.string.delete_account),
                message = stringResource(R.string.delete_account_message),
                onConfirm = onDeleteAccount,
                size = ButtonSize.Full,
                enabled = uiState.activity == null,
                confirmLabel = stringResource(R.string.delete),
            )
            PrivacyPolicyLink()
        }
    }
}

@Composable
private fun AccountContentPreview(uiState: AccountUiState) {
    TrackerheartTheme {
        AccountContent(
            uiState = uiState,
            onLink = {},
            onSignOut = {},
            onDeleteAccount = {},
            onUp = {},
            onFooterClick = {},
        )
    }
}

@Preview(name = "Google", showSystemUi = true)
@Composable
private fun AccountGooglePreview() {
    AccountContentPreview(
        AccountUiState(
            signedInText = AccountViewModel.signedInText(listOf(SignInProvider.GOOGLE), "rowan@example.com"),
            linkLabel = AccountViewModel.linkLabel(SignInProvider.APPLE),
            unlinkedProvider = SignInProvider.APPLE,
        ),
    )
}

@Preview(name = "Both linked", showSystemUi = true)
@Composable
private fun AccountBothLinkedPreview() {
    AccountContentPreview(
        AccountUiState(
            signedInText = AccountViewModel.signedInText(
                listOf(SignInProvider.APPLE, SignInProvider.GOOGLE),
                "rowan@example.com",
            ),
        ),
    )
}

@Preview(name = "Deleting", showSystemUi = true)
@Composable
private fun AccountDeletingPreview() {
    AccountContentPreview(
        AccountUiState(
            signedInText = AccountViewModel.signedInText(listOf(SignInProvider.APPLE), "rowan@example.com"),
            linkLabel = AccountViewModel.linkLabel(SignInProvider.GOOGLE),
            unlinkedProvider = SignInProvider.GOOGLE,
            activity = AccountActivity.Deleting,
        ),
    )
}
