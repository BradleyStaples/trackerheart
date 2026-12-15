package com.trackerheart.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue

/**
 * A document in `Games/{gameId}`, run by a GM. See docs/data-model.md.
 *
 * Timestamps are nullable because a local snapshot with a pending server
 * timestamp has null for those fields.
 */
data class Game(
    val id: String,
    val name: String,
    val gameMasterName: String,
    /** 0–12. */
    val fear: Int,
    /** Six characters from `0-9A-Z`, claimed in ShareCodes. */
    val shareCode: String,
    /** Firebase Auth uid of the GM who created it. */
    val ownerUid: String,
    val createdAt: Timestamp? = null,
    val lastModifiedAt: Timestamp? = null,
) {
    /** The fields a user can edit. */
    val input: GameInput get() = GameInput(name = name, gameMasterName = gameMasterName, fear = fear)

    companion object {
        /** Read a Game from a DocumentSnapshot by hand, converting Long to Int. */
        fun fromSnapshot(snapshot: DocumentSnapshot): Game? {
            val data = snapshot.data ?: return null
            return Game(
                id = snapshot.id,
                name = data["name"] as String,
                gameMasterName = data["gameMasterName"] as String,
                fear = (data["fear"] as Long).toInt(),
                shareCode = data["shareCode"] as String,
                ownerUid = data["ownerUid"] as String,
                createdAt = data["createdAt"] as? Timestamp,
                lastModifiedAt = data["lastModifiedAt"] as? Timestamp,
            )
        }
    }
}

/**
 * The fields a user edits on a Game. The id, owner, share code and timestamps
 * are set by the repository.
 */
data class GameInput(
    val name: String,
    val gameMasterName: String,
    val fear: Int,
) : java.io.Serializable {
    /** Map for creating a new Game document, with all required fields. */
    fun toCreateMap(shareCode: String, ownerUid: String): Map<String, Any> = mapOf(
        "name" to name,
        "gameMasterName" to gameMasterName,
        "fear" to fear,
        "shareCode" to shareCode,
        "ownerUid" to ownerUid,
        "createdAt" to FieldValue.serverTimestamp(),
        "lastModifiedAt" to FieldValue.serverTimestamp(),
    )

    /** Map for updating an existing Game document, with only the editable fields. */
    fun toUpdateMap(): Map<String, Any> = mapOf(
        "name" to name,
        "gameMasterName" to gameMasterName,
        "fear" to fear,
        "lastModifiedAt" to FieldValue.serverTimestamp(),
    )
}

/** Map for creating a ShareCodes entry in the same batch as a Game. */
fun createShareCodeMap(gameId: String, ownerUid: String): Map<String, Any> = mapOf(
    "gameId" to gameId,
    "ownerUid" to ownerUid,
    "createdAt" to FieldValue.serverTimestamp(),
    "lastModifiedAt" to FieldValue.serverTimestamp(),
)
