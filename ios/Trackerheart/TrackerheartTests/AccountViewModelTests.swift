//
//  AccountViewModelTests.swift
//  TrackerheartTests
//

import AuthenticationServices
import Foundation
import Testing
@testable import Trackerheart

@MainActor
struct AccountViewModelTests {
    let service = FakeAuthService(
        state: .signedIn(uid: "uid-1", providers: [.google], email: "rowan@example.com")
    )
    let repository = FakeRepository()

    private func makeModel() -> AccountViewModel {
        AccountViewModel(service: service, repository: repository)
    }

    private static let appleCancel = NSError(
        domain: ASAuthorizationError.errorDomain,
        code: ASAuthorizationError.Code.canceled.rawValue
    )

    // MARK: - How the user is signed in

    @Test func namesTheProviderAndEmail() {
        let state = AuthState.signedIn(uid: "uid-1", providers: [.google], email: "rowan@example.com")

        #expect(AccountViewModel.signedInText(for: state) == "Signed in with Google as rowan@example.com")
    }

    @Test func namesBothProvidersAppleFirst() {
        let state = AuthState.signedIn(uid: "uid-1", providers: [.apple, .google], email: "rowan@example.com")

        #expect(AccountViewModel.signedInText(for: state) == "Signed in with Apple and Google as rowan@example.com")
    }

    @Test func leavesOutAMissingEmail() {
        let state = AuthState.signedIn(uid: "uid-1", providers: [.apple], email: nil)

        #expect(AccountViewModel.signedInText(for: state) == "Signed in with Apple")
    }

    @Test func showsNothingWhileSignedOut() {
        #expect(AccountViewModel.signedInText(for: .signedOut) == nil)
        #expect(AccountViewModel.unlinkedProvider(in: .signedOut) == nil)
    }

    // MARK: - Linking

    @Test func offersTheProviderNotYetLinked() {
        let google = AuthState.signedIn(uid: "uid-1", providers: [.google], email: nil)
        let apple = AuthState.signedIn(uid: "uid-1", providers: [.apple], email: nil)
        let both = AuthState.signedIn(uid: "uid-1", providers: [.apple, .google], email: nil)

        #expect(AccountViewModel.unlinkedProvider(in: google) == .apple)
        #expect(AccountViewModel.unlinkedProvider(in: apple) == .google)
        #expect(AccountViewModel.unlinkedProvider(in: both) == nil)
    }

    @Test func labelsTheLinkButton() {
        #expect(AccountViewModel.linkLabel(for: .apple) == "Link Apple to Google account")
        #expect(AccountViewModel.linkLabel(for: .google) == "Link Google to Apple account")
    }

    @Test func linkingShowsTheProviderLinked() async {
        let model = makeModel()

        await model.link(.apple)

        #expect(service.linked == [.apple])
        #expect(service.state.providers == [.apple, .google])
        #expect(shown(model.statusMessage) == "success: Apple linked.")
        #expect(model.activity == nil)
    }

    @Test func closingTheSheetWhileLinkingShowsNothing() async {
        service.linkError = Self.appleCancel
        let model = makeModel()

        await model.link(.apple)

        #expect(model.statusMessage == nil)
        #expect(model.activity == nil)
    }

    @Test func linkingAnAccountInUseShowsTheConflict() async {
        service.linkError = AuthError.accountInUse(.apple)
        let model = makeModel()

        await model.link(.apple)

        #expect(shown(model.statusMessage) == "error: " + (AuthError.accountInUse(.apple).errorDescription ?? ""))
    }

    @Test func aFailedLinkShowsTheFailure() async {
        service.linkError = FakeError()
        let model = makeModel()

        await model.link(.google)

        #expect(shown(model.statusMessage) == "error: Unable to sign in, please try again.")
    }

    // MARK: - Deleting the account

    @Test func deletingSignsInAgainDeletesTheDataAndSignsOut() async {
        let model = makeModel()

        await model.deleteAccount()

        #expect(service.reauthenticateCount == 1)
        #expect(repository.calls == [.deleteAccountData])
        #expect(service.state == .signedOut)
        #expect(repository.clearLocalCacheCount == 1)
        #expect(model.statusMessage == nil)
        // Stays "Deleting..." until the screen goes Home.
        #expect(model.activity == .deleting)
    }

    @Test func closingTheSheetStopsTheDeleteAndShowsNothing() async {
        service.reauthenticateError = AuthError.cancelled
        let model = makeModel()

        await model.deleteAccount()

        #expect(repository.calls.isEmpty)
        #expect(service.state.uid == "uid-1")
        #expect(model.statusMessage == nil)
        #expect(model.activity == nil)
    }

    @Test func aFailedSignInStopsTheDelete() async {
        service.reauthenticateError = FakeError()
        let model = makeModel()

        await model.deleteAccount()

        #expect(repository.calls.isEmpty)
        #expect(shown(model.statusMessage) == "error: Error deleting, please try again.")
        #expect(model.activity == nil)
    }

    @Test func aFailedDataDeleteShowsTheFailureAndStaysSignedIn() async {
        repository.deleteAccountDataError = FakeError()
        let model = makeModel()

        await model.deleteAccount()

        #expect(service.state.uid == "uid-1")
        #expect(repository.clearLocalCacheCount == 0)
        #expect(shown(model.statusMessage) == "error: Error deleting, please try again.")
        #expect(model.activity == nil)
    }

    @Test func aFailedRevokeShowsTheFailureAndRetryRedoesEveryStep() async {
        service.revokeError = FakeError()
        let model = makeModel()

        await model.deleteAccount()

        #expect(shown(model.statusMessage) == "error: Error deleting, please try again.")
        #expect(service.state.uid == "uid-1")

        service.revokeError = nil
        await model.deleteAccount()

        #expect(service.reauthenticateCount == 2)
        #expect(repository.calls == [.deleteAccountData, .deleteAccountData])
        #expect(service.state == .signedOut)
    }
}
