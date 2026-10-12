//
//  CharacterViewModelTests.swift
//  TrackerHeartTests
//

import Testing
@testable import TrackerHeart

@MainActor
struct CharacterViewModelTests {
    let repository = FakeRepository()

    private static let newInput = CharacterInput(
        name: "Marlowe",
        playerName: "Alex",
        hope: 1,
        stress: 0,
        maxStress: 6,
        hitPoints: 0,
        maxHitPoints: 7,
        armorSlots: 0,
        maxArmorSlots: 4
    )

    /// A Character screen showing `character` in `game`, or in no Game,
    /// following its live updates until the returned task is cancelled.
    private func loadedModel(
        _ character: Character = .saved(),
        in game: Game? = nil
    ) async -> (CharacterViewModel, Task<Void, Never>) {
        let model = CharacterViewModel(characterId: character.id, repository: repository)
        let following = Task { await model.follow() }
        repository.ownedCharacter.continuation.yield(character)
        repository.gameForCharacter.continuation.yield(game)
        await waitUntil { model.loadState == .loaded && model.membership != .unknown }
        return (model, following)
    }

    // MARK: - Save a new Character

    @Test func savingANewCharacterCreatesItWithTrimmedNames() async {
        let model = CharacterViewModel(characterId: nil, repository: repository)
        var input = Self.newInput
        input.name = " Marlowe  "
        input.playerName = "  Alex"
        model.draft = input

        let newCharacterId = await model.save()

        #expect(newCharacterId == "new-character")
        #expect(repository.calls == [.createCharacter(Self.newInput)])
        #expect(!model.isSaving)
    }

    @Test(arguments: [("", "Alex"), ("Marlowe", ""), ("Marlowe", "  ")])
    func aNewCharacterNeedsBothNames(name: String, playerName: String) async {
        let model = CharacterViewModel(characterId: nil, repository: repository)
        model.draft.name = name
        model.draft.playerName = playerName

        #expect(!model.canSave)
        #expect(await model.save() == nil)
        #expect(repository.calls.isEmpty)
    }

    @Test func failingToCreateACharacterShowsAnError() async {
        repository.createCharacterResult = .failure(FakeError())
        let model = CharacterViewModel(characterId: nil, repository: repository)
        model.draft = Self.newInput

        #expect(await model.save() == nil)
        #expect(shown(model.statusMessage) == "error: Error saving, please try again.")
        #expect(!model.isSaving)
        #expect(model.canSave)
    }

    @Test func aNewCharacterTheServerConfirmsLateOpensOnceItLands() async {
        let pending = PendingCreate(landsWith: .success("late-character"))
        repository.createCharacterResult = .failure(pending.timeout)
        let model = CharacterViewModel(characterId: nil, repository: repository)
        model.draft = Self.newInput

        let saving = Task { await model.save() }
        await waitUntil { model.isCreatePending }
        #expect(shown(model.statusMessage) == "error: Error saving, please try again.")
        // Saving again would create a second Character.
        #expect(!model.canSave)

        pending.land()
        #expect(await saving.value == "late-character")
        #expect(!model.isCreatePending)
        #expect(repository.calls.count == 1)
    }

    @Test func aNewCharacterTheServerNeverConfirmsCanBeSavedAgain() async {
        let pending = PendingCreate(landsWith: .failure(FakeError()))
        repository.createCharacterResult = .failure(pending.timeout)
        let model = CharacterViewModel(characterId: nil, repository: repository)
        model.draft = Self.newInput

        let saving = Task { await model.save() }
        await waitUntil { model.isCreatePending }
        pending.land()

        #expect(await saving.value == nil)
        #expect(shown(model.statusMessage) == "error: Error saving, please try again.")
        #expect(!model.isCreatePending)
        #expect(model.canSave)
    }

    // MARK: - Save an existing Character

    @Test func savingAnExistingCharacterUpdatesItAndShowsSaved() async {
        let character = Character.saved()
        let (model, following) = await loadedModel(character)
        defer { following.cancel() }
        model.draft.hope = 6
        model.draft.playerName = "Alex  "

        #expect(await model.save() == nil)

        var saved = character.input
        saved.hope = 6
        #expect(repository.calls == [.updateCharacter(id: "character-1", saved)])
        #expect(shown(model.statusMessage) == "success: Character saved.")
        #expect(model.draft == saved)
        #expect(!model.hasUnsavedChanges)
        #expect(!model.canSave)
    }

    @Test func anUnchangedCharacterCantBeSaved() async {
        let (model, following) = await loadedModel()
        defer { following.cancel() }

        #expect(!model.canSave)
        // Spaces around the names don't count, since saving trims them.
        model.draft.name = "  Marlowe "
        #expect(!model.canSave)

        #expect(await model.save() == nil)
        #expect(repository.calls.isEmpty)
    }

    @Test func failingToUpdateACharacterKeepsTheEdits() async {
        repository.updateError = FakeError()
        let (model, following) = await loadedModel()
        defer { following.cancel() }
        model.draft.stress = 4

        #expect(await model.save() == nil)

        #expect(shown(model.statusMessage) == "error: Error saving, please try again.")
        #expect(model.draft.stress == 4)
        #expect(model.hasUnsavedChanges)
        #expect(model.canSave)
    }

    // MARK: - Delete

    @Test func deletingACharacterSucceeds() async {
        let (model, following) = await loadedModel()
        defer { following.cancel() }

        #expect(await model.delete())

        #expect(repository.calls == [.deleteCharacter(id: "character-1")])
        // Stays "Deleting..." until the screen goes Home.
        #expect(model.isDeleting)
    }

    @Test func failingToDeleteACharacterShowsAnError() async {
        repository.deleteError = FakeError()
        let (model, following) = await loadedModel()
        defer { following.cancel() }

        #expect(await model.delete() == false)

        #expect(shown(model.statusMessage) == "error: Error deleting, please try again.")
        #expect(!model.isDeleting)
    }

    @Test func aNewCharacterCantBeDeleted() async {
        let model = CharacterViewModel(characterId: nil, repository: repository)

        #expect(await model.delete() == false)
        #expect(repository.calls.isEmpty)
    }

    // MARK: - Join

    @Test func joiningAGameSwitchesToItStraightAway() async {
        let game = Game.saved()
        repository.joinGameResult = .success(game)
        let (model, following) = await loadedModel()
        defer { following.cancel() }
        model.inviteCode = "a b c 1 2 3"

        #expect(model.canJoin)
        await model.join()

        #expect(repository.calls == [.joinGame(characterId: "character-1", shareCode: "a b c 1 2 3")])
        #expect(model.membership == .joined(game))
        #expect(model.inviteCode.isEmpty)
        #expect(shown(model.statusMessage) == nil)
        #expect(!model.isJoining)
    }

    @Test(arguments: ["", "ABC12", "ABC1234", "ABC-12"])
    func joiningNeedsSixLettersOrDigits(inviteCode: String) async {
        let (model, following) = await loadedModel()
        defer { following.cancel() }
        model.inviteCode = inviteCode

        #expect(!model.canJoin)
        await model.join()
        #expect(repository.calls.isEmpty)
    }

    @Test func joiningWithAnUnusedCodeShowsNoGameFound() async {
        repository.joinGameResult = .success(nil)
        let (model, following) = await loadedModel()
        defer { following.cancel() }
        model.inviteCode = "ZZZ999"

        await model.join()

        #expect(shown(model.statusMessage) == "error: No Game found with that Share Code.")
        #expect(model.membership == CharacterViewModel.Membership.none)
        #expect(model.inviteCode == "ZZZ999")
        #expect(!model.isJoining)
    }

    @Test func failingToJoinShowsAnError() async {
        repository.joinGameResult = .failure(FakeError())
        let (model, following) = await loadedModel()
        defer { following.cancel() }
        model.inviteCode = "ABC123"

        await model.join()

        #expect(shown(model.statusMessage) == "error: Unable to join this Game. Please try again.")
        #expect(model.membership == CharacterViewModel.Membership.none)
        #expect(model.inviteCode == "ABC123")
        #expect(!model.isJoining)
    }

    @Test func aNewCharacterCantJoin() async {
        let model = CharacterViewModel(characterId: nil, repository: repository)
        model.inviteCode = "ABC123"

        await model.join()
        #expect(repository.calls.isEmpty)
    }

    // MARK: - Leave

    @Test func leavingAGameSwitchesBackToJoinStraightAway() async {
        let (model, following) = await loadedModel(in: .saved())
        defer { following.cancel() }

        await model.leave()

        #expect(repository.calls == [.removeCharacterFromGame(characterId: "character-1")])
        #expect(model.membership == CharacterViewModel.Membership.none)
        #expect(!model.isLeaving)
        // The player asked to leave, so it isn't shown as a lost Game.
        repository.gameForCharacter.continuation.yield(nil)
        try? await Task.sleep(for: .milliseconds(50))
        #expect(model.lostGame == nil)
    }

    @Test func failingToLeaveKeepsTheGame() async {
        let game = Game.saved()
        repository.removeError = FakeError()
        let (model, following) = await loadedModel(in: game)
        defer { following.cancel() }

        await model.leave()

        #expect(shown(model.statusMessage) == "error: Unable to remove this Character. Please try again.")
        #expect(model.membership == .joined(game))
        #expect(!model.isLeaving)
    }

    @Test func beingRemovedByTheGMShowsTheLostGame() async {
        let game = Game.saved()
        let (model, following) = await loadedModel(in: game)
        defer { following.cancel() }

        repository.gameForCharacter.continuation.yield(nil)
        await waitUntil { model.membership == CharacterViewModel.Membership.none }

        #expect(model.lostGame == game)
    }
}
