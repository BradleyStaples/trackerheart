//
//  GameView.swift
//  TrackerHeart
//

import SwiftUI

/// The New Game and Game screens, which share one form. Ported from
/// web/src/pages/games/new.tsx, [id].tsx and components/Game.tsx.
///
/// Below the form, an existing Game lists its Characters, updating live as
/// they join, leave or save.
struct GameView: View {
    @State private var model: GameViewModel
    /// Where to go once the user confirms discarding unsaved edits.
    @State private var pendingExit: Exit?
    /// False once the user leaves the screen, so a save that finishes late
    /// doesn't navigate from wherever they are now.
    @State private var isShowing = false

    @Environment(Router.self) private var router

    private enum Exit {
        case back, home
    }

    /// - Parameters:
    ///   - gameId: the Game to show, or `nil` for New Game.
    ///   - showsSavedMessage: true when a new Game opens here after its first
    ///     save.
    init(gameId: String?, showsSavedMessage: Bool = false) {
        _model = State(initialValue: GameViewModel(
            gameId: gameId,
            showsSavedMessage: showsSavedMessage
        ))
    }

    var body: some View {
        ScreenContainer {
            switch model.loadState {
            case .loading:
                LoadStateMessage.loading(isSlow: model.isSlowToLoad)
            case .notFound:
                LoadStateMessage.unavailable("Game not found.")
            case .deleted:
                LoadStateMessage.unavailable("This Game has been deleted.")
            case .failed:
                LoadStateMessage.unavailable("Unable to load this Game. Please try again.")
            case .loaded:
                VStack(alignment: .leading, spacing: 16) {
                    form
                    charactersInGame
                }
            }
        }
        // With unsaved edits, Back asks before discarding them. Hiding the
        // system Back button also turns off the swipe back, which would skip
        // the question.
        .navigationBarBackButtonHidden(model.hasUnsavedChanges)
        .toolbar {
            if model.hasUnsavedChanges {
                ToolbarItem(placement: .topBarLeading) {
                    Button {
                        pendingExit = .back
                    } label: {
                        Image(systemName: "chevron.backward")
                    }
                    .accessibilityLabel("Back")
                }
            }
        }
        .confirmation(
            "Discard changes?",
            isPresented: Binding(
                get: { pendingExit != nil },
                set: { if !$0 { pendingExit = nil } }
            ),
            confirmLabel: "Discard"
        ) {
            if let pendingExit {
                exit(pendingExit)
            }
        }
        .task {
            await model.follow()
        }
        .onAppear { isShowing = true }
        .onDisappear { isShowing = false }
    }

    // MARK: - Form

    private var form: some View {
        VStack(alignment: .leading, spacing: 16) {
            FormTextField("Game name", text: $model.draft.name)
            FormTextField("GM name", text: $model.draft.gameMasterName)
            if let inviteCode = model.formattedInviteCode {
                inviteCodeField(inviteCode)
            }
            ResourceEditor(.fear, value: $model.draft.fear)
            actionButtons
                .padding(.top, 16)
        }
    }

    private func inviteCodeField(_ inviteCode: String) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text("Invite Code:")
                .font(Theme.Fonts.fieldLabel)
                .accessibilityHidden(true)
            HStack {
                Text(inviteCode)
                    .textSelection(.enabled)
                    .accessibilityLabel("Invite Code")
                    .accessibilityValue(inviteCode)
                Spacer()
                Button("Copy") { model.copyInviteCode() }
                    .buttonStyle(.secondary.size(.small))
                    .accessibilityLabel("Copy Invite Code")
                    .statusMessage($model.copyMessage)
            }
            .formFieldStyle()
        }
    }

    private var actionButtons: some View {
        HStack(alignment: .top, spacing: 12) {
            Button("Home") {
                leave(to: .home)
            }
            .buttonStyle(.secondary.size(.full))

            // An empty slot on New Game keeps Save on the right, as on the web.
            Group {
                if let game = model.game {
                    ConfirmButton(
                        model.isDeleting ? "Deleting..." : "Delete",
                        message: "Are you sure you want to delete \(game.name)? This cannot be undone.",
                        style: .destructive.size(.full)
                    ) {
                        Task {
                            if await model.delete() {
                                router.goHome()
                            }
                        }
                    }
                    .disabled(model.isDeleting || model.isSaving)
                    .statusMessage($model.deleteMessage)
                } else {
                    Color.clear.frame(height: 0)
                }
            }
            .frame(maxWidth: .infinity)

            Button(model.isSaving ? "Saving..." : "Save") {
                Task { await save() }
            }
            .buttonStyle(.primary.size(.full))
            .disabled(!model.canSave)
            .statusMessage($model.saveMessage)
        }
    }

    // MARK: - Characters

    @ViewBuilder
    private var charactersInGame: some View {
        if model.game != nil, !model.hasLoadedCharacters {
            Text("Loading Characters...")
                .frame(maxWidth: .infinity)
                .padding(.top, 16)
        } else if let game = model.game, !model.characters.isEmpty {
            Rectangle()
                .fill(Theme.Colors.teal)
                .frame(height: 2)
                .padding(.vertical, 8)
                .accessibilityHidden(true)

            Text("Characters in game: \(model.characters.count)")
                .font(Theme.Fonts.sectionHeading)
                .foregroundStyle(Theme.Colors.gold)
                .frame(maxWidth: .infinity)
                .accessibilityAddTraits(.isHeader)

            ForEach(Array(model.characters.enumerated()), id: \.element.id) { index, character in
                if index > 0 {
                    Rectangle()
                        .fill(Theme.Colors.teal)
                        .frame(height: 2)
                        .accessibilityHidden(true)
                }
                characterCard(character, in: game)
            }
        }
    }

    private func characterCard(_ character: Character, in game: Game) -> some View {
        let characterId = character.id ?? ""
        let isRemoving = model.removingCharacterIds.contains(characterId)

        return VStack(spacing: 12) {
            Group {
                if character.playerName.isEmpty {
                    Text(character.name)
                        .font(Theme.Fonts.fieldLabel)
                } else {
                    Text("\(Text(character.name).font(Theme.Fonts.fieldLabel)) (\(character.playerName))")
                }
            }
            .foregroundStyle(Theme.Colors.gold)
            .multilineTextAlignment(.center)
            .accessibilityAddTraits(.isHeader)

            VStack(alignment: .leading, spacing: 8) {
                ResourceIconsRow(.hope, value: character.hope, max: Resource.hope.slots)
                ResourceIconsRow(.hitPoints, value: character.hitPoints, max: character.maxHitPoints)
                ResourceIconsRow(.stress, value: character.stress, max: character.maxStress)
                ResourceIconsRow(.armorSlots, value: character.armorSlots, max: character.maxArmorSlots)
            }

            ConfirmButton(
                isRemoving ? "Removing..." : "Remove from Game",
                message: "Remove \(character.name) from \(game.name)?",
                style: .tertiary.size(.small)
            ) {
                Task { await model.remove(character) }
            }
            .disabled(isRemoving)
            .accessibilityLabel("Remove \(character.name) from Game")
            .statusMessage(Binding(
                get: { model.removeMessages[characterId] },
                set: { model.removeMessages[characterId] = $0 }
            ))
        }
        .frame(maxWidth: .infinity)
    }

    // MARK: - Navigation

    private func save() async {
        if let newGameId = await model.save(), isShowing {
            // Back from the new Game's screen goes Home, not to New Game.
            router.replaceTop(with: .game(id: newGameId, showsSavedMessage: true))
        }
    }

    /// Leaves the screen, first asking to discard any unsaved edits.
    private func leave(to destination: Exit) {
        if model.hasUnsavedChanges {
            pendingExit = destination
        } else {
            exit(destination)
        }
    }

    private func exit(_ destination: Exit) {
        switch destination {
        case .back: router.goBack()
        case .home: router.goHome()
        }
    }
}

#Preview("New Game") {
    NavigationStack {
        GameView(gameId: nil)
    }
    .environment(Router())
    .tint(Theme.Colors.teal)
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}
