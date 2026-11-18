//
//  FirebaseRepository.swift
//  Trackerheart
//

import Foundation
import FirebaseFirestore
import os

/// Reads and writes Firestore following the contract in docs/data-model.md.
/// Mirrors web/src/utils/firestore.ts; the write sequences and batches must
/// match it exactly, because the security rules check them across documents.
///
/// Every call checks for a signed-in user first, since the rules identify
/// users by their uid.
nonisolated final class FirebaseRepository: Sendable {
    static let shared = FirebaseRepository()

    /// How many times `createGame` tries a new share code after a rejected
    /// batch before giving up.
    static let maxShareCodeAttempts = 5

    /// How long a write waits for the server to confirm it before reporting
    /// failure. Offline, Firestore queues writes instead of failing them, so
    /// without this a save would wait until the device reconnects.
    static let serverTimeout: Duration = .seconds(10)

    private let auth: any AuthService
    private let logger = Logger(
        subsystem: Bundle.main.bundleIdentifier ?? "Trackerheart",
        category: "FirebaseRepository"
    )

    init(auth: any AuthService = FirebaseAuthService.shared) {
        self.auth = auth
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
    ///
    /// Throws `ServerTimeout` if the server doesn't confirm the Game in time.
    func createGame(_ input: GameInput) async throws -> String {
        try await write("creating Game") { [self] in
            let uid = try auth.ensureSignedIn()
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
                    [
                        "gameId": gameRef.documentID,
                        "ownerUid": uid,
                        "createdAt": FieldValue.serverTimestamp(),
                        "lastModifiedAt": FieldValue.serverTimestamp(),
                    ],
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
        try await write("updating Game") { [self] in
            _ = try auth.ensureSignedIn()
            try await db.collection("Games").document(gameId)
                .updateData(Self.updateFields(input))
        }
    }

    /// Deletes the Game, its share code and every GameCharacters mapping for
    /// it, all in one batch, so its Characters aren't left pointing at a Game
    /// that no longer exists.
    func deleteGame(id gameId: String) async throws {
        try await write("deleting Game") { [self] in
            let uid = try auth.ensureSignedIn()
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
    ///
    /// Throws `ServerTimeout` if the server doesn't confirm the Character in
    /// time.
    func createCharacter(_ input: CharacterInput) async throws -> String {
        try await write("creating Character") { [self] in
            let uid = try auth.ensureSignedIn()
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
        try await write("updating Character") { [self] in
            _ = try auth.ensureSignedIn()
            try await db.collection("Characters").document(characterId)
                .updateData(Self.updateFields(input))
        }
    }

    /// Deletes the Character and its GameCharacters mapping in one batch, so it
    /// doesn't linger in a Game's character list. The mapping is found by
    /// query because the rules reject deleting one that doesn't exist.
    func deleteCharacter(id characterId: String) async throws {
        try await write("deleting Character") { [self] in
            let uid = try auth.ensureSignedIn()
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
        try await write("joining Game") { [self] in
            let uid = try auth.ensureSignedIn()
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
        try await write("removing Character from Game") { [self] in
            _ = try auth.ensureSignedIn()
            try await db.collection("GameCharacters").document(characterId).delete()
        }
    }

    // MARK: - Deleting an account

    /// Deletes every Game the user owns, then every Character, each with its
    /// own delete's batch, following "Deleting an account" in
    /// docs/data-model.md. The Account screen calls this after the user signs
    /// in again, and only then revokes the Apple token and deletes the
    /// Firebase user.
    ///
    /// Not one atomic write: if a delete fails, a retry queries again and
    /// finds only what's left. Only the document IDs are read, so a document
    /// that no longer decodes can't block the delete.
    func deleteAccountData() async throws {
        try await logging("deleting account data") {
            for gameId in try await ownedDocumentIds("Games") {
                try await deleteGame(id: gameId)
            }
            for characterId in try await ownedDocumentIds("Characters") {
                try await deleteCharacter(id: characterId)
            }
        }
    }

    // MARK: - Live updates
    //
    // Each stream yields the current data as soon as it's available and again
    // on every change. It signs in first, then starts its snapshot listeners.
    // Ending the stream, whether the task iterating it is cancelled or an
    // error ends it, removes every listener, including any that start after
    // it ended. Firestore stops a listener after its first error, so errors
    // end the stream.
    //
    // Firestore calls listeners one at a time on the main queue, so the state
    // each stream keeps between callbacks is only touched from there.
    //
    // Offline, Firestore reports a document it hasn't cached as missing, so a
    // stream only reports that something doesn't exist once the server
    // confirms it. Until then, and so while offline, it waits.

    /// Follows the Game, yielding `nil` when it doesn't exist or belongs to
    /// another user.
    func ownedGameUpdates(id gameId: String) -> AsyncThrowingStream<Game?, any Error> {
        listen("following Game") { uid, group in
            let gameRef = self.db.collection("Games").document(gameId)
            group.add(gameRef.addSnapshotListener { snapshot, error in
                if Self.isUnconfirmedAbsence(snapshot) { return }
                do {
                    let game = try Self.decodeDocument(snapshot, error, as: Game.self)
                    group.yield(game?.ownerUid == uid ? game : nil)
                } catch {
                    group.finish(throwing: error)
                }
            }, forKey: gameRef.path)
        }
    }

    /// Follows the Character, yielding `nil` when it doesn't exist or belongs
    /// to another user. The rules reject reading either one, so a rejection
    /// counts as not found; it also stops the listener, so the stream ends
    /// after yielding `nil`.
    func ownedCharacterUpdates(id characterId: String) -> AsyncThrowingStream<Character?, any Error> {
        listen("following Character") { uid, group in
            let characterRef = self.db.collection("Characters").document(characterId)
            group.add(characterRef.addSnapshotListener { snapshot, error in
                if Self.isUnconfirmedAbsence(snapshot) { return }
                do {
                    let character = try Self.decodeDocument(snapshot, error, as: Character.self)
                    group.yield(character?.ownerUid == uid ? character : nil)
                } catch let caught where Self.isPermissionDenied(caught) {
                    group.yield(nil)
                    group.finish()
                } catch {
                    group.finish(throwing: error)
                }
            }, forKey: characterRef.path)
        }
    }

    /// Follows the Character's Game as it changes, including when the
    /// Character joins, leaves or switches Games: it follows the Character's
    /// GameCharacters mapping, then the Game it names. Yields `nil` when the
    /// Character isn't in a Game.
    func gameUpdates(forCharacterId characterId: String) -> AsyncThrowingStream<Game?, any Error> {
        listen("following Game for Character") { uid, group in
            // false until the first mapping snapshot, so a Character that
            // isn't in a Game still gets reported
            var hasMappingSnapshot = false
            var currentGameId: String?
            let gameKey = "Games"

            let mappingQuery = self.db.collection("GameCharacters")
                .whereField("characterId", isEqualTo: characterId)
                .whereField("playerUid", isEqualTo: uid)
            // With metadata changes, so the server confirming an empty cached
            // result arrives as its own snapshot; without them, Firestore
            // sends nothing when the server agrees with the cache, and a
            // Character that isn't in a Game would never be reported. The
            // check against `currentGameId` drops the repeats.
            group.add(mappingQuery.addSnapshotListener(includeMetadataChanges: true) { snapshot, error in
                if let error {
                    group.finish(throwing: error)
                    return
                }
                guard let snapshot,
                      !(snapshot.metadata.isFromCache && snapshot.documents.isEmpty)
                else { return }
                let gameId = snapshot.documents.first?.get("gameId") as? String
                if hasMappingSnapshot && gameId == currentGameId { return }
                hasMappingSnapshot = true
                currentGameId = gameId

                guard let gameId else {
                    group.remove(forKey: gameKey)
                    group.yield(nil)
                    return
                }
                // Replaces, and so removes, the previous Game's listener.
                group.add(self.db.collection("Games").document(gameId).addSnapshotListener { snapshot, error in
                    if Self.isUnconfirmedAbsence(snapshot) { return }
                    do {
                        group.yield(try Self.decodeDocument(snapshot, error, as: Game.self))
                    } catch {
                        group.finish(throwing: error)
                    }
                }, forKey: gameKey)
            }, forKey: "GameCharacters")
        }
    }

    /// Follows the Characters in the GM's Game as they change, including when
    /// Characters join or leave, sorted by ID. Each Character gets its own
    /// listener, added and removed as GameCharacters mappings come and go,
    /// because the rules only let the GM read them one document at a time.
    func charactersInGameUpdates(gameId: String) -> AsyncThrowingStream<[Character], any Error> {
        listen("following Characters in Game") { uid, group in
            // The Characters being followed, and those whose first snapshot
            // has arrived.
            var followedIds: Set<String> = []
            var characters: [String: Character] = [:]

            // Waits until every Character has loaded, so the list doesn't
            // fill in one at a time.
            func report() {
                guard characters.count == followedIds.count else { return }
                group.yield(characters.sorted { $0.key < $1.key }.map(\.value))
            }

            func characterRef(_ characterId: String) -> DocumentReference {
                self.db.collection("Characters").document(characterId)
            }

            func stopFollowing(_ characterId: String) {
                group.remove(forKey: characterRef(characterId).path)
                followedIds.remove(characterId)
                characters[characterId] = nil
            }

            func follow(_ characterId: String) {
                followedIds.insert(characterId)
                let ref = characterRef(characterId)
                group.add(ref.addSnapshotListener { snapshot, error in
                    do {
                        if let character = try Self.decodeDocument(snapshot, error, as: Character.self) {
                            characters[characterId] = character
                        } else {
                            stopFollowing(characterId)
                        }
                    } catch let caught where Self.isPermissionDenied(caught) {
                        // Expected when the Character leaves the Game before
                        // its mapping's removal reaches this listener.
                        stopFollowing(characterId)
                    } catch {
                        group.finish(throwing: error)
                        return
                    }
                    report()
                }, forKey: ref.path)
            }

            let mappingQuery = self.db.collection("GameCharacters")
                .whereField("gameId", isEqualTo: gameId)
                .whereField("gmUid", isEqualTo: uid)
            group.add(mappingQuery.addSnapshotListener { snapshot, error in
                if let error {
                    group.finish(throwing: error)
                    return
                }
                guard let snapshot else { return }
                let characterIds = Set(snapshot.documents.compactMap {
                    $0.get("characterId") as? String
                })
                for characterId in followedIds.subtracting(characterIds) {
                    stopFollowing(characterId)
                }
                for characterId in characterIds.subtracting(followedIds) {
                    follow(characterId)
                }
                report()
            }, forKey: "GameCharacters")
        }
    }

    // MARK: - Helpers

    /// Makes a stream that checks for a signed-in user, then calls `start`
    /// with the uid to add its listeners to the group. Ending the stream
    /// removes them all.
    private func listen<Element: Sendable>(
        _ action: String,
        start: @escaping @Sendable (_ uid: String, _ group: ListenerGroup<Element>) -> Void
    ) -> AsyncThrowingStream<Element, any Error> {
        let (stream, continuation) = AsyncThrowingStream.makeStream(of: Element.self)
        let group = ListenerGroup(continuation: continuation, action: action, logger: logger)
        continuation.onTermination = { _ in group.removeAll() }
        do {
            start(try auth.ensureSignedIn(), group)
        } catch {
            group.finish(throwing: error)
        }
        return stream
    }

    /// Whether the snapshot says the document doesn't exist, but only from the
    /// local cache, as when offline.
    private static func isUnconfirmedAbsence(_ snapshot: DocumentSnapshot?) -> Bool {
        guard let snapshot else { return false }
        return !snapshot.exists && snapshot.metadata.isFromCache
    }

    /// The document a listener received, decoded, or `nil` when it doesn't
    /// exist. Throws the listener's error.
    private static func decodeDocument<T: Decodable>(
        _ snapshot: DocumentSnapshot?,
        _ error: (any Error)?,
        as type: T.Type
    ) throws -> T? {
        if let error { throw error }
        guard let snapshot, snapshot.exists else { return nil }
        return try snapshot.data(as: T.self)
    }

    private func queryOwnedBy<T: Decodable>(
        _ collectionName: String,
        as type: T.Type
    ) async throws -> [T] {
        let uid = try auth.ensureSignedIn()
        let snapshot = try await db.collection(collectionName)
            .whereField("ownerUid", isEqualTo: uid)
            .getDocuments()
        return try snapshot.documents.map { try $0.data(as: T.self) }
    }

    private func ownedDocumentIds(_ collectionName: String) async throws -> [String] {
        let uid = try auth.ensureSignedIn()
        let snapshot = try await db.collection(collectionName)
            .whereField("ownerUid", isEqualTo: uid)
            .getDocuments()
        return snapshot.documents.map(\.documentID)
    }

    /// The editable fields plus `lastModifiedAt` as a server timestamp, for
    /// updating a Game or Character.
    private static func updateFields<Input: Encodable>(_ input: Input) throws -> [String: Any] {
        var fields = try Firestore.Encoder().encode(input)
        fields["lastModifiedAt"] = FieldValue.serverTimestamp()
        return fields
    }

    /// Runs a write, logging any failure, and throws `ServerTimeout` if the
    /// server hasn't confirmed it within `serverTimeout`.
    ///
    /// Offline, Firestore applies writes to its local cache, so listeners see
    /// them straight away, and keeps them queued until it reconnects; their
    /// `await` doesn't return until then. A queued write can't be cancelled,
    /// so after the timeout it carries on, and `ServerTimeout.completion`
    /// finishes when it does.
    private func write<T: Sendable>(
        _ action: String,
        _ operation: @escaping @Sendable () async throws -> T
    ) async throws -> T {
        try await logging(action) {
            let completion = Task { try await operation() }
            return try await withCheckedThrowingContinuation { continuation in
                // Whichever finishes first, the write or the timer, resumes
                // the caller; the other is ignored.
                let caller = OSAllocatedUnfairLock<CheckedContinuation<T, any Error>?>(
                    initialState: continuation
                )
                @Sendable func resume(with result: Result<T, any Error>) {
                    caller.withLock { pending in
                        defer { pending = nil }
                        return pending
                    }?.resume(with: result)
                }
                let timer = Task {
                    guard (try? await Task.sleep(for: Self.serverTimeout)) != nil else { return }
                    resume(with: .failure(ServerTimeout(completion: completion)))
                }
                Task {
                    do {
                        resume(with: .success(try await completion.value))
                    } catch {
                        resume(with: .failure(error))
                    }
                    timer.cancel()
                }
            }
        }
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

    // MARK: - Signing out

    /// Deletes Firestore's on-disk cache, so the next user to sign in on this
    /// device can't read the last user's Games and Characters from it, as the
    /// web app's memory-only cache never keeps them. Call after signing out.
    ///
    /// The cache can only be cleared once its instance is terminated, which
    /// stops its listeners and drops writes the server hasn't confirmed; those
    /// already showed as failed saves. The next `Firestore.firestore()` starts
    /// a new, empty instance. A failure is only logged, since the user is
    /// signed out either way.
    func clearLocalCache() async {
        let db = db
        do {
            try await db.terminate()
            try await db.clearPersistence()
        } catch {
            logger.error("Error clearing the local cache: \(error)")
        }
    }

    static func isPermissionDenied(_ error: any Error) -> Bool {
        let error = error as NSError
        return error.domain == FirestoreErrorDomain
            && error.code == FirestoreErrorCode.permissionDenied.rawValue
    }
}

/// The snapshot listeners feeding one stream, so they can all be removed when
/// it ends, keyed so a listener can be replaced or removed on its own.
///
/// Firestore calls listeners on the main queue, but a stream can end on any
/// thread, so the registrations are locked.
nonisolated private final class ListenerGroup<Element: Sendable>: @unchecked Sendable {
    private let continuation: AsyncThrowingStream<Element, any Error>.Continuation
    private let action: String
    private let logger: Logger
    private let lock = NSLock()
    private var isStopped = false
    private var registrations: [String: any ListenerRegistration] = [:]

    init(
        continuation: AsyncThrowingStream<Element, any Error>.Continuation,
        action: String,
        logger: Logger
    ) {
        self.continuation = continuation
        self.action = action
        self.logger = logger
    }

    func yield(_ element: Element) {
        continuation.yield(element)
    }

    /// Ends the stream, which removes every listener. Logs the error, if any,
    /// like the repository's other calls.
    func finish(throwing error: (any Error)? = nil) {
        if let error {
            logger.error("Error \(self.action, privacy: .public): \(error)")
        }
        continuation.finish(throwing: error)
    }

    /// Keeps the listener under `key`, removing any listener it replaces. If
    /// the stream has already ended, removes it straight away.
    func add(_ registration: any ListenerRegistration, forKey key: String) {
        let unwanted = lock.withLock { () -> (any ListenerRegistration)? in
            if isStopped { return registration }
            defer { registrations[key] = registration }
            return registrations[key]
        }
        unwanted?.remove()
    }

    func remove(forKey key: String) {
        lock.withLock { registrations.removeValue(forKey: key) }?.remove()
    }

    /// Removes every listener, and any added later.
    func removeAll() {
        let all = lock.withLock {
            isStopped = true
            defer { registrations = [:] }
            return Array(registrations.values)
        }
        for registration in all {
            registration.remove()
        }
    }
}

nonisolated enum RepositoryError: Error, Equatable {
    /// The Game doesn't exist or belongs to another user.
    case gameNotFound
}

/// The server didn't confirm a write in time, usually because the device is
/// offline. Firestore keeps the write queued and sends it once it reconnects;
/// `completion` finishes then, with the write's result.
nonisolated struct ServerTimeout<Value: Sendable>: Error {
    let completion: Task<Value, any Error>
}
