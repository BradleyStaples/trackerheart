package com.trackerheart

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner
import com.trackerheart.data.InMemoryRepository

/**
 * Runs the instrumented tests with [InMemoryTrackerheartApplication], so no
 * test talks to the real Firebase project. Set as `testInstrumentationRunner`
 * in app/build.gradle.kts.
 */
class TrackerheartTestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader?, className: String?, context: Context?): Application =
        super.newApplication(cl, InMemoryTrackerheartApplication::class.java.name, context)
}

/** The app with an empty [InMemoryRepository] in place of Firebase. */
class InMemoryTrackerheartApplication : TrackerheartApplication() {
    override fun createContainer() = AppContainer(repository = InMemoryRepository())
}
