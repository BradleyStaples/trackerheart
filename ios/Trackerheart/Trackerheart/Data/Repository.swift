//
//  Repository.swift
//  Trackerheart
//

import Foundation

/// The reads and writes the screens need. `FirebaseRepository` is the real
/// one; tests use fakes, so the view models can be tested without Firebase.
///
/// See `FirebaseRepository` for what each call does.
nonisolated protocol Repository: Sendable {
    func getGamesForCurrentUser() async throws -> [Game]
    func getCharactersForCurrentUser() async throws -> [Character]

    /// Returns the new Game's ID. Throws `ServerTimeout<String>` if the
    /// server doesn't confirm the Game in time.
    func createGame(_ input: GameInput) async throws -> String
    func updateGame(id gameId: String, _ input: GameInput) async throws
    func deleteGame(id gameId: String) async throws

    /// Returns the new Character's ID. Throws `ServerTimeout<String>` if the
    /// server doesn't confirm the Character in time.
    func createCharacter(_ input: CharacterInput) async throws -> String
    func updateCharacter(id characterId: String, _ input: CharacterInput) async throws
    func deleteCharacter(id characterId: String) async throws

    /// Returns the Game, or `nil` when no Game has that share code.
    func joinGame(characterId: String, shareCode: String) async throws -> Game?
    func removeCharacterFromGame(characterId: String) async throws

    func ownedGameUpdates(id gameId: String) -> AsyncThrowingStream<Game?, any Error>
    func ownedCharacterUpdates(id characterId: String) -> AsyncThrowingStream<Character?, any Error>
    func gameUpdates(forCharacterId characterId: String) -> AsyncThrowingStream<Game?, any Error>
    func charactersInGameUpdates(gameId: String) -> AsyncThrowingStream<[Character], any Error>

    /// Deletes every Game and Character the signed-in user owns, before their
    /// account is deleted.
    func deleteAccountData() async throws

    /// Deletes everything cached on the device, after signing out.
    func clearLocalCache() async
}

extension FirebaseRepository: Repository {}

nonisolated enum AppRepository {
    /// The repository the screens use: Firestore, or in debug builds an
    /// in-memory one when the app is launched with
    /// `InMemoryRepository.launchArgument`, so UI tests don't write to
    /// Firebase.
    static let shared: any Repository = {
        #if DEBUG
        if ProcessInfo.processInfo.arguments.contains(InMemoryRepository.launchArgument) {
            return InMemoryRepository()
        }
        #endif
        return FirebaseRepository.shared
    }()
}
