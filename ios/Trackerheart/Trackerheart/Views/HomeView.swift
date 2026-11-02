//
//  HomeView.swift
//  Trackerheart
//

import SwiftUI

/// The root screen: the user's Games as GM and Characters as a player.
/// Ported from web/src/pages/index.tsx and components/Tracker.tsx.
struct HomeView: View {
    @State private var model = HomeViewModel()

    var body: some View {
        HomeContent(
            games: model.games?.compactMap { game in
                game.id.map { HomeItem(name: game.name, route: .game(id: $0)) }
            },
            characters: model.characters?.compactMap { character in
                character.id.map { HomeItem(name: character.name, route: .character(id: $0)) }
            }
        )
        // `.task` runs each time Home appears, including when the user comes
        // back from another screen, so the lists pick up Games and Characters
        // created, renamed or deleted there.
        .task {
            await model.load()
        }
    }
}

/// Home's layout, separate from loading so it can be previewed without
/// Firebase.
private struct HomeContent: View {
    /// `nil` while loading.
    let games: [HomeItem]?
    /// `nil` while loading.
    let characters: [HomeItem]?

    var body: some View {
        ScreenContainer(subtitle: "An app to track GM & Player resources in Daggerheart") {
            VStack(alignment: .leading, spacing: 16) {
                HomeSection(
                    heading: "As GM, Your Games:",
                    items: games,
                    emptyText: "You do not have any Games.",
                    addLabel: "Add New Game",
                    addRoute: .newGame
                )

                Rectangle()
                    .fill(Theme.Colors.teal)
                    .frame(height: 2)
                    .padding(.vertical, 24)
                    .accessibilityHidden(true)

                HomeSection(
                    heading: "As a Player, Your Characters:",
                    items: characters,
                    emptyText: "You do not have any Characters.",
                    addLabel: "Add New Character",
                    addRoute: .newCharacter
                )
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .toolbar(.hidden, for: .navigationBar)
    }
}

/// A Game or Character in a Home list.
private struct HomeItem: Identifiable {
    let name: String
    let route: Route

    var id: Route { route }
}

/// A heading, its list of links (or empty-state text), and an Add button.
private struct HomeSection: View {
    let heading: String
    /// `nil` while loading.
    let items: [HomeItem]?
    let emptyText: String
    let addLabel: String
    let addRoute: Route

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            Text(heading)
                .font(Theme.Fonts.sectionHeading)
                .foregroundStyle(Theme.Colors.goldLight)
                .accessibilityAddTraits(.isHeader)

            if let items {
                if items.isEmpty {
                    Text(emptyText)
                } else {
                    ForEach(items) { item in
                        NavigationLink(item.name, value: item.route)
                            .buttonStyle(.primary.size(.large))
                    }
                }
            } else {
                Text("Loading...")
            }

            NavigationLink(addLabel, value: addRoute)
                .buttonStyle(.tertiary.size(.large))
        }
    }
}

#Preview("With Games and Characters") {
    NavigationStack {
        HomeContent(
            games: [
                HomeItem(name: "The Sablewood", route: .game(id: "1")),
                HomeItem(name: "Witherwild", route: .game(id: "2")),
            ],
            characters: [HomeItem(name: "Marlowe Fairwind", route: .character(id: "3"))]
        )
    }
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}

#Preview("Empty") {
    NavigationStack {
        HomeContent(games: [], characters: [])
    }
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}

#Preview("Loading") {
    NavigationStack {
        HomeContent(games: nil, characters: nil)
    }
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}
