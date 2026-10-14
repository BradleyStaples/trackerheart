package com.trackerheart.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SignInTest {

    /** Counts sign-in attempts, failing the first [failures] of them. */
    private class FakeAuth(private val failures: Int = 0) : AuthProvider {
        var attempts = 0
            private set

        /** If true, currentUid returns a uid without needing anonymous sign-in. */
        var hasRestoredUser = false

        override suspend fun currentUid(): String? {
            return if (hasRestoredUser) "restored-uid" else null
        }

        override suspend fun signInAnonymously(): String {
            attempts++
            val attempt = attempts
            // Give concurrent callers time to pile up behind this sign-in.
            delay(50)
            if (attempt <= failures) {
                throw SignInFailed()
            }
            return "uid-$attempt"
        }
    }

    private class SignInFailed : Exception("sign-in failed")

    @Test
    fun returnsTheUid() = runTest {
        val auth = FakeAuth()
        val signIn = SignIn(auth)
        assertEquals("uid-1", signIn.ensureSignedIn())
    }

    @Test
    fun reusesTheRestoredUser() = runTest {
        val auth = FakeAuth().apply { hasRestoredUser = true }
        val signIn = SignIn(auth)
        assertEquals("restored-uid", signIn.ensureSignedIn())
        assertEquals(0, auth.attempts)
    }

    @Test
    fun laterCallsReuseTheUid() = runTest {
        val auth = FakeAuth()
        val signIn = SignIn(auth)
        signIn.ensureSignedIn()
        assertEquals("uid-1", signIn.ensureSignedIn())
        assertEquals(1, auth.attempts)
    }

    @Test
    fun concurrentCallersShareOneSignIn() = runTest {
        val auth = FakeAuth()
        val signIn = SignIn(auth)
        val uids = (1..10).map {
            async { signIn.ensureSignedIn() }
        }.awaitAll()
        assertEquals(List(10) { "uid-1" }, uids)
        assertEquals(1, auth.attempts)
    }

    @Test
    fun aFailedSignInIsRetriedOnTheNextCall() = runTest {
        val auth = FakeAuth(failures = 1)
        val signIn = SignIn(auth)
        try {
            signIn.ensureSignedIn()
            fail("expected exception")
        } catch (e: SignInFailed) {
            // expected
        }
        assertEquals("uid-2", signIn.ensureSignedIn())
        assertEquals(2, auth.attempts)
    }

    @Test
    fun concurrentCallersAllSeeTheSameFailure() = runTest {
        val auth = FakeAuth(failures = 1)
        val signIn = SignIn(auth)
        val failures = (1..5).map {
            async {
                try {
                    signIn.ensureSignedIn()
                    false
                } catch (e: SignInFailed) {
                    true
                }
            }
        }.awaitAll()
        assertTrue(failures.all { it })
        assertEquals(1, auth.attempts)
    }
}
