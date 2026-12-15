//
//  HomeViewModel.swift
//  Trackerheart
//

import Observation

/// The current user's Games and Characters for Home. Ported from
/// web/src/components/GameMaster.tsx and Player.tsx.
@Observable
final class HomeViewModel {
    /// `nil` until the first load finishes.
    private(set) var games: [Game]?
    /// `nil` until the first load finishes.
    private(set) var characters: [Character]?

    private let repository: any Repository
    /// Whose lists are shown.
    private var uid: String?

    init(repository: any Repository = AppRepository.shared) {
        self.repository = repository
    }

    /// Fetches both lists for the signed-in user `uid`. When a different user
    /// signed in, the last user's lists go back to loading first, so they
    /// never show for the new one. As in the web app's useDataStore, a failed
    /// fetch (already logged by the repository) shows as an empty list.
    func load(forUid uid: String) async {
        if uid != self.uid {
            self.uid = uid
            games = nil
            characters = nil
        }
        async let fetchedGames = try? repository.getGamesForCurrentUser()
        async let fetchedCharacters = try? repository.getCharactersForCurrentUser()
        let (games, characters) = await (fetchedGames, fetchedCharacters)
        // A reload cancelled by leaving Home keeps the lists already shown.
        guard !Task.isCancelled else { return }
        self.games = games ?? []
        self.characters = characters ?? []
    }
}
