package com.nexus.music.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.nexus.music.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

data class SignedInAccount(
    val email: String?,
    val displayName: String?,
)

/**
 * Google sign-in through Credential Manager (the current API; GoogleSignInClient is deprecated).
 *
 * The ID token it returns is sent to your backend, which verifies it and issues a session
 * token. The app never trusts the Google token on its own.
 */
@Singleton
class GoogleAuthManager @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val syncRepository: SyncRepository,
) {
    private val credentialManager by lazy { CredentialManager.create(appContext) }

    val isConfigured: Boolean get() = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()

    /** [activityContext] must be the Activity, not the application, or the sheet cannot show. */
    suspend fun signIn(activityContext: Context): Result<SignedInAccount> {
        if (!isConfigured) {
            return Result.failure(
                IllegalStateException(
                    "No Google web client ID. Set nexus.googleWebClientId in gradle.properties.",
                ),
            )
        }

        val option = GetGoogleIdOption.Builder()
            .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()

        val credential = try {
            credentialManager.getCredential(activityContext, request).credential
        } catch (e: GetCredentialException) {
            return Result.failure(e)
        }

        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return Result.failure(IllegalStateException("Unexpected credential type"))
        }

        val googleCredential = runCatching { GoogleIdTokenCredential.createFrom(credential.data) }
            .getOrElse { return Result.failure(it) }

        return syncRepository.exchangeGoogleToken(
            idToken = googleCredential.idToken,
            email = googleCredential.id,
            displayName = googleCredential.displayName,
        )
    }

    suspend fun signOut() = syncRepository.signOut()
}
