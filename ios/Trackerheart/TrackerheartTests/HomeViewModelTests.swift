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

        await model.load()

        #expect(model.games == [.saved()])
        #expect(model.characters == [.saved()])
    }

    @Test func aFailedFetchShowsAsAnEmptyList() async {
        repository.gamesResult = .failure(FakeError())
        repository.charactersResult = .success([.saved()])
        let model = HomeViewModel(repository: repository)

        await model.load()

        #expect(model.games == [])
        #expect(model.characters == [.saved()])
    }
}
