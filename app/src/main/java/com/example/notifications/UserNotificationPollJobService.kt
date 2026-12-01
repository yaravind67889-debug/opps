package com.example.notifications

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import com.example.data.firebase.FirestoreClient
import com.example.data.model.NotificationEntity
import com.example.data.repository.toNotification
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class UserNotificationPollJobService : JobService() {

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.w("UserNotifPollJob", "Suppressed poll error: ${throwable.message}")
    }
    private val jobScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)

    override fun onStartJob(params: JobParameters?): Boolean {
        FirestoreClient.ensureFirebaseInitialized(applicationContext)
        val uid = FirestoreClient.safeCurrentUserUid()
        if (uid.isNullOrBlank()) {
            cancelSchedule(applicationContext)
            return false
        }

        jobScope.launch {
            try {
                val db = FirestoreClient.getDatabase(applicationContext)
                val now = System.currentTimeMillis()
                val snap = db.collection("notifications")
                    .whereEqualTo("userId", uid)
                    .get()
                    .await()

                val activeUnread = mutableListOf<NotificationEntity>()
                for (doc in snap.documents) {
                    val notif = doc.toNotification() ?: continue
                    if (UserNotificationNotifier.isNotificationExpired(notif.timestamp, now)) {
                        runCatching { doc.reference.delete().await() }
                    } else if (!notif.isRead) {
                        activeUnread.add(notif)
                    }
                }

                activeUnread
                    .sortedBy { it.timestamp }
                    .forEach { notif ->
                        if (UserNotificationNotifier.shouldDispatchToUser(notif)) {
                            UserNotificationNotifier.dispatchUserNotification(applicationContext, notif)
                        }
                    }
            } catch (e: Exception) {
                Log.w("UserNotifPollJob", "Background user notifications check skipped: ${e.message}")
            } finally {
                try {
                    jobFinished(params, false)
                } catch (_: Exception) {}
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        jobScope.cancel()
        return false
    }

    override fun onDestroy() {
        jobScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val JOB_ID = 9402
        private const val POLL_INTERVAL_MS = 15L * 60L * 1000L

        fun scheduleForUser(context: Context, uid: String?) {
            if (uid.isNullOrBlank()) {
                cancelSchedule(context)
                return
            }
            try {
                val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
                if (scheduler.getPendingJob(JOB_ID) != null) return

                val component = ComponentName(context, UserNotificationPollJobService::class.java)
                val jobInfo = JobInfo.Builder(JOB_ID, component)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(POLL_INTERVAL_MS)
                    .setPersisted(false)
                    .build()
                scheduler.schedule(jobInfo)
            } catch (e: Exception) {
                Log.w("UserNotifPollJob", "Could not schedule background user notification job: ${e.message}")
            }
        }

        fun cancelSchedule(context: Context) {
            try {
                val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
                scheduler.cancel(JOB_ID)
            } catch (e: Exception) {
                Log.w("UserNotifPollJob", "Could not cancel background user notification job: ${e.message}")
            }
        }
    }
}
