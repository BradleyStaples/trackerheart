//
//  GameViewModelTests.swift
//  TrackerHeartTests
//

import Testing
@testable import TrackerHeart

@MainActor
struct GameViewModelTests {
    let repository = FakeRepository()

    /// A Game screen showing `game`, following its live updates until the
    /// returned task is cancelled.
    private func loadedModel(
        _ game: Game = .saved()
    ) async -> (GameViewModel, Task<Void, Never>) {
        let model = GameViewModel(gameId: game.id, repository: repository)
        let following = Task { await model.follow() }
        repository.ownedGame.continuation.yield(game)
        await waitUntil { model.loadState == .loaded }
        return (model, following)
    }

    // MARK: - Save a new Game

    @Test func savingANewGameCreatesItWithTrimmedNames() async {
        let model = GameViewModel(gameId: nil, repository: repository)
        model.draft = GameInput(name: "  The Witherwild ", gameMasterName: " Sam ", fear: 2)

        let newGameId = await model.save()

        #expect(newGameId == "new-game")
        #expect(repository.calls == [
            .createGame(GameInput(name: "The Witherwild", gameMasterName: "Sam", fear: 2)),
        ])
        #expect(!model.isSaving)
    }

    @Test func aNewGameStartsWithZeroFear() {
        let model = GameViewModel(gameId: nil, repository: repository)
        #expect(model.draft.fear == 0)
    }

    @Test(arguments: [("", "Sam"), ("The Witherwild", ""), ("   ", "Sam")])
    func aNewGameNeedsBothNames(name: String, gameMasterName: String) async {
        let model = GameViewModel(gameId: nil, repository: repository)
        model.draft = GameInput(name: name, gameMasterName: gameMasterName, fear: 0)

        #expect(!model.canSave)
        #expect(await model.save() == nil)
        #expect(repository.calls.isEmpty)
    }

    @Test func failingToCreateAGameShowsAnError() async {
        repository.createGameResult = .failure(FakeError())
        let model = GameViewModel(gameId: nil, repository: repository)
        model.draft = GameInput(name: "The Witherwild", gameMasterName: "Sam", fear: 0)

        #expect(await model.save() == nil)
        #expect(shown(model.statusMessage) == "error: Error saving, please try again.")
        #expect(!model.isSaving)
        #expect(model.canSave)
    }

    @Test func aNewGameTheServerConfirmsLateOpensOnceItLands() async {
        let pending = PendingCreate(landsWith: .success("late-game"))
        repository.createGameResult = .failure(pending.timeout)
        let model = GameViewModel(gameId: nil, repository: repository)
        model.draft = GameInput(name: "The Witherwild", gameMasterName: "Sam", fear: 0)

        let saving = Task { await model.save() }
        await waitUntil { model.isCreatePending }
        #expect(shown(model.statusMessage) == "error: Error saving, please try again.")
        // Saving again would create a second Game.
        #expect(!model.canSave)

        pending.land()
        #expect(await saving.value == "late-game")
        #expect(!model.isCreatePending)
        #expect(repository.calls.count == 1)
    }

    @Test func aNewGameTheServerNeverConfirmsCanBeSavedAgain() async {
        let pending = PendingCreate(landsWith: .failure(FakeError()))
        repository.createGameResult = .failure(pending.timeout)
        let model = GameViewModel(gameId: nil, repository: repository)
        model.draft = GameInput(name: "The Witherwild", gameMasterName: "Sam", fear: 0)

        let saving = Task { await model.save() }
        await waitUntil { model.isCreatePending }
        pending.land()

        #expect(await saving.value == nil)
        #expect(shown(model.statusMessage) == "error: Error saving, please try again.")
        #expect(!model.isCreatePending)
        #expect(model.canSave)
    }

    // MARK: - Save an existing Game

    @Test func savingAnExistingGameUpdatesItAndShowsSaved() async {
        let (model, following) = await loadedModel()
        defer { following.cancel() }
        model.draft.name = " The Sablewood "
        model.draft.fear = 5

        #expect(await model.save() == nil)

        let saved = GameInput(name: "The Sablewood", gameMasterName: "Sam", fear: 5)
        #expect(repository.calls == [.updateGame(id: "game-1", saved)])
        #expect(shown(model.statusMessage) == "success: Game saved.")
        #expect(model.draft == saved)
        #expect(!model.hasUnsavedChanges)
        #expect(!model.canSave)
    }

    @Test func anUnchangedGameCantBeSaved() async {
        let (model, following) = await loadedModel()
        defer { following.cancel() }

        #expect(!model.canSave)
        // Spaces around the names don't count, since saving trims them.
        model.draft.name = " The Witherwild  "
        #expect(!model.canSave)

        #expect(await model.save() == nil)
        #expect(repository.calls.isEmpty)
    }

    @Test func failingToUpdateAGameKeepsTheEdits() async {
        repository.updateError = FakeError()
        let (model, following) = await loadedModel()
        defer { following.cancel() }
        model.draft.fear = 7

        #expect(await model.save() == nil)

        #expect(shown(model.statusMessage) == "error: Error saving, please try again.")
        #expect(model.draft.fear == 7)
        #expect(model.hasUnsavedChanges)
        #expect(model.canSave)
    }

    @Test func liveUpdatesDontOverwriteUnsavedEdits() async {
        let (model, following) = await loadedModel()
        defer { following.cancel() }
        model.draft.fear = 7

        repository.ownedGame.continuation.yield(.saved(name: "Renamed"))
        await waitUntil { model.game?.name == "Renamed" }

        #expect(model.draft.fear == 7)
        #expect(model.draft.name == "The Witherwild")
    }

    // MARK: - Delete

    @Test func deletingAGameSucceeds() async {
        let (model, following) = await loadedModel()
        defer { following.cancel() }

        #expect(await model.delete())

        #expect(repository.calls == [.deleteGame(id: "game-1")])
        // Stays "Deleting..." until the screen goes Home.
        #expect(model.isDeleting)
    }

    @Test func theGameDisappearingWhileDeletingIsntReportedAsDeleted() async {
        let (model, following) = await loadedModel()
        defer { following.cancel() }

        #expect(await model.delete())
        repository.ownedGame.continuation.yield(nil)
        try? await Task.sleep(for: .milliseconds(50))

        #expect(model.loadState == .loaded)
    }

    @Test func failingToDeleteAGameShowsAnError() async {
        repository.deleteError = FakeError()
        let (model, following) = await loadedModel()
        defer { following.cancel() }

        #expect(await model.delete() == false)

        #expect(shown(model.statusMessage) == "error: Error deleting, please try again.")
        #expect(!model.isDeleting)
    }

    @Test func aNewGameCantBeDeleted() async {
        let model = GameViewModel(gameId: nil, repository: repository)

        #expect(await model.delete() == false)
        #expect(repository.calls.isEmpty)
    }

    // MARK: - Remove from Game

    @Test func removingACharacterFromTheGame() async {
        let (model, following) = await loadedModel()
        defer { following.cancel() }

        await model.remove(.saved(id: "character-1"))

        #expect(repository.calls == [.removeCharacterFromGame(characterId: "character-1")])
        #expect(shown(model.statusMessage) == nil)
        #expect(model.removingCharacterIds.isEmpty)
    }

    @Test func failingToRemoveACharacterShowsAnError() async {
        repository.removeError = FakeError()
        let (model, following) = await loadedModel()
        defer { following.cancel() }

        await model.remove(.saved(id: "character-1"))

        #expect(shown(model.statusMessage) == "error: Unable to remove this Character. Please try again.")
        #expect(model.removingCharacterIds.isEmpty)
    }
}
