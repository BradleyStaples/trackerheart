package com.trackerheart

import android.app.Activity
import android.app.Application
import com.google.firebase.FirebaseApp
import com.trackerheart.data.ActivitySignInLauncher
import com.trackerheart.data.AuthException
import com.trackerheart.data.AuthState
import com.trackerheart.data.FirebaseAuthProvider
import com.trackerheart.data.FirebaseRepository
import com.trackerheart.data.Repository
import com.trackerheart.data.SignIn
import com.trackerheart.data.SignInLauncher
import kotlinx.coroutines.flow.StateFlow

/**
 * Manual dependency injection container. ViewModels and screens receive their
 * dependencies from here rather than constructing them directly, so tests can
 * substitute a fake repository and auth provider without Hilt.
 */
class AppContainer(
    val repository: Repository,
    val signIn: SignIn,
    /** Makes the [SignInLauncher] a screen signs in from. The instrumented
     *  tests swap in one that skips Google's sheet. */
    val signInLauncher: (Activity) -> SignInLauncher = ::ActivitySignInLauncher,
) {
    /** Who's signed in. Home shows the sign-in panel while signed out, and
     *  the navigation graph returns to Home when the user changes. */
    val authState: StateFlow<AuthState> get() = signIn.authState

    /**
     * Signs out, then clears Firestore's on-disk cache, so the next user on
     * the device can't read the last user's documents from it, as on iOS.
     * The screens follow [authState] back to Home.
     */
    suspend fun signOut() {
        signIn.signOut()
        repository.clearLocalCache()
    }

    /**
     * Signs in again from [launcher]'s Activity, deletes the user's Games and
     * Characters and then the account (see [SignIn.deleteAccount]), and
     * clears the cache as [signOut] does. Throws [AuthException] if any step
     * fails, or [AuthException.Cancelled] if the user closes the sign-in.
     */
    suspend fun deleteAccount(launcher: SignInLauncher) {
        signIn.deleteAccount(launcher) { repository.deleteAccountData() }
        repository.clearLocalCache()
    }
}

open class TrackerheartApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
        container = createContainer()
    }

    /**
     * The instrumented tests' application overrides this to use the debug
     * build's InMemoryRepository, so they never talk to Firebase.
     */
    protected open fun createContainer(): AppContainer {
        val signIn = SignIn(FirebaseAuthProvider(this))
        return AppContainer(repository = FirebaseRepository(signIn), signIn = signIn)
    }
}
