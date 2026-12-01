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
import com.example.data.model.NotificationEntity
import org.json.JSONArray

object UserNotificationNotifier {
    const val CHANNEL_ID = "redeemhub_user_notifications"
    private const val CHANNEL_NAME = "RedeemHub Updates & Deliveries"
    private const val CHANNEL_DESC = "Notifications for approved orders, approved tasks, and admin announcements."
    const val EXTRA_OPEN_VAULT = "open_vault_screen"
    const val EXTRA_OPEN_ARENA_TASKS = "open_arena_tasks"
    const val NOTIFICATION_TTL_MS = 60L * 60L * 1000L

    private const val PREFS_NAME = "redeemhub_notif_dedup"
    private const val PREF_KEY_USER_KEYS = "user_notif_dedup_keys"
    private const val MAX_PERSISTED_KEYS = 500

    private val lock = Any()
    private var loadedFromPrefs = false
    private val notifiedKeys = LinkedHashSet<String>()

    private fun ensureLoaded(context: Context) {
        if (loadedFromPrefs) return
        try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(PREF_KEY_USER_KEYS, null)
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
                .putString(PREF_KEY_USER_KEYS, arr.toString())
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

    fun isNotificationExpired(timestamp: Long, nowMs: Long = System.currentTimeMillis()): Boolean {
        return timestamp > 0L && (nowMs - timestamp) >= NOTIFICATION_TTL_MS
    }

    /**
     * Push notifications go to users ONLY when required:
     * - Pending gift card purchase or wallet top-up is approved by admin
     * - Submitted task proof is approved by admin
     * - Admin sends a promo/campaign announcement
     */
    fun shouldDispatchToUser(notification: NotificationEntity): Boolean {
        val title = notification.title.lowercase()
        val type = notification.type.uppercase()
        if (title.contains("rejected") || title.contains("cancelled") || title.contains("expired") || title.contains("failed")) {
            return false
        }
        val isOrderApproved = (type == "ORDER" || title.contains("order") || title.contains("top-up")) &&
            (title.contains("approved") || title.contains("delivered"))
        val isTaskApproved = (type == "TASK" || title.contains("task")) &&
            title.contains("approved")
        val isCampaignOrAdmin = type == "PROMO" || type == "CAMPAIGN" ||
            title.contains("campaign") || title.contains("announcement")
        return isOrderApproved || isTaskApproved || isCampaignOrAdmin
    }

    fun dispatchUserNotification(
        context: Context,
        notification: NotificationEntity
    ): Boolean {
        if (isNotificationExpired(notification.timestamp)) return false
        if (!shouldDispatchToUser(notification)) return false
        if (!isPermissionGranted(context)) return false
        val dedupKey = "user_notif_${notification.id}"
        if (hasAlreadyNotified(context, dedupKey)) return false

        ensureNotificationChannel(context)

        val lowerTitle = notification.title.lowercase()
        val isTaskApproved = (notification.type.uppercase() == "TASK" || lowerTitle.contains("task")) &&
            lowerTitle.contains("approved")
        val isVaultOrder = !isTaskApproved &&
            (notification.type.uppercase() == "ORDER" || lowerTitle.contains("order approved") || lowerTitle.contains("delivered"))

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            when {
                isTaskApproved -> putExtra(EXTRA_OPEN_ARENA_TASKS, true)
                isVaultOrder -> putExtra(EXTRA_OPEN_VAULT, true)
            }
        }
        val notificationId = dedupKey.hashCode().let { if (it == 0) 2001 else it }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_app_logo)
            .setContentTitle(notification.title)
            .setContentText(notification.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notification.message))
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
