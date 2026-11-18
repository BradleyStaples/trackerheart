//
//  FakeRepository.swift
//  TrackerheartTests
//

import Foundation
import Testing
@testable import Trackerheart

/// A `Repository` that records every write and returns whatever the test
/// sets up. Each live stream has a continuation the test yields snapshots to.
///
/// `@unchecked Sendable` because it's only used from the main actor: the view
/// models call it there, and with approachable concurrency its nonisolated
/// async methods run on the caller's actor.
final class FakeRepository: Repository, @unchecked Sendable {
    enum Call: Equatable {
        case createGame(GameInput)
        case updateGame(id: String, GameInput)
        case deleteGame(id: String)
        case createCharacter(CharacterInput)
        case updateCharacter(id: String, CharacterInput)
        case deleteCharacter(id: String)
        case joinGame(characterId: String, shareCode: String)
        case removeCharacterFromGame(characterId: String)
        case deleteAccountData
    }

    /// The writes made, in order.
    private(set) var calls: [Call] = []

    var gamesResult: Result<[Game], any Error> = .success([])
    var charactersResult: Result<[Character], any Error> = .success([])
    var createGameResult: Result<String, any Error> = .success("new-game")
    var createCharacterResult: Result<String, any Error> = .success("new-character")
    var joinGameResult: Result<Game?, any Error> = .success(nil)
    /// Thrown by `updateGame` and `updateCharacter`.
    var updateError: (any Error)?
    /// Thrown by `deleteGame` and `deleteCharacter`.
    var deleteError: (any Error)?
    /// Thrown by `removeCharacterFromGame`.
    var removeError: (any Error)?
    /// Thrown by `deleteAccountData`.
    var deleteAccountDataError: (any Error)?
    /// How many times `clearLocalCache` was called.
    private(set) var clearLocalCacheCount = 0

    let ownedGame = AsyncThrowingStream<Game?, any Error>.makeStream()
    let ownedCharacter = AsyncThrowingStream<Character?, any Error>.makeStream()
    let gameForCharacter = AsyncThrowingStream<Game?, any Error>.makeStream()
    let charactersInGame = AsyncThrowingStream<[Character], any Error>.makeStream()

    // MARK: - Queries

    func getGamesForCurrentUser() async throws -> [Game] {
        try gamesResult.get()
    }

    func getCharactersForCurrentUser() async throws -> [Character] {
        try charactersResult.get()
    }

    // MARK: - Writes

    func createGame(_ input: GameInput) async throws -> String {
        calls.append(.createGame(input))
        return try createGameResult.get()
    }

    func updateGame(id gameId: String, _ input: GameInput) async throws {
        calls.append(.updateGame(id: gameId, input))
        if let updateError { throw updateError }
    }

    func deleteGame(id gameId: String) async throws {
        calls.append(.deleteGame(id: gameId))
        if let deleteError { throw deleteError }
    }

    func createCharacter(_ input: CharacterInput) async throws -> String {
        calls.append(.createCharacter(input))
        return try createCharacterResult.get()
    }

    func updateCharacter(id characterId: String, _ input: CharacterInput) async throws {
        calls.append(.updateCharacter(id: characterId, input))
        if let updateError { throw updateError }
    }

    func deleteCharacter(id characterId: String) async throws {
        calls.append(.deleteCharacter(id: characterId))
        if let deleteError { throw deleteError }
    }

    func joinGame(characterId: String, shareCode: String) async throws -> Game? {
        calls.append(.joinGame(characterId: characterId, shareCode: shareCode))
        return try joinGameResult.get()
    }

    func removeCharacterFromGame(characterId: String) async throws {
        calls.append(.removeCharacterFromGame(characterId: characterId))
        if let removeError { throw removeError }
    }

    func deleteAccountData() async throws {
        calls.append(.deleteAccountData)
        if let deleteAccountDataError { throw deleteAccountDataError }
    }

    // MARK: - Live updates

    func ownedGameUpdates(id gameId: String) -> AsyncThrowingStream<Game?, any Error> {
        ownedGame.stream
    }

    func ownedCharacterUpdates(id characterId: String) -> AsyncThrowingStream<Character?, any Error> {
        ownedCharacter.stream
    }

    func gameUpdates(forCharacterId characterId: String) -> AsyncThrowingStream<Game?, any Error> {
        gameForCharacter.stream
    }

    func charactersInGameUpdates(gameId: String) -> AsyncThrowingStream<[Character], any Error> {
        charactersInGame.stream
    }

    // MARK: - Signing out

    func clearLocalCache() async {
        clearLocalCacheCount += 1
    }
}

struct FakeError: Error {}

/// A write the server hasn't confirmed, as `FirebaseRepository` reports when
/// the device is offline. The queued write finishes with `result` once the
/// test calls `land()`.
final class PendingCreate: @unchecked Sendable {
    let timeout: ServerTimeout<String>
    private let gate = AsyncStream<Void>.makeStream()

    init(landsWith result: Result<String, any Error>) {
        let gate = gate.stream
        timeout = ServerTimeout(completion: Task {
            for await _ in gate { break }
            return try result.get()
        })
    }

    func land() {
        gate.continuation.finish()
    }
}

/// Waits for something the view model does asynchronously, such as handling a
/// live update, failing the test if it doesn't happen within 2 seconds.
@MainActor
func waitUntil(
    _ condition: () -> Bool,
    sourceLocation: SourceLocation = #_sourceLocation
) async {
    for _ in 0..<200 {
        if condition() { return }
        try? await Task.sleep(for: .milliseconds(10))
    }
    Issue.record("Timed out waiting for condition", sourceLocation: sourceLocation)
}

extension Game {
    static func saved(
        id: String = "game-1",
        name: String = "The Witherwild",
        gameMasterName: String = "Sam",
        fear: Int = 3,
        shareCode: String = "ABC123"
    ) -> Game {
        Game(
            input: GameInput(name: name, gameMasterName: gameMasterName, fear: fear),
            shareCode: shareCode,
            ownerUid: "gm-uid",
            id: id
        )
    }
}

extension Character {
    static func saved(
        id: String = "character-1",
        name: String = "Marlowe",
        playerName: String = "Alex"
    ) -> Character {
        Character(
            input: CharacterInput(
                name: name,
                playerName: playerName,
                hope: 2,
                stress: 1,
                maxStress: 6,
                hitPoints: 3,
                maxHitPoints: 7,
                armorSlots: 0,
                maxArmorSlots: 4
            ),
            ownerUid: "player-uid",
            id: id
        )
    }
}

/// The tone and text of `message`, such as "error: Error saving, please try
/// again.", for comparing messages, since each has its own ID.
@MainActor
func shown(_ message: StatusMessage?) -> String? {
    message.map { "\($0.tone): \($0.text)" }
}
