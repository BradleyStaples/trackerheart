package com.trackerheart.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.trackerheart.TrackerheartApplication
import com.trackerheart.data.AuthException
import com.trackerheart.data.AuthState
import com.trackerheart.data.Repository
import com.trackerheart.data.SignIn
import com.trackerheart.data.SignInLauncher
import com.trackerheart.data.SignInProvider
import com.trackerheart.model.Character
import com.trackerheart.model.Game
import com.trackerheart.ui.components.StatusMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What Home shows. While signed out, the sign-in panel in place of the
 * lists; once signed in, each list is null until its first fetch finishes.
 */
data class HomeUiState(
    val isSignedIn: Boolean = false,
    /** True while a sign-in is in progress, so a second tap can't start
     *  another. */
    val isSigningIn: Boolean = false,
    val games: List<Game>? = null,
    val characters: List<Character>? = null,
)

/**
 * The current user's Games and Characters for Home, and signing in while
 * signed out. Ported from web/src/components/GameMaster.tsx, Player.tsx and
 * SignIn.tsx.
 */
class HomeViewModel(
    private val repository: Repository,
    private val signIn: SignIn,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState(isSignedIn = uid != null))
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _messages = Channel<StatusMessage>(Channel.BUFFERED)

    /** Sign-in failures, to show once each. A cancel shows nothing. */
    val messages: Flow<StatusMessage> = _messages.receiveAsFlow()

    private var loadJobs: List<Job> = emptyList()

    private val uid: String? get() = (signIn.authState.value as? AuthState.SignedIn)?.uid

    init {
        // Signing in with Apple happens on Home, so an Apple sign-in that
        // Android interrupted reports here.
        viewModelScope.launch {
            signIn.pendingAppleFailures.collect { e ->
                e.message?.let { _messages.send(StatusMessage.error(it)) }
            }
        }
        // The lists belong to one user, so a different user (or none) starts
        // them over. The first value is the user Home opened with, which
        // load() fetches for when Home starts.
        viewModelScope.launch {
            signIn.authState
                .map { (it as? AuthState.SignedIn)?.uid }
                .distinctUntilChanged()
                .drop(1)
                .collect { uid ->
                    loadJobs.forEach { it.cancel() }
                    _uiState.update { HomeUiState(isSignedIn = uid != null, isSigningIn = it.isSigningIn) }
                    // Signing in happens on Home, so it's showing.
                    if (uid != null) load()
                }
        }
    }

    /**
     * Fetches both lists, each updating as soon as its own fetch finishes.
     * A reload keeps the lists already shown until it finishes. As in the web
     * app's useDataStore, a failed fetch (already logged by the repository)
     * shows as an empty list. Does nothing while signed out.
     */
    fun load() {
        loadJobs.forEach { it.cancel() }
        if (uid == null) {
            loadJobs = emptyList()
            return
        }
        loadJobs = listOf(
            viewModelScope.launch {
                val games = fetchOrEmpty { repository.getGamesForCurrentUser() }
                _uiState.update { it.copy(games = games) }
            },
            viewModelScope.launch {
                val characters = fetchOrEmpty { repository.getCharactersForCurrentUser() }
                _uiState.update { it.copy(characters = characters) }
            },
        )
    }

    /**
     * Shows [provider]'s sign-in UI from [launcher]'s Activity, then signs in.
     * Home switches to the lists when the auth state changes.
     */
    fun signIn(provider: SignInProvider, launcher: SignInLauncher) {
        if (_uiState.value.isSigningIn) return
        _uiState.update { it.copy(isSigningIn = true) }
        viewModelScope.launch {
            try {
                signIn.signIn(provider, launcher)
            } catch (e: AuthException) {
                // A cancel has no message, so it shows nothing.
                e.message?.let { _messages.send(StatusMessage.error(it)) }
            } finally {
                _uiState.update { it.copy(isSigningIn = false) }
            }
        }
    }

    private suspend fun <T> fetchOrEmpty(fetch: suspend () -> List<T>): List<T> =
        try {
            fetch()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as TrackerheartApplication
                HomeViewModel(application.container.repository, application.container.signIn)
            }
        }
    }
}
