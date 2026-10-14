package com.trackerheart.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.trackerheart.TrackerHeartApplication
import com.trackerheart.data.Repository
import com.trackerheart.model.Character
import com.trackerheart.model.Game
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What Home shows. Each list is null until its first fetch finishes. */
data class HomeUiState(
    val games: List<Game>? = null,
    val characters: List<Character>? = null,
)

/**
 * The current user's Games and Characters for Home. Ported from
 * web/src/components/GameMaster.tsx and Player.tsx.
 */
class HomeViewModel(private val repository: Repository) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var loadJobs: List<Job> = emptyList()

    /**
     * Fetches both lists, each updating as soon as its own fetch finishes.
     * A reload keeps the lists already shown until it finishes. As in the web
     * app's useDataStore, a failed fetch (already logged by the repository)
     * shows as an empty list.
     */
    fun load() {
        loadJobs.forEach { it.cancel() }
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
                val application = this[APPLICATION_KEY] as TrackerHeartApplication
                HomeViewModel(application.container.repository)
            }
        }
    }
}
