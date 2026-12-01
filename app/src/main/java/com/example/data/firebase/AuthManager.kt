package com.example.data.firebase

import android.app.Activity
import android.content.Context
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
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object AuthManager {
    private const val TAG = "Auth"

    const val PRIMARY_ADMIN_NOTIFICATION_EMAIL = "yaravind67889@gmail.com"

    private val ADMIN_EMAILS = setOf(
        "redeemhubpaymentreferrnces@gmail.com",
        "redeemhub67889@gmail.com",
        PRIMARY_ADMIN_NOTIFICATION_EMAIL,
        "wow219084@gmail.com"
    )

    private val _currentUser = MutableStateFlow<FirebaseUser?>(null)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    @Volatile
    private var _listenerInitialized = false

    fun initListener(context: Context) {
        val appCtx = context.applicationContext ?: context
        if (!FirestoreClient.ensureFirebaseInitialized(appCtx)) {
            _currentUser.value = null
            return
        }

        // Pre-initialize memory-only Cloud Firestore before any reads/writes
        try {
            FirestoreClient.getDatabase(appCtx)
        } catch (e: Throwable) {
            Log.w(TAG, "Firestore pre-init warning: ${e.message}")
        }

        try {
            _currentUser.value = try {
                Firebase.auth.currentUser
            } catch (_: Throwable) {
                null
            }

            if (!_listenerInitialized) {
                _listenerInitialized = true
                Firebase.auth.addAuthStateListener { auth ->
                    _currentUser.value = auth.currentUser
                }
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to initialize FirebaseAuth listener: ${e.message}", e)
            _currentUser.value = null
        }
    }

    fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser)
        }
        try {
            Firebase.auth.addAuthStateListener(listener)
        } catch (e: Throwable) {
            Log.w(TAG, "authStateFlow listener registration warning: ${e.message}")
            trySend(null)
        }
        awaitClose {
            try {
                Firebase.auth.removeAuthStateListener(listener)
            } catch (_: Throwable) {}
        }
    }

    fun isAdminEmail(email: String?): Boolean {
        if (email.isNullOrBlank()) return false
        return ADMIN_EMAILS.contains(email.trim().lowercase())
    }

    fun isPrimaryAlertAdminEmail(email: String?): Boolean {
        if (email.isNullOrBlank()) return false
        return email.trim().equals(PRIMARY_ADMIN_NOTIFICATION_EMAIL, ignoreCase = true)
    }

    /**
     * Silent Auto-Sign-In on startup using GetGoogleIdOption (one credential option per request).
     * Allows multiple accounts without any device-binding restriction.
     */
    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: (FirebaseUser) -> Unit,
        onUnauthenticated: () -> Unit,
        scope: CoroutineScope
    ) {
        if (!FirestoreClient.ensureFirebaseInitialized(context)) {
            onUnauthenticated()
            return
        }

        val existing = try {
            Firebase.auth.currentUser
        } catch (_: Throwable) {
            null
        }
        if (existing != null) {
            _currentUser.value = existing
            onAuthSuccess(existing)
            return
        }

        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Throwable) {
            onUnauthenticated()
            return
        }

        val googleIdOption = try {
            GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build()
        } catch (_: Throwable) {
            onUnauthenticated()
            return
        }

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        scope.launch {
            try {
                val result = credentialManager.getCredential(context, request)
                val cred = result.credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val authResult = Firebase.auth
                        .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                        .await()
                    val user = authResult.user
                    if (user != null) {
                        _currentUser.value = user
                        withContext(Dispatchers.Main) { onAuthSuccess(user) }
                    } else {
                        withContext(Dispatchers.Main) { onUnauthenticated() }
                    }
                } else {
                    withContext(Dispatchers.Main) { onUnauthenticated() }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                withContext(Dispatchers.Main) { onUnauthenticated() }
            }
        }
    }

    /**
     * Interactive Google Sign-In using GetSignInWithGoogleOption (one credential option per request).
     * Allows switching or signing in with any Google account on any device.
     */
    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: (FirebaseUser) -> Unit,
        onAuthError: (String) -> Unit,
        scope: CoroutineScope,
        onAuthCancelled: () -> Unit = {}
    ) {
        if (!FirestoreClient.ensureFirebaseInitialized(context)) {
            onAuthError("Firebase services are unavailable right now. Please try again.")
            return
        }

        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Throwable) {
            onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
            return
        }

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        scope.launch {
            try {
                val activityContext = context as? Activity ?: context
                val result = credentialManager.getCredential(activityContext, request)
                val cred = result.credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val authResult = Firebase.auth
                        .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                        .await()
                    val user = authResult.user
                    if (user != null) {
                        _currentUser.value = user
                        withContext(Dispatchers.Main) { onAuthSuccess(user) }
                    } else {
                        withContext(Dispatchers.Main) { onAuthError("Google Sign-In returned no user record") }
                    }
                } else {
                    withContext(Dispatchers.Main) { onAuthError("Unexpected credential type") }
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                withContext(Dispatchers.Main) { onAuthCancelled() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Log.e(TAG, "Google Sign-In failed", e)
                withContext(Dispatchers.Main) {
                    onAuthError(e.localizedMessage ?: "Sign in failed")
                }
            }
        }
    }

    /**
     * Sign out cleanly using NonCancellable so UI unmount never skips clearing Credential Manager state.
     */
    fun signOut(
        credentialManager: CredentialManager?,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager?.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Throwable) {
                    Log.w(TAG, "Failed to clear credential state: ${e.message}")
                } finally {
                    try {
                        Firebase.auth.signOut()
                    } catch (_: Throwable) {}
                    _currentUser.value = null
                    withContext(Dispatchers.Main) {
                        onSignOutComplete()
                    }
                }
            }
        }
    }
}
