//
//  Route.swift
//  Trackerheart
//

import Observation

/// The screens pushed onto the `NavigationStack` above Home, one per screen in
/// docs/requirements.md.
enum Route: Hashable {
    case newGame
    /// `showsSavedMessage` is true when a new Game opens its screen after its
    /// first save, so the screen shows "Game saved."
    case game(id: String, showsSavedMessage: Bool = false)
    case newCharacter
    /// `showsSavedMessage` is true when a new Character opens its screen after
    /// its first save, so the screen shows "Character saved."
    case character(id: String, showsSavedMessage: Bool = false)
    case license
    case howToPlay
    case account
}

/// The navigation path, shared through the environment so screens can go
/// Home or replace themselves, such as a new Game opening its Game screen
/// once saved.
@Observable
final class Router {
    var path: [Route] = []

    /// Pops back to Home, as the Home button and Delete do.
    func goHome() {
        path.removeAll()
    }

    /// Pops the top screen, as the Back button does.
    func goBack() {
        if !path.isEmpty {
            path.removeLast()
        }
    }

    /// Replaces the top screen with `route`, so Back skips the screen it
    /// replaces.
    func replaceTop(with route: Route) {
        if !path.isEmpty {
            path.removeLast()
        }
        path.append(route)
    }
}
