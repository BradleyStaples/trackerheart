package com.trackerheart.data

import android.util.Log
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.trackerheart.model.Character
import com.trackerheart.model.CharacterInput
import com.trackerheart.model.Game
import com.trackerheart.model.GameInput
import com.trackerheart.model.createShareCodeMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Reads and writes Firestore following the contract in docs/data-model.md.
 * Mirrors web/src/utils/firestore.ts; the write sequences and batches must
 * match it exactly, because the security rules check them across documents.
 *
 * Every call checks for a signed-in user first, since the rules identify users
 * by their uid, and throws [AuthException.NotSignedIn] while signed out.
 */
class FirebaseRepository(
    private val signIn: SignIn,
) : Repository {

    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    /** Runs writes, so one the server is slow to confirm can carry on after
     *  its caller stops waiting. */
    private val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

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

    // MARK: - Deleting an account

    /**
     * The Firestore steps of "Deleting an account" in docs/data-model.md:
     * each of the user's Games with [deleteGame]'s batch, then each of their
     * Characters with [deleteCharacter]'s. Called after the user signs in
     * again, and before the Apple token is revoked and the Firebase user
     * deleted. A retry finds only what's left.
     *
     * Each delete waits for the server, so offline it throws
     * [ServerTimeoutException] rather than going on to delete the user while
     * the deletes are still queued.
     */
    override suspend fun deleteAccountData(): Unit = logged("deleting account data") {
        for (gameId in queryOwnedBy("Games") { it.id }) deleteGame(gameId)
        for (characterId in queryOwnedBy("Characters") { it.id }) deleteCharacter(characterId)
    }

    /**
     * Clears Firestore's on-disk cache, so the next user on the device can't
     * read the last user's Games and Characters from it, as the web app's
     * memory-only cache never keeps them. Called after signing out.
     *
     * The cache can only be cleared once its instance is terminated, which
     * stops its listeners and drops writes the server hasn't confirmed; those
     * already showed as failed saves. The next [FirebaseFirestore.getInstance]
     * starts a new, empty instance. A failure is only logged, since the user
     * is signed out either way.
     */
    override suspend fun clearLocalCache() {
        val db = db
        try {
            db.terminate().await()
            db.clearPersistence().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing the local cache", e)
        }
    }

    // MARK: - Live updates
    //
    // Each Flow signs in, then starts its snapshot listeners. Cancelling the
    // collector, or an error ending the Flow, removes every listener,
    // including any that start after it ended. Firestore stops a listener
    // after its first error, so errors end the Flow.
    //
    // Firestore calls listeners on the main thread, so the state each Flow
    // keeps between callbacks is only touched from there.
    //
    // Offline, Firestore reports a document it hasn't cached as missing, so a
    // Flow only reports that something doesn't exist once the server confirms
    // it. Until then, and so while offline, it waits.

    /** Follows the Game, emitting null when it doesn't exist or belongs to
     *  another user. */
    override fun ownedGameUpdates(gameId: String): Flow<Game?> = listen("following Game") { uid, group ->
        val gameRef = db.collection("Games").document(gameId)
        group.add(gameRef.path, gameRef.addSnapshotListener { snapshot, error ->
            if (isUnconfirmedAbsence(snapshot)) return@addSnapshotListener
            val game = try {
                decodeDocument(snapshot, error, Game::fromSnapshot)
            } catch (e: Exception) {
                close(e)
                return@addSnapshotListener
            }
            trySend(game?.takeIf { it.ownerUid == uid })
        })
    }

    /**
     * Follows the Character, emitting null when it doesn't exist or belongs
     * to another user. The rules reject reading either one, so a rejection
     * counts as not found; it also stops the listener, so the Flow completes
     * after emitting null.
     */
    override fun ownedCharacterUpdates(characterId: String): Flow<Character?> =
        listen("following Character") { uid, group ->
            val characterRef = db.collection("Characters").document(characterId)
            group.add(characterRef.path, characterRef.addSnapshotListener { snapshot, error ->
                if (isUnconfirmedAbsence(snapshot)) return@addSnapshotListener
                val character = try {
                    decodeDocument(snapshot, error, Character::fromSnapshot)
                } catch (e: Exception) {
                    if (isPermissionDenied(e)) {
                        trySend(null)
                        close()
                    } else {
                        close(e)
                    }
                    return@addSnapshotListener
                }
                trySend(character?.takeIf { it.ownerUid == uid })
            })
        }

    /**
     * Follows the Character's Game as it changes, including when the Character
     * joins, leaves or switches Games: it follows the Character's
     * GameCharacters mapping, then the Game it names. Emits null when the
     * Character isn't in a Game.
     */
    override fun gameUpdatesForCharacter(characterId: String): Flow<Game?> =
        listen("following Game for Character") { uid, group ->
            // false until the first mapping snapshot, so a Character that
            // isn't in a Game still gets reported
            var hasMappingSnapshot = false
            var currentGameId: String? = null

            val mappingQuery = db.collection("GameCharacters")
                .whereEqualTo("characterId", characterId)
                .whereEqualTo("playerUid", uid)
            // With metadata changes, so the server confirming an empty cached
            // result arrives as its own snapshot; without them, Firestore
            // sends nothing when the server agrees with the cache, and a
            // Character that isn't in a Game would never be reported. The
            // check against currentGameId drops the repeats.
            group.add(GAME_CHARACTERS_KEY, mappingQuery.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot == null || (snapshot.metadata.isFromCache && snapshot.isEmpty)) {
                    return@addSnapshotListener
                }
                val gameId = snapshot.documents.firstOrNull()?.getString("gameId")
                if (hasMappingSnapshot && gameId == currentGameId) return@addSnapshotListener
                hasMappingSnapshot = true
                currentGameId = gameId

                if (gameId == null) {
                    group.remove(GAMES_KEY)
                    trySend(null)
                    return@addSnapshotListener
                }
                // Replaces, and so removes, the previous Game's listener.
                group.add(GAMES_KEY, db.collection("Games").document(gameId).addSnapshotListener { gameSnapshot, gameError ->
                    if (isUnconfirmedAbsence(gameSnapshot)) return@addSnapshotListener
                    try {
                        trySend(decodeDocument(gameSnapshot, gameError, Game::fromSnapshot))
                    } catch (e: Exception) {
                        close(e)
                    }
                })
            })
        }

    /**
     * Follows the Characters in the GM's Game as they change, including when
     * Characters join or leave, sorted by ID. Each Character gets its own
     * listener, added and removed as GameCharacters mappings come and go,
     * because the rules only let the GM read them one document at a time.
     */
    override fun charactersInGameUpdates(gameId: String): Flow<List<Character>> =
        listen("following Characters in Game") { uid, group ->
            // The Characters being followed, and those whose first snapshot
            // has arrived.
            val followedIds = mutableSetOf<String>()
            val characters = sortedMapOf<String, Character>()

            // Waits until every Character has loaded, so the list doesn't
            // fill in one at a time.
            fun report() {
                if (characters.size == followedIds.size) trySend(characters.values.toList())
            }

            fun characterRef(characterId: String) = db.collection("Characters").document(characterId)

            fun stopFollowing(characterId: String) {
                group.remove(characterRef(characterId).path)
                followedIds.remove(characterId)
                characters.remove(characterId)
            }

            fun follow(characterId: String) {
                followedIds.add(characterId)
                val ref = characterRef(characterId)
                group.add(ref.path, ref.addSnapshotListener { snapshot, error ->
                    try {
                        val character = decodeDocument(snapshot, error, Character::fromSnapshot)
                        if (character != null) {
                            characters[characterId] = character
                        } else {
                            stopFollowing(characterId)
                        }
                    } catch (e: Exception) {
                        if (!isPermissionDenied(e)) {
                            close(e)
                            return@addSnapshotListener
                        }
                        // Expected when the Character leaves the Game before
                        // its mapping's removal reaches this listener.
                        stopFollowing(characterId)
                    }
                    report()
                })
            }

            val mappingQuery = db.collection("GameCharacters")
                .whereEqualTo("gameId", gameId)
                .whereEqualTo("gmUid", uid)
            group.add(GAME_CHARACTERS_KEY, mappingQuery.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                val characterIds = snapshot.documents.mapNotNull { it.getString("characterId") }.toSet()
                (followedIds - characterIds).forEach(::stopFollowing)
                (characterIds - followedIds).forEach(::follow)
                report()
            })
        }

    // MARK: - Helpers

    /**
     * Makes a Flow that signs in, then calls [start] with the uid to add its
     * listeners to the group. Ending the Flow removes them all. Cancelling it
     * before sign-in finishes means they never start. Failures are logged
     * like the repository's other calls.
     */
    private fun <T> listen(
        action: String,
        start: ProducerScope<T>.(uid: String, group: ListenerGroup) -> Unit,
    ): Flow<T> = callbackFlow {
        val uid = signIn.ensureSignedIn()
        val group = ListenerGroup()
        try {
            start(uid, group)
        } catch (e: Exception) {
            group.removeAll()
            throw e
        }
        awaitClose { group.removeAll() }
    }.catch { e ->
        Log.e(TAG, "Error $action", e)
        throw e
    }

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
     * so after the timeout it carries on, and
     * [ServerTimeoutException.completion] finishes when it does.
     */
    private suspend fun <T> writeWithTimeout(action: String, operation: suspend () -> T): T =
        logged(action) {
            val completion = writeScope.async { operation() }
            // Waits with join, not await, so a write that returns null, as
            // joinGame does for an unknown code, isn't taken for a timeout.
            val isConfirmed = withTimeoutOrNull(SERVER_TIMEOUT_MS) { completion.join() } != null
            if (!isConfirmed) {
                completion.invokeOnCompletion { e ->
                    if (e != null) Log.e(TAG, "Error $action after timeout", e)
                }
                throw ServerTimeoutException(completion)
            }
            completion.await()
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

        /** How long a write waits for the server, and how long a screen
         *  loads before suggesting the connection is the problem. */
        const val SERVER_TIMEOUT_MS = 10_000L

        private const val GAME_CHARACTERS_KEY = "GameCharacters"
        private const val GAMES_KEY = "Games"

        /** Whether the snapshot says the document doesn't exist, but only
         *  from the local cache, as when offline. */
        private fun isUnconfirmedAbsence(snapshot: DocumentSnapshot?): Boolean =
            snapshot != null && !snapshot.exists() && snapshot.metadata.isFromCache

        /** The document a listener received, read with [fromSnapshot], or
         *  null when it doesn't exist. Throws the listener's error. */
        private fun <T> decodeDocument(
            snapshot: DocumentSnapshot?,
            error: Exception?,
            fromSnapshot: (DocumentSnapshot) -> T?,
        ): T? {
            if (error != null) throw error
            if (snapshot == null || !snapshot.exists()) return null
            return fromSnapshot(snapshot)
        }

        fun isPermissionDenied(error: Exception): Boolean =
            error is FirebaseFirestoreException &&
                error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
    }
}
