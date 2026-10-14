package com.trackerheart.data

import android.util.Log
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.trackerheart.model.Character
import com.trackerheart.model.CharacterInput
import com.trackerheart.model.Game
import com.trackerheart.model.GameInput
import com.trackerheart.model.createShareCodeMap
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Reads and writes Firestore following the contract in docs/data-model.md.
 * Mirrors web/src/utils/firestore.ts; the write sequences and batches must
 * match it exactly, because the security rules check them across documents.
 *
 * Every call signs in first, since the rules identify users by their uid.
 */
class FirebaseRepository(
    private val signIn: SignIn,
) : Repository {

    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    // MARK: - Queries

    override suspend fun getGamesForCurrentUser(): List<Game> = logged("fetching Games for user") {
        queryOwnedBy("Games") { Game.fromSnapshot(it) }
    }

    override suspend fun getCharactersForCurrentUser(): List<Character> = logged("fetching Characters for user") {
        queryOwnedBy("Characters") { Character.fromSnapshot(it) }
    }

    // MARK: - Games

    /**
     * Creates a Game and claims a share code for it, returning the new Game's ID.
     *
     * The Game and its ShareCodes entry are written in one batch, which the
     * rules reject if the code already belongs to another Game. Codes already
     * in use are skipped before writing, so a rejection is almost always a
     * real error rather than a collision; it's retried anyway in case two GMs
     * drew the same code at once.
     */
    override suspend fun createGame(input: GameInput): String = writeWithTimeout("creating Game") {
        val uid = signIn.ensureSignedIn()
        var attempt = 0
        while (true) {
            attempt++
            val shareCode = ShareCode.generate()
            val shareCodeRef = db.collection("ShareCodes").document(shareCode)
            if (shareCodeRef.get().await().exists()) continue

            val gameRef = db.collection("Games").document()
            val batch = db.batch()
            batch.set(gameRef, input.toCreateMap(shareCode, uid))
            batch.set(shareCodeRef, createShareCodeMap(gameRef.id, uid))
            try {
                batch.commit().await()
                return@writeWithTimeout gameRef.id
            } catch (e: Exception) {
                if (!isPermissionDenied(e) || attempt >= MAX_SHARE_CODE_ATTEMPTS) {
                    throw e
                }
            }
        }
        @Suppress("UNREACHABLE_CODE")
        error("unreachable")
    }

    override suspend fun updateGame(gameId: String, input: GameInput): Unit = writeWithTimeout("updating Game") {
        signIn.ensureSignedIn()
        db.collection("Games").document(gameId)
            .update(input.toUpdateMap())
            .await()
    }

    /**
     * Deletes the Game, its share code and every GameCharacters mapping for it,
     * all in one batch, so its Characters aren't left pointing at a Game that
     * no longer exists.
     */
    override suspend fun deleteGame(gameId: String): Unit = writeWithTimeout("deleting Game") {
        val uid = signIn.ensureSignedIn()
        val gameRef = db.collection("Games").document(gameId)
        val gameSnapshot = gameRef.get().await()
        if (!gameSnapshot.exists() || gameSnapshot.getString("ownerUid") != uid) {
            error("Game not found for this user.")
        }
        val shareCode = gameSnapshot.getString("shareCode")
            ?: error("Game missing shareCode.")

        val mappings = db.collection("GameCharacters")
            .whereEqualTo("gameId", gameId)
            .whereEqualTo("gmUid", uid)
            .get().await()

        val batch = db.batch()
        batch.delete(gameRef)
        batch.delete(db.collection("ShareCodes").document(shareCode))
        for (mapping in mappings.documents) {
            batch.delete(mapping.reference)
        }
        batch.commit().await()
    }

    // MARK: - Characters

    override suspend fun createCharacter(input: CharacterInput): String = writeWithTimeout("creating Character") {
        val uid = signIn.ensureSignedIn()
        val characterRef = db.collection("Characters").document()
        characterRef.set(input.toCreateMap(uid)).await()
        characterRef.id
    }

    override suspend fun updateCharacter(characterId: String, input: CharacterInput): Unit =
        writeWithTimeout("updating Character") {
            signIn.ensureSignedIn()
            db.collection("Characters").document(characterId)
                .update(input.toUpdateMap())
                .await()
        }

    /**
     * Deletes the Character and its GameCharacters mapping in one batch, so it
     * doesn't linger in a Game's character list. The mapping is found by query
     * because the rules reject deleting one that doesn't exist.
     */
    override suspend fun deleteCharacter(characterId: String): Unit = writeWithTimeout("deleting Character") {
        val uid = signIn.ensureSignedIn()
        val mappings = db.collection("GameCharacters")
            .whereEqualTo("characterId", characterId)
            .whereEqualTo("playerUid", uid)
            .get().await()

        val batch = db.batch()
        batch.delete(db.collection("Characters").document(characterId))
        for (mapping in mappings.documents) {
            batch.delete(mapping.reference)
        }
        batch.commit().await()
    }

    // MARK: - Joining and leaving Games

    /**
     * Links the Character to the Game with the given share code, which may
     * have any case and spaces. Returns the Game, or null when no Game has
     * that share code.
     */
    override suspend fun joinGame(characterId: String, shareCode: String): Game? =
        writeWithTimeout("joining Game") {
            val uid = signIn.ensureSignedIn()
            val normalized = ShareCode.normalize(shareCode) ?: return@writeWithTimeout null

            val shareCodeSnapshot = db.collection("ShareCodes").document(normalized)
                .get().await()
            if (!shareCodeSnapshot.exists()) return@writeWithTimeout null
            val gameId = shareCodeSnapshot.getString("gameId") ?: return@writeWithTimeout null
            val gmUid = shareCodeSnapshot.getString("ownerUid") ?: return@writeWithTimeout null

            val gameSnapshot = db.collection("Games").document(gameId).get().await()
            if (!gameSnapshot.exists()) return@writeWithTimeout null
            val game = Game.fromSnapshot(gameSnapshot) ?: return@writeWithTimeout null

            db.collection("GameCharacters").document(characterId).set(
                mapOf(
                    "characterId" to characterId,
                    "gameId" to gameId,
                    "playerUid" to uid,
                    "gmUid" to gmUid,
                    "shareCode" to normalized,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "lastModifiedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            game
        }

    override suspend fun removeCharacterFromGame(characterId: String): Unit =
        writeWithTimeout("removing Character from Game") {
            signIn.ensureSignedIn()
            db.collection("GameCharacters").document(characterId).delete().await()
        }

    // MARK: - Helpers

    private suspend fun <T> queryOwnedBy(
        collectionName: String,
        fromSnapshot: (DocumentSnapshot) -> T?,
    ): List<T> {
        val uid = signIn.ensureSignedIn()
        val snapshot = db.collection(collectionName)
            .whereEqualTo("ownerUid", uid)
            .get().await()
        return snapshot.documents.mapNotNull(fromSnapshot)
    }

    /**
     * Runs a write, logging any failure, and throws [ServerTimeoutException]
     * if the server hasn't confirmed it within [SERVER_TIMEOUT_MS].
     *
     * Offline, Firestore applies writes to its local cache, so listeners see
     * them straight away, and keeps them queued until it reconnects; their
     * Task doesn't complete until then. A queued write can't be cancelled,
     * so after the timeout it carries on in the background.
     */
    private suspend fun <T> writeWithTimeout(action: String, operation: suspend () -> T): T =
        logged(action) {
            withTimeoutOrNull(SERVER_TIMEOUT_MS) {
                operation()
            } ?: throw ServerTimeoutException()
        }

    private suspend fun <T> logged(action: String, operation: suspend () -> T): T {
        return try {
            operation()
        } catch (e: Exception) {
            Log.e(TAG, "Error $action", e)
            throw e
        }
    }

    companion object {
        private const val TAG = "FirebaseRepository"
        private const val MAX_SHARE_CODE_ATTEMPTS = 5
        private const val SERVER_TIMEOUT_MS = 10_000L

        fun isPermissionDenied(error: Exception): Boolean =
            error is FirebaseFirestoreException &&
                error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
    }
}
