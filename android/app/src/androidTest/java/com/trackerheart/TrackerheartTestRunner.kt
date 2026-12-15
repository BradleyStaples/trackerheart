package com.trackerheart

import android.app.Application
import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.AndroidJUnitRunner
import com.trackerheart.data.InMemoryAuthProvider
import com.trackerheart.data.InMemoryRepository
import com.trackerheart.data.InMemorySignInLauncher
import com.trackerheart.data.SignIn
import org.junit.rules.ExternalResource

/**
 * Runs the instrumented tests with [InMemoryTrackerheartApplication], so no
 * test talks to the real Firebase project. Set as `testInstrumentationRunner`
 * in app/build.gradle.kts.
 */
class TrackerheartTestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader?, className: String?, context: Context?): Application =
        super.newApplication(cl, InMemoryTrackerheartApplication::class.java.name, context)
}

/**
 * The app with an empty [InMemoryRepository] and an [InMemoryAuthProvider] in
 * place of Firebase. It starts signed in with Google, so the tests start on
 * Home's lists; [InMemoryAuthRule] starts a test signed out instead.
 */
class InMemoryTrackerheartApplication : TrackerheartApplication() {
    val auth = InMemoryAuthProvider()

    override fun createContainer() = AppContainer(
        repository = InMemoryRepository(),
        signIn = SignIn(auth),
        signInLauncher = ::InMemorySignInLauncher,
    )
}

/**
 * Sets the sign-in state a test starts in, and signs back in with Google
 * afterwards, since the tests share one application. Order it before the
 * Compose rule, so the state is set before the Activity launches:
 *
 * ```
 * @get:Rule(order = 0) val auth = InMemoryAuthRule(signedOut = true)
 * @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()
 * ```
 */
class InMemoryAuthRule(private val signedOut: Boolean = false) : ExternalResource() {
    val auth: InMemoryAuthProvider
        get() = (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
            as InMemoryTrackerheartApplication).auth

    override fun before() {
        auth.reset()
        if (signedOut) auth.startSignedOut()
    }

    override fun after() = auth.reset()
}
