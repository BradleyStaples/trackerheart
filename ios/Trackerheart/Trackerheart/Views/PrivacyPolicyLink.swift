//
//  PrivacyPolicyLink.swift
//  Trackerheart
//

import SwiftUI

/// The web app's Privacy Policy page, which the App Store and Google's
/// consent screen link to too. The app has no screen of its own for it.
enum PrivacyPolicy {
    // A valid literal, so this never fails.
    static let url = URL(string: "https://trackerheart.com/privacy")!
}

/// "Privacy Policy", opening the web page in Safari. Shown under the sign-in
/// buttons and on the Account screen, as on the web.
struct PrivacyPolicyLink: View {
    var body: some View {
        Link("Privacy Policy", destination: PrivacyPolicy.url)
            .font(Theme.Fonts.fieldLabel)
            .foregroundStyle(Theme.Colors.tealLight)
            .underline()
    }
}
