//
//  AuthModelTests.swift
//  TrackerheartTests
//

import AuthenticationServices
import Foundation
import GoogleSignIn
import Testing
@testable import Trackerheart

@MainActor
struct AuthModelTests {
    let service = FakeAuthService(state: .signedOut)
    let repository = FakeRepository()

    private func makeModel() -> AuthModel {
        AuthModel(service: service, repository: repository)
    }

    @Test func startsFromTheServicesState() {
        let service = FakeAuthService(state: .signedIn(uid: "uid-1", providers: [.apple], email: nil))
        let model = AuthModel(service: service, repository: repository)

        #expect(model.state.uid == "uid-1")
    }

    @Test func followsTheServicesState() async {
        let model = makeModel()
        let observing = Task { await model.observe() }
        defer { observing.cancel() }
        await Task.yield()

        service.publish(.signedIn(uid: "uid-2", providers: [.google], email: nil))
        while model.state.uid == nil {
            await Task.yield()
        }

        #expect(model.state.uid == "uid-2")
    }

    // MARK: - Signing in

    @Test func signingInShowsNothingAndSignsIn() async {
        let model = makeModel()

        let message = await model.signInWithGoogle()

        #expect(message == nil)
        #expect(model.state == service.signedInState)
        #expect(!model.isSigningIn)
    }

    @Test func closingGooglesSheetShowsNothing() async {
        service.signInError = NSError(
            domain: GIDSignInError.errorDomain,
            code: GIDSignInError.Code.canceled.rawValue
        )
        let model = makeModel()

        let message = await model.signInWithGoogle()

        #expect(message == nil)
        #expect(model.state == .signedOut)
    }

    @Test func closingApplesSheetShowsNothing() async {
        let cancel = NSError(
            domain: ASAuthorizationError.errorDomain,
            code: ASAuthorizationError.Code.canceled.rawValue
        )
        let model = makeModel()

        let message = await model.signInWithApple(.failure(cancel))

        #expect(message == nil)
        #expect(model.state == .signedOut)
    }

    @Test func aFailedAppleSheetShowsTheFailure() async {
        let failure = NSError(
            domain: ASAuthorizationError.errorDomain,
            code: ASAuthorizationError.Code.failed.rawValue
        )
        let model = makeModel()

        let message = await model.signInWithApple(.failure(failure))

        #expect(message?.text == "Unable to sign in, please try again.")
        #expect(message?.tone == .error)
    }

    @Test func aFailedSignInShowsTheServicesMessage() async {
        service.signInError = AuthError.emailInUse(.google)
        let model = makeModel()

        let message = await model.signInWithGoogle()

        #expect(message?.text == AuthError.emailInUse(.google).errorDescription)
        #expect(message?.tone == .error)
        #expect(!model.isSigningIn)
    }

    // MARK: - Signing out

    @Test func signingOutSignsOutAndClearsTheCache() async throws {
        service.publish(service.signedInState)
        let model = makeModel()

        try await model.signOut()

        #expect(model.state == .signedOut)
        #expect(repository.clearLocalCacheCount == 1)
    }

    @Test func aFailedSignOutKeepsTheCache() async {
        service.publish(service.signedInState)
        service.signOutError = FakeError()
        let model = makeModel()

        await #expect(throws: FakeError.self) {
            try await model.signOut()
        }
        #expect(model.state == service.signedInState)
        #expect(repository.clearLocalCacheCount == 0)
    }
}
