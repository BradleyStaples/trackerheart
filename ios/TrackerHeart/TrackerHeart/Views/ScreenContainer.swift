//
//  ScreenContainer.swift
//  TrackerHeart
//

import SwiftUI

/// The frame around every screen: the "Trackerheart" title, an optional
/// subtitle, a blue rule, the screen's content in a scrolling column on the
/// purple background, and a "License & Credits" link at the bottom. Ported
/// from web/src/components/Wrapper.tsx.
///
/// The column starts the same distance from the top of the screen whether or
/// not a navigation bar is showing, so the header doesn't drop below the Back
/// button on pushed screens. That needs `providesScreenTopInset()` on
/// the `NavigationStack`, as `ContentView` does; without it the column starts
/// below any bars.
struct ScreenContainer<Content: View>: View {
    private let subtitle: String?
    private let showsLicenseLink: Bool
    private let content: Content

    /// The web app's 340-point column, widened as the text size grows.
    @ScaledMetric(relativeTo: .body) private var contentWidth: CGFloat = 340

    @Environment(\.screenTopInset) private var screenTopInset

    /// - Parameter showsLicenseLink: pass `false` only on the License &
    ///   Credits screen itself.
    init(
        subtitle: String? = nil,
        showsLicenseLink: Bool = true,
        @ViewBuilder content: () -> Content
    ) {
        self.subtitle = subtitle
        self.showsLicenseLink = showsLicenseLink
        self.content = content()
    }

    var body: some View {
        // The column is at least as tall as the visible area, so the spacer
        // pins the License & Credits link to the bottom of the screen when the
        // content is short, and leaves it after the content when it scrolls.
        GeometryReader { geometry in
            ScrollView {
                VStack(spacing: 16) {
                    header

                    content
                        .frame(maxWidth: contentWidth)
                        .padding(.horizontal, 16)
                        .frame(maxWidth: .infinity)

                    if showsLicenseLink {
                        Spacer(minLength: 32)
                        NavigationLink("License & Credits", value: Route.license)
                            .font(Theme.Fonts.fieldLabel)
                            .foregroundStyle(Theme.Colors.teal)
                    }
                }
                .padding(.top, 32 + (screenTopInset ?? 0))
                .padding(.bottom, 32)
                .frame(minHeight: geometry.size.height, alignment: .top)
            }
            .scrollDismissesKeyboard(.interactively)
        }
        // Lay out from the top of the screen, ignoring the status and
        // navigation bars, then pad back down by the status bar alone.
        .ignoresSafeArea(.container, edges: screenTopInset == nil ? [] : .top)
        .font(Theme.Fonts.bodyText)
        .foregroundStyle(Theme.Colors.gray)
        .background(Theme.Colors.purple)
    }

    private var header: some View {
        VStack(spacing: 4) {
            Text("Trackerheart")
                .font(Theme.Fonts.appTitle)
                .foregroundStyle(Theme.Colors.gold)
                .accessibilityAddTraits(.isHeader)
            if let subtitle {
                Text(subtitle)
                    .font(Theme.Fonts.subtitle)
                    .foregroundStyle(Theme.Colors.teal)
                    .accessibilityAddTraits(.isHeader)
            }
        }
        .multilineTextAlignment(.center)
        .padding(.horizontal, 16)
        .padding(.bottom, 8)
        .frame(maxWidth: .infinity)
        .overlay(alignment: .bottom) {
            Rectangle()
                .fill(Theme.Colors.blue)
                .frame(height: 3)
        }
        .padding(.bottom, 8)
    }
}

extension EnvironmentValues {
    /// The window's top safe-area inset (the status bar or sensor housing),
    /// not counting any navigation bar. `nil` when unknown.
    @Entry var screenTopInset: CGFloat?
}

extension View {
    /// Measures this view's top safe-area inset and passes it down as
    /// `\.screenTopInset`. Apply it to the `NavigationStack`, outside which
    /// the inset doesn't include the navigation bar.
    func providesScreenTopInset() -> some View {
        modifier(ScreenTopInsetReader())
    }
}

private struct ScreenTopInsetReader: ViewModifier {
    @State private var inset: CGFloat?

    func body(content: Content) -> some View {
        content
            .environment(\.screenTopInset, inset)
            .onGeometryChange(for: CGFloat.self) { geometry in
                geometry.safeAreaInsets.top
            } action: { newInset in
                inset = newInset
            }
    }
}

#Preview("With subtitle") {
    NavigationStack {
        ScreenContainer(subtitle: "An app to track GM & Player resources in Daggerheart") {
            VStack(alignment: .leading, spacing: 12) {
                Text("As GM, Your Games:")
                    .font(Theme.Fonts.sectionHeading)
                    .foregroundStyle(Theme.Colors.gold)
                Text("You do not have any Games.")
                Button("Add New Game") {}
                    .buttonStyle(.tertiary.size(.small))
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}

#Preview("Without subtitle") {
    NavigationStack {
        ScreenContainer {
            Text("Screen content")
        }
    }
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}

#Preview("Tall content") {
    NavigationStack {
        ScreenContainer {
            VStack(spacing: 12) {
                ForEach(1...30, id: \.self) { number in
                    Text("Row \(number)")
                }
            }
        }
    }
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}

#Preview("Without License link") {
    NavigationStack {
        ScreenContainer(subtitle: "License & Credits", showsLicenseLink: false) {
            Text("License text")
        }
    }
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}

#Preview("Pushed, with Back button") {
    NavigationStack(path: .constant([Route.newGame])) {
        ScreenContainer(subtitle: "Home") {
            Text("Home content")
        }
        .navigationDestination(for: Route.self) { _ in
            ScreenContainer(subtitle: "New Game") {
                Text("Screen content")
            }
        }
    }
    .tint(Theme.Colors.teal)
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}
