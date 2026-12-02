package com.trackerheart

import android.app.Application
import com.google.firebase.FirebaseApp
import com.trackerheart.data.FirebaseAuthProvider
import com.trackerheart.data.FirebaseRepository
import com.trackerheart.data.Repository
import com.trackerheart.data.SignIn

/**
 * Manual dependency injection container. ViewModels and screens receive their
 * dependencies from here rather than constructing them directly, so tests can
 * substitute a fake repository without Hilt.
 */
class AppContainer(
    val repository: Repository,
)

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
    protected open fun createContainer(): AppContainer =
        AppContainer(repository = FirebaseRepository(SignIn(FirebaseAuthProvider(this))))
}
