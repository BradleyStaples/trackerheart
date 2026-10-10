//
//  CharacterView.swift
//  TrackerHeart
//

import SwiftUI

/// The New Character and Character screens, which share one form. Ported from
/// web/src/pages/characters/new.tsx, [id].tsx and components/Character.tsx.
///
/// Below the form, a saved Character shows its Game, with the GM's Fear
/// updating live and a Leave Game button, or a Join a Game form when it isn't
/// in one.
struct CharacterView: View {
    @State private var model: CharacterViewModel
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
    ///   - characterId: the Character to show, or `nil` for New Character.
    ///   - showsSavedMessage: true when a new Character opens here after its
    ///     first save.
    init(characterId: String?, showsSavedMessage: Bool = false) {
        _model = State(initialValue: CharacterViewModel(
            characterId: characterId,
            showsSavedMessage: showsSavedMessage
        ))
    }

    var body: some View {
        ScreenContainer {
            switch model.loadState {
            case .loading:
                LoadStateMessage.loading(isSlow: model.isSlowToLoad)
            case .notFound:
                LoadStateMessage.unavailable("Character not found.")
            case .deleted:
                LoadStateMessage.unavailable("This Character has been deleted.")
            case .failed:
                LoadStateMessage.unavailable("Unable to load this Character. Please try again.")
            case .loaded:
                VStack(alignment: .leading, spacing: 16) {
                    form
                    gameSection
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
            FormTextField("Character name", text: $model.draft.name)
            FormTextField("Player name", text: $model.draft.playerName)
            ResourceEditor(.hope, value: $model.draft.hope)
            ResourceEditor(.hitPoints, value: $model.draft.hitPoints, max: $model.draft.maxHitPoints)
            ResourceEditor(.stress, value: $model.draft.stress, max: $model.draft.maxStress)
            ResourceEditor(.armorSlots, value: $model.draft.armorSlots, max: $model.draft.maxArmorSlots)
            actionButtons
                .padding(.top, 16)
        }
    }

    private var actionButtons: some View {
        HStack(alignment: .top, spacing: 12) {
            Button("Home") {
                leave(to: .home)
            }
            .buttonStyle(.secondary.size(.full))

            // An empty slot on New Character keeps Save on the right, as on
            // the web.
            Group {
                if let character = model.character {
                    ConfirmButton(
                        model.isDeleting ? "Deleting..." : "Delete",
                        message: "Are you sure you want to delete \(character.name)? This cannot be undone.",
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

    // MARK: - Game

    /// Only saved Characters can join or leave Games, so New Character shows
    /// nothing here.
    @ViewBuilder
    private var gameSection: some View {
        switch model.membership {
        case .unknown:
            if !model.isNew {
                divider
                Text("Loading...")
                    .frame(maxWidth: .infinity)
            }
        case .joined(let game):
            divider
            joinedGame(game)
        case .none:
            divider
            joinGameForm
        }
    }

    private var divider: some View {
        Rectangle()
            .fill(Theme.Colors.teal)
            .frame(height: 2)
            .padding(.vertical, 8)
            .accessibilityHidden(true)
    }

    private func joinedGame(_ game: Game) -> some View {
        VStack(spacing: 16) {
            partOfGameText(game)
                .font(Theme.Fonts.sectionHeading)
                .foregroundStyle(Theme.Colors.teal)
                .multilineTextAlignment(.center)
                .accessibilityAddTraits(.isHeader)

            ResourceIconsRow(.fear, value: game.fear, max: Resource.fear.slots)

            VStack(spacing: 8) {
                ConfirmButton(
                    model.isLeaving ? "Removing..." : "Leave Game",
                    message: "Leave \(game.name)?",
                    style: .tertiary.size(.small)
                ) {
                    Task { await model.leave() }
                }
                .disabled(model.isLeaving)

                if let leaveError = model.leaveError {
                    Text(leaveError)
                        .multilineTextAlignment(.center)
                }
            }
        }
        .frame(maxWidth: .infinity)
    }

    /// "This character is part of <game> by <GM name>", with the Game's name
    /// in gold. Leaves out "by" when the GM didn't give a name.
    private func partOfGameText(_ game: Game) -> Text {
        let gameName = Text(game.name).foregroundStyle(Theme.Colors.gold)
        if game.gameMasterName.isEmpty {
            return Text("This character is part of \(gameName)")
        }
        return Text("This character is part of \(gameName) by \(game.gameMasterName)")
    }

    private var joinGameForm: some View {
        VStack(alignment: .leading, spacing: 16) {
            if let lostGame = model.lostGame {
                Text("This character is no longer part of \(Text(lostGame.name).foregroundStyle(Theme.Colors.gold)).")
                    .frame(maxWidth: .infinity)
                    .multilineTextAlignment(.center)
            }

            Text("Join a Game")
                .font(Theme.Fonts.sectionHeading)
                .foregroundStyle(Theme.Colors.gold)
                .accessibilityAddTraits(.isHeader)

            VStack(alignment: .leading, spacing: 4) {
                Text("Invite Code:")
                    .font(Theme.Fonts.fieldLabel)
                    .accessibilityHidden(true)
                TextField("Invite Code", text: $model.inviteCode)
                    .textInputAutocapitalization(.characters)
                    .autocorrectionDisabled()
                    .submitLabel(.join)
                    .onSubmit {
                        Task { await model.join() }
                    }
                    .formFieldStyle()
            }

            Button(model.isJoining ? "Joining..." : "Join Game") {
                Task { await model.join() }
            }
            .buttonStyle(.primary.size(.large))
            .disabled(!model.canJoin)

            if let joinError = model.joinError {
                Text(joinError)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    // MARK: - Navigation

    private func save() async {
        if let newCharacterId = await model.save(), isShowing {
            // Back from the new Character's screen goes Home, not to New
            // Character.
            router.replaceTop(with: .character(id: newCharacterId, showsSavedMessage: true))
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

#Preview("New Character") {
    NavigationStack {
        CharacterView(characterId: nil)
    }
    .environment(Router())
    .tint(Theme.Colors.teal)
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}
