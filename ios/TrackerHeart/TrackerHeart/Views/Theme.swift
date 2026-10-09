//
//  Theme.swift
//  TrackerHeart
//

import SwiftUI

/// The brand colors and fonts from docs/requirements.md ("Visual design").
enum Theme {
    enum Colors {
        /// Screen background.
        static let purple = Color(.brandPurple)
        /// Body text.
        static let gray = Color(.brandGray)
        /// App title, section headings, Character names.
        static let gold = Color(.brandGold)
        /// Subtitles, dividers, links.
        static let teal = Color(.brandTeal)
        /// Text inside input fields.
        static let blue = Color(.brandBlue)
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
        /// Body text, buttons and input fields.
        static let bodyText = Font.custom(body, size: 17, relativeTo: .body)
        /// Labels above form fields and resource rows.
        static let fieldLabel = Font.custom(label, size: 15, relativeTo: .subheadline)
        /// Button labels and status messages.
        static let button = Font.custom(label, size: 15, relativeTo: .subheadline)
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
            .font(Theme.Fonts.bodyText)
            .foregroundStyle(Theme.Colors.teal)
        Text("As GM, Your Games:")
            .font(Theme.Fonts.sectionHeading)
            .foregroundStyle(Theme.Colors.gold)
        Text("Game name")
            .font(Theme.Fonts.fieldLabel)
            .foregroundStyle(Theme.Colors.gray)
        Text("Field text")
            .font(Theme.Fonts.bodyText)
            .foregroundStyle(Theme.Colors.blue)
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
