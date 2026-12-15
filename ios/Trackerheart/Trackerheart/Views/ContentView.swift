//
//  ContentView.swift
//  Trackerheart
//
//  Created by Bradley Staples on 10/9/26.
//

import SwiftUI

/// The app's `NavigationStack`: Home at the root, with every other screen
/// pushed as a `Route`.
struct ContentView: View {
    @State private var router = Router()
    @State private var auth = AuthModel()

    var body: some View {
        NavigationStack(path: $router.path) {
            HomeView()
                .navigationDestination(for: Route.self) { route in
                    destination(for: route)
                        .navigationBarTitleDisplayMode(.inline)
                }
        }
        // The Back button, in the brand's link color.
        .tint(Theme.Colors.tealLight)
        .environment(router)
        .environment(auth)
        .task {
            await auth.observe()
        }
        // Every screen but Home needs the user who opened it, so signing out
        // (or any change of user) returns Home, signed out.
        .onChange(of: auth.state.uid) {
            router.goHome()
        }
        .providesScreenTopInset()
    }

    @ViewBuilder
    private func destination(for route: Route) -> some View {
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
            LicenseView()
        case .howToPlay:
            HowToPlayView()
        case .account:
            AccountView()
        }
    }
}
