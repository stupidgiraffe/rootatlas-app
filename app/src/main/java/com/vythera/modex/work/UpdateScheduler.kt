package com.vythera.modex.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.vythera.modex.data.model.UpdateFrequency
import java.util.concurrent.TimeUnit

/**
 * Owns the periodic update check.
 *
 * One uniquely-named periodic work request, replaced whenever the user changes
 * frequency or constraints. Using KEEP instead of UPDATE here would be a bug
 * you would not notice for a month: switching from monthly to daily would
 * silently keep the monthly schedule.
 */
object UpdateScheduler {

    const val WORK_NAME = "modex-update-check"

    fun apply(
        context: Context,
        frequency: UpdateFrequency,
        wifiOnly: Boolean,
        requiresCharging: Boolean,
    ) {
        val manager = WorkManager.getInstance(context.applicationContext)

        if (!frequency.isAutomatic) {
            manager.cancelUniqueWork(WORK_NAME)
            return
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresCharging(requiresCharging)
            .setRequiresBatteryNotLow(true)
            .build()

        val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(
            frequency.hours, TimeUnit.HOURS,
            // A flex window lets the scheduler batch this with other wakeups
            // rather than forcing its own. Capped so a daily check cannot drift
            // into being an every-other-day check.
            flexInterval(frequency.hours), TimeUnit.HOURS,
        )
            .setConstraints(constraints)
            .addTag(WORK_NAME)
            .build()

        manager.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    /** A quarter of the period, clamped to WorkManager's 5-minute floor. */
    private fun flexInterval(hours: Long): Long = (hours / 4).coerceAtLeast(1L)

    fun cancel(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
    }
}
