//
//  FontRegistration.swift
//  Trackerheart
//

import CoreText
import Foundation
import OSLog

/// Registers the bundled fonts with Core Text for this process.
///
/// The target generates its Info.plist, which can't list `UIAppFonts`, so the
/// fonts are registered in code at launch instead. Registering a variable font
/// file also makes its named instances (such as "Geist-Bold") available by
/// PostScript name.
enum FontRegistration {
    private static let fontFiles = ["TikTokSans-Variable", "Geist-Variable", "Roboto-Variable"]
    private static let logger = Logger(subsystem: "com.trackerheart.TrackerHeart", category: "Fonts")

    static func registerBundledFonts() {
        for name in fontFiles {
            guard let url = Bundle.main.url(forResource: name, withExtension: "ttf") else {
                logger.error("Missing font file \(name, privacy: .public).ttf")
                continue
            }
            var error: Unmanaged<CFError>?
            if !CTFontManagerRegisterFontsForURL(url as CFURL, .process, &error) {
                // Registering an already-registered font fails harmlessly, so
                // this is logged rather than treated as fatal.
                let description = error?.takeRetainedValue().localizedDescription ?? "unknown error"
                logger.error("Couldn't register \(name, privacy: .public): \(description, privacy: .public)")
            }
        }
    }
}
