package com.example.notifications

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import com.example.data.firebase.AuthManager
import com.example.data.firebase.FirestoreClient
import com.example.data.repository.toAdminAlert
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class AdminAlertPollJobService : JobService() {

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.w("AdminAlertPollJob", "Suppressed poll error: ${throwable.message}")
    }
    private val jobScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)

    override fun onStartJob(params: JobParameters?): Boolean {
        FirestoreClient.ensureFirebaseInitialized(applicationContext)
        val currentEmail = FirestoreClient.safeCurrentUserEmail()
        if (!AuthManager.isPrimaryAlertAdminEmail(currentEmail)) {
            cancelSchedule(applicationContext)
            return false
        }

        jobScope.launch {
            try {
                val db = FirestoreClient.getDatabase(applicationContext)
                val now = System.currentTimeMillis()
                val snap = db.collection("admin_alerts")
                    .get()
                    .await()

                val activeUnreadAlerts = mutableListOf<com.example.data.model.AdminAlertEntity>()
                for (doc in snap.documents) {
                    val alert = doc.toAdminAlert() ?: continue
                    if (AdminAlertNotifier.isAlertExpired(alert.createdAt, now)) {
                        runCatching { doc.reference.delete().await() }
                    } else if (!alert.isRead) {
                        activeUnreadAlerts.add(alert)
                    }
                }

                activeUnreadAlerts
                    .sortedBy { it.createdAt }
                    .forEach { alert ->
                        AdminAlertNotifier.notifyAlertIfPrimaryAdmin(applicationContext, alert)
                    }
            } catch (e: Exception) {
                Log.w("AdminAlertPollJob", "Background alert check skipped: ${e.message}")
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
        private const val JOB_ID = 9401
        private const val POLL_INTERVAL_MS = 15L * 60L * 1000L

        fun scheduleIfPrimaryAdmin(context: Context, userEmail: String?) {
            if (!AuthManager.isPrimaryAlertAdminEmail(userEmail)) {
                cancelSchedule(context)
                return
            }
            try {
                val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
                if (scheduler.getPendingJob(JOB_ID) != null) return

                val component = ComponentName(context, AdminAlertPollJobService::class.java)
                val jobInfo = JobInfo.Builder(JOB_ID, component)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(POLL_INTERVAL_MS)
                    .setPersisted(false)
                    .build()
                scheduler.schedule(jobInfo)
            } catch (e: Exception) {
                Log.w("AdminAlertPollJob", "Could not schedule background alert job: ${e.message}")
            }
        }

        fun cancelSchedule(context: Context) {
            try {
                val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
                scheduler.cancel(JOB_ID)
            } catch (e: Exception) {
                Log.w("AdminAlertPollJob", "Could not cancel background alert job: ${e.message}")
            }
        }
    }
}
