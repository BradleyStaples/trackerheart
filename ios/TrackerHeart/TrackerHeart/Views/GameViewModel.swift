//
//  GameViewModel.swift
//  TrackerHeart
//

import Observation
import UIKit

/// The New Game and Game screens: the form, saving and deleting, the Invite
/// Code, and the Characters in the Game. Ported from
/// web/src/components/Game.tsx and hooks/useGame.ts and useCharactersInGame.ts.
///
/// Edits go into `draft` and reach Firestore only on Save. The draft fills in
/// from the first snapshot of the Game, then follows later snapshots only while
/// it has no unsaved edits, so live updates never overwrite them.
@Observable
final class GameViewModel {
    enum LoadState {
        case loading
        case loaded
        /// The Game doesn't exist or belongs to another user.
        case notFound
    }

    /// `nil` for a new Game.
    let gameId: String?
    private(set) var loadState: LoadState
    /// The Game as last received from Firestore; `nil` for a new Game or while
    /// loading.
    private(set) var game: Game?
    /// The form's values.
    var draft: GameInput
    /// The Characters in the Game, updated whenever one joins, leaves or saves.
    private(set) var characters: [Character] = []

    private(set) var isSaving = false
    private(set) var isDeleting = false
    /// Characters whose removal from the Game is in progress.
    private(set) var removingCharacterIds: Set<String> = []

    /// Shown by the Save button.
    var saveMessage: StatusMessage?
    /// Shown by the Delete button.
    var deleteMessage: StatusMessage?
    /// Shown by the Invite Code's Copy button.
    var copyMessage: StatusMessage?
    /// Shown by each Character's Remove from Game button, by Character ID.
    var removeMessages: [String: StatusMessage] = [:]

    /// The values the draft is compared with to find unsaved edits: the saved
    /// Game's, or a new Game's defaults.
    private var savedInput: GameInput

    private let repository: FirebaseRepository

    /// A new Game starts with 0 Fear, since the GM sets it once they know how
    /// many players there are.
    private static let newGameInput = GameInput(name: "", gameMasterName: "", fear: 0)

    /// - Parameters:
    ///   - gameId: the Game to edit, or `nil` for a new one.
    ///   - showsSavedMessage: true when a new Game has just been saved and
    ///     opened, to show "Game saved."
    init(
        gameId: String?,
        showsSavedMessage: Bool = false,
        repository: FirebaseRepository = .shared
    ) {
        self.gameId = gameId
        self.repository = repository
        loadState = gameId == nil ? .loaded : .loading
        draft = Self.newGameInput
        savedInput = Self.newGameInput
        if showsSavedMessage {
            saveMessage = .success("Game saved.")
        }
    }

    var isNew: Bool { gameId == nil }

    var hasUnsavedChanges: Bool { draft != savedInput }

    /// The Game name is required.
    var canSave: Bool { !isSaving && !isDeleting && !Self.trimmed(draft.name).isEmpty }

    /// The Invite Code with spaces between its characters, for display.
    var formattedInviteCode: String? {
        game.map { ShareCode.formatted($0.shareCode) }
    }

    // MARK: - Live updates

    /// Follows the Game and its Characters until the calling task is
    /// cancelled. Does nothing for a new Game.
    func follow() async {
        guard let gameId else { return }
        async let game: Void = followGame(id: gameId)
        async let characters: Void = followCharacters(gameId: gameId)
        _ = await (game, characters)
    }

    private func followGame(id gameId: String) async {
        do {
            for try await game in repository.ownedGameUpdates(id: gameId) {
                if let game {
                    receive(game)
                } else if !isDeleting {
                    // While deleting, the Game disappears just before the
                    // screen goes Home; keep showing it until then.
                    self.game = nil
                    loadState = .notFound
                }
            }
        } catch {
            // Already logged by the repository. Keep showing a Game that has
            // loaded; otherwise there's nothing to show.
            if game == nil, !Task.isCancelled {
                loadState = .notFound
            }
        }
    }

    private func receive(_ game: Game) {
        if !hasUnsavedChanges {
            draft = game.input
        }
        savedInput = game.input
        self.game = game
        loadState = .loaded
    }

    private func followCharacters(gameId: String) async {
        do {
            for try await characters in repository.charactersInGameUpdates(gameId: gameId) {
                self.characters = characters
            }
        } catch {
            // Already logged by the repository; keep the last list shown.
        }
    }

    // MARK: - Actions

    /// Saves the draft, trimming the names as the web app does. Returns the new
    /// Game's ID when this created it, so the screen can open it.
    func save() async -> String? {
        guard canSave else { return nil }
        let submitted = draft
        let input = GameInput(
            name: Self.trimmed(submitted.name),
            gameMasterName: Self.trimmed(submitted.gameMasterName),
            fear: submitted.fear
        )

        isSaving = true
        defer { isSaving = false }
        do {
            guard let gameId else {
                return try await repository.createGame(input)
            }
            try await repository.updateGame(id: gameId, input)
            // Show the saved values, unless the user kept editing while the
            // save was in progress.
            if draft == submitted {
                draft = input
            }
            savedInput = input
            saveMessage = .success("Game saved.")
        } catch {
            saveMessage = .error("Error saving, please try again.")
        }
        return nil
    }

    /// Deletes the Game, its Invite Code and its Characters' mappings. Returns
    /// whether it succeeded, so the screen can go Home.
    func delete() async -> Bool {
        guard let gameId, !isDeleting else { return false }
        isDeleting = true
        do {
            try await repository.deleteGame(id: gameId)
            // Stays "Deleting..." until the screen goes Home.
            return true
        } catch {
            isDeleting = false
            deleteMessage = .error("Error deleting, please try again.")
            return false
        }
    }

    /// Copies the Invite Code without spaces.
    func copyInviteCode() {
        guard let shareCode = game?.shareCode else { return }
        let pasteboard = UIPasteboard.general
        // Setting the pasteboard can't report failure, but its change count
        // only goes up when the copy took. Reading the string back instead
        // would ask the user for permission to paste.
        let changeCount = pasteboard.changeCount
        pasteboard.string = shareCode
        copyMessage = pasteboard.changeCount != changeCount
            ? .info("Invite Code copied.")
            : .error("Unable to copy, please try again.")
    }

    /// Removes the Character from the Game. The live list drops it once the
    /// removal lands.
    func remove(_ character: Character) async {
        guard let characterId = character.id,
              !removingCharacterIds.contains(characterId)
        else { return }
        removingCharacterIds.insert(characterId)
        defer { removingCharacterIds.remove(characterId) }
        do {
            try await repository.removeCharacterFromGame(characterId: characterId)
        } catch {
            removeMessages[characterId] = .error("Unable to remove this Character. Please try again.")
        }
    }

    private static func trimmed(_ text: String) -> String {
        text.trimmingCharacters(in: .whitespacesAndNewlines)
    }
}
