//
//  TrackerheartApp.swift
//  Trackerheart
//
//  Created by Bradley Staples on 10/9/26.
//

import SwiftUI
import FirebaseCore
import GoogleSignIn

@main
struct TrackerheartApp: App {
    init() {
        FirebaseApp.configure()
        FirebaseAuthService.configureGoogleSignIn()
        FontRegistration.registerBundledFonts()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                // Google's sign-in sheet returns to the app through the
                // REVERSED_CLIENT_ID URL scheme.
                .onOpenURL { url in
                    GIDSignIn.sharedInstance.handle(url)
                }
        }
    }
}
