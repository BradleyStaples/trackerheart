//
//  AuthModel.swift
//  Trackerheart
//

import AuthenticationServices
import Observation
import os

/// Who's signed in, shared through the environment from `ContentView`, and
/// the sign-in and sign-out actions the screens call. Ported from
/// web/src/hooks/useAuth.ts and the sign-in panel's handlers.
@Observable
final class AuthModel {
    private(set) var state: AuthState
    /// True while a sign-in is in progress, so a second tap can't start
    /// another.
    private(set) var isSigningIn = false

    @ObservationIgnored private let service: any AuthService
    @ObservationIgnored private let repository: any Repository
    @ObservationIgnored private let logger = Logger(
        subsystem: Bundle.main.bundleIdentifier ?? "Trackerheart",
        category: "AuthModel"
    )

    init(service: any AuthService = AppAuth.shared, repository: any Repository = AppRepository.shared) {
        self.service = service
        self.repository = repository
        state = service.state
    }

    /// Follows the service's state until the task is cancelled.
    func observe() async {
        for await state in service.stateUpdates() {
            self.state = state
        }
    }

    /// Sets up a Sign in with Apple request, from `SignInWithAppleButton`'s
    /// `onRequest`.
    func prepare(_ request: ASAuthorizationAppleIDRequest) {
        service.prepare(request)
    }

    /// Finishes Sign in with Apple with the result of `SignInWithAppleButton`'s
    /// `onCompletion`. Returns the failure to show, or `nil` on success or
    /// when the user closed the sheet.
    func signInWithApple(_ result: Result<ASAuthorization, any Error>) async -> StatusMessage? {
        await signIn(with: .apple) {
            let authorization: ASAuthorization
            do {
                authorization = try result.get()
            } catch {
                // The service logs its own failures, but not the sheet's.
                if AuthError(signingInWith: .apple, error: error) != .cancelled {
                    logger.error("Error from Sign in with Apple: \(error)")
                }
                throw error
            }
            guard let credential = authorization.credential as? ASAuthorizationAppleIDCredential else {
                logger.error("Sign in with Apple returned no Apple ID credential.")
                throw AuthError.failed
            }
            try await service.signInWithApple(credential)
        }
    }

    /// True when Sign in with Apple happens without Apple's sheet, with the
    /// in-memory auth service, so the sign-in panel calls
    /// `signInWithAppleWithoutSheet()` instead of showing it.
    var signsInWithoutAppleSheet: Bool {
        #if DEBUG
        service is InMemoryAuthService
        #else
        false
        #endif
    }

    /// Signs in with Apple without its sheet, when `signsInWithoutAppleSheet`
    /// is true. Returns the failure to show, or `nil` on success.
    func signInWithAppleWithoutSheet() async -> StatusMessage? {
        await signIn(with: .apple) {
            #if DEBUG
            if let service = service as? InMemoryAuthService {
                try await service.signInWithAppleWithoutSheet()
                return
            }
            #endif
            logger.error("Signing in with Apple without its sheet needs the in-memory auth service.")
            throw AuthError.failed
        }
    }

    /// Shows Google's sign-in sheet, then signs in. Returns the failure to
    /// show, or `nil` on success or when the user closed the sheet.
    func signInWithGoogle() async -> StatusMessage? {
        await signIn(with: .google) {
            try await service.signInWithGoogle()
        }
    }

    /// Signs out, then clears the device's cache of the user's data.
    /// `ContentView` returns to Home when the user changes.
    func signOut() async throws {
        try service.signOut()
        state = service.state
        await repository.clearLocalCache()
    }

    private func signIn(
        with provider: SignInProvider,
        _ attempt: () async throws -> Void
    ) async -> StatusMessage? {
        guard !isSigningIn else { return nil }
        isSigningIn = true
        defer { isSigningIn = false }
        do {
            try await attempt()
            // Already published by the service, but `observe()` may not have
            // seen it yet.
            state = service.state
            return nil
        } catch {
            // A cancel has no description, so it shows nothing.
            return AuthError(signingInWith: provider, error: error).errorDescription.map(StatusMessage.error)
        }
    }
}
