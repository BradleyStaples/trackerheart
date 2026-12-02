package com.trackerheart.data

import android.app.Activity
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SignInTest {

    /** Records each call, and throws [error] from sign-ins and links if set. */
    private class FakeAuth(initial: AuthState = AuthState.SignedOut) : AuthProvider {
        val state = MutableStateFlow(initial)
        override val authState: StateFlow<AuthState> = state
        val calls = mutableListOf<String>()
        var error: Exception? = null

        override suspend fun signInWithGoogle(idToken: String) = record("signInWithGoogle($idToken)")
        override suspend fun signInWithApple(launcher: SignInLauncher) = record("signInWithApple")
        override suspend fun linkGoogle(idToken: String) = record("linkGoogle($idToken)")
        override suspend fun linkApple(launcher: SignInLauncher) = record("linkApple")
        override suspend fun signOut() {
            calls += "signOut"
            state.value = AuthState.SignedOut
        }

        private fun record(call: String) {
            calls += call
            error?.let { throw it }
        }
    }

    /** Returns a Google ID token, or throws [error] if set, as closing the
     *  sheet does. */
    private class FakeLauncher(private val error: Exception? = null) : SignInLauncher {
        override val activity: Activity get() = error("No Activity in unit tests")
        override suspend fun googleIdToken(): String = error?.let { throw it } ?: "google-token"
    }

    /** Stands in for a `FirebaseAuthException`, which needs Android to
     *  construct. */
    private class FirebaseError(val code: String) : Exception(code)

    private val signedIn = AuthState.SignedIn("uid-1", listOf(SignInProvider.GOOGLE), "rowan@example.com")

    private fun signIn(auth: FakeAuth, logged: MutableList<String> = mutableListOf()) =
        SignIn(
            auth,
            errorCode = { (it as? FirebaseError)?.code },
            logError = { message, _ -> logged += message },
        )

    private suspend fun assertThrows(block: suspend () -> Unit): AuthException {
        try {
            block()
        } catch (e: AuthException) {
            return e
        }
        fail("expected an AuthException")
        throw AssertionError()
    }

    // MARK: - ensureSignedIn

    @Test
    fun ensureSignedInReturnsTheUid() {
        assertEquals("uid-1", signIn(FakeAuth(signedIn)).ensureSignedIn())
    }

    @Test
    fun ensureSignedInThrowsWhileSignedOut() = runTest {
        val e = assertThrows { signIn(FakeAuth()).ensureSignedIn() }
        assertTrue(e is AuthException.NotSignedIn)
    }

    @Test
    fun ensureSignedInFollowsTheAuthState() = runTest {
        val auth = FakeAuth(signedIn)
        val signIn = signIn(auth)
        auth.state.value = AuthState.SignedIn("uid-2", listOf(SignInProvider.APPLE), null)
        assertEquals("uid-2", signIn.ensureSignedIn())
        signIn.signOut()
        assertTrue(assertThrows { signIn.ensureSignedIn() } is AuthException.NotSignedIn)
    }

    // MARK: - AuthState

    @Test
    fun anAnonymousUserIsSignedOut() {
        val state = AuthState.of("anon", isAnonymous = true, email = null, linked = emptyList())
        assertEquals(AuthState.SignedOut, state)
    }

    @Test
    fun providersAreListedAppleFirst() {
        val state = AuthState.of(
            uid = "uid-1",
            isAnonymous = false,
            email = "rowan@example.com",
            linked = listOf(
                AuthState.LinkedProvider("firebase", null),
                AuthState.LinkedProvider("google.com", "rowan@example.com"),
                AuthState.LinkedProvider("apple.com", "rowan@example.com"),
            ),
        )
        assertEquals(
            AuthState.SignedIn("uid-1", listOf(SignInProvider.APPLE, SignInProvider.GOOGLE), "rowan@example.com"),
            state,
        )
    }

    @Test
    fun theEmailFallsBackToAProvidersEmail() {
        val state = AuthState.of(
            uid = "uid-1",
            isAnonymous = false,
            email = null,
            linked = listOf(AuthState.LinkedProvider("apple.com", "relay@privaterelay.appleid.com")),
        )
        assertEquals("relay@privaterelay.appleid.com", (state as AuthState.SignedIn).email)
    }

    // MARK: - Signing in

    @Test
    fun signsInWithGooglesIdToken() = runTest {
        val auth = FakeAuth()
        signIn(auth).signIn(SignInProvider.GOOGLE, FakeLauncher())
        assertEquals(listOf("signInWithGoogle(google-token)"), auth.calls)
    }

    @Test
    fun signsInWithApple() = runTest {
        val auth = FakeAuth()
        signIn(auth).signIn(SignInProvider.APPLE, FakeLauncher())
        assertEquals(listOf("signInWithApple"), auth.calls)
    }

    @Test
    fun closingGooglesSheetIsASilentCancel() = runTest {
        val auth = FakeAuth()
        val logged = mutableListOf<String>()
        val e = assertThrows {
            signIn(auth, logged).signIn(SignInProvider.GOOGLE, FakeLauncher(GetCredentialCancellationException()))
        }
        assertTrue(e is AuthException.Cancelled)
        assertNull(e.message)
        assertTrue(auth.calls.isEmpty())
        assertTrue(logged.isEmpty())
    }

    @Test
    fun closingApplesCustomTabIsASilentCancel() = runTest {
        val auth = FakeAuth().apply {
            error = FirebaseError("ERROR_WEB_CONTEXT_CANCELED")
        }
        val e = assertThrows { signIn(auth).signIn(SignInProvider.APPLE, FakeLauncher()) }
        assertTrue(e is AuthException.Cancelled)
        assertNull(e.message)
    }

    @Test
    fun noGoogleAccountOnTheDeviceIsAFailure() = runTest {
        val logged = mutableListOf<String>()
        val e = assertThrows {
            signIn(FakeAuth(), logged).signIn(SignInProvider.GOOGLE, FakeLauncher(NoCredentialException()))
        }
        assertTrue(e is AuthException.Failed)
        assertEquals("Unable to sign in, please try again.", e.message)
        assertEquals(listOf("Error signing in with Google"), logged)
    }

    @Test
    fun anEmailUsedWithAppleNamesApple() = runTest {
        val auth = FakeAuth().apply { error = FirebaseError("ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL") }
        val e = assertThrows { signIn(auth).signIn(SignInProvider.GOOGLE, FakeLauncher()) }
        assertTrue(e is AuthException.EmailInUse)
        assertEquals(
            "This email is already used with Apple. Sign in with Apple, then link Google from your Account.",
            e.message,
        )
    }

    @Test
    fun anEmailUsedWithGoogleNamesGoogle() = runTest {
        val auth = FakeAuth().apply { error = FirebaseError("ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL") }
        val e = assertThrows { signIn(auth).signIn(SignInProvider.APPLE, FakeLauncher()) }
        assertEquals(
            "This email is already used with Google. Sign in with Google, then link Apple from your Account.",
            e.message,
        )
    }

    @Test
    fun anyOtherSignInErrorIsAFailure() = runTest {
        val auth = FakeAuth().apply { error = IllegalStateException("network") }
        val e = assertThrows { signIn(auth).signIn(SignInProvider.APPLE, FakeLauncher()) }
        assertTrue(e is AuthException.Failed)
    }

    // MARK: - Linking

    @Test
    fun linksGoogleWithItsIdToken() = runTest {
        val auth = FakeAuth(signedIn)
        signIn(auth).link(SignInProvider.GOOGLE, FakeLauncher())
        assertEquals(listOf("linkGoogle(google-token)"), auth.calls)
    }

    @Test
    fun linksApple() = runTest {
        val auth = FakeAuth(signedIn)
        signIn(auth).link(SignInProvider.APPLE, FakeLauncher())
        assertEquals(listOf("linkApple"), auth.calls)
    }

    @Test
    fun neverLinksWhileSignedOut() = runTest {
        val auth = FakeAuth()
        val e = assertThrows { signIn(auth).link(SignInProvider.APPLE, FakeLauncher()) }
        assertTrue(e is AuthException.NotSignedIn)
        assertTrue(auth.calls.isEmpty())
    }

    @Test
    fun linkingAProviderWithItsOwnAccountIsAnAccountInUse() = runTest {
        for (code in listOf("ERROR_CREDENTIAL_ALREADY_IN_USE", "ERROR_EMAIL_ALREADY_IN_USE")) {
            val auth = FakeAuth(signedIn).apply { error = FirebaseError(code) }
            val e = assertThrows { signIn(auth).link(SignInProvider.APPLE, FakeLauncher()) }
            assertTrue(code, e is AuthException.AccountInUse)
            assertEquals(
                "That Apple account already has its own Trackerheart account. " +
                    "To link it here, sign in with Apple and delete that account first.",
                e.message,
            )
        }
    }

    @Test
    fun closingTheSheetWhileLinkingIsASilentCancel() = runTest {
        val auth = FakeAuth(signedIn)
        val e = assertThrows {
            signIn(auth).link(SignInProvider.GOOGLE, FakeLauncher(GetCredentialCancellationException()))
        }
        assertTrue(e is AuthException.Cancelled)
    }

    // MARK: - Signing out

    @Test
    fun signsOut() = runTest {
        val auth = FakeAuth(signedIn)
        val signIn = signIn(auth)
        signIn.signOut()
        assertEquals(listOf("signOut"), auth.calls)
        assertEquals(AuthState.SignedOut, signIn.authState.value)
    }
}
