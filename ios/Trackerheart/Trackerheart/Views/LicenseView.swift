//
//  LicenseView.swift
//  Trackerheart
//

import SwiftUI

/// The License & Credits screen: the Daggerheart banner and logo, the
/// Darrington Press Community Gaming License credit, and the MIT License for
/// the rest of the software. Ported from web/src/pages/license.tsx.
struct LicenseView: View {
    /// The logo's width in the web app, widened as the text size grows.
    @ScaledMetric(relativeTo: .body) private var logoWidth: CGFloat = 50
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    var body: some View {
        ScreenContainer(subtitle: "License & Credits", showsLicenseLink: false) {
            VStack(alignment: .leading, spacing: 16) {
                Image(.daggerheartCompatible)
                    .resizable()
                    .scaledToFit()
                    .frame(maxWidth: .infinity)
                    .accessibilityLabel("Daggerheart Compatible")
                    .padding(.bottom, 16)

                // At accessibility text sizes the logo goes above the text,
                // which would otherwise be squeezed into a column too narrow
                // for whole words.
                let creditLayout = dynamicTypeSize.isAccessibilitySize
                    ? AnyLayout(VStackLayout(alignment: .leading, spacing: 16))
                    : AnyLayout(HStackLayout(alignment: .center, spacing: 16))
                creditLayout {
                    Image(.daggerheartLogo)
                        .resizable()
                        .scaledToFit()
                        .frame(width: logoWidth)
                        .accessibilityLabel("Daggerheart potion logo")

                    VStack(alignment: .leading, spacing: 16) {
                        Text(Self.sourceCredit)
                        Text(Self.moreInformation)
                    }
                    .foregroundStyle(Theme.Colors.tealLight)
                }

                Rectangle()
                    .fill(Theme.Colors.teal)
                    .frame(height: 2)
                    .padding(.top, 24)
                    .accessibilityHidden(true)

                Text("The portions of the software not covered by the Darrington Press Community Gaming License are licensed under the **MIT License**.")
                Text("Copyright © 2026 Bradley Staples")
                Text("Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the \"Software\"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:")
                Text("The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.")
                Text("THE SOFTWARE IS PROVIDED \"AS IS\", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.")
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            // Links open in Safari through the default `openURL` action.
            .tint(Theme.Colors.tealLight)
        }
    }

    /// The SRD credit, with the license name linking to the license.
    private static let sourceCredit: AttributedString = {
        var text = AttributedString("This product includes material from the Daggerheart System Reference Document 1.0, © Critical Role, LLC, under the terms of the ")
        text += link("Darrington Press Community Gaming License", to: "https://darringtonpress.com/license")
        text += AttributedString(".")
        return text
    }()

    private static let moreInformation: AttributedString = {
        var text = AttributedString("More information available at:\n")
        text += link("https://www.daggerheart.com", to: "https://www.daggerheart.com")
        return text
    }()

    /// Underlined link text, as on the web page.
    private static func link(_ title: String, to address: String) -> AttributedString {
        var text = AttributedString(title)
        text.link = URL(string: address)
        text.underlineStyle = .single
        return text
    }
}

#Preview {
    NavigationStack {
        LicenseView()
    }
    .providesScreenTopInset()
    .onAppear { FontRegistration.registerBundledFonts() }
}
