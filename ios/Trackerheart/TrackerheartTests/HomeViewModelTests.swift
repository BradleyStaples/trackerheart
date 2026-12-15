//
//  HomeViewModelTests.swift
//  TrackerheartTests
//

import Testing
@testable import Trackerheart

@MainActor
struct HomeViewModelTests {
    let repository = FakeRepository()

    @Test func listsAreLoadingUntilTheFirstLoad() {
        let model = HomeViewModel(repository: repository)

        #expect(model.games == nil)
        #expect(model.characters == nil)
    }

    @Test func loadingFetchesTheUsersGamesAndCharacters() async {
        repository.gamesResult = .success([.saved()])
        repository.charactersResult = .success([.saved()])
        let model = HomeViewModel(repository: repository)

        await model.load(forUid: "uid-1")

        #expect(model.games == [.saved()])
        #expect(model.characters == [.saved()])
    }

    @Test func aFailedFetchShowsAsAnEmptyList() async {
        repository.gamesResult = .failure(FakeError())
        repository.charactersResult = .success([.saved()])
        let model = HomeViewModel(repository: repository)

        await model.load(forUid: "uid-1")

        #expect(model.games == [])
        #expect(model.characters == [.saved()])
    }

    @Test func aDifferentUserStartsLoadingAgain() async {
        repository.gamesResult = .success([.saved()])
        repository.charactersResult = .success([.saved()])
        let model = HomeViewModel(repository: repository)
        await model.load(forUid: "uid-1")
        repository.gamesResult = .success([])
        repository.charactersResult = .success([])

        // Cancelled before it finishes, so only the reset shows.
        let task = Task { await model.load(forUid: "uid-2") }
        task.cancel()
        await task.value

        #expect(model.games == nil)
        #expect(model.characters == nil)
    }

    @Test func reloadingForTheSameUserKeepsTheListsShown() async {
        repository.gamesResult = .success([.saved()])
        let model = HomeViewModel(repository: repository)
        await model.load(forUid: "uid-1")

        let task = Task { await model.load(forUid: "uid-1") }
        task.cancel()
        await task.value

        #expect(model.games == [.saved()])
    }
}
