//
//  SignInTests.swift
//  TrackerheartTests
//

import AuthenticationServices
import FirebaseAuth
import Foundation
import GoogleSignIn
import Testing
@testable import Trackerheart

struct SignInTests {
    /// Only its state matters to `ensureSignedIn`; it never signs in.
    final class FakeAuthService: AuthService {
        let state: AuthState

        init(state: AuthState) {
            self.state = state
        }

        func stateUpdates() -> AsyncStream<AuthState> {
            AsyncStream { $0.yield(state) }
        }

        func prepare(_ request: ASAuthorizationAppleIDRequest) {}
        func signInWithApple(_ credential: ASAuthorizationAppleIDCredential) async throws {}
        func signInWithGoogle() async throws {}
        func link(with signIn: ProviderSignIn) async throws {}
        func signOut() throws {}
    }

    struct SomeError: Error {}

    private static func authError(_ code: AuthErrorCode) -> NSError {
        NSError(domain: AuthErrors.domain, code: code.rawValue)
    }

    // MARK: - ensureSignedIn

    @Test func ensureSignedInReturnsTheUid() throws {
        let auth = FakeAuthService(state: .signedIn(uid: "uid-1", providers: [.google], email: nil))
        #expect(try auth.ensureSignedIn() == "uid-1")
    }

    @Test func ensureSignedInThrowsWhenSignedOut() {
        let auth = FakeAuthService(state: .signedOut)
        #expect(throws: AuthError.notSignedIn) {
            try auth.ensureSignedIn()
        }
    }

    // MARK: - AuthState

    @Test func anAnonymousUserCountsAsSignedOut() {
        let state = AuthState(uid: "anon", isAnonymous: true, email: nil, linked: [])
        #expect(state == .signedOut)
        #expect(state.uid == nil)
    }

    @Test func listsTheLinkedProvidersAppleFirst() {
        let state = AuthState(
            uid: "uid-1",
            isAnonymous: false,
            email: "rowan@example.com",
            linked: [("google.com", "rowan@example.com"), ("apple.com", nil)]
        )
        #expect(state == .signedIn(uid: "uid-1", providers: [.apple, .google], email: "rowan@example.com"))
    }

    @Test func ignoresOtherProviders() {
        let state = AuthState(
            uid: "uid-1",
            isAnonymous: false,
            email: nil,
            linked: [("password", nil), ("google.com", nil)]
        )
        #expect(state == .signedIn(uid: "uid-1", providers: [.google], email: nil))
    }

    @Test func fallsBackToAProviderEmail() {
        let state = AuthState(
            uid: "uid-1",
            isAnonymous: false,
            email: nil,
            linked: [("apple.com", nil), ("google.com", "rowan@example.com")]
        )
        #expect(state == .signedIn(uid: "uid-1", providers: [.apple, .google], email: "rowan@example.com"))
    }

    // MARK: - Errors

    @Test func theEmailConflictNamesTheOtherProvider() {
        #expect(
            AuthError.emailInUse(.google).errorDescription
                == "This email is already used with Apple. Sign in with Apple, then link Google from your Account."
        )
        #expect(
            AuthError.emailInUse(.apple).errorDescription
                == "This email is already used with Google. Sign in with Google, then link Apple from your Account."
        )
    }

    @Test func theLinkConflictNamesTheProviderBeingLinked() {
        #expect(
            AuthError.accountInUse(.apple).errorDescription
                == "That Apple account already has its own Trackerheart account. "
                + "To link it here, sign in with Apple and delete that account first."
        )
    }

    @Test func otherFailuresShowTheSignInFailedMessage() {
        #expect(AuthError.failed.errorDescription == "Unable to sign in, please try again.")
    }

    @Test func aCancelShowsNothing() {
        #expect(AuthError.cancelled.errorDescription == nil)
    }

    @Test func mapsAccountExistsToTheEmailConflict() {
        let error = Self.authError(.accountExistsWithDifferentCredential)
        #expect(AuthError(signingInWith: .google, error: error) == .emailInUse(.google))
        #expect(AuthError(signingInWith: .apple, error: error) == .emailInUse(.apple))
    }

    @Test func mapsClosingEitherSheetToACancel() {
        let google = NSError(domain: GIDSignInError.errorDomain, code: GIDSignInError.Code.canceled.rawValue)
        let apple = NSError(domain: ASAuthorizationError.errorDomain, code: ASAuthorizationError.Code.canceled.rawValue)
        #expect(AuthError(signingInWith: .google, error: google) == .cancelled)
        #expect(AuthError(signingInWith: .apple, error: apple) == .cancelled)
        #expect(AuthError(linking: .google, error: google) == .cancelled)
    }

    @Test func mapsOtherSignInErrorsToFailed() {
        #expect(AuthError(signingInWith: .google, error: SomeError()) == .failed)
        #expect(AuthError(signingInWith: .apple, error: Self.authError(.networkError)) == .failed)
        let googleKeychain = NSError(domain: GIDSignInError.errorDomain, code: GIDSignInError.Code.keychain.rawValue)
        #expect(AuthError(signingInWith: .google, error: googleKeychain) == .failed)
    }

    @Test func passesAuthErrorsThrough() {
        #expect(AuthError(signingInWith: .apple, error: AuthError.notSignedIn) == .notSignedIn)
        #expect(AuthError(linking: .google, error: AuthError.failed) == .failed)
    }

    @Test func mapsAnAccountAlreadyInUseToTheLinkConflict() {
        #expect(AuthError(linking: .apple, error: Self.authError(.credentialAlreadyInUse)) == .accountInUse(.apple))
        #expect(AuthError(linking: .google, error: Self.authError(.emailAlreadyInUse)) == .accountInUse(.google))
    }

    @Test func mapsOtherLinkErrorsToFailed() {
        #expect(AuthError(linking: .apple, error: Self.authError(.providerAlreadyLinked)) == .failed)
        #expect(AuthError(linking: .google, error: SomeError()) == .failed)
    }

    // MARK: - Apple nonce

    @Test func noncesAreRandom() {
        let first = AppleNonce.random()
        let second = AppleNonce.random()
        #expect(first.count == 32)
        #expect(first != second)
    }

    @Test func hashesTheNonceAsLowercaseHex() {
        // The SHA-256 test vector for "abc" from FIPS 180-2.
        #expect(
            AppleNonce.sha256("abc")
                == "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        )
    }
}
