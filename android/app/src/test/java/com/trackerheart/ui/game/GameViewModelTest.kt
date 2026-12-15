package com.trackerheart.ui.game

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.trackerheart.R
import com.trackerheart.data.FakeRepository
import com.trackerheart.data.Repository
import com.trackerheart.model.Character
import com.trackerheart.model.Game
import com.trackerheart.model.GameInput
import com.trackerheart.ui.components.StatusMessage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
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

        assertEquals(GameInput("The Sablewood", "Rowan", 2), repository.createdGame)
        viewModel.events.test { assertEquals(GameEvent.Created("new-id"), awaitItem()) }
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

        assertEquals("g1" to GameInput("Witherwild", "Rowan", 0), repository.updatedGame)
        val state = viewModel.uiState.value
        assertEquals("Witherwild", state.draft.name)
        assertFalse(state.isSaving)
        assertFalse(state.canSave)
        viewModel.events.test { assertEquals(GameEvent.Status(R.string.game_saved, StatusMessage.Tone.Success), awaitItem()) }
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
        viewModel.events.test { assertEquals(GameEvent.Status(R.string.error_saving, StatusMessage.Tone.Error), awaitItem()) }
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
        viewModel.events.test { assertEquals(GameEvent.Status(R.string.game_saved, StatusMessage.Tone.Success), awaitItem()) }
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
    fun aGameDeletedWhileShowingSaysSo() = test {
        val repository = FakeRepository()
        val viewModel = viewModel(repository, gameId = "g1")
        repository.game.emit(game())
        advanceUntilIdle()
        viewModel.updateFear(4)

        repository.game.emit(null)
        advanceUntilIdle()

        assertEquals(GameLoadState.Deleted, viewModel.uiState.value.loadState)
        assertNull(viewModel.uiState.value.game)
        // Nothing left to save the edits to, so leaving doesn't ask.
        assertFalse(viewModel.uiState.value.hasUnsavedChanges)
    }

    @Test
    fun slowLoadingSuggestsCheckingTheConnection() = test {
        val viewModel = viewModel(FakeRepository(), gameId = "g1")
        advanceTimeBy(5_000)
        assertFalse(viewModel.uiState.value.isSlowToLoad)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isSlowToLoad)
    }

    @Test
    fun aNewGameTheServerIsSlowToConfirmOpensOnceItLands() = test {
        val pending = CompletableDeferred<String>()
        val viewModel = viewModel(FakeRepository(pendingCreate = pending))
        viewModel.updateName("The Sablewood")
        viewModel.updateGameMasterName("Rowan")

        viewModel.save()
        advanceUntilIdle()
        viewModel.events.test { assertEquals(GameEvent.Status(R.string.error_saving, StatusMessage.Tone.Error), awaitItem()) }
        // Saving again would create a second Game.
        assertTrue(viewModel.uiState.value.isCreatePending)
        assertFalse(viewModel.uiState.value.canSave)

        pending.complete("late-id")
        advanceUntilIdle()
        viewModel.events.test { assertEquals(GameEvent.Created("late-id"), awaitItem()) }
    }

    @Test
    fun aNewGameThatFailsAfterTheTimeoutCanBeSavedAgain() = test {
        val pending = CompletableDeferred<String>()
        val viewModel = viewModel(FakeRepository(pendingCreate = pending))
        viewModel.updateName("The Sablewood")
        viewModel.updateGameMasterName("Rowan")
        viewModel.save()
        advanceUntilIdle()
        viewModel.events.test { skipItems(1) }

        pending.completeExceptionally(IllegalStateException("rejected"))
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isCreatePending)
        assertTrue(viewModel.uiState.value.canSave)
        viewModel.events.test { assertEquals(GameEvent.Status(R.string.error_saving, StatusMessage.Tone.Error), awaitItem()) }
    }

    @Test
    fun unsavedEditsSurviveTheAppBeingStopped() = test {
        val repository = FakeRepository()
        val handle = SavedStateHandle(mapOf(GameViewModel.ID_KEY to "g1"))
        val viewModel = GameViewModel(handle, repository)
        repository.game.emit(game())
        advanceUntilIdle()
        assertNull(handle[GameViewModel.DRAFT_KEY])

        viewModel.updateFear(7)
        advanceUntilIdle()
        val draft = GameInput("The Sablewood", "Rowan", 7)
        assertEquals(draft, handle[GameViewModel.DRAFT_KEY])

        // A new process restores the handle; the Game arrives afresh.
        val restoredHandle = SavedStateHandle(mapOf(GameViewModel.ID_KEY to "g1", GameViewModel.DRAFT_KEY to draft))
        val restored = GameViewModel(restoredHandle, FakeRepository().apply { game.emit(game(fear = 2)) })
        advanceUntilIdle()
        assertEquals(draft, restored.uiState.value.draft)
        assertEquals(2, restored.uiState.value.savedInput.fear)
        assertTrue(restored.uiState.value.hasUnsavedChanges)
        assertEquals(draft, restoredHandle[GameViewModel.DRAFT_KEY])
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

        assertEquals("g1", repository.deletedGame)
        assertEquals(GameLoadState.Loaded, viewModel.uiState.value.loadState)
        viewModel.events.test { assertEquals(GameEvent.Deleted, awaitItem()) }
    }

    @Test
    fun saveIsDisabledWhileSaving() = test {
        val repository = FakeRepository()
        val viewModel = viewModel(repository, gameId = "g1")
        repository.game.emit(game())
        advanceUntilIdle()

        viewModel.updateFear(1)
        viewModel.save()
        assertTrue(viewModel.uiState.value.isSaving)
        assertFalse(viewModel.uiState.value.canSave)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isSaving)
    }

    @Test
    fun aFailedDeleteStaysOnTheGame() = test {
        val repository = FakeRepository(failWrites = true)
        val viewModel = viewModel(repository, gameId = "g1")
        repository.game.emit(game())
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.delete()
            assertTrue(viewModel.uiState.value.isDeleting)
            advanceUntilIdle()

            assertEquals(GameEvent.Status(R.string.error_deleting, StatusMessage.Tone.Error), awaitItem())
            assertFalse(viewModel.uiState.value.isDeleting)
            assertEquals(game(), viewModel.uiState.value.game)
        }
    }

    @Test
    fun theCharactersInTheGameUpdateLive() = test {
        val repository = FakeRepository()
        val viewModel = viewModel(repository, gameId = "g1")
        repository.game.emit(game())
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.characters)

        repository.charactersInGame.emit(listOf(character("c1", hope = 2)))
        advanceUntilIdle()
        assertEquals(listOf(character("c1", hope = 2)), viewModel.uiState.value.characters)

        // A player saves, and another joins.
        repository.charactersInGame.emit(listOf(character("c1", hope = 5), character("c2")))
        advanceUntilIdle()
        assertEquals(listOf(5, 0), viewModel.uiState.value.characters?.map { it.hope })
    }

    @Test
    fun removingACharacterRemovesItsMapping() = test {
        val repository = FakeRepository()
        val viewModel = viewModel(repository, gameId = "g1")

        viewModel.removeCharacter("c1")
        advanceUntilIdle()

        assertEquals("c1", repository.removed)
        assertEquals(emptySet<String>(), viewModel.uiState.value.removingCharacterIds)
    }

    @Test
    fun removingACharacterFailsWithAMessage() = test {
        val repository = FakeRepository(failWrites = true)
        val viewModel = viewModel(repository, gameId = "g1")

        viewModel.removeCharacter("c1")
        assertEquals(setOf("c1"), viewModel.uiState.value.removingCharacterIds)
        advanceUntilIdle()

        assertEquals(emptySet<String>(), viewModel.uiState.value.removingCharacterIds)
        viewModel.events.test { assertEquals(GameEvent.Status(R.string.leave_game_failed, StatusMessage.Tone.Error), awaitItem()) }
    }

    private fun character(id: String, hope: Int = 0) = Character(
        id = id, name = "Character $id", playerName = "Sam", hope = hope, stress = 0, maxStress = 6,
        hitPoints = 0, maxHitPoints = 6, armorSlots = 0, maxArmorSlots = 3, ownerUid = "player",
    )

    private fun game(fear: Int = 0) = Game(
        id = "g1", name = "The Sablewood", gameMasterName = "Rowan", fear = fear,
        shareCode = "ABC123", ownerUid = "uid",
    )
}
