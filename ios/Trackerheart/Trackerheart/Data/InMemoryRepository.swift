//
//  InMemoryRepository.swift
//  Trackerheart
//

#if DEBUG
import Foundation

/// A repository that keeps everything in memory for one launch, for UI tests,
/// so they don't write to Firebase. Launch the app with `launchArgument` to
/// use it. Debug builds only.
///
/// It follows the same rules as `FirebaseRepository`: one user owns
/// everything, deleting a Game frees its Invite Code and removes its
/// Characters, and every stream yields the current data straight away and
/// again after every write.
nonisolated final class InMemoryRepository: Repository, @unchecked Sendable {
    static let launchArgument = "-useInMemoryRepository"

    /// The uid that owns everything, which `InMemoryAuthService` signs in as.
    static let ownerUid = "in-memory-user"

    private struct State {
        var games: [String: Game] = [:]
        var characters: [String: Character] = [:]
        /// Game IDs, keyed by Character ID, like GameCharacters.
        var gameIdsByCharacterId: [String: String] = [:]
        /// Called after every write, one per open stream.
        var observers: [UUID: @Sendable () -> Void] = [:]
    }

    private let lock = NSLock()
    private var state = State()

    // MARK: - Queries

    func getGamesForCurrentUser() async throws -> [Game] {
        read { Array($0.games.values) }
    }

    func getCharactersForCurrentUser() async throws -> [Character] {
        read { Array($0.characters.values) }
    }

    // MARK: - Games

    func createGame(_ input: GameInput) async throws -> String {
        let shareCode = try ShareCode.generate()
        let id = UUID().uuidString
        write {
            $0.games[id] = Game(input: input, shareCode: shareCode, ownerUid: Self.ownerUid, id: id)
        }
        return id
    }

    func updateGame(id gameId: String, _ input: GameInput) async throws {
        write {
            guard let game = $0.games[gameId] else { return }
            $0.games[gameId] = Game(input: input, shareCode: game.shareCode, ownerUid: game.ownerUid, id: gameId)
        }
    }

    func deleteGame(id gameId: String) async throws {
        write {
            $0.games[gameId] = nil
            $0.gameIdsByCharacterId = $0.gameIdsByCharacterId.filter { $0.value != gameId }
        }
    }

    // MARK: - Characters

    func createCharacter(_ input: CharacterInput) async throws -> String {
        let id = UUID().uuidString
        write {
            $0.characters[id] = Character(input: input, ownerUid: Self.ownerUid, id: id)
        }
        return id
    }

    func updateCharacter(id characterId: String, _ input: CharacterInput) async throws {
        write {
            guard $0.characters[characterId] != nil else { return }
            $0.characters[characterId] = Character(input: input, ownerUid: Self.ownerUid, id: characterId)
        }
    }

    func deleteCharacter(id characterId: String) async throws {
        write {
            $0.characters[characterId] = nil
            $0.gameIdsByCharacterId[characterId] = nil
        }
    }

    // MARK: - Joining and leaving Games

    func joinGame(characterId: String, shareCode: String) async throws -> Game? {
        guard let shareCode = ShareCode.normalize(shareCode) else { return nil }
        return write { state -> Game? in
            guard let game = state.games.values.first(where: { $0.shareCode == shareCode }),
                  let gameId = game.id
            else { return nil }
            state.gameIdsByCharacterId[characterId] = gameId
            return game
        }
    }

    func removeCharacterFromGame(characterId: String) async throws {
        write { $0.gameIdsByCharacterId[characterId] = nil }
    }

    // MARK: - Live updates

    func ownedGameUpdates(id gameId: String) -> AsyncThrowingStream<Game?, any Error> {
        updates { $0.games[gameId] }
    }

    func ownedCharacterUpdates(id characterId: String) -> AsyncThrowingStream<Character?, any Error> {
        updates { $0.characters[characterId] }
    }

    func gameUpdates(forCharacterId characterId: String) -> AsyncThrowingStream<Game?, any Error> {
        updates { state in
            state.gameIdsByCharacterId[characterId].flatMap { state.games[$0] }
        }
    }

    func charactersInGameUpdates(gameId: String) -> AsyncThrowingStream<[Character], any Error> {
        updates { state in
            state.gameIdsByCharacterId
                .filter { $0.value == gameId }
                .keys
                .sorted()
                .compactMap { state.characters[$0] }
        }
    }

    // MARK: - Deleting an account

    /// One user owns everything, so this deletes everything.
    func deleteAccountData() async throws {
        write {
            $0.games = [:]
            $0.characters = [:]
            $0.gameIdsByCharacterId = [:]
        }
    }

    // MARK: - Signing out

    /// Nothing to do: the data stands in for the server's, not a device's
    /// cache, so it's kept for the next sign-in.
    func clearLocalCache() async {}

    // MARK: - Helpers

    private func read<T>(_ body: (State) -> T) -> T {
        lock.withLock { body(state) }
    }

    /// Changes the state, then tells every open stream.
    @discardableResult
    private func write<T>(_ body: (inout State) -> T) -> T {
        let (result, observers) = lock.withLock {
            (body(&state), Array(state.observers.values))
        }
        for observer in observers {
            observer()
        }
        return result
    }

    /// A stream of `value`, yielded now and after every write until the stream
    /// ends.
    private func updates<Element: Sendable>(
        _ value: @escaping @Sendable (State) -> Element
    ) -> AsyncThrowingStream<Element, any Error> {
        let (stream, continuation) = AsyncThrowingStream<Element, any Error>.makeStream()
        let key = UUID()
        let yieldCurrent: @Sendable () -> Void = { [self] in
            continuation.yield(read(value))
        }
        lock.withLock { state.observers[key] = yieldCurrent }
        continuation.onTermination = { [weak self] _ in
            guard let self else { return }
            lock.withLock { _ = self.state.observers.removeValue(forKey: key) }
        }
        yieldCurrent()
        return stream
    }
}
#endif
