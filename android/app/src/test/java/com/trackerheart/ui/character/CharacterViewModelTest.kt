package com.trackerheart.ui.character

import androidx.lifecycle.SavedStateHandle
import com.trackerheart.R
import com.trackerheart.data.Repository
import com.trackerheart.data.ServerTimeoutException
import com.trackerheart.model.Character
import com.trackerheart.model.CharacterInput
import com.trackerheart.model.Game
import com.trackerheart.model.GameInput
import com.trackerheart.ui.components.StatusMessage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CharacterViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun test(block: suspend TestScope.() -> Unit) = runTest(dispatcher) { block() }

    private fun viewModel(repository: Repository, characterId: String? = null, saved: Boolean = false) =
        CharacterViewModel(
            SavedStateHandle(
                buildMap {
                    if (characterId != null) put(CharacterViewModel.ID_KEY, characterId)
                    if (saved) put(CharacterViewModel.SAVED_KEY, true)
                },
            ),
            repository,
        )

    /** A view model showing the saved Character [c1], not in a Game. */
    private suspend fun TestScope.loaded(repository: FakeRepository): CharacterViewModel {
        val viewModel = viewModel(repository, characterId = "c1")
        repository.character.emit(character())
        repository.game.emit(null)
        advanceUntilIdle()
        return viewModel
    }

    @Test
    fun newCharacterStartsAtZeroAndNeedsBothNames() = test {
        val viewModel = viewModel(FakeRepository())
        val state = viewModel.uiState.value
        assertEquals(CharacterInput("", "", 0, 0, 0, 0, 0, 0, 0), state.draft)
        assertEquals(Membership.Unknown, state.membership)
        assertFalse(state.canSave)
        assertFalse(state.canJoin)

        viewModel.updateName("Marlowe")
        viewModel.updatePlayerName("  ")
        assertFalse(viewModel.uiState.value.canSave)

        viewModel.updatePlayerName("Sam")
        assertTrue(viewModel.uiState.value.canSave)
    }

    @Test
    fun savingANewCharacterTrimsTheNamesAndOpensIt() = test {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        viewModel.updateName(" Marlowe ")
        viewModel.updatePlayerName("Sam")
        viewModel.updateHitPoints(2, 6)

        viewModel.save()
        assertTrue(viewModel.uiState.value.isSaving)
        advanceUntilIdle()

        assertEquals(CharacterInput("Marlowe", "Sam", 0, 0, 0, 2, 6, 0, 0), repository.created)
        assertEquals(CharacterEvent.Created("new-id"), viewModel.events.first())
    }

    @Test
    fun saveIsDisabledUntilTheTrimmedFormDiffers() = test {
        val viewModel = loaded(FakeRepository())
        assertEquals(CharacterLoadState.Loaded, viewModel.uiState.value.loadState)
        assertFalse(viewModel.uiState.value.canSave)

        viewModel.updateName("Marlowe  ")
        assertFalse(viewModel.uiState.value.canSave)
        assertFalse(viewModel.uiState.value.hasUnsavedChanges)

        viewModel.updateStress(2, 6)
        assertTrue(viewModel.uiState.value.canSave)
        assertTrue(viewModel.uiState.value.hasUnsavedChanges)
    }

    @Test
    fun savingACharacterShowsCharacterSaved() = test {
        val repository = FakeRepository()
        val viewModel = loaded(repository)

        viewModel.updateHope(5)
        viewModel.updateArmorSlots(1, 2)
        viewModel.save()
        advanceUntilIdle()

        assertEquals("c1" to character().input.copy(hope = 5, armorSlots = 1, maxArmorSlots = 2), repository.updated)
        assertFalse(viewModel.uiState.value.canSave)
        assertEquals(
            CharacterEvent.Status(R.string.character_saved, StatusMessage.Tone.Success),
            viewModel.events.first(),
        )
    }

    @Test
    fun aFailedSaveKeepsTheEdits() = test {
        val viewModel = loaded(FakeRepository(failWrites = true))

        viewModel.updateHope(6)
        viewModel.save()
        advanceUntilIdle()

        assertEquals(6, viewModel.uiState.value.draft.hope)
        assertTrue(viewModel.uiState.value.canSave)
        assertEquals(CharacterEvent.Status(R.string.error_saving, StatusMessage.Tone.Error), viewModel.events.first())
    }

    @Test
    fun theDraftFollowsTheSavedCharacterUnlessItHasEdits() = test {
        val repository = FakeRepository()
        val viewModel = loaded(repository)

        repository.character.emit(character(hope = 3))
        advanceUntilIdle()
        assertEquals(3, viewModel.uiState.value.draft.hope)

        viewModel.updateName("Ash")
        repository.character.emit(character(hope = 1))
        advanceUntilIdle()
        assertEquals("Ash", viewModel.uiState.value.draft.name)
        assertEquals(3, viewModel.uiState.value.draft.hope)
        assertEquals(1, viewModel.uiState.value.savedInput.hope)
    }

    @Test
    fun showsCharacterSavedAfterANewCharacterOpens() = test {
        val viewModel = viewModel(FakeRepository(), characterId = "c1", saved = true)
        assertEquals(
            CharacterEvent.Status(R.string.character_saved, StatusMessage.Tone.Success),
            viewModel.events.first(),
        )
    }

    @Test
    fun aMissingCharacterIsNotFound() = test {
        val repository = FakeRepository()
        val viewModel = viewModel(repository, characterId = "c1")
        repository.character.emit(null)
        advanceUntilIdle()
        assertEquals(CharacterLoadState.NotFound, viewModel.uiState.value.loadState)
        assertFalse(viewModel.uiState.value.hasUnsavedChanges)
    }

    @Test
    fun deletingGoesHomeAndKeepsShowingTheCharacterAndGame() = test {
        val repository = FakeRepository()
        val viewModel = loaded(repository)
        repository.game.emit(game())
        advanceUntilIdle()

        viewModel.delete()
        repository.character.emit(null)
        repository.game.emit(null)
        advanceUntilIdle()

        assertEquals("c1", repository.deleted)
        assertEquals(CharacterLoadState.Loaded, viewModel.uiState.value.loadState)
        assertEquals(Membership.Joined(game()), viewModel.uiState.value.membership)
        assertEquals(CharacterEvent.Deleted, viewModel.events.first())
    }

    @Test
    fun theGameUpdatesLive() = test {
        val repository = FakeRepository()
        val viewModel = loaded(repository)
        assertEquals(Membership.None, viewModel.uiState.value.membership)

        repository.game.emit(game(fear = 4))
        advanceUntilIdle()
        assertEquals(Membership.Joined(game(fear = 4)), viewModel.uiState.value.membership)
    }

    @Test
    fun joinIsEnabledOnlyForAWellFormedCode() = test {
        val viewModel = loaded(FakeRepository())

        viewModel.updateInviteCode("abc12")
        assertFalse(viewModel.uiState.value.canJoin)
        viewModel.updateInviteCode("ABC12!")
        assertFalse(viewModel.uiState.value.canJoin)
        viewModel.updateInviteCode(" a b c 1 2 3 ")
        assertTrue(viewModel.uiState.value.canJoin)
    }

    @Test
    fun joiningSwitchesToTheGameAtOnce() = test {
        val repository = FakeRepository(joinResult = game())
        val viewModel = loaded(repository)

        viewModel.updateInviteCode("abc 123")
        viewModel.join()
        assertTrue(viewModel.uiState.value.isJoining)
        assertFalse(viewModel.uiState.value.canJoin)
        advanceUntilIdle()

        assertEquals("c1" to "abc 123", repository.joined)
        val state = viewModel.uiState.value
        assertEquals(Membership.Joined(game()), state.membership)
        assertEquals("", state.inviteCode)
        assertFalse(state.isJoining)
    }

    @Test
    fun joiningAnUnusedCodeSaysNoGameFound() = test {
        val viewModel = loaded(FakeRepository(joinResult = null))

        viewModel.updateInviteCode("ZZZ999")
        viewModel.join()
        advanceUntilIdle()

        assertEquals(Membership.None, viewModel.uiState.value.membership)
        assertEquals("ZZZ999", viewModel.uiState.value.inviteCode)
        assertEquals(
            CharacterEvent.Status(R.string.join_game_not_found, StatusMessage.Tone.Error),
            viewModel.events.first(),
        )
    }

    @Test
    fun aFailedJoinSaysTryAgain() = test {
        val viewModel = loaded(FakeRepository(failWrites = true))

        viewModel.updateInviteCode("ABC123")
        viewModel.join()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.canJoin)
        assertEquals(
            CharacterEvent.Status(R.string.join_game_failed, StatusMessage.Tone.Error),
            viewModel.events.first(),
        )
    }

    @Test
    fun leavingSwitchesToTheJoinForm() = test {
        val repository = FakeRepository()
        val viewModel = loaded(repository)
        repository.game.emit(game())
        advanceUntilIdle()

        viewModel.leave()
        assertTrue(viewModel.uiState.value.isLeaving)
        advanceUntilIdle()

        assertEquals("c1", repository.removed)
        assertEquals(Membership.None, viewModel.uiState.value.membership)
        assertFalse(viewModel.uiState.value.isLeaving)
    }

    @Test
    fun aFailedLeaveKeepsTheGame() = test {
        val repository = FakeRepository(failWrites = true)
        val viewModel = loaded(repository)
        repository.game.emit(game())
        advanceUntilIdle()

        viewModel.leave()
        advanceUntilIdle()

        assertNull(repository.removed)
        assertEquals(Membership.Joined(game()), viewModel.uiState.value.membership)
        assertEquals(
            CharacterEvent.Status(R.string.leave_game_failed, StatusMessage.Tone.Error),
            viewModel.events.first(),
        )
    }

    @Test
    fun aCharacterDeletedWhileShowingSaysSo() = test {
        val repository = FakeRepository()
        val viewModel = loaded(repository)

        repository.character.emit(null)
        advanceUntilIdle()

        assertEquals(CharacterLoadState.Deleted, viewModel.uiState.value.loadState)
        assertFalse(viewModel.uiState.value.hasUnsavedChanges)
    }

    @Test
    fun aCharacterOpenedAfterBeingDeletedIsNotFound() = test {
        val repository = FakeRepository()
        val viewModel = viewModel(repository, characterId = "c1")
        repository.character.emit(null)
        advanceUntilIdle()
        assertEquals(CharacterLoadState.NotFound, viewModel.uiState.value.loadState)
    }

    @Test
    fun beingRemovedFromAGameNamesTheGameAboveTheJoinForm() = test {
        val repository = FakeRepository()
        val viewModel = loaded(repository)
        repository.game.emit(game())
        advanceUntilIdle()

        // The GM removes the Character, or deletes the Game.
        repository.game.emit(null)
        advanceUntilIdle()

        assertEquals(Membership.None, viewModel.uiState.value.membership)
        assertEquals(game(), viewModel.uiState.value.lostGame)
    }

    @Test
    fun leavingAGameDoesNotSayItWasLost() = test {
        val repository = FakeRepository()
        val viewModel = loaded(repository)
        repository.game.emit(game())
        advanceUntilIdle()

        viewModel.leave()
        repository.game.emit(null)
        advanceUntilIdle()

        assertEquals(Membership.None, viewModel.uiState.value.membership)
        assertNull(viewModel.uiState.value.lostGame)
    }

    @Test
    fun aNewCharacterTheServerIsSlowToConfirmOpensOnceItLands() = test {
        val pending = CompletableDeferred<String>()
        val viewModel = viewModel(FakeRepository(pendingCreate = pending))
        viewModel.updateName("Marlowe")
        viewModel.updatePlayerName("Sam")

        viewModel.save()
        advanceUntilIdle()
        assertEquals(
            CharacterEvent.Status(R.string.error_saving, StatusMessage.Tone.Error),
            viewModel.events.first(),
        )
        assertFalse(viewModel.uiState.value.canSave)

        pending.complete("late-id")
        advanceUntilIdle()
        assertEquals(CharacterEvent.Created("late-id"), viewModel.events.first())
    }

    @Test
    fun unsavedEditsSurviveTheAppBeingStopped() = test {
        val draft = character(hope = 5).input
        val handle = SavedStateHandle(mapOf(CharacterViewModel.ID_KEY to "c1", CharacterViewModel.DRAFT_KEY to draft))
        val repository = FakeRepository()
        val viewModel = CharacterViewModel(handle, repository)
        repository.character.emit(character())
        advanceUntilIdle()

        assertEquals(draft, viewModel.uiState.value.draft)
        assertTrue(viewModel.uiState.value.hasUnsavedChanges)

        // Undoing the edit leaves nothing to restore.
        viewModel.updateHope(2)
        advanceUntilIdle()
        assertNull(handle[CharacterViewModel.DRAFT_KEY])
    }

    private fun character(hope: Int = 2) = Character(
        id = "c1", name = "Marlowe", playerName = "Sam", hope = hope, stress = 1, maxStress = 6,
        hitPoints = 3, maxHitPoints = 7, armorSlots = 0, maxArmorSlots = 3, ownerUid = "uid",
    )

    private fun game(fear: Int = 0) = Game(
        id = "g1", name = "The Sablewood", gameMasterName = "Rowan", fear = fear,
        shareCode = "ABC123", ownerUid = "gm",
    )

    private class FakeRepository(
        private val failWrites: Boolean = false,
        private val joinResult: Game? = null,
        /** When set, creating times out, then finishes with this. */
        private val pendingCreate: CompletableDeferred<String>? = null,
    ) : Repository {
        val character = MutableSharedFlow<Character?>(replay = 1)
        val game = MutableSharedFlow<Game?>(replay = 1)
        var created: CharacterInput? = null
        var updated: Pair<String, CharacterInput>? = null
        var deleted: String? = null
        var joined: Pair<String, String>? = null
        var removed: String? = null

        private fun write() {
            if (failWrites) throw IllegalStateException("offline")
        }

        override suspend fun createCharacter(input: CharacterInput): String {
            write()
            if (pendingCreate != null) throw ServerTimeoutException(pendingCreate)
            created = input
            return "new-id"
        }

        override suspend fun updateCharacter(characterId: String, input: CharacterInput) {
            write()
            updated = characterId to input
        }

        override suspend fun deleteCharacter(characterId: String) {
            write()
            deleted = characterId
        }

        override suspend fun joinGame(characterId: String, shareCode: String): Game? {
            write()
            joined = characterId to shareCode
            return joinResult
        }

        override suspend fun removeCharacterFromGame(characterId: String) {
            write()
            removed = characterId
        }

        override fun ownedCharacterUpdates(characterId: String): Flow<Character?> = character
        override fun gameUpdatesForCharacter(characterId: String): Flow<Game?> = game

        override suspend fun getGamesForCurrentUser(): List<Game> = unused()
        override suspend fun getCharactersForCurrentUser(): List<Character> = unused()
        override suspend fun createGame(input: GameInput): String = unused()
        override suspend fun updateGame(gameId: String, input: GameInput) = unused()
        override suspend fun deleteGame(gameId: String) = unused()
        override fun ownedGameUpdates(gameId: String): Flow<Game?> = unused()
        override fun charactersInGameUpdates(gameId: String): Flow<List<Character>> = unused()

        private fun unused(): Nothing = throw UnsupportedOperationException()
    }
}
