package com.trackerheart.data

import com.trackerheart.model.Character
import com.trackerheart.model.CharacterInput
import com.trackerheart.model.Game
import com.trackerheart.model.GameInput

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
}

/** The server didn't confirm a write in time, usually because the device is
 *  offline. Firestore keeps the write queued and sends it once it reconnects. */
class ServerTimeoutException : Exception("Server did not confirm the write within the timeout")
