package com.trackerheart.ui.game

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.trackerheart.R
import com.trackerheart.TrackerheartApplication
import com.trackerheart.data.FirebaseRepository
import com.trackerheart.data.Repository
import com.trackerheart.data.ServerTimeoutException
import com.trackerheart.model.Character
import com.trackerheart.model.Game
import com.trackerheart.model.GameInput
import com.trackerheart.ui.components.StatusMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Whether the Game has arrived, for an existing Game. A new Game is [Loaded]. */
enum class GameLoadState {
    Loading,
    Loaded,

    /** The Game doesn't exist or belongs to another user, as when it's
     *  opened from a Home list loaded before it was deleted. */
    NotFound,

    /** The Game was deleted while it was showing, perhaps on another device. */
    Deleted,

    /** The Game couldn't be loaded. */
    Failed,
}

/**
 * What the New Game and Game screens show.
 *
 * @property draft the form's values, which reach Firestore only on Save.
 * @property savedInput what [draft] is compared with to find unsaved edits:
 *   the saved Game's values, or a new Game's defaults.
 * @property characters the Characters in the Game; null until they first arrive.
 */
data class GameUiState(
    val isNew: Boolean,
    val loadState: GameLoadState,
    val game: Game? = null,
    val draft: GameInput = NEW_GAME_INPUT,
    val savedInput: GameInput = NEW_GAME_INPUT,
    val characters: List<Character>? = null,
    /** True once loading has taken long enough to suggest the device is offline. */
    val isSlowToLoad: Boolean = false,
    val isSaving: Boolean = false,
    /**
     * True while a new Game the server didn't confirm in time is still
     * queued, usually because the device is offline. Saving again would
     * create a second Game.
     */
    val isCreatePending: Boolean = false,
    val isDeleting: Boolean = false,
    /** Characters whose removal from the Game is in progress. */
    val removingCharacterIds: Set<String> = emptySet(),
) {
    /**
     * Whether leaving should ask "Discard changes?". Spaces around the names
     * don't count, since saving trims them off. Only a form that's showing can
     * have unsaved changes.
     */
    val hasUnsavedChanges: Boolean
        get() = loadState == GameLoadState.Loaded && draft.trimmed() != savedInput

    /**
     * The Game name and GM name are required. A saved Game also needs an edit,
     * so an unchanged form never writes to Firestore.
     */
    val canSave: Boolean
        get() {
            val input = draft.trimmed()
            return loadState == GameLoadState.Loaded && !isSaving && !isCreatePending && !isDeleting &&
                input.name.isNotEmpty() && input.gameMasterName.isNotEmpty() &&
                (isNew || input != savedInput)
        }
}

/** Something the screen does once: navigate, or show a status message. */
sealed interface GameEvent {
    /** A new Game was saved; open its Game screen in place of New Game. */
    data class Created(val gameId: String) : GameEvent

    /** The Game was deleted; go Home. */
    data object Deleted : GameEvent

    data class Status(@StringRes val text: Int, val tone: StatusMessage.Tone) : GameEvent
}

/**
 * The New Game and Game screens: the form, saving and deleting, and the
 * Characters in the Game. Ported from web/src/components/Game.tsx and
 * hooks/useGame.ts, useCharactersInGame.ts and useDraft.ts.
 *
 * The Game's ID comes from the route in [savedStateHandle], and is null for
 * New Game. The draft lives here, so it survives configuration changes, and
 * unsaved edits are kept in [savedStateHandle], so they survive the app being
 * stopped in the background and restored.
 */
class GameViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val repository: Repository,
) : ViewModel() {

    private val gameId: String? = savedStateHandle[ID_KEY]

    /** Unsaved edits from before the app was stopped, kept over the first
     *  snapshot of the Game rather than replaced by it. */
    private var restoredDraft: GameInput? = savedStateHandle[DRAFT_KEY]

    private val _uiState = MutableStateFlow(
        GameUiState(
            isNew = gameId == null,
            loadState = if (gameId == null) GameLoadState.Loaded else GameLoadState.Loading,
            draft = restoredDraft ?: NEW_GAME_INPUT,
        ),
    )
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private val _events = Channel<GameEvent>(Channel.BUFFERED)

    /** Collected by the screen while it's showing; events wait until then. */
    val events: Flow<GameEvent> = _events.receiveAsFlow()

    init {
        if (savedStateHandle.get<Boolean>(SAVED_KEY) == true) {
            // Shown once, not again after the app is restored.
            savedStateHandle[SAVED_KEY] = false
            showStatus(R.string.game_saved, StatusMessage.Tone.Success)
        }
        if (gameId != null) {
            viewModelScope.launch { followGame(gameId) }
            viewModelScope.launch { followCharacters(gameId) }
            viewModelScope.launch { noteSlowLoad() }
        }
        viewModelScope.launch { saveUnsavedEdits() }
    }

    /** Keeps the unsaved edits, if any, in the SavedStateHandle. Waits while
     *  the Game loads, so restored edits aren't cleared before they show. */
    private suspend fun saveUnsavedEdits() {
        _uiState
            .map { state ->
                when {
                    state.loadState != GameLoadState.Loaded -> return@map restoredDraft
                    state.hasUnsavedChanges -> state.draft
                    else -> null
                }
            }
            .distinctUntilChanged()
            .collect { savedStateHandle[DRAFT_KEY] = it }
    }

    private suspend fun noteSlowLoad() {
        delay(FirebaseRepository.SERVER_TIMEOUT_MS)
        _uiState.update { it.copy(isSlowToLoad = it.loadState == GameLoadState.Loading) }
    }

    // Live updates

    private suspend fun followGame(gameId: String) {
        try {
            repository.ownedGameUpdates(gameId).collect { game ->
                if (game != null) {
                    receive(game)
                } else if (!_uiState.value.isDeleting) {
                    // While deleting, the Game disappears just before the
                    // screen goes Home; keep showing it until then.
                    _uiState.update {
                        val loadState = when (it.loadState) {
                            GameLoadState.Loading -> GameLoadState.NotFound
                            GameLoadState.Loaded -> GameLoadState.Deleted
                            else -> it.loadState
                        }
                        it.copy(loadState = loadState, game = null)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Already logged by the repository. Keep showing a Game that has
            // loaded; otherwise there's nothing to show.
            _uiState.update { if (it.game == null) it.copy(loadState = GameLoadState.Failed) else it }
        }
    }

    /**
     * As in useDraft: the draft follows the saved Game unless it has unsaved
     * edits of its own, so a live update never overwrites them.
     */
    private fun receive(game: Game) {
        val keepsDraft = restoredDraft != null
        restoredDraft = null
        _uiState.update {
            val saved = game.input
            it.copy(
                game = game,
                loadState = GameLoadState.Loaded,
                draft = if (!keepsDraft && it.draft.trimmed() == it.savedInput) saved else it.draft,
                savedInput = saved,
            )
        }
    }

    private suspend fun followCharacters(gameId: String) {
        try {
            repository.charactersInGameUpdates(gameId).collect { characters ->
                _uiState.update { it.copy(characters = characters) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Already logged by the repository; keep the last list shown.
        }
    }

    // Edits

    fun updateName(name: String) = updateDraft { it.copy(name = name) }

    fun updateGameMasterName(gameMasterName: String) = updateDraft { it.copy(gameMasterName = gameMasterName) }

    fun updateFear(fear: Int) = updateDraft { it.copy(fear = fear) }

    private fun updateDraft(change: (GameInput) -> GameInput) {
        _uiState.update { it.copy(draft = change(it.draft)) }
    }

    // Actions

    /**
     * Saves the draft with the names trimmed. A new Game then opens its Game
     * screen through [GameEvent.Created].
     *
     * If the server doesn't confirm a new Game in time, shows the error but
     * keeps waiting for the queued write, opening the Game once it lands.
     */
    fun save() {
        val state = _uiState.value
        if (!state.canSave) return
        val submitted = state.draft
        val input = submitted.trimmed()

        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                if (gameId == null) {
                    val newGameId = repository.createGame(input)
                    // Stays "Saving..." until the Game screen replaces this one.
                    _events.send(GameEvent.Created(newGameId))
                    return@launch
                }
                repository.updateGame(gameId, input)
                _uiState.update {
                    it.copy(
                        // Show the trimmed names, unless the user kept editing
                        // while the save was in progress.
                        draft = if (it.draft == submitted) input else it.draft,
                        savedInput = input,
                        isSaving = false,
                    )
                }
                showStatus(R.string.game_saved, StatusMessage.Tone.Success)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ServerTimeoutException) {
                _uiState.update { it.copy(isSaving = false, isCreatePending = gameId == null) }
                showStatus(R.string.error_saving, StatusMessage.Tone.Error)
                if (gameId == null) awaitPendingCreate(e)
            } catch (_: Exception) {
                _uiState.update { it.copy(isSaving = false) }
                showStatus(R.string.error_saving, StatusMessage.Tone.Error)
            }
        }
    }

    /** Opens the new Game once its queued write lands, or reports that it
     *  failed. */
    private suspend fun awaitPendingCreate(timeout: ServerTimeoutException) {
        try {
            val newGameId = timeout.completion.await() as String
            _events.send(GameEvent.Created(newGameId))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _uiState.update { it.copy(isCreatePending = false) }
            showStatus(R.string.error_saving, StatusMessage.Tone.Error)
        }
    }

    /**
     * Deletes the Game, its Invite Code and its Characters' mappings, then goes
     * Home through [GameEvent.Deleted].
     */
    fun delete() {
        val state = _uiState.value
        if (gameId == null || state.isDeleting) return
        _uiState.update { it.copy(isDeleting = true) }
        viewModelScope.launch {
            try {
                repository.deleteGame(gameId)
                // Stays "Deleting..." until the screen goes Home.
                _events.send(GameEvent.Deleted)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(isDeleting = false) }
                showStatus(R.string.error_deleting, StatusMessage.Tone.Error)
            }
        }
    }

    /** Removes the Character from the Game. The live list drops it once the
     *  removal lands. */
    fun removeCharacter(characterId: String) {
        if (characterId in _uiState.value.removingCharacterIds) return
        _uiState.update { it.copy(removingCharacterIds = it.removingCharacterIds + characterId) }
        viewModelScope.launch {
            try {
                repository.removeCharacterFromGame(characterId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                showStatus(R.string.leave_game_failed, StatusMessage.Tone.Error)
            } finally {
                _uiState.update { it.copy(removingCharacterIds = it.removingCharacterIds - characterId) }
            }
        }
    }

    private fun showStatus(@StringRes text: Int, tone: StatusMessage.Tone) {
        _events.trySend(GameEvent.Status(text, tone))
    }

    companion object {
        /** Route.Game's argument names, which Navigation stores in the SavedStateHandle. */
        internal const val ID_KEY = "id"
        internal const val SAVED_KEY = "saved"
        internal const val DRAFT_KEY = "draft"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as TrackerheartApplication
                GameViewModel(createSavedStateHandle(), application.container.repository)
            }
        }
    }
}

/** A new Game starts at 0 Fear; the GM sets it once the table is ready. */
private val NEW_GAME_INPUT = GameInput(name = "", gameMasterName = "", fear = 0)

/** The values Save writes, with spaces trimmed from the names. */
internal fun GameInput.trimmed(): GameInput =
    copy(name = name.trim(), gameMasterName = gameMasterName.trim())
