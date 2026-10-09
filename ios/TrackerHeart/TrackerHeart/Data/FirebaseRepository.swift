//
//  FirebaseRepository.swift
//  TrackerHeart
//

import Foundation
import FirebaseFirestore
import os

/// Reads and writes Firestore following the contract in docs/data-model.md.
/// Mirrors web/src/utils/firestore.ts; the write sequences and batches must
/// match it exactly, because the security rules check them across documents.
///
/// Every call signs in first, since the rules identify users by their uid.
nonisolated final class FirebaseRepository: Sendable {
    static let shared = FirebaseRepository()

    /// How many times `createGame` tries a new share code after a rejected
    /// batch before giving up.
    static let maxShareCodeAttempts = 5

    private let signIn: SignIn
    private let logger = Logger(
        subsystem: Bundle.main.bundleIdentifier ?? "TrackerHeart",
        category: "FirebaseRepository"
    )

    init(signIn: SignIn = .shared) {
        self.signIn = signIn
    }

    /// `Firestore` isn't Sendable, so it's looked up when needed rather than
    /// stored. The SDK returns the same instance every time.
    private var db: Firestore { Firestore.firestore() }

    // MARK: - Queries

    /// The current user's Games. The rules only allow queries filtered on
    /// `ownerUid == uid`.
    func getGamesForCurrentUser() async throws -> [Game] {
        try await logging("fetching Games for user") {
            try await queryOwnedBy("Games", as: Game.self)
        }
    }

    /// The current user's Characters. The rules only allow queries filtered on
    /// `ownerUid == uid`.
    func getCharactersForCurrentUser() async throws -> [Character] {
        try await logging("fetching Characters for user") {
            try await queryOwnedBy("Characters", as: Character.self)
        }
    }

    // MARK: - Games

    /// Creates a Game and claims a share code for it, returning the new Game's
    /// ID.
    ///
    /// The Game and its ShareCodes entry are written in one batch, which the
    /// rules reject if the code already belongs to another Game. Codes already
    /// in use are skipped before writing, so a rejection is almost always a
    /// real error rather than a collision; it's retried anyway in case two GMs
    /// drew the same code at once.
    ///
    /// `createdAt` and `lastModifiedAt` are server timestamps, so devices with
    /// wrong or skewed clocks can't corrupt them.
    func createGame(_ input: GameInput) async throws -> String {
        try await logging("creating Game") {
            let uid = try await signIn.ensureSignedIn()
            // As in the web app, skipped codes count as attempts, but only a
            // rejected batch ends the loop.
            var attempt = 0
            while true {
                attempt += 1
                let shareCode = try ShareCode.generate()
                let shareCodeRef = db.collection("ShareCodes").document(shareCode)
                if try await shareCodeRef.getDocument().exists { continue }

                let gameRef = db.collection("Games").document()
                let game = Game(input: input, shareCode: shareCode, ownerUid: uid)
                let batch = db.batch()
                try batch.setData(from: game, forDocument: gameRef)
                batch.setData(
                    ["gameId": gameRef.documentID, "ownerUid": uid],
                    forDocument: shareCodeRef
                )
                do {
                    try await batch.commit()
                    return gameRef.documentID
                } catch {
                    if !Self.isPermissionDenied(error)
                        || attempt >= Self.maxShareCodeAttempts {
                        throw error
                    }
                }
            }
        }
    }

    /// Updates the editable fields. `ownerUid` and `shareCode` are deliberately
    /// not editable after creation.
    func updateGame(id gameId: String, _ input: GameInput) async throws {
        try await logging("updating Game") {
            _ = try await signIn.ensureSignedIn()
            try await db.collection("Games").document(gameId)
                .updateData(Self.updateFields(input))
        }
    }

    /// Deletes the Game, its share code and every GameCharacters mapping for
    /// it, all in one batch, so its Characters aren't left pointing at a Game
    /// that no longer exists.
    func deleteGame(id gameId: String) async throws {
        try await logging("deleting Game") {
            let uid = try await signIn.ensureSignedIn()
            let gameRef = db.collection("Games").document(gameId)
            let gameSnapshot = try await gameRef.getDocument()
            guard gameSnapshot.exists,
                  gameSnapshot.get("ownerUid") as? String == uid,
                  let shareCode = gameSnapshot.get("shareCode") as? String
            else {
                throw RepositoryError.gameNotFound
            }

            let mappings = try await db.collection("GameCharacters")
                .whereField("gameId", isEqualTo: gameId)
                .whereField("gmUid", isEqualTo: uid)
                .getDocuments()
            let batch = db.batch()
            batch.deleteDocument(gameRef)
            batch.deleteDocument(db.collection("ShareCodes").document(shareCode))
            for mapping in mappings.documents {
                batch.deleteDocument(mapping.reference)
            }
            try await batch.commit()
        }
    }

    // MARK: - Characters

    /// Creates a Character, returning its ID. `createdAt` and `lastModifiedAt`
    /// are server timestamps, so devices with wrong or skewed clocks can't
    /// corrupt them.
    func createCharacter(_ input: CharacterInput) async throws -> String {
        try await logging("creating Character") {
            let uid = try await signIn.ensureSignedIn()
            let characterRef = db.collection("Characters").document()
            let character = Character(input: input, ownerUid: uid)
            // setData(from:) has no async variant, so encode first to await
            // the write.
            try await characterRef.setData(Firestore.Encoder().encode(character))
            return characterRef.documentID
        }
    }

    /// Updates the editable fields. `ownerUid` is deliberately not editable
    /// after creation.
    func updateCharacter(id characterId: String, _ input: CharacterInput) async throws {
        try await logging("updating Character") {
            _ = try await signIn.ensureSignedIn()
            try await db.collection("Characters").document(characterId)
                .updateData(Self.updateFields(input))
        }
    }

    /// Deletes the Character and its GameCharacters mapping in one batch, so it
    /// doesn't linger in a Game's character list. The mapping is found by
    /// query because the rules reject deleting one that doesn't exist.
    func deleteCharacter(id characterId: String) async throws {
        try await logging("deleting Character") {
            let uid = try await signIn.ensureSignedIn()
            let mappings = try await db.collection("GameCharacters")
                .whereField("characterId", isEqualTo: characterId)
                .whereField("playerUid", isEqualTo: uid)
                .getDocuments()
            let batch = db.batch()
            batch.deleteDocument(db.collection("Characters").document(characterId))
            for mapping in mappings.documents {
                batch.deleteDocument(mapping.reference)
            }
            try await batch.commit()
        }
    }

    // MARK: - Joining and leaving Games

    /// Links the Character to the Game with the given share code, which may
    /// have any case and spaces. Returns the Game, or `nil` when no Game has
    /// that share code.
    ///
    /// The mapping's document ID is the Character's ID, since a Character
    /// plays in one Game at a time. Joining another Game replaces the previous
    /// mapping, and joining twice is harmless; both count as a fresh create,
    /// so `createdAt` and `lastModifiedAt` are reset each time. The share code
    /// is stored so the rules can confirm the player was invited.
    func joinGame(characterId: String, shareCode: String) async throws -> Game? {
        try await logging("joining Game") {
            let uid = try await signIn.ensureSignedIn()
            guard let shareCode = ShareCode.normalize(shareCode) else { return nil }

            let shareCodeSnapshot = try await db.collection("ShareCodes")
                .document(shareCode).getDocument()
            guard shareCodeSnapshot.exists,
                  let gameId = shareCodeSnapshot.get("gameId") as? String,
                  let gmUid = shareCodeSnapshot.get("ownerUid") as? String
            else {
                return nil
            }

            let gameSnapshot = try await db.collection("Games")
                .document(gameId).getDocument()
            guard gameSnapshot.exists else { return nil }
            let game = try gameSnapshot.data(as: Game.self)

            try await db.collection("GameCharacters").document(characterId).setData([
                "characterId": characterId,
                "gameId": gameId,
                "playerUid": uid,
                "gmUid": gmUid,
                "shareCode": shareCode,
                "createdAt": FieldValue.serverTimestamp(),
                "lastModifiedAt": FieldValue.serverTimestamp(),
            ])
            return game
        }
    }

    /// Removes the Character from its Game. Used both by the player leaving
    /// and by the GM removing the Character.
    func removeCharacterFromGame(characterId: String) async throws {
        try await logging("removing Character from Game") {
            _ = try await signIn.ensureSignedIn()
            try await db.collection("GameCharacters").document(characterId).delete()
        }
    }

    // MARK: - Helpers

    private func queryOwnedBy<T: Decodable>(
        _ collectionName: String,
        as type: T.Type
    ) async throws -> [T] {
        let uid = try await signIn.ensureSignedIn()
        let snapshot = try await db.collection(collectionName)
            .whereField("ownerUid", isEqualTo: uid)
            .getDocuments()
        return try snapshot.documents.map { try $0.data(as: T.self) }
    }

    /// The editable fields plus `lastModifiedAt` as a server timestamp, for
    /// updating a Game or Character.
    private static func updateFields<Input: Encodable>(_ input: Input) throws -> [String: Any] {
        var fields = try Firestore.Encoder().encode(input)
        fields["lastModifiedAt"] = FieldValue.serverTimestamp()
        return fields
    }

    /// Logs a failed operation before passing its error on, like the web app.
    private func logging<T>(
        _ action: String,
        _ operation: () async throws -> T
    ) async throws -> T {
        do {
            return try await operation()
        } catch {
            logger.error("Error \(action, privacy: .public): \(error)")
            throw error
        }
    }

    static func isPermissionDenied(_ error: any Error) -> Bool {
        let error = error as NSError
        return error.domain == FirestoreErrorDomain
            && error.code == FirestoreErrorCode.permissionDenied.rawValue
    }
}

nonisolated enum RepositoryError: Error, Equatable {
    /// The Game doesn't exist or belongs to another user.
    case gameNotFound
}
