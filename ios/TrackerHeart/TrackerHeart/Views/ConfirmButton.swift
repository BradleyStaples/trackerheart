//
//  ConfirmButton.swift
//  TrackerHeart
//

import SwiftUI

/// A button that asks for confirmation before it acts. Ported from
/// web/src/components/ConfirmModal.tsx.
struct ConfirmButton: View {
    private let label: String
    private let message: String
    private let style: TrackerButtonStyle
    private let onConfirm: () -> Void

    @State private var isConfirming = false

    /// - Parameters:
    ///   - label: the button's label, such as "Delete" or "Deleting...".
    ///   - message: the question to confirm, such as "Leave <game>?".
    ///   - style: defaults to a large destructive button, as on the web.
    init(
        _ label: String,
        message: String,
        style: TrackerButtonStyle = .destructive.size(.large),
        onConfirm: @escaping () -> Void
    ) {
        self.label = label
        self.message = message
        self.style = style
        self.onConfirm = onConfirm
    }

    var body: some View {
        Button(label) {
            isConfirming = true
        }
        .buttonStyle(style)
        .confirmation(message, isPresented: $isConfirming, onConfirm: onConfirm)
    }
}

extension View {
    /// Asks `message` with confirm and cancel buttons (Confirm and Cancel by
    /// default) while `isPresented` is true, calling `onConfirm` if the user
    /// confirms. For confirmations not started by a button, such as "Discard
    /// changes?" when leaving a screen.
    func confirmation(
        _ message: String,
        isPresented: Binding<Bool>,
        confirmLabel: String = "Confirm",
        cancelLabel: String = "Cancel",
        onConfirm: @escaping () -> Void
    ) -> some View {
        // The alert's buttons take the tint where it's attached. The app's
        // teal-light tint, there for the Back button, is unreadable on the
        // alert's light background, so the alert hangs off a background view
        // with the system blue instead. (`Color.accentColor` would pick up
        // the teal-light tint.)
        background {
            Color.clear
                .alert(message, isPresented: isPresented) {
                    Button(confirmLabel, role: .destructive, action: onConfirm)
                    Button(cancelLabel, role: .cancel) {}
                }
                .tint(.blue)
        }
    }
}

#Preview {
    @Previewable @State var deleted = false

    VStack(spacing: 16) {
        ConfirmButton(
            "Delete",
            message: "Are you sure you want to delete The Sablewood? This cannot be undone."
        ) {
            deleted = true
        }
        ConfirmButton(
            "Leave Game",
            message: "Leave The Sablewood?",
            style: .tertiary.size(.small)
        ) {}
        Text(deleted ? "Deleted" : "Not deleted")
            .foregroundStyle(Theme.Colors.gray)
    }
    .padding()
    .frame(maxWidth: .infinity, maxHeight: .infinity)
    .background(Theme.Colors.purple)
    .onAppear { FontRegistration.registerBundledFonts() }
}
