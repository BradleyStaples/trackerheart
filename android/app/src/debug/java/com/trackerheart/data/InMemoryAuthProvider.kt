package com.trackerheart.data

import android.app.Activity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * An [AuthProvider] that never talks to Firebase, for instrumented tests,
 * used alongside [InMemoryRepository]. Debug builds only, like the iOS app's
 * InMemoryAuthService.
 *
 * It starts signed in with Google as the in-memory repository's user unless
 * given another state; a test can [startSignedOut] instead. Signing in or
 * linking with either provider happens at once, without Google's sheet or
 * Apple's Custom Tab (with [InMemorySignInLauncher]), signing out signs out,
 * and deleting the account signs out.
 */
class InMemoryAuthProvider(initial: AuthState = DEFAULT_STATE) : AuthProvider {

    private val state = MutableStateFlow(initial)
    override val authState: StateFlow<AuthState> = state.asStateFlow()

    /** Signs out, so a test can sign in from Home. */
    fun startSignedOut() {
        state.value = AuthState.SignedOut
    }

    /** Signs back in as at launch, so one test's sign-in or sign-out doesn't
     *  carry over to the next, which shares this provider. */
    fun reset() {
        state.value = DEFAULT_STATE
    }

    override suspend fun signInWithGoogle(idToken: String) = signIn(SignInProvider.GOOGLE)

    override suspend fun signInWithApple(launcher: SignInLauncher) = signIn(SignInProvider.APPLE)

    override suspend fun linkGoogle(idToken: String) = link(SignInProvider.GOOGLE)

    override suspend fun linkApple(launcher: SignInLauncher) = link(SignInProvider.APPLE)

    override suspend fun signOut() {
        state.value = AuthState.SignedOut
    }

    override suspend fun reauthenticateWithGoogle(idToken: String) {
        signedIn()
    }

    override suspend fun reauthenticateWithApple(launcher: SignInLauncher): String {
        signedIn()
        return APPLE_ACCESS_TOKEN
    }

    override suspend fun revokeAppleToken(accessToken: String) {
        signedIn()
    }

    override suspend fun deleteUser() {
        signedIn()
        state.value = AuthState.SignedOut
    }

    /** No Apple flow is ever left pending. */
    override suspend fun finishPendingAppleFlow() {}

    /** Signs in fresh, as the one user, with only [provider] linked. */
    private fun signIn(provider: SignInProvider) {
        state.value = AuthState.SignedIn(InMemoryRepository.OWNER_UID, listOf(provider), emailFor(provider))
    }

    private fun link(provider: SignInProvider) {
        val user = signedIn()
        val linked = (user.providers + provider).toSet()
        state.value = user.copy(providers = SignInProvider.entries.filter { it in linked })
    }

    private fun signedIn(): AuthState.SignedIn =
        state.value as? AuthState.SignedIn ?: throw AuthException.NotSignedIn()

    companion object {
        /** The fake accounts' emails, as Firebase would report them. */
        const val GOOGLE_EMAIL = "rowan@example.com"
        const val APPLE_EMAIL = "rowan@privaterelay.appleid.com"

        private const val APPLE_ACCESS_TOKEN = "in-memory-apple-token"

        fun emailFor(provider: SignInProvider) = when (provider) {
            SignInProvider.APPLE -> APPLE_EMAIL
            SignInProvider.GOOGLE -> GOOGLE_EMAIL
        }

        private val DEFAULT_STATE = AuthState.SignedIn(
            InMemoryRepository.OWNER_UID,
            listOf(SignInProvider.GOOGLE),
            GOOGLE_EMAIL,
        )
    }
}

/**
 * A [SignInLauncher] that returns a fake Google ID token rather than showing
 * Google's sheet, which tests can't get past. [InMemoryAuthProvider] ignores
 * the token, and needs no Activity for Apple.
 */
class InMemorySignInLauncher(override val activity: Activity) : SignInLauncher {
    override suspend fun googleIdToken(): String = "in-memory-google-token"
}
