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
        /// The Game doesn't exist or belongs to another user, as when it's
        /// opened from a Home list loaded before it was deleted.
        case notFound
        /// The Game was deleted while it was showing, perhaps on another
        /// device.
        case deleted
        /// The Game couldn't be loaded.
        case failed
    }

    /// `nil` for a new Game.
    let gameId: String?
    private(set) var loadState: LoadState
    /// True once loading has taken long enough to suggest the device is
    /// offline.
    private(set) var isSlowToLoad = false
    /// The Game as last received from Firestore; `nil` for a new Game or while
    /// loading.
    private(set) var game: Game?
    /// The form's values.
    var draft: GameInput
    /// The Characters in the Game, updated whenever one joins, leaves or saves.
    private(set) var characters: [Character] = []
    /// False until the Characters in the Game first arrive.
    private(set) var hasLoadedCharacters = false

    private(set) var isSaving = false
    private(set) var isDeleting = false
    /// True while a new Game the server didn't confirm in time is still
    /// queued, usually because the device is offline. Saving again would
    /// create a second Game.
    private(set) var isCreatePending = false
    /// Characters whose removal from the Game is in progress.
    private(set) var removingCharacterIds: Set<String> = []

    /// Shown at the top of the screen, such as "Game saved."
    var statusMessage: StatusMessage?

    /// The values the draft is compared with to find unsaved edits: the saved
    /// Game's, or a new Game's defaults.
    private var savedInput: GameInput

    private let repository: any Repository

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
        repository: any Repository = AppRepository.shared
    ) {
        self.gameId = gameId
        self.repository = repository
        loadState = gameId == nil ? .loaded : .loading
        draft = Self.newGameInput
        savedInput = Self.newGameInput
        if showsSavedMessage {
            statusMessage = .success("Game saved.")
        }
    }

    var isNew: Bool { gameId == nil }

    /// Only a form that's showing can have unsaved changes; once the Game is
    /// gone there's nothing to save them to.
    var hasUnsavedChanges: Bool { loadState == .loaded && draft != savedInput }

    /// The Game name and GM name are required. A saved Game also needs an
    /// edit, so an unchanged form doesn't write to Firestore; edits that only
    /// add spaces around the names don't count, since saving trims them off.
    var canSave: Bool {
        let input = trimmedDraft
        return !isSaving && !isDeleting && !isCreatePending
            && !input.name.isEmpty
            && !input.gameMasterName.isEmpty
            && (isNew || input != savedInput)
    }

    /// The draft as Save writes it, with the names trimmed as the web app
    /// does.
    private var trimmedDraft: GameInput {
        GameInput(
            name: Self.trimmed(draft.name),
            gameMasterName: Self.trimmed(draft.gameMasterName),
            fear: draft.fear
        )
    }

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
        async let slowLoad: Void = noteSlowLoad()
        _ = await (game, characters, slowLoad)
    }

    private func noteSlowLoad() async {
        guard (try? await Task.sleep(for: FirebaseRepository.serverTimeout)) != nil else { return }
        isSlowToLoad = loadState == .loading
    }

    private func followGame(id gameId: String) async {
        do {
            for try await game in repository.ownedGameUpdates(id: gameId) {
                if let game {
                    receive(game)
                } else if !isDeleting {
                    // While deleting, the Game disappears just before the
                    // screen goes Home; keep showing it until then.
                    switch loadState {
                    case .loading: loadState = .notFound
                    case .loaded: loadState = .deleted
                    case .notFound, .deleted, .failed: break
                    }
                    self.game = nil
                }
            }
        } catch {
            // Already logged by the repository. Keep showing a Game that has
            // loaded; otherwise there's nothing to show.
            if game == nil, !Task.isCancelled {
                loadState = .failed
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
                hasLoadedCharacters = true
            }
        } catch {
            // Already logged by the repository; keep the last list shown.
        }
    }

    // MARK: - Actions

    /// Saves the draft, trimming the names as the web app does. Returns the new
    /// Game's ID when this created it, so the screen can open it.
    ///
    /// If the server doesn't confirm a new Game in time, shows the error but
    /// keeps waiting for the queued write, returning its ID once it lands.
    func save() async -> String? {
        guard canSave else { return nil }
        let submitted = draft
        let input = trimmedDraft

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
            statusMessage = .success("Game saved.")
        } catch let timeout as ServerTimeout<String> {
            statusMessage = .error("Error saving, please try again.")
            isSaving = false
            isCreatePending = true
            defer { isCreatePending = false }
            if let newGameId = try? await timeout.completion.value {
                return newGameId
            }
            statusMessage = .error("Error saving, please try again.")
        } catch {
            statusMessage = .error("Error saving, please try again.")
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
            statusMessage = .error("Error deleting, please try again.")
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
        statusMessage = pasteboard.changeCount != changeCount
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
            statusMessage = .error("Unable to remove this Character. Please try again.")
        }
    }

    private static func trimmed(_ text: String) -> String {
        text.trimmingCharacters(in: .whitespacesAndNewlines)
    }
}
