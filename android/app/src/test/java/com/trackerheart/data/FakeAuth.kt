package com.trackerheart.data

import android.app.Activity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * An [AuthProvider] that records each call, and throws [error] from sign-ins,
 * links and the steps of deleting the account if set, or [errorOn] only from
 * the call whose name starts with it. A sign-in that succeeds signs in as
 * [signsInAs], if set.
 */
class FakeAuth(
    initial: AuthState = AuthState.SignedOut,
    private val signsInAs: AuthState.SignedIn? = null,
) : AuthProvider {
    val state = MutableStateFlow(initial)
    override val authState: StateFlow<AuthState> = state
    val calls = mutableListOf<String>()
    var error: Exception? = null
    var errorOn: String? = null

    override suspend fun signInWithGoogle(idToken: String) = signInRecording("signInWithGoogle($idToken)")
    override suspend fun signInWithApple(launcher: SignInLauncher) = signInRecording("signInWithApple")
    override suspend fun linkGoogle(idToken: String) = record("linkGoogle($idToken)")
    override suspend fun linkApple(launcher: SignInLauncher) = record("linkApple")
    override suspend fun signOut() {
        calls += "signOut"
        state.value = AuthState.SignedOut
    }

    override suspend fun reauthenticateWithGoogle(idToken: String) = record("reauthenticateWithGoogle($idToken)")

    override suspend fun reauthenticateWithApple(launcher: SignInLauncher): String {
        record("reauthenticateWithApple")
        return APPLE_TOKEN
    }

    override suspend fun revokeAppleToken(accessToken: String) = record("revokeAppleToken($accessToken)")

    /** What [finishPendingAppleFlow] throws, as a pending Apple flow that
     *  failed; null when it finished or there wasn't one. */
    var pendingError: Exception? = null

    override suspend fun finishPendingAppleFlow() {
        calls += "finishPendingAppleFlow"
        pendingError?.let { throw it }
    }

    override suspend fun deleteUser() {
        record("deleteUser")
        state.value = AuthState.SignedOut
    }

    private fun signInRecording(call: String) {
        record(call)
        signsInAs?.let { state.value = it }
    }

    private fun record(call: String) {
        calls += call
        error?.let { e -> if (errorOn.let { it == null || call.startsWith(it) }) throw e }
    }

    companion object {
        /** The Apple access token every reauthentication returns. */
        const val APPLE_TOKEN = "apple-token"
    }
}

/** Returns a Google ID token, or throws [error] if set, as closing the
 *  sheet does. */
class FakeLauncher(private val error: Exception? = null) : SignInLauncher {
    override val activity: Activity get() = error("No Activity in unit tests")
    override suspend fun googleIdToken(): String = error?.let { throw it } ?: "google-token"
}

/** A [SignIn] over [auth] that logs to [logged] rather than Logcat. */
fun fakeSignIn(auth: FakeAuth, logged: MutableList<String> = mutableListOf()) =
    SignIn(auth, errorCode = { null }, logError = { message, _ -> logged += message })
