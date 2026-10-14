package com.trackerheart

import android.app.Application
import com.google.firebase.FirebaseApp

/**
 * Manual dependency injection container. ViewModels and screens receive their
 * dependencies from here rather than constructing them directly, so tests can
 * substitute a fake repository without Hilt.
 */
class AppContainer {
    // Repository will be added in Task 7. Placeholder to establish the pattern.
}

class TrackerHeartApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
        container = AppContainer()
    }
}
