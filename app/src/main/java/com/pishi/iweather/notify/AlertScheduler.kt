package com.pishi.iweather.notify

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.pishi.iweather.util.AppSettings
import java.util.concurrent.TimeUnit

/** Keeps the periodic alert-check work and the daily morning-brief work in sync with the user's settings. */
object AlertScheduler {
    private const val WORK_NAME = "iweather_alert_checks"
    private const val BRIEF_WORK = "iweather_morning_brief"
    private const val EVENING_WORK = "iweather_evening_brief"

    /** Both workers fetch weather: defer to connectivity instead of waking up to fail (AUD-005). */
    private val networkConstraints: Constraints
        get() = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun reschedule(context: Context, settings: AppSettings) {
        val wm = WorkManager.getInstance(context)

        if (!settings.notifEnabled) {
            wm.cancelUniqueWork(WORK_NAME)
        } else {
            val request = PeriodicWorkRequestBuilder<AlertCheckWorker>(
                settings.notifIntervalH.toLong().coerceAtLeast(1), TimeUnit.HOURS,
            )
                .setConstraints(networkConstraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
                .build()
            wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }

        scheduleDaily(context, wm, BRIEF_WORK, settings.briefEnabled, settings.briefHour, evening = false)
        scheduleDaily(context, wm, EVENING_WORK, settings.eveningEnabled, settings.eveningHour, evening = true)
    }

    /**
     * UPDATE keeps the original enqueue time, so a new hour would never take effect. The work is
     * therefore re-enqueued only when the hour changes and otherwise left alone.
     */
    private fun scheduleDaily(context: Context, wm: WorkManager, name: String, enabled: Boolean, hour: Int, evening: Boolean) {
        val prefs = context.getSharedPreferences("iweather_schedule", Context.MODE_PRIVATE)
        if (!enabled) {
            wm.cancelUniqueWork(name)
            prefs.edit().remove(name).apply()
            return
        }
        val policy = if (prefs.getInt(name, -1) != hour) {
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE
        } else {
            ExistingPeriodicWorkPolicy.KEEP
        }
        val request = PeriodicWorkRequestBuilder<MorningBriefWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(millisUntilNext(hour), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(MorningBriefWorker.KEY_EVENING to evening))
            .setConstraints(networkConstraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
            .build()
        wm.enqueueUniquePeriodicWork(name, policy, request)
        prefs.edit().putInt(name, hour).apply()
    }
}
