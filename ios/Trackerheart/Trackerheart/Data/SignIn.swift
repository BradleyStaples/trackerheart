//
//  SignIn.swift
//  Trackerheart
//

import AuthenticationServices
import CryptoKit
import FirebaseAuth
import FirebaseCore
import Foundation
import GoogleSignIn
import os
import UIKit

/// A provider the user can sign in with. Listed Apple first, the order every
/// app shows them in.
nonisolated enum SignInProvider: CaseIterable, Sendable {
    case apple
    case google

    /// The name shown to the user, as in "Sign in with Apple".
    var label: String {
        switch self {
        case .apple: "Apple"
        case .google: "Google"
        }
    }

    /// Firebase's ID for the provider, as in `UserInfo.providerID`.
    var providerID: String {
        switch self {
        case .apple: "apple.com"
        case .google: "google.com"
        }
    }

    /// There are only two providers, so a conflict is always with the other.
    var other: SignInProvider {
        self == .apple ? .google : .apple
    }
}

/// Who's signed in. Mirrors `AuthState` in web/src/utils/auth.ts, without its
/// unknown state: Auth restores the saved user synchronously at launch, so on
/// iOS the state is always known.
nonisolated enum AuthState: Equatable, Sendable {
    case signedOut
    /// `providers` are the linked providers, Apple first.
    case signedIn(uid: String, providers: [SignInProvider], email: String?)

    var uid: String? {
        guard case .signedIn(let uid, _, _) = self else { return nil }
        return uid
    }

    /// The linked providers, Apple first; none while signed out.
    var providers: [SignInProvider] {
        guard case .signedIn(_, let providers, _) = self else { return [] }
        return providers
    }

    /// `linked` pairs each linked provider's ID with the email it reported,
    /// which is used when the user has no email of their own. An anonymous
    /// user from an earlier version of the app counts as signed out (D2).
    init(
        uid: String,
        isAnonymous: Bool,
        email: String?,
        linked: [(providerID: String, email: String?)]
    ) {
        guard !isAnonymous else {
            self = .signedOut
            return
        }
        let linkedIDs = Set(linked.map(\.providerID))
        self = .signedIn(
            uid: uid,
            providers: SignInProvider.allCases.filter { linkedIDs.contains($0.providerID) },
            email: email ?? linked.lazy.compactMap(\.email).first
        )
    }

    init(user: User?) {
        guard let user else {
            self = .signedOut
            return
        }
        self.init(
            uid: user.uid,
            isAnonymous: user.isAnonymous,
            email: user.email,
            linked: user.providerData.map { ($0.providerID, $0.email) }
        )
    }
}

/// Why signing in, linking or `ensureSignedIn` failed. `errorDescription` is
/// the message to show, from Status messages in docs/requirements.md; a
/// cancel has none, since it shows nothing.
nonisolated enum AuthError: LocalizedError, Equatable {
    /// There's no Google or Apple user. Every read and write throws this
    /// while signed out.
    case notSignedIn
    /// The user closed the provider's sheet.
    case cancelled
    /// Signing in with this provider found the email already used with the
    /// other one (D3).
    case emailInUse(SignInProvider)
    /// Linking this provider found it already has its own Firebase user.
    case accountInUse(SignInProvider)
    /// Any other failure.
    case failed

    var errorDescription: String? {
        switch self {
        case .notSignedIn:
            "Not signed in."
        case .cancelled:
            nil
        case .emailInUse(let provider):
            "This email is already used with \(provider.other.label). Sign in with "
                + "\(provider.other.label), then link \(provider.label) from your Account."
        case .accountInUse(let provider):
            "That \(provider.label) account already has its own Trackerheart account. "
                + "To link it here, sign in with \(provider.label) and delete that account first."
        case .failed:
            "Unable to sign in, please try again."
        }
    }

    /// Maps an error from signing in with `provider`.
    init(signingInWith provider: SignInProvider, error: any Error) {
        if let error = error as? AuthError {
            self = error
        } else if Self.isCancel(error) {
            self = .cancelled
        } else if Self.hasAuthCode(error, [.accountExistsWithDifferentCredential]) {
            self = .emailInUse(provider)
        } else {
            self = .failed
        }
    }

    /// Maps an error from linking `provider` to the signed-in user.
    init(linking provider: SignInProvider, error: any Error) {
        if let error = error as? AuthError {
            self = error
        } else if Self.isCancel(error) {
            self = .cancelled
        } else if Self.hasAuthCode(error, [.credentialAlreadyInUse, .emailAlreadyInUse]) {
            self = .accountInUse(provider)
        } else {
            self = .failed
        }
    }

    /// Closing Google's sheet, or Apple's.
    private static func isCancel(_ error: any Error) -> Bool {
        let error = error as NSError
        switch error.domain {
        case GIDSignInError.errorDomain:
            return error.code == GIDSignInError.Code.canceled.rawValue
        case ASAuthorizationError.errorDomain:
            return error.code == ASAuthorizationError.Code.canceled.rawValue
        default:
            return false
        }
    }

    private static func hasAuthCode(_ error: any Error, _ codes: [AuthErrorCode]) -> Bool {
        let error = error as NSError
        return error.domain == AuthErrors.domain && codes.contains { $0.rawValue == error.code }
    }
}

/// Sign-in with Apple and Google through Firebase Authentication (see Sign-in
/// in docs/requirements.md). Mirrors web/src/utils/auth.ts.
/// `FirebaseAuthService` is the real one; tests fake it.
///
/// Every sign-in is fresh: an old anonymous user is replaced, never linked
/// to, so nothing made anonymously carries over (D2). Failures throw
/// `AuthError`.
nonisolated protocol AuthService: Sendable {
    /// Who's signed in now.
    var state: AuthState { get }

    /// The current state, then each change to it.
    func stateUpdates() -> AsyncStream<AuthState>

    /// Sets up a Sign in with Apple request, from `SignInWithAppleButton`'s
    /// `onRequest`, before its credential is passed to `signInWithApple`.
    @MainActor func prepare(_ request: ASAuthorizationAppleIDRequest)

    @MainActor func signInWithApple(_ credential: ASAuthorizationAppleIDCredential) async throws

    /// Shows Google's sign-in sheet, then signs in.
    @MainActor func signInWithGoogle() async throws

    /// Shows the sign-in sheet of a provider not yet linked, then links it to
    /// the signed-in user, so they can sign in either way (D3).
    @MainActor func link(_ provider: SignInProvider) async throws

    /// Deletes the account (see Account in docs/requirements.md): shows a
    /// linked provider's sheet to sign in again, Apple if it's linked, then
    /// calls `deleteData` to delete the user's Games and Characters, revokes
    /// the Apple token if Apple is linked, and deletes the Firebase user,
    /// which signs out. Closing the sheet throws `AuthError.cancelled`.
    @MainActor func deleteAccount(deletingData deleteData: () async throws -> Void) async throws

    /// Signs out of Firebase and of the provider's SDK.
    @MainActor func signOut() throws
}

nonisolated extension AuthService {
    /// Security rules identify users by their uid, so every read and write
    /// calls this first. It never signs in: it returns the signed-in user's
    /// uid, or throws `AuthError.notSignedIn`.
    func ensureSignedIn() throws -> String {
        guard let uid = state.uid else { throw AuthError.notSignedIn }
        return uid
    }
}

nonisolated enum AppAuth {
    /// The auth service the screens use: Firebase Authentication, or in debug
    /// builds an in-memory one when the app is launched with
    /// `InMemoryRepository.launchArgument`, so UI tests never sign in to
    /// Firebase. It starts signed in, or signed out with
    /// `InMemoryAuthService.signedOutLaunchArgument` too.
    static let shared: any AuthService = {
        #if DEBUG
        let arguments = ProcessInfo.processInfo.arguments
        if arguments.contains(InMemoryRepository.launchArgument) {
            return arguments.contains(InMemoryAuthService.signedOutLaunchArgument)
                ? InMemoryAuthService(state: .signedOut)
                : InMemoryAuthService()
        }
        #endif
        return FirebaseAuthService.shared
    }()
}

nonisolated final class FirebaseAuthService: AuthService {
    static let shared = FirebaseAuthService()

    private struct Shared {
        var state: AuthState
        var continuations: [UUID: AsyncStream<AuthState>.Continuation] = [:]
        /// The raw nonce whose hash went in the last Apple request, kept until
        /// its credential arrives.
        var appleNonce: String?
    }

    private let shared: OSAllocatedUnfairLock<Shared>
    private let logger = Logger(
        subsystem: Bundle.main.bundleIdentifier ?? "Trackerheart",
        category: "FirebaseAuthService"
    )

    /// Starts from the user Auth restored from the keychain. There's no
    /// `authStateReady()` on iOS: Auth restores the saved user on its own
    /// serial queue at startup, and `currentUser` waits on that queue, so it
    /// already reflects the restored user.
    private init() {
        let auth = Auth.auth()
        shared = OSAllocatedUnfairLock(initialState: Shared(state: AuthState(user: auth.currentUser)))
        // Fires on sign-in and sign-out, but not when a provider is linked,
        // since the user stays the same, so `link(_:)` publishes that
        // itself. The service lives as long as the app, so the listener is
        // never removed.
        _ = auth.addStateDidChangeListener { [weak self] _, user in
            self?.publish(AuthState(user: user))
        }
    }

    /// Configures Google Sign-In with the `CLIENT_ID` from
    /// GoogleService-Info.plist. Call once at launch, after
    /// `FirebaseApp.configure()`.
    @MainActor static func configureGoogleSignIn() {
        guard let clientID = FirebaseApp.app()?.options.clientID else {
            Logger(subsystem: Bundle.main.bundleIdentifier ?? "Trackerheart", category: "FirebaseAuthService")
                .error("GoogleService-Info.plist has no CLIENT_ID.")
            return
        }
        GIDSignIn.sharedInstance.configuration = GIDConfiguration(clientID: clientID)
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
        // Under the lock, so no change is missed or arrives out of order.
        shared.withLock { shared in
            shared.continuations[id] = continuation
            continuation.yield(shared.state)
        }
        return stream
    }

    @MainActor func prepare(_ request: ASAuthorizationAppleIDRequest) {
        let nonce = AppleNonce.random()
        shared.withLock { $0.appleNonce = nonce }
        // As on the web, only the email: the account's name is never used.
        request.requestedScopes = [.email]
        request.nonce = AppleNonce.sha256(nonce)
    }

    @MainActor func signInWithApple(_ credential: ASAuthorizationAppleIDCredential) async throws {
        do {
            try await signIn(with: appleCredential(from: credential))
        } catch {
            throw failure(AuthError(signingInWith: .apple, error: error), "signing in with Apple", error)
        }
    }

    @MainActor func signInWithGoogle() async throws {
        do {
            try await signIn(with: googleCredential())
        } catch {
            throw failure(AuthError(signingInWith: .google, error: error), "signing in with Google", error)
        }
    }

    @MainActor func link(_ provider: SignInProvider) async throws {
        // Never link to an anonymous user (D2).
        guard let user = Auth.auth().currentUser, !user.isAnonymous else {
            logger.error("Cannot link \(provider.label, privacy: .public) while signed out.")
            throw AuthError.notSignedIn
        }
        do {
            let credential = switch provider {
            case .apple: try appleCredential(from: await showAppleSheet())
            case .google: try await googleCredential()
            }
            let result = try await user.link(with: credential)
            publish(AuthState(user: result.user))
        } catch {
            throw failure(AuthError(linking: provider, error: error), "linking \(provider.label)", error)
        }
    }

    @MainActor func deleteAccount(deletingData deleteData: () async throws -> Void) async throws {
        guard let user = Auth.auth().currentUser, !user.isAnonymous else {
            logger.error("Cannot delete an account while signed out.")
            throw AuthError.notSignedIn
        }
        // Apple if it's linked, since its sheet also gives the authorization
        // code to revoke.
        let provider: SignInProvider = AuthState(user: user).providers.contains(.apple) ? .apple : .google
        do {
            var appleAuthorizationCode: String?
            switch provider {
            case .apple:
                let appleIDCredential = try await showAppleSheet()
                guard let codeData = appleIDCredential.authorizationCode,
                      let code = String(data: codeData, encoding: .utf8) else {
                    logger.error("Sign in with Apple returned no authorization code.")
                    throw AuthError.failed
                }
                try await user.reauthenticate(with: appleCredential(from: appleIDCredential))
                appleAuthorizationCode = code
            case .google:
                try await user.reauthenticate(with: googleCredential())
            }
            try await deleteData()
            // Apple's code is single-use and lasts five minutes, so it's
            // fetched fresh for each attempt.
            if let appleAuthorizationCode {
                try await Auth.auth().revokeToken(withAuthorizationCode: appleAuthorizationCode)
            }
            try await user.delete()
        } catch {
            if AuthError(signingInWith: provider, error: error) == .cancelled {
                throw AuthError.cancelled
            }
            logger.error("Error deleting account: \(error)")
            throw error
        }
        GIDSignIn.sharedInstance.signOut()
        publish(.signedOut)
    }

    @MainActor func signOut() throws {
        do {
            try Auth.auth().signOut()
        } catch {
            logger.error("Error signing out: \(error)")
            throw error
        }
        GIDSignIn.sharedInstance.signOut()
        publish(.signedOut)
    }

    // MARK: - Helpers

    /// Signs in fresh, replacing any anonymous user rather than linking to it
    /// (D2).
    @MainActor private func signIn(with credential: AuthCredential) async throws {
        let result = try await Auth.auth().signIn(with: credential)
        // Publish now rather than waiting for the state listener, so callers
        // see the new user as soon as this returns.
        publish(AuthState(user: result.user))
    }

    /// Each nonce is used once, by the credential from the request it was
    /// prepared for.
    private func appleCredential(from credential: ASAuthorizationAppleIDCredential) throws -> AuthCredential {
        let nonce = shared.withLock { shared in
            defer { shared.appleNonce = nil }
            return shared.appleNonce
        }
        guard let nonce else {
            logger.error("Sign in with Apple finished without a prepared request.")
            throw AuthError.failed
        }
        guard let tokenData = credential.identityToken,
              let idToken = String(data: tokenData, encoding: .utf8) else {
            logger.error("Sign in with Apple returned no identity token.")
            throw AuthError.failed
        }
        return OAuthProvider.appleCredential(
            withIDToken: idToken,
            rawNonce: nonce,
            fullName: credential.fullName
        )
    }

    /// Shows Sign in with Apple's sheet without its button, for linking Apple
    /// and for signing in again before deleting the account.
    @MainActor private func showAppleSheet() async throws -> ASAuthorizationAppleIDCredential {
        let request = ASAuthorizationAppleIDProvider().createRequest()
        prepare(request)
        return try await AppleSignInSheet().present(request)
    }

    /// Shows Google's sign-in sheet and returns its credential for Firebase.
    @MainActor private func googleCredential() async throws -> AuthCredential {
        guard let presenter = Self.presentingViewController() else {
            logger.error("No view controller to present Google Sign-In from.")
            throw AuthError.failed
        }
        let result = try await GIDSignIn.sharedInstance.signIn(withPresenting: presenter)
        guard let idToken = result.user.idToken?.tokenString else {
            logger.error("Google Sign-In returned no ID token.")
            throw AuthError.failed
        }
        return GoogleAuthProvider.credential(
            withIDToken: idToken,
            accessToken: result.user.accessToken.tokenString
        )
    }

    /// The topmost view controller of the active window, which GIDSignIn
    /// presents its sheet from.
    @MainActor private static func presentingViewController() -> UIViewController? {
        var controller = activeWindow()?.rootViewController
        while let presented = controller?.presentedViewController {
            controller = presented
        }
        return controller
    }

    /// The key window of the active scene, which the providers' sheets
    /// present over.
    @MainActor static func activeWindow() -> UIWindow? {
        UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .first { $0.activationState == .foregroundActive }?
            .keyWindow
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

    /// Logs a failure, unless it's a cancel, and returns the error to throw.
    private func failure(_ authError: AuthError, _ action: String, _ error: any Error) -> AuthError {
        if authError != .cancelled {
            logger.error("Error \(action, privacy: .public): \(error)")
        }
        return authError
    }
}

/// Shows Sign in with Apple's sheet for one request and returns its
/// credential, as `SignInWithAppleButton` does when tapped. Closing the sheet
/// throws `ASAuthorizationError.canceled`.
private final class AppleSignInSheet: NSObject, ASAuthorizationControllerDelegate,
    ASAuthorizationControllerPresentationContextProviding {
    private var continuation: CheckedContinuation<ASAuthorizationAppleIDCredential, any Error>?
    /// Kept until the sheet finishes, since nothing else holds it, and it
    /// holds its delegate weakly.
    private var controller: ASAuthorizationController?

    func present(_ request: ASAuthorizationAppleIDRequest) async throws -> ASAuthorizationAppleIDCredential {
        let controller = ASAuthorizationController(authorizationRequests: [request])
        controller.delegate = self
        controller.presentationContextProvider = self
        self.controller = controller
        return try await withCheckedThrowingContinuation { continuation in
            self.continuation = continuation
            controller.performRequests()
        }
    }

    func authorizationController(
        controller: ASAuthorizationController,
        didCompleteWithAuthorization authorization: ASAuthorization
    ) {
        if let credential = authorization.credential as? ASAuthorizationAppleIDCredential {
            finish(.success(credential))
        } else {
            finish(.failure(AuthError.failed))
        }
    }

    func authorizationController(controller: ASAuthorizationController, didCompleteWithError error: any Error) {
        finish(.failure(error))
    }

    func presentationAnchor(for controller: ASAuthorizationController) -> ASPresentationAnchor {
        FirebaseAuthService.activeWindow() ?? ASPresentationAnchor()
    }

    private func finish(_ result: Result<ASAuthorizationAppleIDCredential, any Error>) {
        continuation?.resume(with: result)
        continuation = nil
        controller = nil
    }
}

/// The nonce that ties a Sign in with Apple request to its credential, so a
/// stolen identity token can't be replayed. The request carries its SHA-256,
/// and Firebase checks the raw nonce against it.
nonisolated enum AppleNonce {
    /// 64 characters, so every character is equally likely.
    private static let characters = Array(
        "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz-_"
    )

    /// A random nonce from `SystemRandomNumberGenerator`, which is
    /// cryptographically secure on Apple platforms.
    static func random(length: Int = 32) -> String {
        String((0..<length).compactMap { _ in characters.randomElement() })
    }

    /// The SHA-256 of `nonce`, as lowercase hex.
    static func sha256(_ nonce: String) -> String {
        SHA256.hash(data: Data(nonce.utf8))
            .map { String(format: "%02x", $0) }
            .joined()
    }
}
