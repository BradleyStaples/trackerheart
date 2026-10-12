//
//  LoadStateMessage.swift
//  TrackerHeart
//

import SwiftUI

/// What the Game and Character screens show in place of their form while it
/// loads, or when there's nothing to load: "Loading...", or a message such as
/// "Game not found." with a Home button.
struct LoadStateMessage: View {
    private let text: String
    /// Shown below `text`, such as a hint while loading is slow.
    private let detail: String?
    private let showsHomeButton: Bool

    @Environment(Router.self) private var router

    private init(text: String, detail: String?, showsHomeButton: Bool) {
        self.text = text
        self.detail = detail
        self.showsHomeButton = showsHomeButton
    }

    /// "Loading...", with a hint about the connection once `isSlow` is true.
    static func loading(isSlow: Bool) -> LoadStateMessage {
        LoadStateMessage(
            text: "Loading...",
            detail: isSlow ? "This is taking a while. Check your internet connection." : nil,
            showsHomeButton: false
        )
    }

    /// A message saying there's nothing to show, with a Home button.
    static func unavailable(_ text: String) -> LoadStateMessage {
        LoadStateMessage(text: text, detail: nil, showsHomeButton: true)
    }

    var body: some View {
        VStack(spacing: 16) {
            Text(text)
            if let detail {
                Text(detail)
                    .foregroundStyle(Theme.Colors.tealLight)
            }
            if showsHomeButton {
                Button("Home") { router.goHome() }
                    .buttonStyle(.secondary.size(.full))
            }
        }
        .multilineTextAlignment(.center)
        .frame(maxWidth: .infinity)
        .animation(.default, value: detail)
    }
}

#Preview("Slow loading") {
    NavigationStack {
        ScreenContainer {
            LoadStateMessage.loading(isSlow: true)
        }
    }
    .environment(Router())
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}

#Preview("Deleted") {
    NavigationStack {
        ScreenContainer {
            LoadStateMessage.unavailable("This Game has been deleted.")
        }
    }
    .environment(Router())
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}
