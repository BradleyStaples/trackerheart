package com.trackerheart

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner
import com.trackerheart.data.InMemoryRepository

/**
 * Runs the instrumented tests with [InMemoryTrackerHeartApplication], so no
 * test talks to the real Firebase project. Set as `testInstrumentationRunner`
 * in app/build.gradle.kts.
 */
class TrackerHeartTestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader?, className: String?, context: Context?): Application =
        super.newApplication(cl, InMemoryTrackerHeartApplication::class.java.name, context)
}

/** The app with an empty [InMemoryRepository] in place of Firebase. */
class InMemoryTrackerHeartApplication : TrackerHeartApplication() {
    override fun createContainer() = AppContainer(repository = InMemoryRepository())
}
