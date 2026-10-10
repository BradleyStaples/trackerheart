//
//  StatusMessage.swift
//  TrackerHeart
//

import SwiftUI

/// A short-lived message such as "Game saved.", "Error saving, please try
/// again." or "Invite Code copied." Ported from web/src/components/Toast.tsx.
///
/// Each message has its own identity, so showing the same text again restarts
/// its timer.
struct StatusMessage: Equatable, Identifiable {
    enum Tone {
        case info, success, error
    }

    let id = UUID()
    let text: String
    let tone: Tone

    /// For confirmations such as "Invite Code copied."
    static func info(_ text: String) -> StatusMessage {
        StatusMessage(text: text, tone: .info)
    }

    /// For completed saves, such as "Game saved."
    static func success(_ text: String) -> StatusMessage {
        StatusMessage(text: text, tone: .success)
    }

    /// For failures, such as "Error saving, please try again."
    static func error(_ text: String) -> StatusMessage {
        StatusMessage(text: text, tone: .error)
    }
}

extension View {
    /// Shows `message` over this view for a few seconds, then sets it to `nil`.
    /// Apply it to the control the message is about, such as the Save button,
    /// as the web app anchors its toasts.
    func statusMessage(_ message: Binding<StatusMessage?>, alignment: Alignment = .center) -> some View {
        modifier(StatusMessageModifier(message: message, alignment: alignment))
    }
}

private struct StatusMessageModifier: ViewModifier {
    @Binding var message: StatusMessage?
    let alignment: Alignment

    /// The web app's DISPLAY_DURATION.
    private static let displayDuration: Duration = .seconds(3)

    func body(content: Content) -> some View {
        content
            .overlay(alignment: alignment) {
                if let message {
                    StatusMessageView(message: message) {
                        self.message = nil
                    }
                    .transition(.opacity)
                }
            }
            // Draw over the views that follow this one in a stack.
            .zIndex(message == nil ? 0 : 1)
            .animation(.easeInOut(duration: 0.2), value: message)
            .task(id: message?.id) {
                guard let shown = message else { return }
                AccessibilityNotification.Announcement(shown.text).post()
                try? await Task.sleep(for: Self.displayDuration)
                // A newer message cancels this task and starts its own timer.
                if !Task.isCancelled, message?.id == shown.id {
                    message = nil
                }
            }
    }
}

private struct StatusMessageView: View {
    let message: StatusMessage
    let onDismiss: () -> Void

    var body: some View {
        HStack(spacing: 8) {
            Text(message.text)
                .font(Theme.Fonts.button)
                .multilineTextAlignment(.center)
                .frame(maxWidth: .infinity)
            Button(action: onDismiss) {
                Image(systemName: "xmark")
                    .font(.caption.bold())
            }
            .accessibilityLabel("Dismiss")
        }
        .foregroundStyle(message.tone.textColor)
        .padding(.horizontal, 12)
        .padding(.vertical, 10)
        .frame(minWidth: 192)
        .fixedSize(horizontal: false, vertical: true)
        .background(message.tone.backgroundColor, in: .rect(cornerRadius: 8))
        .shadow(color: .black.opacity(0.25), radius: 4, y: 2)
        .accessibilityElement(children: .contain)
    }
}

// The web app's Tailwind 4 colors (converted from oklch to sRGB):
// blue-200/700, red-200/700, and Flowbite's white toast with gray-500 text.
private extension StatusMessage.Tone {
    var backgroundColor: Color {
        switch self {
        case .info: .white
        case .success: Color(hex: 0xbedbff)
        case .error: Color(hex: 0xffc9c9)
        }
    }

    var textColor: Color {
        switch self {
        case .info: Color(hex: 0x6a7282)
        case .success: Color(hex: 0x1447e6)
        case .error: Color(hex: 0xc10007)
        }
    }
}

#Preview {
    @Previewable @State var message: StatusMessage?

    VStack(spacing: 24) {
        Button("Save") {
            message = .success("Game saved.")
        }
        .buttonStyle(.primary.size(.large))
        .statusMessage($message)

        Button("Fail") {
            message = .error("Error saving, please try again.")
        }
        .buttonStyle(.destructive)

        Button("Copy") {
            message = .info("Invite Code copied.")
        }
        .buttonStyle(.tertiary.size(.small))
    }
    .padding()
    .frame(maxWidth: .infinity, maxHeight: .infinity)
    .background(Theme.Colors.purple)
    .onAppear { FontRegistration.registerBundledFonts() }
}
