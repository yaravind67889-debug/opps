package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.firebase.AuthManager
import com.example.data.firebase.FirestoreClient
import com.example.data.model.AdminAlertEntity
import org.json.JSONArray

object AdminAlertNotifier {
    const val CHANNEL_ID = "redeemhub_admin_alerts"
    private const val CHANNEL_NAME = "Admin Attention Alerts"
    private const val CHANNEL_DESC = "Urgent approvals, UPI daily limits, and stock alerts for primary admin."
    const val EXTRA_ADMIN_TAB = "open_admin_tab"
    const val NOTIFICATION_TTL_MS = 60L * 60L * 1000L

    private const val PREFS_NAME = "redeemhub_notif_dedup"
    private const val PREF_KEY_ADMIN_KEYS = "admin_alert_dedup_keys"
    private const val MAX_PERSISTED_KEYS = 500

    private val lock = Any()
    private var loadedFromPrefs = false
    private val notifiedKeys = LinkedHashSet<String>()

    private fun getActiveEmailSafely(context: Context): String? {
        FirestoreClient.ensureFirebaseInitialized(context)
        return FirestoreClient.safeCurrentUserEmail()
    }

    private fun ensureLoaded(context: Context) {
        if (loadedFromPrefs) return
        try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(PREF_KEY_ADMIN_KEYS, null)
            if (!raw.isNullOrBlank()) {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val key = arr.optString(i)
                    if (key.isNotBlank()) notifiedKeys.add(key)
                }
            }
        } catch (_: Exception) {
        } finally {
            loadedFromPrefs = true
        }
    }

    private fun persistKeys(context: Context) {
        try {
            val arr = JSONArray()
            notifiedKeys.forEach { arr.put(it) }
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(PREF_KEY_ADMIN_KEYS, arr.toString())
                .apply()
        } catch (_: Exception) {}
    }

    fun isPermissionGranted(context: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                NotificationManagerCompat.from(context).areNotificationsEnabled()
            }
        } catch (_: Exception) {
            false
        }
    }

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        CHANNEL_NAME,
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = CHANNEL_DESC
                        enableVibration(true)
                        enableLights(true)
                    }
                    manager.createNotificationChannel(channel)
                }
            } catch (_: Exception) {}
        }
    }

    fun hasAlreadyNotified(context: Context, dedupKey: String): Boolean {
        synchronized(lock) {
            ensureLoaded(context)
            return notifiedKeys.contains(dedupKey)
        }
    }

    private fun markAsNotified(context: Context, dedupKey: String) {
        synchronized(lock) {
            ensureLoaded(context)
            if (notifiedKeys.contains(dedupKey)) return
            while (notifiedKeys.size >= MAX_PERSISTED_KEYS) {
                val iterator = notifiedKeys.iterator()
                if (iterator.hasNext()) {
                    iterator.next()
                    iterator.remove()
                } else break
            }
            notifiedKeys.add(dedupKey)
            persistKeys(context)
        }
    }

    fun isAlertExpired(createdAt: Long, nowMs: Long = System.currentTimeMillis()): Boolean {
        return createdAt > 0L && (nowMs - createdAt) >= NOTIFICATION_TTL_MS
    }

    fun notifyAlertIfPrimaryAdmin(
        context: Context,
        alert: AdminAlertEntity
    ): Boolean {
        val activeEmail = getActiveEmailSafely(context)
        if (!AuthManager.isPrimaryAlertAdminEmail(activeEmail)) return false
        if (isAlertExpired(alert.createdAt)) return false
        return dispatchNotification(
            context = context,
            dedupKey = "alert_${alert.id}",
            title = alert.title,
            message = alert.message,
            targetTab = alert.targetTab
        )
    }

    fun dispatchNotification(
        context: Context,
        dedupKey: String,
        title: String,
        message: String,
        targetTab: String = "APPROVALS"
    ): Boolean {
        val activeEmail = getActiveEmailSafely(context)
        if (!AuthManager.isPrimaryAlertAdminEmail(activeEmail)) return false
        if (!isPermissionGranted(context)) return false
        if (hasAlreadyNotified(context, dedupKey)) return false

        ensureNotificationChannel(context)

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ADMIN_TAB, targetTab)
        }
        val notificationId = dedupKey.hashCode().let { if (it == 0) 1001 else it }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_app_logo)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(pendingIntent)

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            markAsNotified(context, dedupKey)
            true
        } catch (_: Exception) {
            false
        }
    }
}
