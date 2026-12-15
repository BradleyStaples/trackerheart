package com.trackerheart.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue

/**
 * A document in `Characters/{characterId}`, owned by a player.
 * See docs/data-model.md.
 *
 * `hitPoints`, `stress` and `armorSlots` count marked slots out of their max.
 * Timestamps are nullable because a local snapshot with a pending server
 * timestamp has null for those fields.
 */
data class Character(
    val id: String,
    val name: String,
    val playerName: String,
    /** 0–6. */
    val hope: Int,
    /** 0–`maxStress`. */
    val stress: Int,
    /** 0–12. */
    val maxStress: Int,
    /** 0–`maxHitPoints`. */
    val hitPoints: Int,
    /** 0–12. */
    val maxHitPoints: Int,
    /** 0–`maxArmorSlots`. */
    val armorSlots: Int,
    /** 0–12. */
    val maxArmorSlots: Int,
    /** Firebase Auth uid of the player who created it. */
    val ownerUid: String,
    val createdAt: Timestamp? = null,
    val lastModifiedAt: Timestamp? = null,
) {
    /** The fields a user can edit. */
    val input: CharacterInput
        get() = CharacterInput(
            name = name,
            playerName = playerName,
            hope = hope,
            stress = stress,
            maxStress = maxStress,
            hitPoints = hitPoints,
            maxHitPoints = maxHitPoints,
            armorSlots = armorSlots,
            maxArmorSlots = maxArmorSlots,
        )

    companion object {
        /** Read a Character from a DocumentSnapshot by hand, converting Long to Int. */
        fun fromSnapshot(snapshot: DocumentSnapshot): Character? {
            val data = snapshot.data ?: return null
            return Character(
                id = snapshot.id,
                name = data["name"] as String,
                playerName = data["playerName"] as String,
                hope = (data["hope"] as Long).toInt(),
                stress = (data["stress"] as Long).toInt(),
                maxStress = (data["maxStress"] as Long).toInt(),
                hitPoints = (data["hitPoints"] as Long).toInt(),
                maxHitPoints = (data["maxHitPoints"] as Long).toInt(),
                armorSlots = (data["armorSlots"] as Long).toInt(),
                maxArmorSlots = (data["maxArmorSlots"] as Long).toInt(),
                ownerUid = data["ownerUid"] as String,
                createdAt = data["createdAt"] as? Timestamp,
                lastModifiedAt = data["lastModifiedAt"] as? Timestamp,
            )
        }
    }
}

/**
 * The fields a user edits on a Character. The id, owner and timestamps are
 * set by the repository.
 */
data class CharacterInput(
    val name: String,
    val playerName: String,
    val hope: Int,
    val stress: Int,
    val maxStress: Int,
    val hitPoints: Int,
    val maxHitPoints: Int,
    val armorSlots: Int,
    val maxArmorSlots: Int,
) : java.io.Serializable {
    /** Map for creating a new Character document, with all required fields. */
    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "name" to name,
        "playerName" to playerName,
        "hope" to hope,
        "stress" to stress,
        "maxStress" to maxStress,
        "hitPoints" to hitPoints,
        "maxHitPoints" to maxHitPoints,
        "armorSlots" to armorSlots,
        "maxArmorSlots" to maxArmorSlots,
        "ownerUid" to ownerUid,
        "createdAt" to FieldValue.serverTimestamp(),
        "lastModifiedAt" to FieldValue.serverTimestamp(),
    )

    /** Map for updating an existing Character document, with only the editable fields. */
    fun toUpdateMap(): Map<String, Any> = mapOf(
        "name" to name,
        "playerName" to playerName,
        "hope" to hope,
        "stress" to stress,
        "maxStress" to maxStress,
        "hitPoints" to hitPoints,
        "maxHitPoints" to maxHitPoints,
        "armorSlots" to armorSlots,
        "maxArmorSlots" to maxArmorSlots,
        "lastModifiedAt" to FieldValue.serverTimestamp(),
    )
}
