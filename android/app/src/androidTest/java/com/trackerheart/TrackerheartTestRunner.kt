package com.trackerheart

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner
import com.trackerheart.data.AuthProvider
import com.trackerheart.data.AuthState
import com.trackerheart.data.InMemoryRepository
import com.trackerheart.data.SignIn
import com.trackerheart.data.SignInLauncher
import com.trackerheart.data.SignInProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Runs the instrumented tests with [InMemoryTrackerheartApplication], so no
 * test talks to the real Firebase project. Set as `testInstrumentationRunner`
 * in app/build.gradle.kts.
 */
class TrackerheartTestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader?, className: String?, context: Context?): Application =
        super.newApplication(cl, InMemoryTrackerheartApplication::class.java.name, context)
}

/** The app with an empty [InMemoryRepository] in place of Firebase, signed
 *  in for the whole run. */
class InMemoryTrackerheartApplication : TrackerheartApplication() {
    override fun createContainer() =
        AppContainer(repository = InMemoryRepository(), signIn = SignIn(SignedInAuthProvider()))
}

/**
 * Always signed in with Google, so the tests start on Home's lists.
 * Signing in, linking and deleting the account aren't used by the tests.
 */
private class SignedInAuthProvider : AuthProvider {
    override val authState: StateFlow<AuthState> = MutableStateFlow(
        AuthState.SignedIn("test-uid", listOf(SignInProvider.GOOGLE), "rowan@example.com"),
    )

    override suspend fun signInWithGoogle(idToken: String) {}
    override suspend fun signInWithApple(launcher: SignInLauncher) {}
    override suspend fun linkGoogle(idToken: String) {}
    override suspend fun linkApple(launcher: SignInLauncher) {}
    override suspend fun signOut() {}
    override suspend fun reauthenticateWithGoogle(idToken: String) {}
    override suspend fun reauthenticateWithApple(launcher: SignInLauncher) = ""
    override suspend fun revokeAppleToken(accessToken: String) {}
    override suspend fun deleteUser() {}
    override suspend fun finishPendingAppleFlow() {}
}
