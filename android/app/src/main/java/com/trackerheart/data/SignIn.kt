package com.trackerheart.data

import com.google.firebase.auth.FirebaseAuth
import kotlin.coroutines.resume
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await

/**
 * Abstracts Firebase Auth so [SignIn] can be unit-tested without a real backend.
 */
interface AuthProvider {
    /** Returns the uid of the currently restored user, or null. */
    suspend fun currentUid(): String?

    /** Signs in anonymously and returns the new uid. */
    suspend fun signInAnonymously(): String
}

/**
 * Production [AuthProvider] backed by [FirebaseAuth].
 */
class FirebaseAuthProvider : AuthProvider {
    override suspend fun currentUid(): String? {
        val auth = FirebaseAuth.getInstance()
        // Wait for Auth to restore any saved user from disk. On Android there
        // is no authStateReady(); an AuthStateListener fires once restoration
        // finishes (the first callback always runs, even if there is no user).
        // Only that first callback matters: remove the listener as soon as it
        // fires, because a later sign-in fires it again, and resuming twice
        // crashes.
        suspendCancellableCoroutine { cont ->
            val listener = object : FirebaseAuth.AuthStateListener {
                override fun onAuthStateChanged(firebaseAuth: FirebaseAuth) {
                    firebaseAuth.removeAuthStateListener(this)
                    if (cont.isActive) cont.resume(Unit)
                }
            }
            auth.addAuthStateListener(listener)
            cont.invokeOnCancellation { auth.removeAuthStateListener(listener) }
        }
        return auth.currentUser?.uid
    }

    override suspend fun signInAnonymously(): String {
        val auth = FirebaseAuth.getInstance()
        return auth.signInAnonymously().await().user!!.uid
    }
}

/**
 * Ensures the user is signed in with Firebase Anonymous Auth before any
 * repository call. Mirrors `ensureSignedIn` in web/src/utils/firestore.ts.
 *
 * Concurrent callers share one sign-in. If it fails, the next call retries.
 */
class SignIn(private val authProvider: AuthProvider) {

    private val mutex = Mutex()
    private var deferred: CompletableDeferred<String>? = null

    /**
     * Returns the signed-in user's uid, signing in anonymously the first time.
     * Every repository call awaits this.
     */
    suspend fun ensureSignedIn(): String {
        val (d, isOwner) = mutex.withLock {
            deferred?.let { return@withLock it to false }
            val newDeferred = CompletableDeferred<String>()
            deferred = newDeferred
            newDeferred to true
        }
        if (isOwner) {
            try {
                val uid = authProvider.currentUid() ?: authProvider.signInAnonymously()
                d.complete(uid)
            } catch (e: Exception) {
                d.completeExceptionally(e)
                mutex.withLock {
                    if (deferred === d) {
                        deferred = null
                    }
                }
            }
        }
        return d.await()
    }
}
