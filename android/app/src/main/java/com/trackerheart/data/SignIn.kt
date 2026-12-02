package com.trackerheart.data

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

/** A provider the user can sign in with, listed Apple first, the order every
 *  app shows them in. */
enum class SignInProvider(
    /** The name shown to the user, as in "Sign in with Apple". */
    val label: String,
    /** Firebase's ID for the provider, as in `UserInfo.providerId`. */
    val providerId: String,
) {
    APPLE("Apple", "apple.com"),
    GOOGLE("Google", "google.com");

    /** There are only two providers, so a conflict is always with the other. */
    val other: SignInProvider get() = if (this == APPLE) GOOGLE else APPLE
}

/**
 * Who's signed in. Mirrors `AuthState` in web/src/utils/auth.ts, without its
 * unknown state: Firebase restores the saved user synchronously at launch, so
 * on Android the state is always known.
 */
sealed interface AuthState {
    data object SignedOut : AuthState

    /** [providers] are the linked providers, Apple first. */
    data class SignedIn(
        val uid: String,
        val providers: List<SignInProvider>,
        val email: String?,
    ) : AuthState

    /** One of a user's linked providers, with the email it reported. */
    data class LinkedProvider(val providerId: String, val email: String?)

    companion object {
        /**
         * An anonymous user from an earlier version of the app counts as
         * signed out (D2). [linked]'s emails are used when the user has no
         * email of their own.
         */
        fun of(
            uid: String,
            isAnonymous: Boolean,
            email: String?,
            linked: List<LinkedProvider>,
        ): AuthState {
            if (isAnonymous) return SignedOut
            val linkedIds = linked.map { it.providerId }.toSet()
            return SignedIn(
                uid = uid,
                providers = SignInProvider.entries.filter { it.providerId in linkedIds },
                email = email ?: linked.firstNotNullOfOrNull { it.email },
            )
        }
    }
}

/**
 * Why signing in, linking or [SignIn.ensureSignedIn] failed. [message] is the
 * message to show, from Status messages in docs/requirements.md; a cancel has
 * none, since it shows nothing.
 */
sealed class AuthException(message: String?, cause: Throwable? = null) : Exception(message, cause) {
    /** There's no Google or Apple user. Every read and write throws this
     *  while signed out. */
    class NotSignedIn : AuthException("Not signed in.")

    /** The user closed Google's sheet or Apple's Custom Tab. */
    class Cancelled(cause: Throwable? = null) : AuthException(null, cause)

    /** Signing in with [provider] found the email already used with the
     *  other one (D3). */
    class EmailInUse(val provider: SignInProvider, cause: Throwable? = null) : AuthException(
        "This email is already used with ${provider.other.label}. Sign in with " +
            "${provider.other.label}, then link ${provider.label} from your Account.",
        cause,
    )

    /** Linking [provider] found it already has its own Firebase user. */
    class AccountInUse(val provider: SignInProvider, cause: Throwable? = null) : AuthException(
        "That ${provider.label} account already has its own Trackerheart account. " +
            "To link it here, sign in with ${provider.label} and delete that account first.",
        cause,
    )

    /** Any other failure. */
    class Failed(cause: Throwable? = null) : AuthException(SIGN_IN_ERROR_MESSAGE, cause)

    companion object {
        const val SIGN_IN_ERROR_MESSAGE = "Unable to sign in, please try again."

        /** Maps an error from signing in with [provider], given its
         *  `FirebaseAuthException` error [code], if it has one. */
        fun signingIn(provider: SignInProvider, error: Throwable, code: String?): AuthException = when {
            error is AuthException -> error
            isCancel(error, code) -> Cancelled(error)
            code == "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" -> EmailInUse(provider, error)
            else -> Failed(error)
        }

        /** Maps an error from linking [provider] to the signed-in user. */
        fun linking(provider: SignInProvider, error: Throwable, code: String?): AuthException = when {
            error is AuthException -> error
            isCancel(error, code) -> Cancelled(error)
            code in ACCOUNT_IN_USE_CODES -> AccountInUse(provider, error)
            else -> Failed(error)
        }

        /** The code of a `FirebaseAuthException`, or null for any other error. */
        fun firebaseErrorCode(error: Throwable): String? = (error as? FirebaseAuthException)?.errorCode

        /** Both are `FirebaseAuthUserCollisionException`s. */
        private val ACCOUNT_IN_USE_CODES = setOf(
            "ERROR_CREDENTIAL_ALREADY_IN_USE",
            "ERROR_EMAIL_ALREADY_IN_USE",
        )

        /** Closing Google's sheet, or Apple's Custom Tab. No Google account
         *  on the device (`NoCredentialException`) isn't a cancel, so it
         *  shows the failure message. */
        private fun isCancel(error: Throwable, code: String?): Boolean =
            error is GetCredentialCancellationException || code == "ERROR_WEB_CONTEXT_CANCELED"
    }
}

/**
 * Firebase Authentication, behind an interface so [SignIn] can be unit-tested
 * without a real backend. Failures throw Firebase's or Credential Manager's
 * own exceptions; [SignIn] maps them to [AuthException].
 *
 * Every sign-in is fresh: an old anonymous user is replaced, never linked to,
 * so nothing made anonymously carries over (D2).
 */
interface AuthProvider {
    /** Who's signed in now, and each change to it. */
    val authState: StateFlow<AuthState>

    /** Signs in with the ID token from Google's sheet. */
    suspend fun signInWithGoogle(idToken: String)

    /** Opens Apple's sign-in page in a Custom Tab from [launcher]'s
     *  Activity, then signs in. */
    suspend fun signInWithApple(launcher: SignInLauncher)

    /** Links Google, with the ID token from its sheet, to the signed-in user. */
    suspend fun linkGoogle(idToken: String)

    /** Opens Apple's sign-in page, then links Apple to the signed-in user. */
    suspend fun linkApple(launcher: SignInLauncher)

    /** Signs out of Firebase and clears Credential Manager's state, so the
     *  next sign-in offers every Google account again. */
    suspend fun signOut()
}

/** The production [AuthProvider], backed by [FirebaseAuth]. */
class FirebaseAuthProvider(context: Context) : AuthProvider {

    private val auth = FirebaseAuth.getInstance()
    private val credentialManager = CredentialManager.create(context.applicationContext)

    /** Starts from the user Firebase restored at launch, which
     *  `currentUser` already reflects. */
    private val state = MutableStateFlow(auth.currentUser.toAuthState())
    override val authState: StateFlow<AuthState> = state.asStateFlow()

    init {
        // Fires on sign-in and sign-out, but not when a provider is linked,
        // since the user stays the same, so linking publishes that itself.
        // The provider lives as long as the app, so the listener is never
        // removed.
        auth.addAuthStateListener { state.value = it.currentUser.toAuthState() }
    }

    override suspend fun signInWithGoogle(idToken: String) {
        val result = auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
        publish(result)
    }

    override suspend fun signInWithApple(launcher: SignInLauncher) {
        publish(appleResult { auth.startActivityForSignInWithProvider(launcher.activity, appleProvider()) })
    }

    override suspend fun linkGoogle(idToken: String) {
        val result = signedInUser().linkWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
        publish(result)
    }

    override suspend fun linkApple(launcher: SignInLauncher) {
        val user = signedInUser()
        publish(appleResult { user.startActivityForLinkWithProvider(launcher.activity, appleProvider()) })
    }

    override suspend fun signOut() {
        auth.signOut()
        state.value = AuthState.SignedOut
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: ClearCredentialException) {
            // Firebase has already signed out, which is what matters.
            Log.e(TAG, "Error clearing credential state", e)
        }
    }

    /** Never links to an anonymous user (D2). */
    private fun signedInUser(): FirebaseUser =
        auth.currentUser?.takeUnless { it.isAnonymous } ?: throw AuthException.NotSignedIn()

    /**
     * Finishes an Apple flow that's still pending, or else starts one with
     * [start]. Android can kill the app while Apple's Custom Tab is open, and
     * Firebase then holds the result until it's asked for.
     */
    private suspend fun appleResult(start: () -> Task<AuthResult>): AuthResult =
        (auth.pendingAuthResult ?: start()).await()

    /** Publishes now rather than waiting for the state listener, so callers
     *  see the new user as soon as a sign-in or link returns. */
    private fun publish(result: AuthResult) {
        state.value = result.user.toAuthState()
    }

    private companion object {
        const val TAG = "FirebaseAuthProvider"

        /** As on the web, only the email: the account's name is never used. */
        fun appleProvider(): OAuthProvider =
            OAuthProvider.newBuilder(SignInProvider.APPLE.providerId)
                .setScopes(listOf("email"))
                .build()

        fun FirebaseUser?.toAuthState(): AuthState {
            if (this == null) return AuthState.SignedOut
            return AuthState.of(
                uid = uid,
                isAnonymous = isAnonymous,
                email = email,
                linked = providerData.map { AuthState.LinkedProvider(it.providerId, it.email) },
            )
        }
    }
}

/**
 * Sign-in with Apple and Google through Firebase Authentication (see Sign-in
 * in docs/requirements.md). Mirrors web/src/utils/auth.ts.
 *
 * Both flows show the provider's own UI from an Activity, so screens pass a
 * [SignInLauncher] made from theirs. Failures throw [AuthException], logged
 * unless they're a cancel.
 *
 * [errorCode] and [logError] stand in for Firebase and Logcat in unit tests,
 * which can't construct a `FirebaseAuthException` or call `Log`.
 */
class SignIn(
    private val authProvider: AuthProvider,
    private val errorCode: (Throwable) -> String? = AuthException::firebaseErrorCode,
    private val logError: (String, Throwable) -> Unit = { message, e -> Log.e(TAG, message, e) },
) {
    /** Who's signed in now, and each change to it. */
    val authState: StateFlow<AuthState> get() = authProvider.authState

    /** Shows [provider]'s sign-in UI, then signs in fresh. */
    suspend fun signIn(provider: SignInProvider, launcher: SignInLauncher) {
        try {
            when (provider) {
                SignInProvider.APPLE -> authProvider.signInWithApple(launcher)
                SignInProvider.GOOGLE -> authProvider.signInWithGoogle(launcher.googleIdToken())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw failure(AuthException.signingIn(provider, e, errorCode(e)), "signing in with ${provider.label}", e)
        }
    }

    /** Shows the sign-in UI of a provider not yet linked, then links it to
     *  the signed-in user, so they can sign in either way (D3). */
    suspend fun link(provider: SignInProvider, launcher: SignInLauncher) {
        try {
            // Never link to an anonymous user (D2).
            if (authState.value !is AuthState.SignedIn) throw AuthException.NotSignedIn()
            when (provider) {
                SignInProvider.APPLE -> authProvider.linkApple(launcher)
                SignInProvider.GOOGLE -> authProvider.linkGoogle(launcher.googleIdToken())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw failure(AuthException.linking(provider, e, errorCode(e)), "linking ${provider.label}", e)
        }
    }

    suspend fun signOut() = authProvider.signOut()

    /**
     * Security rules identify users by their uid, so every repository call
     * calls this first. It never signs in: it returns the signed-in user's
     * uid, or throws [AuthException.NotSignedIn].
     */
    fun ensureSignedIn(): String =
        (authState.value as? AuthState.SignedIn)?.uid ?: throw AuthException.NotSignedIn()

    private fun failure(authException: AuthException, action: String, e: Exception): AuthException {
        if (authException !is AuthException.Cancelled) logError("Error $action", e)
        return authException
    }

    private companion object {
        const val TAG = "SignIn"
    }
}
