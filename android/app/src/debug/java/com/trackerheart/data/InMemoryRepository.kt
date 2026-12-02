package com.trackerheart.data

import com.trackerheart.model.Character
import com.trackerheart.model.CharacterInput
import com.trackerheart.model.Game
import com.trackerheart.model.GameInput
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * A repository that keeps everything in memory for one launch, for
 * instrumented tests, so they don't write to Firebase. The test runner in
 * androidTest puts it in the [com.trackerheart.AppContainer]. Debug builds
 * only, like the iOS app's InMemoryRepository.
 *
 * It follows the same rules as [FirebaseRepository]: one user owns
 * everything, deleting a Game frees its Invite Code and removes its
 * Characters, and every Flow emits the current data straight away and again
 * after every write that changes it.
 */
class InMemoryRepository : Repository {

    private data class State(
        val games: Map<String, Game> = emptyMap(),
        val characters: Map<String, Character> = emptyMap(),
        /** Game IDs, keyed by Character ID, like GameCharacters. */
        val gameIdsByCharacterId: Map<String, String> = emptyMap(),
    )

    private val state = MutableStateFlow(State())

    // Queries

    override suspend fun getGamesForCurrentUser(): List<Game> = state.value.games.values.toList()

    override suspend fun getCharactersForCurrentUser(): List<Character> = state.value.characters.values.toList()

    // Games

    override suspend fun createGame(input: GameInput): String {
        val id = newId()
        state.update {
            val game = Game(
                id = id, name = input.name, gameMasterName = input.gameMasterName, fear = input.fear,
                shareCode = ShareCode.generate(), ownerUid = OWNER_UID,
            )
            it.copy(games = it.games + (id to game))
        }
        return id
    }

    override suspend fun updateGame(gameId: String, input: GameInput) {
        state.update {
            val game = it.games[gameId] ?: return@update it
            val updated = game.copy(name = input.name, gameMasterName = input.gameMasterName, fear = input.fear)
            it.copy(games = it.games + (gameId to updated))
        }
    }

    override suspend fun deleteGame(gameId: String) {
        state.update {
            it.copy(
                games = it.games - gameId,
                gameIdsByCharacterId = it.gameIdsByCharacterId.filterValues { id -> id != gameId },
            )
        }
    }

    // Characters

    override suspend fun createCharacter(input: CharacterInput): String {
        val id = newId()
        state.update { it.copy(characters = it.characters + (id to input.toCharacter(id))) }
        return id
    }

    override suspend fun updateCharacter(characterId: String, input: CharacterInput) {
        state.update {
            if (characterId !in it.characters) return@update it
            it.copy(characters = it.characters + (characterId to input.toCharacter(characterId)))
        }
    }

    override suspend fun deleteCharacter(characterId: String) {
        state.update {
            it.copy(
                characters = it.characters - characterId,
                gameIdsByCharacterId = it.gameIdsByCharacterId - characterId,
            )
        }
    }

    // Joining and leaving Games

    override suspend fun joinGame(characterId: String, shareCode: String): Game? {
        val code = ShareCode.normalize(shareCode) ?: return null
        val game = state.value.games.values.firstOrNull { it.shareCode == code } ?: return null
        state.update { it.copy(gameIdsByCharacterId = it.gameIdsByCharacterId + (characterId to game.id)) }
        return game
    }

    override suspend fun removeCharacterFromGame(characterId: String) {
        state.update { it.copy(gameIdsByCharacterId = it.gameIdsByCharacterId - characterId) }
    }

    // Deleting an account

    /** One user owns everything, so this deletes it all. */
    override suspend fun deleteAccountData() {
        state.value = State()
    }

    /** Nothing is cached on disk. */
    override suspend fun clearLocalCache() {}

    // Live updates

    override fun ownedGameUpdates(gameId: String): Flow<Game?> = updates { it.games[gameId] }

    override fun ownedCharacterUpdates(characterId: String): Flow<Character?> =
        updates { it.characters[characterId] }

    override fun gameUpdatesForCharacter(characterId: String): Flow<Game?> =
        updates { state -> state.gameIdsByCharacterId[characterId]?.let { state.games[it] } }

    override fun charactersInGameUpdates(gameId: String): Flow<List<Character>> =
        updates { state ->
            state.gameIdsByCharacterId
                .filterValues { it == gameId }
                .keys
                .sorted()
                .mapNotNull { state.characters[it] }
        }

    /** [value] now and after every write that changes it. */
    private fun <T> updates(value: (State) -> T): Flow<T> = state.map(value).distinctUntilChanged()

    private fun newId() = UUID.randomUUID().toString()

    private fun CharacterInput.toCharacter(id: String) = Character(
        id = id, name = name, playerName = playerName, hope = hope,
        stress = stress, maxStress = maxStress, hitPoints = hitPoints, maxHitPoints = maxHitPoints,
        armorSlots = armorSlots, maxArmorSlots = maxArmorSlots, ownerUid = OWNER_UID,
    )

    companion object {
        /** The one user who owns everything, whom [InMemoryAuthProvider]
         *  signs in as. */
        const val OWNER_UID = "in-memory-user"
    }
}
