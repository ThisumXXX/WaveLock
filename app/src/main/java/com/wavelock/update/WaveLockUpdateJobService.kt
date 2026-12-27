package com.wavelock.update

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.wavelock.service.WaveLockPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Battery-friendly periodic background JobService (persisted across phone reboots)
 * running at Android's fastest allowed periodic interval (15 minutes) to check
 * GitHub Releases (`Noname24-bot/WaveLock`) and fire an instant heads-up Android
 * notification the moment a newer WaveLock release goes live.
 */
class WaveLockUpdateJobService : JobService() {

    companion object {
        const val JOB_ID = 8201
        private const val CHECK_INTERVAL_MS = 15L * 60L * 1000L // 15 minutes (Android min periodic)
        private const val FLEX_INTERVAL_MS = 5L * 60L * 1000L // 5 minutes flex

        fun schedulePeriodic(context: Context, forceReschedule: Boolean = false) {
            val appCtx = context.applicationContext
            val scheduler = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
                ?: return
            val existing = scheduler.getPendingJob(JOB_ID)
            if (existing != null && !forceReschedule && existing.intervalMillis == CHECK_INTERVAL_MS) {
                return
            }

            val component = ComponentName(appCtx, WaveLockUpdateJobService::class.java)
            val jobInfo = JobInfo.Builder(JOB_ID, component)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(CHECK_INTERVAL_MS, FLEX_INTERVAL_MS)
                .setPersisted(true)
                .build()

            runCatching { scheduler.schedule(jobInfo) }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var runningJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        runningJob?.cancel()
        runningJob = scope.launch {
            runCatching {
                val update = WaveLockUpdateChecker.checkForUpdate()
                if (update != null) {
                    val lastTag = WaveLockPrefs.getLastNotifiedUpdateTag(applicationContext)
                    if (lastTag != update.tagName) {
                        WaveLockPrefs.setLastNotifiedUpdateTag(applicationContext, update.tagName)
                        WaveLockUpdateNotifier.notifyUpdateAvailable(applicationContext, update)
                    }
                }
            }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        runningJob?.cancel()
        return true
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
