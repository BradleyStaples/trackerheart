//
//  Theme.swift
//  Trackerheart
//

import SwiftUI

/// The brand colors and fonts from docs/requirements.md ("Visual design").
///
/// On purple, gold and teal only reach the 3:1 contrast that large text needs
/// (24pt, or 18.66pt bold), so smaller text uses their `Light` versions, which
/// reach 4.5:1.
enum Theme {
    enum Colors {
        /// Screen background.
        static let purple = Color(.brandPurple)
        /// Body text.
        static let gray = Color(.brandGray)
        /// Large text: the app title.
        static let gold = Color(.brandGold)
        /// Small text: section headings, Character names, Game names.
        static let goldLight = Color(.brandGoldLight)
        /// Large text: subtitles. Also dividers.
        static let teal = Color(.brandTeal)
        /// Small text: links, the Back button, License text, "This character
        /// is part of…".
        static let tealLight = Color(.brandTealLight)
        /// Filled resource icons, and the rule under the header.
        static let blue = Color(.brandBlue)
        /// Text inside input fields, which blue is too light for on white.
        static let blueDark = Color(.brandBlueDark)
    }

    /// Custom fonts that scale with Dynamic Type relative to a system text style.
    /// The fonts are registered at launch by `FontRegistration`.
    enum Fonts {
        private static let heading = "TikTokSans-SemiBold"
        private static let body = "Geist-Regular"
        private static let label = "Geist-Bold"

        /// The "Trackerheart" app title.
        static let appTitle = Font.custom(heading, size: 34, relativeTo: .largeTitle)
        /// The subtitle under the app title.
        static let subtitle = Font.custom(heading, size: 24, relativeTo: .title2)
        /// Section headings, such as "As GM, Your Games:".
        static let sectionHeading = Font.custom(heading, size: 22, relativeTo: .title2)
        /// Numbered steps under a section heading, on How To Play.
        static let stepHeading = Font.custom(heading, size: 19, relativeTo: .title3)
        /// Body text, buttons and input fields.
        static let bodyText = Font.custom(body, size: 17, relativeTo: .body)
        /// Labels above form fields and resource rows.
        static let fieldLabel = Font.custom(label, size: 15, relativeTo: .subheadline)
        /// The "(required)" after a required field's label.
        static let requiredTag = Font.custom(body, size: 13, relativeTo: .footnote)
        /// Button labels and status messages.
        static let button = Font.custom(label, size: 15, relativeTo: .subheadline)
        /// The "Sign in with Google" button's label, in the Roboto Medium that
        /// Google's branding guidelines require.
        static let googleButton = Font.custom("Roboto-Medium", size: 15, relativeTo: .subheadline)
    }
}

extension Color {
    /// A color from a 24-bit RGB hex value, such as `0x467ff7`.
    init(hex: UInt32) {
        self.init(
            red: Double((hex >> 16) & 0xff) / 255,
            green: Double((hex >> 8) & 0xff) / 255,
            blue: Double(hex & 0xff) / 255
        )
    }
}

#Preview {
    VStack(alignment: .leading, spacing: 12) {
        Text("Trackerheart")
            .font(Theme.Fonts.appTitle)
            .foregroundStyle(Theme.Colors.gold)
        Text("An app to track GM & Player resources in Daggerheart")
            .font(Theme.Fonts.subtitle)
            .foregroundStyle(Theme.Colors.teal)
        Text("As GM, Your Games:")
            .font(Theme.Fonts.sectionHeading)
            .foregroundStyle(Theme.Colors.goldLight)
        Text("Game name")
            .font(Theme.Fonts.fieldLabel)
            .foregroundStyle(Theme.Colors.gray)
        Text("Field text")
            .font(Theme.Fonts.bodyText)
            .foregroundStyle(Theme.Colors.blueDark)
            .padding(8)
            .background(.white, in: .rect(cornerRadius: 6))
        Text("You do not have any Games.")
            .font(Theme.Fonts.bodyText)
            .foregroundStyle(Theme.Colors.gray)
    }
    .padding()
    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
    .background(Theme.Colors.purple)
    .onAppear { FontRegistration.registerBundledFonts() }
}
