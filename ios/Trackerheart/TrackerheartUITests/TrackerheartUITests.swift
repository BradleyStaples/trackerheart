//
//  TrackerheartUITests.swift
//  TrackerheartUITests
//
//  Created by Bradley Staples on 10/9/26.
//

import XCTest

final class TrackerheartUITests: XCTestCase {
    /// Makes the app keep its data in memory instead of Firebase, starting
    /// empty each launch, and sign in with an in-memory auth service instead
    /// of Firebase Authentication, starting signed in. Matches
    /// `InMemoryRepository.launchArgument`. Every test passes it, so the
    /// suite never talks to Firebase.
    private static let inMemoryRepositoryArgument = "-useInMemoryRepository"
    /// With the in-memory repository, the app starts signed in unless given
    /// this too, which starts it signed out with fake Apple and Google
    /// sign-ins. Matches `InMemoryAuthService.signedOutLaunchArgument`.
    private static let signedOutArgument = "-signedOut"

    override func setUpWithError() throws {
        continueAfterFailure = false
    }

    @MainActor
    private func launchApp(signedOut: Bool = false) -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments.append(Self.inMemoryRepositoryArgument)
        if signedOut {
            app.launchArguments.append(Self.signedOutArgument)
        }
        app.launch()
        return app
    }

    @MainActor
    func testSignInWithEachProviderFromHome() throws {
        let app = launchApp(signedOut: true)
        let signedOutText = app.staticTexts["Sign in to track your Games and Characters."]
        XCTAssertTrue(signedOutText.waitForExistence(timeout: 10))
        XCTAssertFalse(app.buttons["Account"].exists)

        for provider in ["Apple", "Google"] {
            app.buttons["Sign in with \(provider)"].tap()

            // Signed in, Home shows the lists and the Account link in place
            // of the sign-in buttons.
            XCTAssertTrue(app.staticTexts["You do not have any Games."].waitForExistence(timeout: 5))
            XCTAssertFalse(signedOutText.exists)

            app.buttons["Account"].tap()
            XCTAssertTrue(app.staticTexts["Signed in with \(provider)"].waitForExistence(timeout: 5))

            // Signing out returns Home, signed out.
            app.buttons["Sign Out"].tap()
            XCTAssertTrue(signedOutText.waitForExistence(timeout: 5))
            XCTAssertTrue(app.buttons["Sign in with Apple"].exists)
            XCTAssertTrue(app.buttons["Sign in with Google"].exists)
        }
    }

    @MainActor
    func testHowToPlayWorksWhileSignedOut() throws {
        let app = launchApp(signedOut: true)
        XCTAssertTrue(app.staticTexts["Sign in to track your Games and Characters."].waitForExistence(timeout: 10))

        app.buttons["How To Play"].tap()
        XCTAssertTrue(app.staticTexts["1. Sign in"].waitForExistence(timeout: 5))
    }

    @MainActor
    func testCreateCharacterSaveAndReturnHome() throws {
        let app = launchApp()
        XCTAssertTrue(app.staticTexts["You do not have any Characters."].waitForExistence(timeout: 10))

        app.buttons["Add New Character"].tap()
        XCTAssertTrue(app.staticTexts["New Character"].waitForExistence(timeout: 5))
        enter("Marlowe", into: "Character name, required", in: app)
        enter("Alex", into: "Player name, required", in: app)
        app.buttons["Save"].tap()

        // Saving opens the new Character's screen in place of New Character.
        XCTAssertTrue(app.staticTexts["Character saved."].waitForExistence(timeout: 5))
        XCTAssertTrue(app.staticTexts["Marlowe"].exists)
        XCTAssertTrue(app.buttons["Delete"].exists)

        app.navigationBars.buttons.firstMatch.tap()

        XCTAssertTrue(app.buttons["Marlowe"].waitForExistence(timeout: 5))
        XCTAssertFalse(app.staticTexts["You do not have any Characters."].exists)
    }

    @MainActor
    func testCreateGameSaveAndReturnHome() throws {
        let app = launchApp()
        XCTAssertTrue(app.staticTexts["You do not have any Games."].waitForExistence(timeout: 10))

        app.buttons["Add New Game"].tap()
        XCTAssertTrue(app.staticTexts["New Game"].waitForExistence(timeout: 5))
        enter("The Witherwild", into: "Game name, required", in: app)
        enter("Sam", into: "GM name, required", in: app)
        app.buttons["Save"].tap()

        // Saving opens the new Game's screen in place of New Game.
        XCTAssertTrue(app.staticTexts["Game saved."].waitForExistence(timeout: 5))
        XCTAssertTrue(app.staticTexts["The Witherwild"].exists)
        XCTAssertTrue(app.buttons["Copy Invite Code"].exists)

        app.navigationBars.buttons.firstMatch.tap()

        XCTAssertTrue(app.buttons["The Witherwild"].waitForExistence(timeout: 5))
        XCTAssertFalse(app.staticTexts["You do not have any Games."].exists)
    }

    /// Types into the form field with the given accessibility label.
    @MainActor
    private func enter(_ text: String, into label: String, in app: XCUIApplication) {
        let field = app.textFields[label]
        XCTAssertTrue(field.waitForExistence(timeout: 5), "No field labeled \(label)")
        field.tap()
        field.typeText(text)
    }

    @MainActor
    func testLaunchPerformance() throws {
        // This measures how long it takes to launch your application, without
        // Firebase so it doesn't depend on the network.
        let app = XCUIApplication()
        app.launchArguments.append(Self.inMemoryRepositoryArgument)
        measure(metrics: [XCTApplicationLaunchMetric()]) {
            app.launch()
        }
    }
}
