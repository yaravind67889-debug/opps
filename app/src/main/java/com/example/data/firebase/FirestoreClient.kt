package com.example.data.firebase

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings

/**
 * Single centralized entry point for Firebase initialization and Cloud Firestore access.
 * Enforces MemoryCacheSettings (100% cloud-backed, zero local disk cache) before any
 * Firestore operations occur anywhere in the app.
 */
object FirestoreClient {
    private const val TAG = "FirestoreClient"

    @Volatile
    private var configuredDb: FirebaseFirestore? = null

    fun ensureFirebaseInitialized(context: Context): Boolean {
        return try {
            val appCtx = context.applicationContext ?: context
            if (FirebaseApp.getApps(appCtx).isEmpty()) {
                FirebaseApp.initializeApp(appCtx) != null
            } else {
                true
            }
        } catch (e: Throwable) {
            Log.e(TAG, "FirebaseApp initialization failed: ${e.message}", e)
            false
        }
    }

    fun getDatabase(context: Context): FirebaseFirestore {
        configuredDb?.let { return it }
        synchronized(this) {
            configuredDb?.let { return it }
            val appCtx = context.applicationContext ?: context
            ensureFirebaseInitialized(appCtx)
            val dbId = try {
                appCtx.getString(R.string.firestore_database_id)
            } catch (_: Throwable) {
                "ai-studio-android-redeemhu-8b0a6308-382d-4d45-9584-24f9421c5e3c"
            }
            val instance = FirebaseFirestore.getInstance(dbId)
            try {
                instance.firestoreSettings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                    .build()
            } catch (e: Throwable) {
                Log.w(TAG, "Firestore memory cache settings skipped: ${e.message}")
            }
            configuredDb = instance
            return instance
        }
    }

    fun safeCurrentUser(): FirebaseUser? {
        return try {
            Firebase.auth.currentUser
        } catch (_: Throwable) {
            null
        }
    }

    fun safeCurrentUserEmail(): String? = safeCurrentUser()?.email

    fun safeCurrentUserUid(): String? = safeCurrentUser()?.uid
}
