package com.trackerheart.data

import com.trackerheart.model.Character
import com.trackerheart.model.CharacterInput
import com.trackerheart.model.Game
import com.trackerheart.model.GameInput
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * A [Repository] the ViewModel tests drive by hand. Fetches wait for the test
 * to complete their Deferred, live updates emit whatever the test emits, and
 * writes record their arguments.
 */
class FakeRepository(
    /** Every write throws, as when the device is offline. */
    private val failWrites: Boolean = false,
    /** What [joinGame] returns; null means no Game has the code. */
    private val joinResult: Game? = null,
    /** When set, creating times out, then finishes with this. */
    private val pendingCreate: CompletableDeferred<String>? = null,
) : Repository {

    // Fetches, completed by the test.
    var gamesFetch = CompletableDeferred<List<Game>>()
    var charactersFetch = CompletableDeferred<List<Character>>()
    var gameFetches = 0
        private set

    // Live updates, emitted by the test.
    val game = MutableSharedFlow<Game?>(replay = 1)
    val charactersInGame = MutableSharedFlow<List<Character>>(replay = 1)
    val character = MutableSharedFlow<Character?>(replay = 1)
    val gameForCharacter = MutableSharedFlow<Game?>(replay = 1)

    // The last successful write of each kind.
    var createdGame: GameInput? = null
    var updatedGame: Pair<String, GameInput>? = null
    var deletedGame: String? = null
    var createdCharacter: CharacterInput? = null
    var updatedCharacter: Pair<String, CharacterInput>? = null
    var deletedCharacter: String? = null
    var joined: Pair<String, String>? = null
    var removed: String? = null

    private fun write() {
        if (failWrites) throw IllegalStateException("offline")
    }

    override suspend fun getGamesForCurrentUser(): List<Game> {
        gameFetches++
        return gamesFetch.await()
    }

    override suspend fun getCharactersForCurrentUser(): List<Character> = charactersFetch.await()

    override suspend fun createGame(input: GameInput): String {
        write()
        if (pendingCreate != null) throw ServerTimeoutException(pendingCreate)
        createdGame = input
        return NEW_ID
    }

    override suspend fun updateGame(gameId: String, input: GameInput) {
        write()
        updatedGame = gameId to input
    }

    override suspend fun deleteGame(gameId: String) {
        write()
        deletedGame = gameId
    }

    override suspend fun createCharacter(input: CharacterInput): String {
        write()
        if (pendingCreate != null) throw ServerTimeoutException(pendingCreate)
        createdCharacter = input
        return NEW_ID
    }

    override suspend fun updateCharacter(characterId: String, input: CharacterInput) {
        write()
        updatedCharacter = characterId to input
    }

    override suspend fun deleteCharacter(characterId: String) {
        write()
        deletedCharacter = characterId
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

    var accountDataDeletes = 0
        private set

    override suspend fun deleteAccountData() {
        write()
        accountDataDeletes++
    }

    var cacheClears = 0
        private set

    override suspend fun clearLocalCache() {
        cacheClears++
    }

    override fun ownedGameUpdates(gameId: String): Flow<Game?> = game
    override fun charactersInGameUpdates(gameId: String): Flow<List<Character>> = charactersInGame
    override fun ownedCharacterUpdates(characterId: String): Flow<Character?> = character
    override fun gameUpdatesForCharacter(characterId: String): Flow<Game?> = gameForCharacter

    companion object {
        /** The ID every created Game or Character gets. */
        const val NEW_ID = "new-id"
    }
}
