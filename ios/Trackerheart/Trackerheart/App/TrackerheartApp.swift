//
//  TrackerheartApp.swift
//  Trackerheart
//
//  Created by Bradley Staples on 10/9/26.
//

import SwiftUI
import FirebaseCore

@main
struct TrackerheartApp: App {
    init() {
        FirebaseApp.configure()
        FontRegistration.registerBundledFonts()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}
