//
//  Game.swift
//  Trackerheart
//

import Foundation
import FirebaseFirestore

/// A document in `Games/{gameId}`, run by a GM. See "`Games/{gameId}`" in
/// docs/data-model.md.
///
/// Encode with `Firestore.Encoder`: it skips `id`, and writes
/// `FieldValue.serverTimestamp()` for a `nil` timestamp, which is what the
/// rules expect when a Game is created.
///
/// The ID and timestamps are stored as Firestore's `DocumentID` and
/// `ServerTimestamp` values rather than with `@DocumentID` and
/// `@ServerTimestamp`, because the compiler rejects those property wrappers
/// in a `nonisolated` Sendable struct ("'nonisolated' cannot be applied to
/// mutable stored properties"). Firestore's encoder and decoder handle them
/// the same way either way.
nonisolated struct Game: Codable, Equatable, Sendable {
    private var _id: DocumentID<String>
    var name: String
    var gameMasterName: String
    /// 0–12.
    var fear: Int
    /// Six characters from `0-9A-Z`, claimed in `ShareCodes`. Not editable.
    var shareCode: String
    /// Firebase Auth uid of the GM who created it. Not editable.
    var ownerUid: String
    private var _createdAt: ServerTimestamp<Date>
    private var _lastModifiedAt: ServerTimestamp<Date>

    private enum CodingKeys: String, CodingKey {
        case _id = "id"
        case name, gameMasterName, fear, shareCode, ownerUid
        case _createdAt = "createdAt"
        case _lastModifiedAt = "lastModifiedAt"
    }

    /// A new, unsaved Game, ready to encode for creation. Fakes of the
    /// repository pass an `id` to stand in for a saved Game.
    init(input: GameInput, shareCode: String, ownerUid: String, id: String? = nil) {
        _id = DocumentID(wrappedValue: id)
        name = input.name
        gameMasterName = input.gameMasterName
        fear = input.fear
        self.shareCode = shareCode
        self.ownerUid = ownerUid
        _createdAt = ServerTimestamp(wrappedValue: nil)
        _lastModifiedAt = ServerTimestamp(wrappedValue: nil)
    }

    /// The auto-generated document ID, filled in when the Game is read and
    /// `nil` before it's saved. Never encoded as a field.
    var id: String? { _id.wrappedValue }
    /// Set by the server on create; `nil` before the Game is saved.
    var createdAt: Date? { _createdAt.wrappedValue }
    /// Set by the server on every write; `nil` before the Game is saved.
    var lastModifiedAt: Date? { _lastModifiedAt.wrappedValue }

    /// The fields a user can edit.
    var input: GameInput {
        GameInput(name: name, gameMasterName: gameMasterName, fear: fear)
    }
}

/// The fields a user edits on a Game. The id, owner, share code and timestamps
/// are set by the repository.
nonisolated struct GameInput: Codable, Equatable, Sendable {
    var name: String
    var gameMasterName: String
    var fear: Int
}
