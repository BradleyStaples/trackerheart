package com.trackerheart.ui.game

import androidx.lifecycle.SavedStateHandle
import com.trackerheart.R
import com.trackerheart.data.Repository
import com.trackerheart.model.Character
import com.trackerheart.model.CharacterInput
import com.trackerheart.model.Game
import com.trackerheart.model.GameInput
import com.trackerheart.ui.components.StatusMessage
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun test(block: suspend TestScope.() -> Unit) = runTest(dispatcher) { block() }

    private fun viewModel(repository: Repository, gameId: String? = null, saved: Boolean = false) =
        GameViewModel(
            SavedStateHandle(
                buildMap {
                    if (gameId != null) put(GameViewModel.ID_KEY, gameId)
                    if (saved) put(GameViewModel.SAVED_KEY, true)
                },
            ),
            repository,
        )

    @Test
    fun newGameStartsAtZeroFearAndNeedsBothNames() = test {
        val viewModel = viewModel(FakeRepository())
        val state = viewModel.uiState.value
        assertEquals(GameInput("", "", 0), state.draft)
        assertFalse(state.canSave)

        viewModel.updateName("The Sablewood")
        viewModel.updateGameMasterName("   ")
        assertFalse(viewModel.uiState.value.canSave)

        viewModel.updateGameMasterName("Rowan")
        assertTrue(viewModel.uiState.value.canSave)
    }

    @Test
    fun savingANewGameTrimsTheNamesAndOpensIt() = test {
        val repository = FakeRepository()
        val viewModel = viewModel(repository)
        viewModel.updateName("  The Sablewood ")
        viewModel.updateGameMasterName("Rowan")
        viewModel.updateFear(2)

        viewModel.save()
        assertTrue(viewModel.uiState.value.isSaving)
        advanceUntilIdle()

        assertEquals(GameInput("The Sablewood", "Rowan", 2), repository.created)
        assertEquals(GameEvent.Created("new-id"), viewModel.events.first())
    }

    @Test
    fun saveIsDisabledUntilTheTrimmedFormDiffers() = test {
        val repository = FakeRepository()
        val viewModel = viewModel(repository, gameId = "g1")
        repository.game.emit(game())
        advanceUntilIdle()
        assertEquals(GameLoadState.Loaded, viewModel.uiState.value.loadState)
        assertFalse(viewModel.uiState.value.canSave)

        viewModel.updateName(" The Sablewood  ")
        assertFalse(viewModel.uiState.value.canSave)
        assertFalse(viewModel.uiState.value.hasUnsavedChanges)

        viewModel.updateFear(4)
        assertTrue(viewModel.uiState.value.canSave)
        assertTrue(viewModel.uiState.value.hasUnsavedChanges)
    }

    @Test
    fun savingAGameShowsTheTrimmedNamesAndGameSaved() = test {
        val repository = FakeRepository()
        val viewModel = viewModel(repository, gameId = "g1")
        repository.game.emit(game())
        advanceUntilIdle()

        viewModel.updateName("Witherwild ")
        viewModel.save()
        advanceUntilIdle()

        assertEquals("g1" to GameInput("Witherwild", "Rowan", 0), repository.updated)
        val state = viewModel.uiState.value
        assertEquals("Witherwild", state.draft.name)
        assertFalse(state.isSaving)
        assertFalse(state.canSave)
        assertEquals(GameEvent.Status(R.string.game_saved, StatusMessage.Tone.Success), viewModel.events.first())
    }

    @Test
    fun aFailedSaveKeepsTheEdits() = test {
        val repository = FakeRepository(failWrites = true)
        val viewModel = viewModel(repository, gameId = "g1")
        repository.game.emit(game())
        advanceUntilIdle()

        viewModel.updateFear(6)
        viewModel.save()
        advanceUntilIdle()

        assertEquals(6, viewModel.uiState.value.draft.fear)
        assertTrue(viewModel.uiState.value.canSave)
        assertEquals(GameEvent.Status(R.string.error_saving, StatusMessage.Tone.Error), viewModel.events.first())
    }

    @Test
    fun theDraftFollowsTheSavedGameUnlessItHasEdits() = test {
        val repository = FakeRepository()
        val viewModel = viewModel(repository, gameId = "g1")
        repository.game.emit(game())
        advanceUntilIdle()

        repository.game.emit(game(fear = 3))
        advanceUntilIdle()
        assertEquals(3, viewModel.uiState.value.draft.fear)

        viewModel.updateName("Mine")
        repository.game.emit(game(fear = 5))
        advanceUntilIdle()
        assertEquals(GameInput("Mine", "Rowan", 3), viewModel.uiState.value.draft)
        assertEquals(5, viewModel.uiState.value.savedInput.fear)
    }

    @Test
    fun showsGameSavedAfterANewGameOpens() = test {
        val viewModel = viewModel(FakeRepository(), gameId = "g1", saved = true)
        assertEquals(GameEvent.Status(R.string.game_saved, StatusMessage.Tone.Success), viewModel.events.first())
    }

    @Test
    fun aMissingGameIsNotFound() = test {
        val repository = FakeRepository()
        val viewModel = viewModel(repository, gameId = "g1")
        repository.game.emit(null)
        advanceUntilIdle()
        assertEquals(GameLoadState.NotFound, viewModel.uiState.value.loadState)
        assertFalse(viewModel.uiState.value.hasUnsavedChanges)
    }

    @Test
    fun deletingGoesHomeAndKeepsShowingTheGame() = test {
        val repository = FakeRepository()
        val viewModel = viewModel(repository, gameId = "g1")
        repository.game.emit(game())
        advanceUntilIdle()

        viewModel.delete()
        repository.game.emit(null)
        advanceUntilIdle()

        assertEquals("g1", repository.deleted)
        assertEquals(GameLoadState.Loaded, viewModel.uiState.value.loadState)
        assertEquals(GameEvent.Deleted, viewModel.events.first())
    }

    @Test
    fun removingACharacterFailsWithAMessage() = test {
        val repository = FakeRepository(failWrites = true)
        val viewModel = viewModel(repository, gameId = "g1")

        viewModel.removeCharacter("c1")
        assertEquals(setOf("c1"), viewModel.uiState.value.removingCharacterIds)
        advanceUntilIdle()

        assertEquals(emptySet<String>(), viewModel.uiState.value.removingCharacterIds)
        assertEquals(
            GameEvent.Status(R.string.leave_game_failed, StatusMessage.Tone.Error),
            viewModel.events.first(),
        )
    }

    private fun game(fear: Int = 0) = Game(
        id = "g1", name = "The Sablewood", gameMasterName = "Rowan", fear = fear,
        shareCode = "ABC123", ownerUid = "uid",
    )

    private class FakeRepository(private val failWrites: Boolean = false) : Repository {
        val game = MutableSharedFlow<Game?>(replay = 1)
        val characters = MutableSharedFlow<List<Character>>(replay = 1)
        var created: GameInput? = null
        var updated: Pair<String, GameInput>? = null
        var deleted: String? = null

        private fun write() {
            if (failWrites) throw IllegalStateException("offline")
        }

        override suspend fun createGame(input: GameInput): String {
            write()
            created = input
            return "new-id"
        }

        override suspend fun updateGame(gameId: String, input: GameInput) {
            write()
            updated = gameId to input
        }

        override suspend fun deleteGame(gameId: String) {
            write()
            deleted = gameId
        }

        override suspend fun removeCharacterFromGame(characterId: String) = write()

        override fun ownedGameUpdates(gameId: String): Flow<Game?> = game
        override fun charactersInGameUpdates(gameId: String): Flow<List<Character>> = characters

        override suspend fun getGamesForCurrentUser(): List<Game> = unused()
        override suspend fun getCharactersForCurrentUser(): List<Character> = unused()
        override suspend fun createCharacter(input: CharacterInput): String = unused()
        override suspend fun updateCharacter(characterId: String, input: CharacterInput) = unused()
        override suspend fun deleteCharacter(characterId: String) = unused()
        override suspend fun joinGame(characterId: String, shareCode: String): Game? = unused()
        override fun ownedCharacterUpdates(characterId: String): Flow<Character?> = unused()
        override fun gameUpdatesForCharacter(characterId: String): Flow<Game?> = unused()

        private fun unused(): Nothing = throw UnsupportedOperationException()
    }
}
