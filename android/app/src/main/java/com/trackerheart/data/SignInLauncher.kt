package com.trackerheart.data

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.trackerheart.R

/**
 * The parts of signing in that need an Activity: Credential Manager's Google
 * sheet and Apple's Custom Tab. A screen makes an [ActivitySignInLauncher]
 * from its Activity and passes it to [SignIn]; tests fake it.
 */
interface SignInLauncher {
    /** The Activity Apple's Custom Tab opens from. */
    val activity: Activity

    /** Shows Google's sign-in sheet and returns the ID token for Firebase.
     *  Closing the sheet throws `GetCredentialCancellationException`. */
    suspend fun googleIdToken(): String
}

class ActivitySignInLauncher(override val activity: Activity) : SignInLauncher {

    override suspend fun googleIdToken(): String {
        // The "Sign in with Google" button's flow, which offers every Google
        // account on the device and lets the user add one. The server client
        // ID is Firebase's web client, from google-services.json.
        val option = GetSignInWithGoogleOption.Builder(
            serverClientId = activity.getString(R.string.default_web_client_id),
        ).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = try {
            CredentialManager.create(activity).getCredential(activity, request).credential
        } catch (e: NoCredentialException) {
            // No Google account on the device. Unlike closing the sheet,
            // this isn't a cancel, so it shows the failure message.
            throw AuthException.Failed(e)
        }
        check(
            credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL,
        ) { "Unexpected credential type: ${credential.type}" }
        return GoogleIdTokenCredential.createFrom(credential.data).idToken
    }
}
