//
//  Character.swift
//  TrackerHeart
//

import Foundation
import FirebaseFirestore

/// A document in `Characters/{characterId}`, owned by a player. See
/// "`Characters/{characterId}`" in docs/data-model.md.
///
/// Encode with `Firestore.Encoder`: it skips `id`, and writes
/// `FieldValue.serverTimestamp()` for a `nil` timestamp, which is what the
/// rules expect when a Character is created. The ID and timestamps are stored
/// without property wrappers for the same reason as in `Game`.
///
/// `hitPoints`, `stress` and `armorSlots` count marked slots out of their max.
nonisolated struct Character: Codable, Equatable, Sendable {
    private var _id: DocumentID<String>
    var name: String
    var playerName: String
    /// 0–6.
    var hope: Int
    /// 0–`maxStress`.
    var stress: Int
    /// 0–12.
    var maxStress: Int
    /// 0–`maxHitPoints`.
    var hitPoints: Int
    /// 0–12.
    var maxHitPoints: Int
    /// 0–`maxArmorSlots`.
    var armorSlots: Int
    /// 0–12.
    var maxArmorSlots: Int
    /// Firebase Auth uid of the player who created it. Not editable.
    var ownerUid: String
    private var _createdAt: ServerTimestamp<Date>
    private var _lastModifiedAt: ServerTimestamp<Date>

    private enum CodingKeys: String, CodingKey {
        case _id = "id"
        case name, playerName, hope, stress, maxStress, hitPoints, maxHitPoints
        case armorSlots, maxArmorSlots, ownerUid
        case _createdAt = "createdAt"
        case _lastModifiedAt = "lastModifiedAt"
    }

    /// A new, unsaved Character, ready to encode for creation. Fakes of the
    /// repository pass an `id` to stand in for a saved Character.
    init(input: CharacterInput, ownerUid: String, id: String? = nil) {
        _id = DocumentID(wrappedValue: id)
        name = input.name
        playerName = input.playerName
        hope = input.hope
        stress = input.stress
        maxStress = input.maxStress
        hitPoints = input.hitPoints
        maxHitPoints = input.maxHitPoints
        armorSlots = input.armorSlots
        maxArmorSlots = input.maxArmorSlots
        self.ownerUid = ownerUid
        _createdAt = ServerTimestamp(wrappedValue: nil)
        _lastModifiedAt = ServerTimestamp(wrappedValue: nil)
    }

    /// The auto-generated document ID, filled in when the Character is read
    /// and `nil` before it's saved. Never encoded as a field.
    var id: String? { _id.wrappedValue }
    /// Set by the server on create; `nil` before the Character is saved.
    var createdAt: Date? { _createdAt.wrappedValue }
    /// Set by the server on every write; `nil` before the Character is saved.
    var lastModifiedAt: Date? { _lastModifiedAt.wrappedValue }

    /// The fields a user can edit.
    var input: CharacterInput {
        CharacterInput(
            name: name,
            playerName: playerName,
            hope: hope,
            stress: stress,
            maxStress: maxStress,
            hitPoints: hitPoints,
            maxHitPoints: maxHitPoints,
            armorSlots: armorSlots,
            maxArmorSlots: maxArmorSlots
        )
    }
}

/// The fields a user edits on a Character. The id, owner and timestamps are
/// set by the repository.
nonisolated struct CharacterInput: Codable, Equatable, Sendable {
    var name: String
    var playerName: String
    var hope: Int
    var stress: Int
    var maxStress: Int
    var hitPoints: Int
    var maxHitPoints: Int
    var armorSlots: Int
    var maxArmorSlots: Int
}
