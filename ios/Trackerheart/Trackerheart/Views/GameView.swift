//
//  GameView.swift
//  Trackerheart
//

import SwiftUI

/// The New Game and Game screens, which share one form. Ported from
/// web/src/pages/games/new.tsx, [id].tsx and components/Game.tsx.
///
/// Below the form, an existing Game lists its Characters, updating live as
/// they join, leave or save.
struct GameView: View {
    @State private var model: GameViewModel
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
    ///   - gameId: the Game to show, or `nil` for New Game.
    ///   - showsSavedMessage: true when a new Game opens here after its first
    ///     save.
    init(gameId: String?, showsSavedMessage: Bool = false) {
        _model = State(initialValue: GameViewModel(
            gameId: gameId,
            showsSavedMessage: showsSavedMessage
        ))
    }

    /// Names the screen under the app title: the saved Game's name, "New
    /// Game", or "Game" while there's no Game to name.
    private var subtitle: String {
        if let game = model.game { game.name } else if model.isNew { "New Game" } else { "Game" }
    }

    var body: some View {
        ScreenContainer(subtitle: subtitle) {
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
            FormTextField("Game name", text: $model.draft.name, isRequired: true)
            FormTextField("GM name", text: $model.draft.gameMasterName, isRequired: true)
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
            FormFieldLabel("Invite Code")
            // Copy moves under the code when both don't fit on one line, so
            // the code itself never wraps.
            ViewThatFits(in: .horizontal) {
                HStack {
                    inviteCodeText(inviteCode)
                    Spacer()
                    copyButton
                }
                VStack(alignment: .leading, spacing: 8) {
                    inviteCodeText(inviteCode)
                        .minimumScaleFactor(0.5)
                    copyButton
                }
            }
            .formFieldStyle()
        }
    }

    private func inviteCodeText(_ inviteCode: String) -> some View {
        Text(inviteCode)
            .lineLimit(1)
            .textSelection(.enabled)
            .accessibilityLabel("Invite Code")
            .accessibilityValue(inviteCode)
    }

    private var copyButton: some View {
        Button("Copy") { model.copyInviteCode() }
            .buttonStyle(.secondary.size(.small))
            .accessibilityLabel("Copy Invite Code")
    }

    private var actionButtons: some View {
        // At accessibility text sizes, side-by-side buttons are too narrow
        // for "Deleting..." or "Saving...", so they stack.
        let isStacked = dynamicTypeSize.isAccessibilitySize
        let layout = isStacked
            ? AnyLayout(VStackLayout(spacing: Self.actionSpacing))
            : AnyLayout(HStackLayout(alignment: .top, spacing: Self.actionSpacing))

        return layout {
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
            }

            Button(model.isSaving ? "Saving..." : "Save") {
                Task { await save() }
            }
            .buttonStyle(.primary.size(.full))
            .disabled(!model.canSave)
            // New Game has no Delete, so Save sits in the middle at the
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
                .foregroundStyle(Theme.Colors.goldLight)
                .multilineTextAlignment(.center)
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

        let removeLabel = isRemoving ? "Removing..." : "Remove from Game"

        return VStack(spacing: 12) {
            Group {
                if character.playerName.isEmpty {
                    Text(character.name)
                        .font(Theme.Fonts.fieldLabel)
                } else {
                    Text("\(Text(character.name).font(Theme.Fonts.fieldLabel)) (\(character.playerName))")
                }
            }
            .foregroundStyle(Theme.Colors.goldLight)
            .multilineTextAlignment(.center)
            .accessibilityAddTraits(.isHeader)

            VStack(alignment: .leading, spacing: 16) {
                ResourceIconsRow(.hope, value: character.hope, max: Resource.hope.slots)
                ResourceIconsRow(.hitPoints, value: character.hitPoints, max: character.maxHitPoints)
                ResourceIconsRow(.stress, value: character.stress, max: character.maxStress)
                ResourceIconsRow(.armorSlots, value: character.armorSlots, max: character.maxArmorSlots)
            }

            ConfirmButton(
                removeLabel,
                message: "Remove \(character.name) from \(game.name)?",
                style: .tertiary.size(.small)
            ) {
                Task { await model.remove(character) }
            }
            .disabled(isRemoving)
            // Each Character has one of these buttons, so VoiceOver adds the
            // name. It goes after the visible text, so Voice Control still
            // matches "Remove from Game".
            .accessibilityLabel("\(removeLabel), \(character.name)")
            .accessibilityInputLabels([removeLabel, "\(removeLabel) \(character.name)"])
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
}

#Preview("New Game") {
    NavigationStack {
        GameView(gameId: nil)
    }
    .environment(Router())
    .tint(Theme.Colors.tealLight)
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}
