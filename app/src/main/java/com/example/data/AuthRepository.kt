package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "Auth"

/** Unwraps Compose ContextThemeWrapper / AlertDialog contexts safely to host Activity. */
tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

sealed interface AuthResult {
    data class Success(val user: FirebaseUser) : AuthResult
    data object Cancelled : AuthResult
    data class Error(val message: String) : AuthResult
}

object AuthHelper {
    /** Silent auto sign-in using GetGoogleIdOption (one option per GetCredentialRequest). */
    suspend fun attemptSilentSignIn(context: Context): FirebaseUser? {
        Firebase.auth.currentUser?.let { return it }
        val activity = context.findActivity() ?: return null
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return null
        }
        return try {
            val credentialManager = CredentialManager.create(context)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .await().user
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /** Interactive Google Sign-In using GetSignInWithGoogleOption exclusively (one option per request). */
    suspend fun signInWithGoogle(context: Context): AuthResult {
        val activity = context.findActivity()
            ?: return AuthResult.Error("Unable to launch Google Sign-In without an Activity context.")
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return AuthResult.Error("Google Sign-In configuration missing (default_web_client_id).")
        }
        return try {
            val credentialManager = CredentialManager.create(context)
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val user = Firebase.auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .await().user
                if (user != null) AuthResult.Success(user)
                else AuthResult.Error("Authentication returned no user profile.")
            } else {
                AuthResult.Error("Unexpected credential type received.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
            AuthResult.Cancelled
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            AuthResult.Error(e.localizedMessage ?: "Google Sign-In failed. Please try again.")
        }
    }

    /** Safe sign-out wrapping credential clearance and Firebase sign-out in NonCancellable. */
    suspend fun signOut(context: Context, onComplete: () -> Unit = {}) {
        withContext(NonCancellable) {
            try {
                CredentialManager.create(context)
                    .clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onComplete()
            }
        }
    }

    /**
     * Re-authenticates the signed-in Google user via Credential Manager (required when Firebase
     * throws FirebaseAuthRecentLoginRequiredException during account deletion).
     */
    suspend fun reauthenticateWithGoogle(context: Context): AuthResult {
        val user = Firebase.auth.currentUser
            ?: return AuthResult.Error("No authenticated user found.")
        val activity = context.findActivity()
            ?: return AuthResult.Error("Unable to re-authenticate without an Activity context.")
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return AuthResult.Error("Google Sign-In configuration missing.")
        }
        return try {
            val credentialManager = CredentialManager.create(context)
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                user.reauthenticate(GoogleAuthProvider.getCredential(token, null)).await()
                AuthResult.Success(user)
            } else {
                AuthResult.Error("Unexpected credential type during re-authentication.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Re-authentication cancelled: ${e.message}", e)
            AuthResult.Cancelled
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Re-authentication failed", e)
            AuthResult.Error(e.localizedMessage ?: "Re-authentication failed.")
        }
    }

    /** Deletes the Firebase Auth account, distinguishing recent-login requirement clearly. */
    suspend fun deleteCurrentAuthUser(): DeleteAuthOutcome {
        val user = Firebase.auth.currentUser ?: return DeleteAuthOutcome.Error("Not signed in.")
        return try {
            user.delete().await()
            DeleteAuthOutcome.Deleted
        } catch (_: FirebaseAuthRecentLoginRequiredException) {
            DeleteAuthOutcome.RequiresReauth
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Account deletion failed", e)
            DeleteAuthOutcome.Error(e.localizedMessage ?: "Account deletion failed.")
        }
    }
}

sealed interface DeleteAuthOutcome {
    data object Deleted : DeleteAuthOutcome
    data object RequiresReauth : DeleteAuthOutcome
    data class Error(val message: String) : DeleteAuthOutcome
}
