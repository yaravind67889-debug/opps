package com.example

import android.app.Application
import android.os.Build
import android.os.Looper
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.request.CachePolicy
import com.example.data.firebase.FirestoreClient

/**
 * Application bootstrapper that:
 * 1. Pre-configures Firebase + memory-only Firestore (zero local disk cache).
 * 2. Purges any legacy local SQLite/SharedPreferences files from prior versions.
 * 3. Configures Coil with disk cache disabled (100% network-backed images).
 * 4. Installs a global anti-crash handler for uncaught background exceptions.
 */
class RedeemHubApplication : Application(), ImageLoaderFactory {

    companion object {
        private const val TAG = "RedeemHubApp"
    }

    override fun onCreate() {
        installGlobalAntiCrashHandler()
        super.onCreate()
        purgeLegacyLocalStorage()
        try {
            FirestoreClient.getDatabase(this)
        } catch (t: Throwable) {
            Log.w(TAG, "Deferred Firestore init error suppressed safely: ${t.message}")
        }
    }

    private fun installGlobalAntiCrashHandler() {
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val mainLooperThread = try {
                Looper.getMainLooper().thread
            } catch (_: Throwable) {
                null
            }
            if (thread !== mainLooperThread) {
                Log.e(TAG, "Suppressed uncaught background exception on thread ${thread.name}", throwable)
                return@setDefaultUncaughtExceptionHandler
            }
            Log.e(TAG, "Uncaught exception on main thread", throwable)
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    private fun purgeLegacyLocalStorage() {
        try {
            deleteDatabase("redeem_hub_db")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                deleteSharedPreferences("redeemhub_admin_push_prefs")
            }
        } catch (_: Throwable) {
            // Safe no-op in test or restricted environments
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.DISABLED)
            .diskCache(null)
            .networkCachePolicy(CachePolicy.ENABLED)
            .crossfade(true)
            .build()
    }
}
