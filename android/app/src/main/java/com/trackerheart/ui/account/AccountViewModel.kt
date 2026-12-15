package com.trackerheart.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.trackerheart.AppContainer
import com.trackerheart.TrackerheartApplication
import com.trackerheart.data.AuthException
import com.trackerheart.data.AuthState
import com.trackerheart.data.SignInLauncher
import com.trackerheart.data.SignInProvider
import com.trackerheart.ui.components.StatusMessage
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What's in progress on the Account screen, so the buttons can't start
 *  another. */
enum class AccountActivity { Linking, Deleting }

/** What the Account screen shows. */
data class AccountUiState(
    /** "Signed in with Apple and Google as rowan@example.com", or null while
     *  signed out, when the screen shows nothing until it goes Home. */
    val signedInText: String? = null,
    /** "Link Apple to Google account", or null once both are linked. */
    val linkLabel: String? = null,
    /** The provider [linkLabel] links. */
    val unlinkedProvider: SignInProvider? = null,
    val activity: AccountActivity? = null,
)

/**
 * How the user is signed in, linking the other provider, signing out and
 * deleting the account, for the Account screen. Ported from
 * web/src/pages/account.tsx and the iOS AccountViewModel.
 *
 * Signing out and deleting the account both end signed out, and the
 * navigation graph then returns Home.
 */
class AccountViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(uiStateOf(container.authState.value, activity = null))
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()

    private var activity: AccountActivity?
        get() = _uiState.value.activity
        set(value) = _uiState.update { it.copy(activity = value) }

    private val _messages = Channel<StatusMessage>(Channel.BUFFERED)

    /** Linking's and deleting's results, to show once each. A cancel shows
     *  nothing. */
    val messages: Flow<StatusMessage> = _messages.receiveAsFlow()

    init {
        // Linking a provider, signing out and deleting the account all
        // change the auth state.
        viewModelScope.launch {
            container.authState.collect { authState -> _uiState.update { uiStateOf(authState, it.activity) } }
        }
        // Linking Apple happens here, so a link that Android interrupted
        // reports here.
        viewModelScope.launch {
            container.signIn.pendingAppleFailures.collect { e ->
                e.message?.let { _messages.send(StatusMessage.error(it)) }
            }
        }
    }

    /** Shows [provider]'s sign-in UI from [launcher]'s Activity and links
     *  it, then shows "<provider> linked." */
    fun link(provider: SignInProvider, launcher: SignInLauncher) {
        if (activity != null) return
        activity = AccountActivity.Linking
        viewModelScope.launch {
            try {
                container.signIn.link(provider, launcher)
                _messages.send(StatusMessage.success("${provider.label} linked."))
            } catch (e: AuthException) {
                // A cancel has no message, so it shows nothing.
                e.message?.let { _messages.send(StatusMessage.error(it)) }
            } finally {
                activity = null
            }
        }
    }

    /** Signs out without asking. Not while the account is being deleted. */
    fun signOut() {
        if (activity == AccountActivity.Deleting) return
        viewModelScope.launch { container.signOut() }
    }

    /**
     * Signs in again from [launcher]'s Activity, then deletes the user's
     * Games, Characters and account (see [AppContainer.deleteAccount]).
     * Stays "Deleting…" once it succeeds, until the screen goes Home. If any
     * step fails, shows "Error deleting, please try again."; closing the
     * sign-in stops the delete and shows nothing.
     */
    fun deleteAccount(launcher: SignInLauncher) {
        if (activity != null) return
        activity = AccountActivity.Deleting
        viewModelScope.launch {
            try {
                container.deleteAccount(launcher)
            } catch (e: AuthException) {
                activity = null
                e.message?.let { _messages.send(StatusMessage.error(it)) }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as TrackerheartApplication
                AccountViewModel(application.container)
            }
        }

        private fun uiStateOf(authState: AuthState, activity: AccountActivity?): AccountUiState {
            val signedIn = authState as? AuthState.SignedIn ?: return AccountUiState(activity = activity)
            val unlinked = unlinkedProvider(signedIn.providers)
            return AccountUiState(
                signedInText = signedInText(signedIn.providers, signedIn.email),
                linkLabel = unlinked?.let(::linkLabel),
                unlinkedProvider = unlinked,
                activity = activity,
            )
        }

        /** "Signed in with Apple and Google as rowan@example.com", naming
         *  [providers] Apple first. */
        fun signedInText(providers: List<SignInProvider>, email: String?): String {
            val via = if (providers.isEmpty()) "" else " with ${providers.joinToString(" and ") { it.label }}"
            return "Signed in$via${email?.let { " as $it" } ?: ""}"
        }

        /** The provider not yet linked, or null once both are, or when
         *  neither is. */
        fun unlinkedProvider(providers: List<SignInProvider>): SignInProvider? =
            if (providers.isEmpty()) null else SignInProvider.entries.firstOrNull { it !in providers }

        /** "Link Apple to Google account": [provider], then the one already
         *  linked. */
        fun linkLabel(provider: SignInProvider): String = "Link ${provider.label} to ${provider.other.label} account"
    }
}
