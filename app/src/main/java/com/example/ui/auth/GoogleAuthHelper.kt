package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun isConfigErrorCancellation(message: String?): Boolean {
    if (message.isNullOrBlank()) return false
    val lower = message.lowercase()
    return lower.contains("28444") ||
        lower.contains("developer") ||
        lower.contains("whitelist") ||
        lower.contains("reauth") ||
        lower.contains("sha") ||
        lower.contains("signature") ||
        lower.contains("config") ||
        lower.contains("16:") ||
        lower.contains("10:")
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    val credentialContext: Context = context.findActivity() ?: context
    scope.launch {
        try {
            val cred = credentialManager.getCredential(credentialContext, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val result = Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                if (result.user != null || Firebase.auth.currentUser != null) {
                    onAuthSuccess()
                } else {
                    onUnauthenticated()
                }
            } else {
                onUnauthenticated()
            }
        } catch (_: NoCredentialException) {
            onUnauthenticated()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Auto sign-in skipped: ${e.message}")
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val activity = context.findActivity()
                ?: throw IllegalStateException("Activity context required for Google Sign-In")
            var cred: androidx.credentials.Credential? = null
            var lastCancellationEx: GetCredentialCancellationException? = null

            try {
                cred = credentialManager.getCredential(activity, request).credential
            } catch (e: GetCredentialCancellationException) {
                lastCancellationEx = e
                Log.w("Auth", "GetSignInWithGoogleOption cancelled/failed: ${e.message}")
                if (e.message?.contains("16") == true || e.message?.contains("reauth", ignoreCase = true) == true) {
                    try {
                        val fallbackOption = GetGoogleIdOption.Builder()
                            .setFilterByAuthorizedAccounts(false)
                            .setServerClientId(clientId)
                            .setAutoSelectEnabled(false)
                            .build()
                        val fallbackRequest = GetCredentialRequest.Builder()
                            .addCredentialOption(fallbackOption)
                            .build()
                        cred = credentialManager.getCredential(activity, fallbackRequest).credential
                        lastCancellationEx = null
                    } catch (e2: GetCredentialCancellationException) {
                        lastCancellationEx = e2
                        Log.w("Auth", "Fallback GetGoogleIdOption cancelled: ${e2.message}")
                    }
                }
            }

            if (lastCancellationEx != null) {
                val msg = lastCancellationEx.message
                if (isConfigErrorCancellation(msg)) {
                    onAuthError(
                        "Google Sign-In configuration error ($msg). Please rebuild the APK with the repository debug.keystore."
                    )
                } else {
                    onAuthCancelled()
                }
                return@launch
            }

            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val result = Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                if (result.user != null || Firebase.auth.currentUser != null) {
                    onAuthSuccess()
                } else {
                    onAuthError("Sign-in completed but no Firebase user session was created.")
                }
            } else {
                onAuthError("Unexpected credential type returned.")
            }
        } catch (e: NoCredentialException) {
            Log.w("Auth", "No Google credentials available on device", e)
            onAuthError("No Google account found on this device. Please add a Google account in device Settings and try again.")
        } catch (e: GetCredentialException) {
            Log.e("Auth", "Google Sign-In credential error", e)
            onAuthError(e.errorMessage?.toString() ?: e.localizedMessage ?: "Google Sign-In failed")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed")
        }
    }
}

fun pickTargetGoogleAccountAndSignIn(
    context: Context,
    credentialManager: CredentialManager,
    currentUid: String,
    currentEmail: String?,
    scope: CoroutineScope,
    onSwitchedToTarget: (com.google.firebase.auth.FirebaseUser) -> Unit,
    onSameAccountSelected: () -> Unit,
    onCancelled: () -> Unit,
    onError: (String) -> Unit,
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    scope.launch {
        try {
            val activity = context.findActivity()
                ?: throw IllegalStateException("Activity context required for Google account picker")

            // Clear only the Credential Manager sticky hint so all Google accounts can be chosen cleanly.
            runCatching {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            }

            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()

            var cred: androidx.credentials.Credential? = null
            var lastCancellationEx: GetCredentialCancellationException? = null

            try {
                cred = credentialManager.getCredential(activity, request).credential
            } catch (e: GetCredentialCancellationException) {
                lastCancellationEx = e
                Log.w("Auth", "Target account GetSignInWithGoogleOption cancelled/failed: ${e.message}")
                if (e.message?.contains("16") == true || e.message?.contains("reauth", ignoreCase = true) == true) {
                    try {
                        val fallbackOption = GetGoogleIdOption.Builder()
                            .setFilterByAuthorizedAccounts(false)
                            .setServerClientId(clientId)
                            .setAutoSelectEnabled(false)
                            .build()
                        val fallbackRequest = GetCredentialRequest.Builder()
                            .addCredentialOption(fallbackOption)
                            .build()
                        cred = credentialManager.getCredential(activity, fallbackRequest).credential
                        lastCancellationEx = null
                    } catch (e2: GetCredentialCancellationException) {
                        lastCancellationEx = e2
                        Log.w("Auth", "Target account fallback GetGoogleIdOption cancelled: ${e2.message}")
                    }
                }
            }

            if (lastCancellationEx != null) {
                val msg = lastCancellationEx.message
                if (isConfigErrorCancellation(msg)) {
                    onError(
                        "Google Sign-In configuration error ($msg). Please rebuild the APK with the repository debug.keystore."
                    )
                } else {
                    onCancelled()
                }
                return@launch
            }

            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                if (!currentEmail.isNullOrBlank() && googleCred.id.equals(currentEmail, ignoreCase = true)) {
                    onSameAccountSelected()
                    return@launch
                }
                val result = Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(googleCred.idToken, null)
                ).await()
                val switchedUser = result.user ?: Firebase.auth.currentUser
                when {
                    switchedUser == null -> onError("Target account sign-in failed to create session.")
                    switchedUser.uid == currentUid -> onSameAccountSelected()
                    else -> onSwitchedToTarget(switchedUser)
                }
            } else {
                onError("Unexpected credential type returned.")
            }
        } catch (e: NoCredentialException) {
            Log.w("Auth", "No Google credentials available for migration", e)
            onError("No other Google account found on this device. Add another Google account in Settings first.")
        } catch (e: GetCredentialException) {
            Log.e("Auth", "Target account credential error", e)
            onError(e.errorMessage?.toString() ?: e.localizedMessage ?: "Account selection failed")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Target account switch failed", e)
            onError(e.localizedMessage ?: "Account migration sign-in failed")
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
