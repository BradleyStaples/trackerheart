//
//  SignInTests.swift
//  TrackerHeartTests
//

import Testing
@testable import TrackerHeart

struct SignInTests {
    struct SignInFailed: Error {}

    /// Counts sign-in attempts, failing the first `failures` of them.
    actor FakeAuth {
        private(set) var attempts = 0
        private let failures: Int

        init(failures: Int = 0) {
            self.failures = failures
        }

        func signIn() async throws -> String {
            attempts += 1
            let attempt = attempts
            // Give concurrent callers time to pile up behind this sign-in.
            try await Task.sleep(for: .milliseconds(50))
            if attempt <= failures {
                throw SignInFailed()
            }
            return "uid-\(attempt)"
        }
    }

    @Test func returnsTheUid() async throws {
        let auth = FakeAuth()
        let signIn = SignIn { try await auth.signIn() }
        #expect(try await signIn.ensureSignedIn() == "uid-1")
    }

    @Test func laterCallsReuseTheUid() async throws {
        let auth = FakeAuth()
        let signIn = SignIn { try await auth.signIn() }
        _ = try await signIn.ensureSignedIn()
        #expect(try await signIn.ensureSignedIn() == "uid-1")
        #expect(await auth.attempts == 1)
    }

    @Test func concurrentCallersShareOneSignIn() async throws {
        let auth = FakeAuth()
        let signIn = SignIn { try await auth.signIn() }
        let uids = try await withThrowingTaskGroup(of: String.self) { group in
            for _ in 0..<10 {
                group.addTask { try await signIn.ensureSignedIn() }
            }
            return try await group.reduce(into: []) { $0.append($1) }
        }
        #expect(uids == Array(repeating: "uid-1", count: 10))
        #expect(await auth.attempts == 1)
    }

    @Test func aFailedSignInIsRetriedOnTheNextCall() async throws {
        let auth = FakeAuth(failures: 1)
        let signIn = SignIn { try await auth.signIn() }
        await #expect(throws: SignInFailed.self) {
            try await signIn.ensureSignedIn()
        }
        #expect(try await signIn.ensureSignedIn() == "uid-2")
        #expect(await auth.attempts == 2)
    }

    @Test func concurrentCallersAllSeeTheSameFailure() async throws {
        let auth = FakeAuth(failures: 1)
        let signIn = SignIn { try await auth.signIn() }
        let failures = await withTaskGroup(of: Bool.self) { group in
            for _ in 0..<5 {
                group.addTask {
                    do {
                        _ = try await signIn.ensureSignedIn()
                        return false
                    } catch {
                        return error is SignInFailed
                    }
                }
            }
            return await group.reduce(into: 0) { $0 += $1 ? 1 : 0 }
        }
        #expect(failures == 5)
        #expect(await auth.attempts == 1)
    }
}
