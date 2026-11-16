//
//  FakeAuthService.swift
//  TrackerheartTests
//

import AuthenticationServices
import Foundation
@testable import Trackerheart

/// An `AuthService` whose state and failures the test sets up. Signing in
/// with Google signs in as `signedInState` unless `signInError` is set;
/// signing out signs out unless `signOutError` is set.
///
/// `@unchecked Sendable` because it's only used from the main actor, like
/// `FakeRepository`.
final class FakeAuthService: AuthService, @unchecked Sendable {
    private(set) var state: AuthState
    /// Thrown by `signInWithGoogle`.
    var signInError: (any Error)?
    /// Thrown by `signOut`.
    var signOutError: (any Error)?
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

    func link(with signIn: ProviderSignIn) async throws {}

    func signOut() throws {
        if let signOutError { throw signOutError }
        publish(.signedOut)
    }
}
