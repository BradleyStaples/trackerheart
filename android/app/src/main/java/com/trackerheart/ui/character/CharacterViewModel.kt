package com.trackerheart.ui.character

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
import com.trackerheart.TrackerHeartApplication
import com.trackerheart.data.FirebaseRepository
import com.trackerheart.data.Repository
import com.trackerheart.data.ServerTimeoutException
import com.trackerheart.data.ShareCode
import com.trackerheart.model.Character
import com.trackerheart.model.CharacterInput
import com.trackerheart.model.Game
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

/** Whether the Character has arrived, for an existing Character. A new Character is [Loaded]. */
enum class CharacterLoadState {
    Loading,
    Loaded,

    /** The Character doesn't exist or belongs to another user, as when it's
     *  opened from a Home list loaded before it was deleted. */
    NotFound,

    /** The Character was deleted while it was showing, perhaps on another
     *  device. */
    Deleted,

    /** The Character couldn't be loaded. */
    Failed,
}

/** The Game the Character plays in. */
sealed interface Membership {
    /** A new Character, or the Game hasn't arrived yet. */
    data object Unknown : Membership

    /** Not in a Game, so it can join one. */
    data object None : Membership

    data class Joined(val game: Game) : Membership
}

/**
 * What the New Character and Character screens show.
 *
 * @property draft the form's values, which reach Firestore only on Save.
 * @property savedInput what [draft] is compared with to find unsaved edits:
 *   the saved Character's values, or a new Character's defaults.
 * @property lostGame the Game the Character was last in, when it left without
 *   the player leaving: the GM removed it or deleted the Game. Shown above
 *   the Join a Game form until the next join.
 * @property inviteCode the Join a Game form's Invite Code, in any case and
 *   with or without spaces.
 */
data class CharacterUiState(
    val isNew: Boolean,
    val loadState: CharacterLoadState,
    val character: Character? = null,
    val draft: CharacterInput = NEW_CHARACTER_INPUT,
    val savedInput: CharacterInput = NEW_CHARACTER_INPUT,
    val membership: Membership = Membership.Unknown,
    val lostGame: Game? = null,
    val inviteCode: String = "",
    /** True once loading has taken long enough to suggest the device is offline. */
    val isSlowToLoad: Boolean = false,
    val isSaving: Boolean = false,
    /**
     * True while a new Character the server didn't confirm in time is still
     * queued, usually because the device is offline. Saving again would
     * create a second Character.
     */
    val isCreatePending: Boolean = false,
    val isDeleting: Boolean = false,
    val isJoining: Boolean = false,
    val isLeaving: Boolean = false,
) {
    /**
     * Whether leaving should ask "Discard changes?". Spaces around the names
     * don't count, since saving trims them off. Only a form that's showing can
     * have unsaved changes.
     */
    val hasUnsavedChanges: Boolean
        get() = loadState == CharacterLoadState.Loaded && draft.trimmed() != savedInput

    /**
     * The Character name and player name are required. A saved Character also
     * needs an edit, so an unchanged form never writes to Firestore.
     */
    val canSave: Boolean
        get() {
            val input = draft.trimmed()
            return loadState == CharacterLoadState.Loaded && !isSaving && !isCreatePending && !isDeleting &&
                input.name.isNotEmpty() && input.playerName.isNotEmpty() &&
                (isNew || input != savedInput)
        }

    /**
     * Joining needs a well-formed code: 6 letters or digits in any case, with
     * or without spaces, checked before reading Firestore. A well-formed code
     * that no Game uses is reported as "No Game found".
     */
    val canJoin: Boolean
        get() = !isNew && !isJoining && !isDeleting && ShareCode.normalize(inviteCode) != null
}

/** Something the screen does once: navigate, or show a status message. */
sealed interface CharacterEvent {
    /** A new Character was saved; open its Character screen in place of New Character. */
    data class Created(val characterId: String) : CharacterEvent

    /** The Character was deleted; go Home. */
    data object Deleted : CharacterEvent

    data class Status(@StringRes val text: Int, val tone: StatusMessage.Tone) : CharacterEvent
}

/**
 * The New Character and Character screens: the form, saving and deleting, and
 * the Game the Character plays in, with joining and leaving. Ported from
 * web/src/components/Character.tsx, JoinGame.tsx and LeaveGame.tsx, and
 * hooks/useCharacter.ts, useGameForCharacter.ts and useDraft.ts.
 *
 * The Character's ID comes from the route in [savedStateHandle], and is null
 * for New Character. The draft lives here, so it survives configuration
 * changes, and unsaved edits are kept in [savedStateHandle], so they survive
 * the app being stopped in the background and restored.
 */
class CharacterViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val repository: Repository,
) : ViewModel() {

    private val characterId: String? = savedStateHandle[ID_KEY]

    /** Unsaved edits from before the app was stopped, kept over the first
     *  snapshot of the Character rather than replaced by it. */
    private var restoredDraft: CharacterInput? = savedStateHandle[DRAFT_KEY]

    private val _uiState = MutableStateFlow(
        CharacterUiState(
            isNew = characterId == null,
            loadState = if (characterId == null) CharacterLoadState.Loaded else CharacterLoadState.Loading,
            draft = restoredDraft ?: NEW_CHARACTER_INPUT,
        ),
    )
    val uiState: StateFlow<CharacterUiState> = _uiState.asStateFlow()

    private val _events = Channel<CharacterEvent>(Channel.BUFFERED)

    /** Collected by the screen while it's showing; events wait until then. */
    val events: Flow<CharacterEvent> = _events.receiveAsFlow()

    init {
        if (savedStateHandle.get<Boolean>(SAVED_KEY) == true) {
            // Shown once, not again after the app is restored.
            savedStateHandle[SAVED_KEY] = false
            showStatus(R.string.character_saved, StatusMessage.Tone.Success)
        }
        if (characterId != null) {
            viewModelScope.launch { followCharacter(characterId) }
            viewModelScope.launch { followGame(characterId) }
            viewModelScope.launch { noteSlowLoad() }
        }
        viewModelScope.launch { saveUnsavedEdits() }
    }

    /** Keeps the unsaved edits, if any, in the SavedStateHandle. Waits while
     *  the Character loads, so restored edits aren't cleared before they show. */
    private suspend fun saveUnsavedEdits() {
        _uiState
            .map { state ->
                when {
                    state.loadState != CharacterLoadState.Loaded -> return@map restoredDraft
                    state.hasUnsavedChanges -> state.draft
                    else -> null
                }
            }
            .distinctUntilChanged()
            .collect { savedStateHandle[DRAFT_KEY] = it }
    }

    private suspend fun noteSlowLoad() {
        delay(FirebaseRepository.SERVER_TIMEOUT_MS)
        _uiState.update { it.copy(isSlowToLoad = it.loadState == CharacterLoadState.Loading) }
    }

    // Live updates

    private suspend fun followCharacter(characterId: String) {
        try {
            repository.ownedCharacterUpdates(characterId).collect { character ->
                if (character != null) {
                    receive(character)
                } else if (!_uiState.value.isDeleting) {
                    // While deleting, the Character disappears just before the
                    // screen goes Home; keep showing it until then.
                    _uiState.update {
                        val loadState = when (it.loadState) {
                            CharacterLoadState.Loading -> CharacterLoadState.NotFound
                            CharacterLoadState.Loaded -> CharacterLoadState.Deleted
                            else -> it.loadState
                        }
                        it.copy(loadState = loadState, character = null)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Already logged by the repository. Keep showing a Character that
            // has loaded; otherwise there's nothing to show.
            _uiState.update { if (it.character == null) it.copy(loadState = CharacterLoadState.Failed) else it }
        }
    }

    /**
     * As in useDraft: the draft follows the saved Character unless it has
     * unsaved edits of its own, so a live update never overwrites them.
     */
    private fun receive(character: Character) {
        val keepsDraft = restoredDraft != null
        restoredDraft = null
        _uiState.update {
            val saved = character.input
            it.copy(
                character = character,
                loadState = CharacterLoadState.Loaded,
                draft = if (!keepsDraft && it.draft.trimmed() == it.savedInput) saved else it.draft,
                savedInput = saved,
            )
        }
    }

    /** Follows the Character's Game as it joins and leaves, and as the GM saves Fear. */
    private suspend fun followGame(characterId: String) {
        try {
            repository.gameUpdatesForCharacter(characterId).collect { game ->
                _uiState.update {
                    // Deleting also removes the Character from its Game; keep
                    // showing the Game, not the Join form, until the screen
                    // goes Home.
                    if (game == null && it.isDeleting) return@update it
                    val membership = game?.let(Membership::Joined) ?: Membership.None
                    val oldMembership = it.membership
                    // Leaving also drops the Game, but the player asked for that.
                    val lostGame = if (oldMembership is Membership.Joined && game == null && !it.isLeaving) {
                        oldMembership.game
                    } else {
                        it.lostGame
                    }
                    it.copy(membership = membership, lostGame = lostGame)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Already logged by the repository; keep the last Game shown.
        }
    }

    // Edits

    fun updateName(name: String) = updateDraft { it.copy(name = name) }

    fun updatePlayerName(playerName: String) = updateDraft { it.copy(playerName = playerName) }

    fun updateHope(hope: Int) = updateDraft { it.copy(hope = hope) }

    fun updateHitPoints(hitPoints: Int, maxHitPoints: Int) =
        updateDraft { it.copy(hitPoints = hitPoints, maxHitPoints = maxHitPoints) }

    fun updateStress(stress: Int, maxStress: Int) =
        updateDraft { it.copy(stress = stress, maxStress = maxStress) }

    fun updateArmorSlots(armorSlots: Int, maxArmorSlots: Int) =
        updateDraft { it.copy(armorSlots = armorSlots, maxArmorSlots = maxArmorSlots) }

    fun updateInviteCode(inviteCode: String) {
        _uiState.update { it.copy(inviteCode = inviteCode) }
    }

    private fun updateDraft(change: (CharacterInput) -> CharacterInput) {
        _uiState.update { it.copy(draft = change(it.draft)) }
    }

    // Actions

    /**
     * Saves the draft with the names trimmed. A new Character then opens its
     * Character screen through [CharacterEvent.Created].
     *
     * If the server doesn't confirm a new Character in time, shows the error
     * but keeps waiting for the queued write, opening the Character once it
     * lands.
     */
    fun save() {
        val state = _uiState.value
        if (!state.canSave) return
        val submitted = state.draft
        val input = submitted.trimmed()

        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                if (characterId == null) {
                    val newCharacterId = repository.createCharacter(input)
                    // Stays "Saving..." until the Character screen replaces this one.
                    _events.send(CharacterEvent.Created(newCharacterId))
                    return@launch
                }
                repository.updateCharacter(characterId, input)
                _uiState.update {
                    it.copy(
                        // Show the trimmed names, unless the user kept editing
                        // while the save was in progress.
                        draft = if (it.draft == submitted) input else it.draft,
                        savedInput = input,
                        isSaving = false,
                    )
                }
                showStatus(R.string.character_saved, StatusMessage.Tone.Success)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ServerTimeoutException) {
                _uiState.update { it.copy(isSaving = false, isCreatePending = characterId == null) }
                showStatus(R.string.error_saving, StatusMessage.Tone.Error)
                if (characterId == null) awaitPendingCreate(e)
            } catch (_: Exception) {
                _uiState.update { it.copy(isSaving = false) }
                showStatus(R.string.error_saving, StatusMessage.Tone.Error)
            }
        }
    }

    /** Opens the new Character once its queued write lands, or reports that
     *  it failed. */
    private suspend fun awaitPendingCreate(timeout: ServerTimeoutException) {
        try {
            val newCharacterId = timeout.completion.await() as String
            _events.send(CharacterEvent.Created(newCharacterId))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _uiState.update { it.copy(isCreatePending = false) }
            showStatus(R.string.error_saving, StatusMessage.Tone.Error)
        }
    }

    /**
     * Deletes the Character and removes it from its Game, then goes Home
     * through [CharacterEvent.Deleted].
     */
    fun delete() {
        val state = _uiState.value
        if (characterId == null || state.isDeleting) return
        _uiState.update { it.copy(isDeleting = true) }
        viewModelScope.launch {
            try {
                repository.deleteCharacter(characterId)
                // Stays "Deleting..." until the screen goes Home.
                _events.send(CharacterEvent.Deleted)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(isDeleting = false) }
                showStatus(R.string.error_deleting, StatusMessage.Tone.Error)
            }
        }
    }

    /**
     * Joins the Game with the entered Invite Code. On success the screen
     * switches to the Game straight away, rather than waiting for the live
     * update that follows.
     */
    fun join() {
        val state = _uiState.value
        if (characterId == null || !state.canJoin) return
        _uiState.update { it.copy(isJoining = true) }
        viewModelScope.launch {
            try {
                val game = repository.joinGame(characterId, state.inviteCode)
                if (game == null) {
                    _uiState.update { it.copy(isJoining = false) }
                    showStatus(R.string.join_game_not_found, StatusMessage.Tone.Error)
                } else {
                    _uiState.update {
                        it.copy(
                            isJoining = false,
                            membership = Membership.Joined(game),
                            lostGame = null,
                            inviteCode = "",
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(isJoining = false) }
                showStatus(R.string.join_game_failed, StatusMessage.Tone.Error)
            }
        }
    }

    /** Leaves the Character's Game. The screen switches back to the Join a
     *  Game form straight away. */
    fun leave() {
        if (characterId == null || _uiState.value.isLeaving) return
        _uiState.update { it.copy(isLeaving = true) }
        viewModelScope.launch {
            try {
                repository.removeCharacterFromGame(characterId)
                _uiState.update { it.copy(isLeaving = false, membership = Membership.None) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(isLeaving = false) }
                showStatus(R.string.leave_game_failed, StatusMessage.Tone.Error)
            }
        }
    }

    private fun showStatus(@StringRes text: Int, tone: StatusMessage.Tone) {
        _events.trySend(CharacterEvent.Status(text, tone))
    }

    companion object {
        /** Route.Character's argument names, which Navigation stores in the SavedStateHandle. */
        internal const val ID_KEY = "id"
        internal const val SAVED_KEY = "saved"
        internal const val DRAFT_KEY = "draft"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as TrackerHeartApplication
                CharacterViewModel(createSavedStateHandle(), application.container.repository)
            }
        }
    }
}

/** A new Character starts with every resource and Max at 0, as on the web. */
private val NEW_CHARACTER_INPUT = CharacterInput(
    name = "",
    playerName = "",
    hope = 0,
    stress = 0,
    maxStress = 0,
    hitPoints = 0,
    maxHitPoints = 0,
    armorSlots = 0,
    maxArmorSlots = 0,
)

/** The values Save writes, with spaces trimmed from the names. */
internal fun CharacterInput.trimmed(): CharacterInput =
    copy(name = name.trim(), playerName = playerName.trim())
