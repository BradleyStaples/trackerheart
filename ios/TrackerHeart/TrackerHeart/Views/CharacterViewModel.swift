//
//  CharacterViewModel.swift
//  TrackerHeart
//

import Observation
import SwiftUI

/// The New Character and Character screens: the form, saving and deleting,
/// and the Game the Character plays in, with joining and leaving. Ported from
/// web/src/components/Character.tsx, JoinGame.tsx and LeaveGame.tsx, and
/// hooks/useCharacter.ts and useGameForCharacter.ts.
///
/// Edits go into `draft` and reach Firestore only on Save. The draft fills in
/// from the first snapshot of the Character, then follows later snapshots only
/// while it has no unsaved edits, so live updates never overwrite them.
@Observable
final class CharacterViewModel {
    enum LoadState {
        case loading
        case loaded
        /// The Character doesn't exist or belongs to another user.
        case notFound
    }

    /// The Game the Character plays in.
    enum Membership: Equatable {
        /// A new Character, or the Game hasn't arrived yet.
        case unknown
        /// Not in a Game, so it can join one.
        case none
        case joined(Game)
    }

    /// `nil` for a new Character.
    let characterId: String?
    private(set) var loadState: LoadState
    /// The Character as last received from Firestore; `nil` for a new
    /// Character or while loading.
    private(set) var character: Character?
    /// The form's values.
    var draft: CharacterInput
    /// The Character's Game, updated whenever it joins, leaves or the GM saves.
    private(set) var membership: Membership = .unknown

    /// The Join a Game form's Invite Code, in any case and with or without
    /// spaces.
    var inviteCode = ""

    private(set) var isSaving = false
    private(set) var isDeleting = false
    private(set) var isJoining = false
    private(set) var isLeaving = false

    /// Shown by the Save button.
    var saveMessage: StatusMessage?
    /// Shown by the Delete button.
    var deleteMessage: StatusMessage?
    /// Shown below the Join a Game form until the next attempt.
    private(set) var joinError: String?
    /// Shown below the Leave Game button until the next attempt.
    private(set) var leaveError: String?

    /// The values the draft is compared with to find unsaved edits: the saved
    /// Character's, or a new Character's defaults.
    private var savedInput: CharacterInput

    private let repository: FirebaseRepository

    /// A new Character starts with every resource and Max at 0, as on the web.
    private static let newCharacterInput = CharacterInput(
        name: "",
        playerName: "",
        hope: 0,
        stress: 0,
        maxStress: 0,
        hitPoints: 0,
        maxHitPoints: 0,
        armorSlots: 0,
        maxArmorSlots: 0
    )

    /// - Parameters:
    ///   - characterId: the Character to edit, or `nil` for a new one.
    ///   - showsSavedMessage: true when a new Character has just been saved
    ///     and opened, to show "Character saved."
    init(
        characterId: String?,
        showsSavedMessage: Bool = false,
        repository: FirebaseRepository = .shared
    ) {
        self.characterId = characterId
        self.repository = repository
        loadState = characterId == nil ? .loaded : .loading
        draft = Self.newCharacterInput
        savedInput = Self.newCharacterInput
        if showsSavedMessage {
            saveMessage = .success("Character saved.")
        }
    }

    var isNew: Bool { characterId == nil }

    var hasUnsavedChanges: Bool { draft != savedInput }

    /// The Character name is required.
    var canSave: Bool { !isSaving && !isDeleting && !Self.trimmed(draft.name).isEmpty }

    /// Joining needs a code to try; any other mistake is reported as "No Game
    /// found".
    var canJoin: Bool { !isJoining && !Self.trimmed(inviteCode).isEmpty }

    // MARK: - Live updates

    /// Follows the Character and its Game until the calling task is
    /// cancelled. Does nothing for a new Character.
    func follow() async {
        guard let characterId else { return }
        async let character: Void = followCharacter(id: characterId)
        async let game: Void = followGame(characterId: characterId)
        _ = await (character, game)
    }

    private func followCharacter(id characterId: String) async {
        do {
            for try await character in repository.ownedCharacterUpdates(id: characterId) {
                if let character {
                    receive(character)
                } else if !isDeleting {
                    // While deleting, the Character disappears just before
                    // the screen goes Home; keep showing it until then.
                    self.character = nil
                    loadState = .notFound
                }
            }
        } catch {
            // Already logged by the repository. Keep showing a Character that
            // has loaded; otherwise there's nothing to show.
            if character == nil, !Task.isCancelled {
                loadState = .notFound
            }
        }
    }

    private func receive(_ character: Character) {
        if !hasUnsavedChanges {
            draft = character.input
        }
        savedInput = character.input
        self.character = character
        loadState = .loaded
    }

    private func followGame(characterId: String) async {
        do {
            for try await game in repository.gameUpdates(forCharacterId: characterId) {
                membership = game.map(Membership.joined) ?? .none
            }
        } catch {
            // Already logged by the repository; keep the last Game shown.
        }
    }

    // MARK: - Actions

    /// Saves the draft, trimming the names as the web app does. Returns the new
    /// Character's ID when this created it, so the screen can open it.
    func save() async -> String? {
        guard canSave else { return nil }
        let submitted = draft
        var input = submitted
        input.name = Self.trimmed(submitted.name)
        input.playerName = Self.trimmed(submitted.playerName)

        isSaving = true
        defer { isSaving = false }
        do {
            guard let characterId else {
                return try await repository.createCharacter(input)
            }
            try await repository.updateCharacter(id: characterId, input)
            // Show the saved values, unless the user kept editing while the
            // save was in progress.
            if draft == submitted {
                draft = input
            }
            savedInput = input
            saveMessage = .success("Character saved.")
        } catch {
            saveMessage = .error("Error saving, please try again.")
        }
        return nil
    }

    /// Deletes the Character and removes it from its Game. Returns whether it
    /// succeeded, so the screen can go Home.
    func delete() async -> Bool {
        guard let characterId, !isDeleting else { return false }
        isDeleting = true
        do {
            try await repository.deleteCharacter(id: characterId)
            // Stays "Deleting..." until the screen goes Home.
            return true
        } catch {
            isDeleting = false
            deleteMessage = .error("Error deleting, please try again.")
            return false
        }
    }

    /// Joins the Game with the entered Invite Code. On success the screen
    /// switches to the Game straight away, rather than waiting for the live
    /// update that follows.
    func join() async {
        guard let characterId, canJoin else { return }
        isJoining = true
        joinError = nil
        defer { isJoining = false }
        do {
            guard let game = try await repository.joinGame(
                characterId: characterId,
                shareCode: inviteCode
            ) else {
                showJoinError("No Game found with that Share Code.")
                return
            }
            membership = .joined(game)
            inviteCode = ""
        } catch {
            showJoinError("Unable to join this Game. Please try again.")
        }
    }

    /// Leaves the Character's Game. The screen switches back to the Join a
    /// Game form straight away.
    func leave() async {
        guard let characterId, !isLeaving else { return }
        isLeaving = true
        leaveError = nil
        defer { isLeaving = false }
        do {
            try await repository.removeCharacterFromGame(characterId: characterId)
            membership = .none
        } catch {
            let message = "Unable to remove this Character. Please try again."
            leaveError = message
            announce(message)
        }
    }

    private func showJoinError(_ message: String) {
        joinError = message
        announce(message)
    }

    /// The web app marks the join and leave errors as alerts; VoiceOver reads
    /// them out the same way here.
    private func announce(_ message: String) {
        AccessibilityNotification.Announcement(message).post()
    }

    private static func trimmed(_ text: String) -> String {
        text.trimmingCharacters(in: .whitespacesAndNewlines)
    }
}
