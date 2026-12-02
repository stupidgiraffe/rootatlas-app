package com.vythera.modex.work

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.vythera.modex.ModexApp
import kotlinx.coroutines.flow.first

/**
 * The scheduled update check.
 * Runs the full pipeline — re-scrape enabled sources, then diff tracked and
 * installed modules against what those sources now publish — and notifies only
 * when something is genuinely new.
 *
 * Failures retry rather than fail: this work runs on a daily-to-monthly cadence,
 * so a dropped connection that returns `failure()` would mean waiting the whole
 * period again for no reason.
 */
class UpdateCheckWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as ModexApp).container

        return try {
            container.catalog.loadFromCache()
            container.catalog.sync(forceRevalidate = false)

            val outcome = container.updateChecker.check()
            val fresh = outcome.records.filterNot { it.dismissed }

            if (fresh.isNotEmpty() && container.store.notifyOnUpdate.first()) {
                Notifier.notifyUpdates(applicationContext, fresh)
            }

            Log.i(TAG, "checked ${outcome.checked} modules, ${fresh.size} update(s), root=${outcome.rootUsed}")
            Result.success()
        } catch (e: Exception) {
            Log.w(TAG, "update check failed", e)
            if (runAttemptCount >= MAX_ATTEMPTS) Result.success() else Result.retry()
        }
    }

    private companion object {
        const val TAG = "UpdateCheckWorker"

        /**
         * Give up quietly after this many tries. Returning success rather than
         * failure keeps the periodic schedule alive for the next window.
         */
        const val MAX_ATTEMPTS = 3
    }
}
