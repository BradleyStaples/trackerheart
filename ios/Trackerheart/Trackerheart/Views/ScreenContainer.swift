//
//  ScreenContainer.swift
//  Trackerheart
//

import SwiftUI

/// The frame around every screen: the "Trackerheart" title, an optional
/// subtitle, a blue rule, the screen's content in a scrolling column on the
/// purple background, and "License & Credits" and "How To Play" links at the
/// bottom. Ported from web/src/components/Wrapper.tsx.
///
/// The column starts the same distance from the top of the screen whether or
/// not a navigation bar is showing, so the header doesn't drop below the Back
/// button on pushed screens. That needs `providesScreenTopInset()` on
/// the `NavigationStack`, as `ContentView` does; without it the column starts
/// below any bars.
struct ScreenContainer<Content: View>: View {
    private let subtitle: String?
    private let footerScreen: FooterScreen?
    private let showsAccountLink: Bool
    private let content: Content

    @Environment(\.screenTopInset) private var screenTopInset
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    /// - Parameters:
    ///   - footerScreen: the footer screen being shown, which the footer
    ///     leaves out of its links. `nil` on every other screen.
    ///   - showsAccountLink: true on Home while signed in, which adds an
    ///     "Account" link at the start of the footer.
    init(
        subtitle: String? = nil,
        footerScreen: FooterScreen? = nil,
        showsAccountLink: Bool = false,
        @ViewBuilder content: () -> Content
    ) {
        self.subtitle = subtitle
        self.footerScreen = footerScreen
        self.showsAccountLink = showsAccountLink
        self.content = content()
    }

    var body: some View {
        // The column is at least as tall as the visible area, so the spacer
        // pins the footer links to the bottom of the screen when the content
        // is short, and leaves them after the content when it scrolls.
        GeometryReader { geometry in
            ScrollView {
                VStack(spacing: 16) {
                    header

                    // Full screen width, unlike the web's fixed 340px column.
                    content
                        .padding(.horizontal, 16)
                        .frame(maxWidth: .infinity)

                    Spacer(minLength: 32)
                    footer
                }
                .padding(.top, 32 + (screenTopInset ?? 0))
                .padding(.bottom, 32)
                .frame(minHeight: geometry.size.height, alignment: .top)
            }
            .scrollDismissesKeyboard(.interactively)
        }
        // Content scrolled up would otherwise show through behind the status
        // bar's clock and icons. Inside `ignoresSafeArea`, so it starts at the
        // top of the screen.
        .overlay(alignment: .top) {
            if let screenTopInset {
                Theme.Colors.purple
                    .frame(height: screenTopInset)
                    .accessibilityHidden(true)
            }
        }
        // Lay out from the top of the screen, ignoring the status and
        // navigation bars, then pad back down by the status bar alone.
        .ignoresSafeArea(.container, edges: screenTopInset == nil ? [] : .top)
        .font(Theme.Fonts.bodyText)
        .foregroundStyle(Theme.Colors.gray)
        .background(Theme.Colors.purple)
    }

    /// Account if shown, then the links to the footer screens, except the one
    /// being shown, separated by a pipe.
    private var footer: some View {
        var links = FooterScreen.allCases
            .filter { $0 != footerScreen }
            .map { (title: $0.title, route: $0.route) }
        if showsAccountLink {
            links.insert((title: "Account", route: .account), at: 0)
        }
        // At accessibility text sizes the links stack, without the pipes, so
        // three still fit.
        let isStacked = dynamicTypeSize.isAccessibilitySize
        let layout = isStacked
            ? AnyLayout(VStackLayout(spacing: 8))
            : AnyLayout(HStackLayout(spacing: 8))
        return layout {
            ForEach(Array(links.enumerated()), id: \.element.route) { index, link in
                if index > 0 && !isStacked {
                    // VoiceOver would read the pipe out as "vertical line".
                    Text("|")
                        .accessibilityHidden(true)
                }
                NavigationLink(link.title, value: link.route)
            }
        }
        .font(Theme.Fonts.fieldLabel)
        .foregroundStyle(Theme.Colors.tealLight)
        .padding(.horizontal, 16)
    }

    private var header: some View {
        VStack(spacing: 4) {
            Text("Trackerheart")
                .font(Theme.Fonts.appTitle)
                .foregroundStyle(Theme.Colors.gold)
                .lineLimit(1)
                .minimumScaleFactor(0.5)
                // Clear of the Back button on either side, so the title stays
                // centered.
                .padding(.horizontal, 48)
                .accessibilityAddTraits(.isHeader)
            if let subtitle {
                Text(subtitle)
                    .font(Theme.Fonts.subtitle)
                    .foregroundStyle(Theme.Colors.teal)
                    .accessibilityAddTraits(.isHeader)
            }
        }
        .multilineTextAlignment(.center)
        // Gold and teal only pass contrast as large text, so the header never
        // shrinks below the default size. It's large already, so it stops
        // growing at the first accessibility size rather than filling the
        // screen.
        .dynamicTypeSize(.large ... .accessibility1)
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

/// The screens linked from the footer of every screen, in the order shown.
enum FooterScreen: CaseIterable {
    case license
    case howToPlay

    var title: String {
        switch self {
        case .license: "License & Credits"
        case .howToPlay: "How To Play"
        }
    }

    var route: Route {
        switch self {
        case .license: .license
        case .howToPlay: .howToPlay
        }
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
                    .foregroundStyle(Theme.Colors.goldLight)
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
        ScreenContainer(subtitle: "License & Credits", footerScreen: .license) {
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
    .tint(Theme.Colors.tealLight)
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}
