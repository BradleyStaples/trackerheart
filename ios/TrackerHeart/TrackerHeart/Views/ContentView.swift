//
//  ContentView.swift
//  TrackerHeart
//
//  Created by Bradley Staples on 10/9/26.
//

import SwiftUI

/// The app's `NavigationStack`: Home at the root, with every other screen
/// pushed as a `Route`.
struct ContentView: View {
    @State private var router = Router()

    var body: some View {
        NavigationStack(path: $router.path) {
            HomeView()
                .navigationDestination(for: Route.self) { route in
                    destination(for: route)
                        .navigationBarTitleDisplayMode(.inline)
                }
        }
        // The Back button, in the brand's link color.
        .tint(Theme.Colors.teal)
        .environment(router)
        .providesScreenTopInset()
    }

    @ViewBuilder
    private func destination(for route: Route) -> some View {
        // A placeholder until License & Credits is built (docs/ios-tasks.md
        // task 14).
        switch route {
        case .newGame:
            GameView(gameId: nil)
        case .game(let id, let showsSavedMessage):
            GameView(gameId: id, showsSavedMessage: showsSavedMessage)
                // A new identity per Game, so replacing one Game screen with
                // another starts a fresh view model.
                .id(id)
        case .newCharacter:
            CharacterView(characterId: nil)
        case .character(let id, let showsSavedMessage):
            CharacterView(characterId: id, showsSavedMessage: showsSavedMessage)
                // A new identity per Character, so replacing one Character
                // screen with another starts a fresh view model.
                .id(id)
        case .license:
            PlaceholderScreen(name: "License & Credits", showsLicenseLink: false)
        }
    }
}

/// Stands in for a screen that isn't built yet.
private struct PlaceholderScreen: View {
    let name: String
    var showsLicenseLink = true

    @Environment(Router.self) private var router

    var body: some View {
        ScreenContainer(subtitle: name, showsLicenseLink: showsLicenseLink) {
            Button("Home", action: router.goHome)
                .buttonStyle(.secondary.size(.large))
        }
    }
}
