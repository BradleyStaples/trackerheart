//
//  FakeAuthService.swift
//  TrackerheartTests
//

import AuthenticationServices
import Foundation
@testable import Trackerheart

/// An `AuthService` whose state and failures the test sets up. Signing in
/// with Google signs in as `signedInState` unless `signInError` is set;
/// signing out signs out unless `signOutError` is set. Linking adds the
/// provider unless `linkError` is set, and deleting the account deletes the
/// data and signs out unless `reauthenticateError` or `revokeError` is set.
///
/// `@unchecked Sendable` because it's only used from the main actor, like
/// `FakeRepository`.
final class FakeAuthService: AuthService, @unchecked Sendable {
    private(set) var state: AuthState
    /// Thrown by `signInWithGoogle`.
    var signInError: (any Error)?
    /// Thrown by `signOut`.
    var signOutError: (any Error)?
    /// Thrown by `link(_:)`.
    var linkError: (any Error)?
    /// Thrown by `deleteAccount` before it deletes the data, as when the
    /// user closes the sheet or signing in again fails.
    var reauthenticateError: (any Error)?
    /// Thrown by `deleteAccount` after it deletes the data, as when revoking
    /// the Apple token or deleting the Firebase user fails.
    var revokeError: (any Error)?
    /// The providers linked, in order.
    private(set) var linked: [SignInProvider] = []
    /// How many times `deleteAccount` signed in again.
    private(set) var reauthenticateCount = 0
    var signedInState = AuthState.signedIn(uid: "uid-1", providers: [.google], email: "rowan@example.com")

    private var continuations: [AsyncStream<AuthState>.Continuation] = []

    init(state: AuthState) {
        self.state = state
    }

    /// Changes the state, as Firebase does when the user signs in or out
    /// elsewhere.
    func publish(_ state: AuthState) {
        self.state = state
        for continuation in continuations {
            continuation.yield(state)
        }
    }

    func stateUpdates() -> AsyncStream<AuthState> {
        let (stream, continuation) = AsyncStream.makeStream(of: AuthState.self)
        continuations.append(continuation)
        continuation.yield(state)
        return stream
    }

    func prepare(_ request: ASAuthorizationAppleIDRequest) {}

    func signInWithApple(_ credential: ASAuthorizationAppleIDCredential) async throws {
        publish(.signedIn(uid: "uid-1", providers: [.apple], email: nil))
    }

    func signInWithGoogle() async throws {
        if let signInError { throw signInError }
        publish(signedInState)
    }

    func link(_ provider: SignInProvider) async throws {
        if let linkError { throw linkError }
        linked.append(provider)
        guard case .signedIn(let uid, let providers, let email) = state else { return }
        let all = Set(providers + [provider])
        publish(.signedIn(uid: uid, providers: SignInProvider.allCases.filter(all.contains), email: email))
    }

    func deleteAccount(deletingData deleteData: () async throws -> Void) async throws {
        reauthenticateCount += 1
        if let reauthenticateError { throw reauthenticateError }
        try await deleteData()
        if let revokeError { throw revokeError }
        publish(.signedOut)
    }

    func signOut() throws {
        if let signOutError { throw signOutError }
        publish(.signedOut)
    }
}
