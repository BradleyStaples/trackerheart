package com.trackerheart.data

import com.trackerheart.model.Character
import com.trackerheart.model.CharacterInput
import com.trackerheart.model.Game
import com.trackerheart.model.GameInput
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.flow.Flow

/**
 * The reads and writes the screens need. [FirebaseRepository] is the real one;
 * tests use fakes, so the ViewModels can be tested without Firebase.
 *
 * See [FirebaseRepository] for what each call does.
 */
interface Repository {
    suspend fun getGamesForCurrentUser(): List<Game>
    suspend fun getCharactersForCurrentUser(): List<Character>

    /** Returns the new Game's ID. Throws [ServerTimeoutException] if the
     *  server doesn't confirm the Game in time. */
    suspend fun createGame(input: GameInput): String
    suspend fun updateGame(gameId: String, input: GameInput)
    suspend fun deleteGame(gameId: String)

    /** Returns the new Character's ID. Throws [ServerTimeoutException] if the
     *  server doesn't confirm the Character in time. */
    suspend fun createCharacter(input: CharacterInput): String
    suspend fun updateCharacter(characterId: String, input: CharacterInput)
    suspend fun deleteCharacter(characterId: String)

    /** Returns the Game, or null when no Game has that share code. */
    suspend fun joinGame(characterId: String, shareCode: String): Game?
    suspend fun removeCharacterFromGame(characterId: String)

    /** Deletes every Game and Character the user owns, before their account
     *  is deleted. */
    suspend fun deleteAccountData()

    /** Clears the device's cache of the signed-out user's data. Never throws. */
    suspend fun clearLocalCache()

    // Live updates. Each Flow emits the current value once it's known and
    // again on every change, until it's cancelled or fails.

    /** The Game, or null when it doesn't exist or belongs to another user. */
    fun ownedGameUpdates(gameId: String): Flow<Game?>

    /** The Character, or null when it doesn't exist or belongs to another
     *  user. */
    fun ownedCharacterUpdates(characterId: String): Flow<Character?>

    /** The Game the Character is in, or null when it isn't in one. */
    fun gameUpdatesForCharacter(characterId: String): Flow<Game?>

    /** The Characters in the GM's Game, sorted by ID. */
    fun charactersInGameUpdates(gameId: String): Flow<List<Character>>
}

/**
 * The server didn't confirm a write in time, usually because the device is
 * offline. Firestore keeps the write queued and sends it once it reconnects;
 * [completion] finishes then, with the write's result, such as a new Game's ID.
 */
class ServerTimeoutException(
    val completion: Deferred<*>,
) : Exception("Server did not confirm the write within the timeout")
