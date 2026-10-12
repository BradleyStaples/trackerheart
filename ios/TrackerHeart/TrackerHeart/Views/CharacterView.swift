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
    /// True while asking whether to discard unsaved edits before going back.
    @State private var isConfirmingDiscard = false
    /// False once the user leaves the screen, so a save that finishes late
    /// doesn't navigate from wherever they are now.
    @State private var isShowing = false
    /// The width of the Delete and Save row, which sizes Save on its own.
    @State private var actionRowWidth: CGFloat = 0

    private static let actionSpacing: CGFloat = 12

    @Environment(Router.self) private var router
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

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

    /// Names the screen under the app title: the saved Character's name, "New
    /// Character", or "Character" while there's no Character to name.
    private var subtitle: String {
        if let character = model.character {
            character.name
        } else if model.isNew {
            "New Character"
        } else {
            "Character"
        }
    }

    var body: some View {
        ScreenContainer(subtitle: subtitle) {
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
        .statusMessage($model.statusMessage)
        // With unsaved edits, Back asks before discarding them. Hiding the
        // system Back button also turns off the swipe back, which would skip
        // the question.
        .navigationBarBackButtonHidden(model.hasUnsavedChanges)
        .toolbar {
            if model.hasUnsavedChanges {
                ToolbarItem(placement: .topBarLeading) {
                    Button {
                        isConfirmingDiscard = true
                    } label: {
                        Image(systemName: "chevron.backward")
                    }
                    .accessibilityLabel("Back")
                }
            }
        }
        .confirmation(
            "Discard changes?",
            isPresented: $isConfirmingDiscard,
            confirmLabel: "Discard",
            cancelLabel: "Keep Editing"
        ) {
            router.goBack()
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
            FormTextField("Character name", text: $model.draft.name, isRequired: true)
            FormTextField("Player name", text: $model.draft.playerName, isRequired: true)
            ResourceEditor(.hope, value: $model.draft.hope)
            ResourceEditor(.hitPoints, value: $model.draft.hitPoints, max: $model.draft.maxHitPoints)
            ResourceEditor(.stress, value: $model.draft.stress, max: $model.draft.maxStress)
            ResourceEditor(.armorSlots, value: $model.draft.armorSlots, max: $model.draft.maxArmorSlots)
            actionButtons
                .padding(.top, 16)
        }
    }

    private var actionButtons: some View {
        // At accessibility text sizes, side-by-side buttons are too narrow
        // for "Deleting..." or "Saving...", so they stack.
        let isStacked = dynamicTypeSize.isAccessibilitySize
        let layout = isStacked
            ? AnyLayout(VStackLayout(spacing: Self.actionSpacing))
            : AnyLayout(HStackLayout(alignment: .top, spacing: Self.actionSpacing))

        return layout {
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
            }

            Button(model.isSaving ? "Saving..." : "Save") {
                Task { await save() }
            }
            .buttonStyle(.primary.size(.full))
            .disabled(!model.canSave)
            // New Character has no Delete, so Save sits in the middle at the
            // width it has beside Delete.
            .frame(width: model.isNew && !isStacked ? max(0, (actionRowWidth - Self.actionSpacing) / 2) : nil)
        }
        .frame(maxWidth: .infinity)
        .onGeometryChange(for: CGFloat.self) { geometry in
            geometry.size.width
        } action: { width in
            actionRowWidth = width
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
                .foregroundStyle(Theme.Colors.tealLight)
                .multilineTextAlignment(.center)
                .accessibilityAddTraits(.isHeader)

            ResourceIconsRow(.fear, value: game.fear, max: Resource.fear.slots)

            ConfirmButton(
                model.isLeaving ? "Removing..." : "Leave Game",
                message: "Leave \(game.name)?",
                style: .tertiary.size(.small)
            ) {
                Task { await model.leave() }
            }
            .disabled(model.isLeaving)
        }
        .frame(maxWidth: .infinity)
    }

    /// "This character is part of <game> by <GM name>", with the Game's name
    /// in gold. Leaves out "by" when the GM didn't give a name.
    private func partOfGameText(_ game: Game) -> Text {
        let gameName = Text(game.name).foregroundStyle(Theme.Colors.goldLight)
        if game.gameMasterName.isEmpty {
            return Text("This character is part of \(gameName)")
        }
        return Text("This character is part of \(gameName) by \(game.gameMasterName)")
    }

    private var joinGameForm: some View {
        VStack(alignment: .leading, spacing: 16) {
            if let lostGame = model.lostGame {
                Text("This character is no longer part of \(Text(lostGame.name).foregroundStyle(Theme.Colors.goldLight)).")
                    .frame(maxWidth: .infinity)
                    .multilineTextAlignment(.center)
            }

            Text("Join a Game")
                .font(Theme.Fonts.sectionHeading)
                .foregroundStyle(Theme.Colors.goldLight)
                .accessibilityAddTraits(.isHeader)

            VStack(alignment: .leading, spacing: 4) {
                FormFieldLabel("Invite Code", isRequired: true)
                // No placeholder: the visible label above already names the
                // field, and placeholder gray is too faint on white.
                TextField("", text: $model.inviteCode)
                    .accessibilityLabel(FormFieldLabel.accessibilityLabel("Invite Code", isRequired: true))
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
}

#Preview("New Character") {
    NavigationStack {
        CharacterView(characterId: nil)
    }
    .environment(Router())
    .tint(Theme.Colors.tealLight)
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}
