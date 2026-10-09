//
//  SignIn.swift
//  TrackerHeart
//

import Foundation
import FirebaseAuth

/// Signs the user in with Firebase Anonymous Auth before any read or write.
/// Mirrors `ensureSignedIn` in web/src/utils/firestore.ts.
actor SignIn {
    static let shared = SignIn(signIn: SignIn.signInToFirebase)

    private let signIn: @Sendable () async throws -> String

    /// The sign-in in progress or already finished. Every caller awaits the same
    /// task, so concurrent callers share one sign-in and later callers get the
    /// cached uid.
    private var signInTask: Task<String, Error>?

    /// Takes the operation that signs in and returns the uid. Tests use this to
    /// supply a fake.
    init(signIn: @escaping @Sendable () async throws -> String) {
        self.signIn = signIn
    }

    /// Returns the signed-in user's uid, signing in anonymously the first time.
    func ensureSignedIn() async throws -> String {
        if let signInTask {
            return try await signInTask.value
        }
        // An unstructured task, so a caller being cancelled doesn't cancel the
        // sign-in other callers are waiting for.
        let task = Task { try await signIn() }
        signInTask = task
        do {
            return try await task.value
        } catch {
            // Let the next call try again. Only clear this task, in case a
            // retry has already started a new one.
            if signInTask == task {
                signInTask = nil
            }
            throw error
        }
    }

    /// Reuses the user restored from the keychain, or signs in anonymously.
    ///
    /// There's no `authStateReady()` on iOS: Auth restores the saved user on
    /// its own serial queue at startup, and `currentUser` waits on that queue,
    /// so it already reflects the restored user. It blocks while it waits,
    /// which is why this runs off the main actor.
    @concurrent
    private static func signInToFirebase() async throws -> String {
        let auth = Auth.auth()
        if let user = auth.currentUser {
            return user.uid
        }
        return try await auth.signInAnonymously().user.uid
    }
}
