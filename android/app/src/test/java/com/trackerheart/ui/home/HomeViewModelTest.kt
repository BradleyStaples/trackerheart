package com.trackerheart.ui.home

import com.trackerheart.data.FakeRepository
import com.trackerheart.model.Character
import com.trackerheart.model.Game
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun test(block: suspend TestScope.() -> Unit) = runTest(dispatcher) { block() }

    @Test
    fun listsAreNullUntilTheirFirstFetchFinishes() = test {
        val repository = FakeRepository()
        val viewModel = HomeViewModel(repository)

        viewModel.load()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.games)
        assertNull(viewModel.uiState.value.characters)

        repository.charactersFetch.complete(listOf(character("c1")))
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.games)
        assertEquals(listOf("c1"), viewModel.uiState.value.characters?.map { it.id })

        repository.gamesFetch.complete(listOf(game("g1")))
        advanceUntilIdle()
        assertEquals(listOf("g1"), viewModel.uiState.value.games?.map { it.id })
    }

    @Test
    fun aFailedFetchShowsAnEmptyList() = test {
        val repository = FakeRepository()
        val viewModel = HomeViewModel(repository)

        viewModel.load()
        repository.gamesFetch.completeExceptionally(IllegalStateException("offline"))
        repository.charactersFetch.complete(emptyList())
        advanceUntilIdle()

        assertEquals(emptyList<Game>(), viewModel.uiState.value.games)
        assertEquals(emptyList<Character>(), viewModel.uiState.value.characters)
    }

    @Test
    fun reloadKeepsTheListsShownUntilItFinishes() = test {
        val repository = FakeRepository()
        val viewModel = HomeViewModel(repository)
        viewModel.load()
        repository.gamesFetch.complete(listOf(game("g1")))
        repository.charactersFetch.complete(listOf(character("c1")))
        advanceUntilIdle()

        repository.gamesFetch = CompletableDeferred()
        repository.charactersFetch = CompletableDeferred()
        viewModel.load()
        advanceUntilIdle()
        assertEquals(listOf("g1"), viewModel.uiState.value.games?.map { it.id })

        repository.gamesFetch.complete(listOf(game("g1"), game("g2")))
        repository.charactersFetch.complete(emptyList())
        advanceUntilIdle()
        assertEquals(listOf("g1", "g2"), viewModel.uiState.value.games?.map { it.id })
        assertEquals(emptyList<Character>(), viewModel.uiState.value.characters)
        assertEquals(2, repository.gameFetches)
    }

    private fun game(id: String) = Game(
        id = id, name = "Game $id", gameMasterName = "GM", fear = 0, shareCode = "ABC123", ownerUid = "uid",
    )

    private fun character(id: String) = Character(
        id = id, name = "Character $id", playerName = "Player", hope = 0,
        stress = 0, maxStress = 6, hitPoints = 0, maxHitPoints = 6, armorSlots = 0, maxArmorSlots = 3,
        ownerUid = "uid",
    )
}
