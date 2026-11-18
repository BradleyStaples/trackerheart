//
//  HomeView.swift
//  Trackerheart
//

import SwiftUI

/// The root screen: the user's Games as GM and Characters as a player, or
/// the sign-in buttons while signed out. Ported from web/src/pages/index.tsx
/// and components/Tracker.tsx.
struct HomeView: View {
    @Environment(AuthModel.self) private var auth
    @State private var model = HomeViewModel()
    @State private var message: StatusMessage?

    var body: some View {
        HomeContent(lists: lists, message: $message)
            // `.task` runs each time Home appears, including when the user
            // comes back from another screen, so the lists pick up Games and
            // Characters created, renamed or deleted there. It runs again when
            // a user signs in.
            .task(id: auth.state.uid) {
                guard let uid = auth.state.uid else { return }
                await model.load(forUid: uid)
            }
            .statusMessage($message)
    }

    /// `nil` while signed out.
    private var lists: HomeLists? {
        guard auth.state.uid != nil else { return nil }
        return HomeLists(
            games: model.games?.compactMap { game in
                game.id.map { HomeItem(name: game.name, route: .game(id: $0)) }
            },
            characters: model.characters?.compactMap { character in
                character.id.map { HomeItem(name: character.name, route: .character(id: $0)) }
            }
        )
    }
}

/// The signed-in user's Games and Characters.
private struct HomeLists {
    /// `nil` while loading.
    let games: [HomeItem]?
    /// `nil` while loading.
    let characters: [HomeItem]?
}

/// Home's layout, separate from loading so it can be previewed without
/// Firebase.
private struct HomeContent: View {
    /// `nil` while signed out, which shows the sign-in buttons instead.
    let lists: HomeLists?
    @Binding var message: StatusMessage?

    var body: some View {
        ScreenContainer(
            subtitle: "An app to track GM & Player resources in Daggerheart",
            showsAccountLink: lists != nil
        ) {
            if let lists {
                VStack(alignment: .leading, spacing: 16) {
                    HomeSection(
                        heading: "As GM, Your Games:",
                        items: lists.games,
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
                        items: lists.characters,
                        emptyText: "You do not have any Characters.",
                        addLabel: "Add New Character",
                        addRoute: .newCharacter
                    )
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            } else {
                SignInPanel(message: $message)
            }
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
            lists: HomeLists(
                games: [
                    HomeItem(name: "The Sablewood", route: .game(id: "1")),
                    HomeItem(name: "Witherwild", route: .game(id: "2")),
                ],
                characters: [HomeItem(name: "Marlowe Fairwind", route: .character(id: "3"))]
            ),
            message: .constant(nil)
        )
    }
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}

#Preview("Empty") {
    NavigationStack {
        HomeContent(lists: HomeLists(games: [], characters: []), message: .constant(nil))
    }
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}

#Preview("Loading") {
    NavigationStack {
        HomeContent(lists: HomeLists(games: nil, characters: nil), message: .constant(nil))
    }
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}

#Preview("Signed out") {
    NavigationStack {
        HomeContent(lists: nil, message: .constant(nil))
    }
    .environment(AuthModel(service: InMemoryAuthService(state: .signedOut), repository: InMemoryRepository()))
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}
