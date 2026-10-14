package com.trackerheart.ui.home

import com.trackerheart.data.Repository
import com.trackerheart.model.Character
import com.trackerheart.model.CharacterInput
import com.trackerheart.model.Game
import com.trackerheart.model.GameInput
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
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

        repository.characters.complete(listOf(character("c1")))
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.games)
        assertEquals(listOf("c1"), viewModel.uiState.value.characters?.map { it.id })

        repository.games.complete(listOf(game("g1")))
        advanceUntilIdle()
        assertEquals(listOf("g1"), viewModel.uiState.value.games?.map { it.id })
    }

    @Test
    fun aFailedFetchShowsAnEmptyList() = test {
        val repository = FakeRepository()
        val viewModel = HomeViewModel(repository)

        viewModel.load()
        repository.games.completeExceptionally(IllegalStateException("offline"))
        repository.characters.complete(emptyList())
        advanceUntilIdle()

        assertEquals(emptyList<Game>(), viewModel.uiState.value.games)
        assertEquals(emptyList<Character>(), viewModel.uiState.value.characters)
    }

    @Test
    fun reloadKeepsTheListsShownUntilItFinishes() = test {
        val repository = FakeRepository()
        val viewModel = HomeViewModel(repository)
        viewModel.load()
        repository.games.complete(listOf(game("g1")))
        repository.characters.complete(listOf(character("c1")))
        advanceUntilIdle()

        repository.games = CompletableDeferred()
        repository.characters = CompletableDeferred()
        viewModel.load()
        advanceUntilIdle()
        assertEquals(listOf("g1"), viewModel.uiState.value.games?.map { it.id })

        repository.games.complete(listOf(game("g1"), game("g2")))
        repository.characters.complete(emptyList())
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

    /** Each fetch waits for the test to complete its Deferred. */
    private class FakeRepository : Repository {
        var games = CompletableDeferred<List<Game>>()
        var characters = CompletableDeferred<List<Character>>()
        var gameFetches = 0

        override suspend fun getGamesForCurrentUser(): List<Game> {
            gameFetches++
            return games.await()
        }

        override suspend fun getCharactersForCurrentUser(): List<Character> = characters.await()

        override suspend fun createGame(input: GameInput): String = unused()
        override suspend fun updateGame(gameId: String, input: GameInput) = unused()
        override suspend fun deleteGame(gameId: String) = unused()
        override suspend fun createCharacter(input: CharacterInput): String = unused()
        override suspend fun updateCharacter(characterId: String, input: CharacterInput) = unused()
        override suspend fun deleteCharacter(characterId: String) = unused()
        override suspend fun joinGame(characterId: String, shareCode: String): Game? = unused()
        override suspend fun removeCharacterFromGame(characterId: String) = unused()
        override fun ownedGameUpdates(gameId: String): Flow<Game?> = unused()
        override fun ownedCharacterUpdates(characterId: String): Flow<Character?> = unused()
        override fun gameUpdatesForCharacter(characterId: String): Flow<Game?> = unused()
        override fun charactersInGameUpdates(gameId: String): Flow<List<Character>> = unused()

        private fun unused(): Nothing = throw UnsupportedOperationException()
    }
}
