//
//  InMemoryAuthService.swift
//  Trackerheart
//

#if DEBUG
import AuthenticationServices
import Foundation
import os

/// An auth service that never talks to Firebase, for UI tests and previews,
/// used alongside `InMemoryRepository`. Debug builds only.
///
/// It starts signed in as the in-memory repository's user unless given
/// another state, or launched with `signedOutLaunchArgument` as well.
/// Signing in or linking with either provider happens at once, without
/// showing a sheet, signing out signs out, and deleting the account deletes
/// the data and signs out.
nonisolated final class InMemoryAuthService: AuthService {
    /// Launched with this and `InMemoryRepository.launchArgument`, the app
    /// starts signed out, so UI tests can sign in from Home.
    static let signedOutLaunchArgument = "-signedOut"

    private struct Shared {
        var state: AuthState
        var continuations: [UUID: AsyncStream<AuthState>.Continuation] = [:]
    }

    private let shared: OSAllocatedUnfairLock<Shared>

    init(state: AuthState = .signedIn(uid: InMemoryRepository.ownerUid, providers: [.apple], email: nil)) {
        shared = OSAllocatedUnfairLock(initialState: Shared(state: state))
    }

    var state: AuthState {
        shared.withLock { $0.state }
    }

    func stateUpdates() -> AsyncStream<AuthState> {
        let (stream, continuation) = AsyncStream.makeStream(
            of: AuthState.self,
            bufferingPolicy: .bufferingNewest(1)
        )
        let id = UUID()
        continuation.onTermination = { [weak self] _ in
            self?.shared.withLock { _ = $0.continuations.removeValue(forKey: id) }
        }
        shared.withLock { shared in
            shared.continuations[id] = continuation
            continuation.yield(shared.state)
        }
        return stream
    }

    @MainActor func prepare(_ request: ASAuthorizationAppleIDRequest) {}

    @MainActor func signInWithApple(_ credential: ASAuthorizationAppleIDCredential) async throws {
        signIn(with: .apple)
    }

    /// Signs in with Apple without Apple's sheet or a credential. The
    /// sign-in panel calls this in place of `SignInWithAppleButton`'s sheet,
    /// which UI tests can't get past.
    @MainActor func signInWithAppleWithoutSheet() async throws {
        signIn(with: .apple)
    }

    @MainActor func signInWithGoogle() async throws {
        signIn(with: .google)
    }

    @MainActor func link(_ provider: SignInProvider) async throws {
        guard case .signedIn(let uid, let providers, let email) = state else {
            throw AuthError.notSignedIn
        }
        let linked = Set(providers + [provider])
        publish(.signedIn(uid: uid, providers: SignInProvider.allCases.filter(linked.contains), email: email))
    }

    @MainActor func deleteAccount(deletingData deleteData: () async throws -> Void) async throws {
        guard state.uid != nil else { throw AuthError.notSignedIn }
        try await deleteData()
        publish(.signedOut)
    }

    @MainActor func signOut() throws {
        publish(.signedOut)
    }

    private func signIn(with provider: SignInProvider) {
        publish(.signedIn(uid: InMemoryRepository.ownerUid, providers: [provider], email: nil))
    }

    private func publish(_ state: AuthState) {
        shared.withLock { shared in
            guard shared.state != state else { return }
            shared.state = state
            for continuation in shared.continuations.values {
                continuation.yield(state)
            }
        }
    }
}
#endif
