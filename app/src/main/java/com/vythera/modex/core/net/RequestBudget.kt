package com.vythera.modex.core.net

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A shared, throttled allowance for one sync.
 *
 * GitHub's limits are per **account**, not per query, and Modex runs a dozen
 * search sources concurrently. A per-source budget therefore means nothing: 12
 * sources each politely spending 8 requests still fires 96 searches against a
 * ceiling of 10 a minute, and all but the first few come back 403.
 *
 * So the budget lives here instead, shared by every source in a sync, and it
 * paces as well as counts — [acquire] serialises callers and holds each one
 * until [minIntervalMs] has passed since the last request went out. Sources
 * stop cleanly when it says no and resume from their cursor next time.
 */
class RequestBudget(
    private val total: Int,
    private val minIntervalMs: Long,
) {
    private val mutex = Mutex()
    private var spent = 0
    private var lastReleasedAt = 0L

    val remaining: Int get() = (total - spent).coerceAtLeast(0)

    /**
     * Waits for a slot and consumes it, or returns false when this sync's
     * allowance is gone. A false is not an error — it means "stop here and
     * carry on next sync", which is exactly what the cursors are for.
     */
    suspend fun acquire(): Boolean {
        val wait: Long
        mutex.withLock {
            if (spent >= total) return false
            spent++

            val now = System.currentTimeMillis()
            val earliest = lastReleasedAt + minIntervalMs
            wait = (earliest - now).coerceAtLeast(0L)
            // Reserve this caller's slot before releasing the lock, so
            // concurrent sources queue up rather than all waking together.
            lastReleasedAt = maxOf(now, earliest)
        }
        if (wait > 0) delay(wait)
        return true
    }

    companion object {
        /**
         * Search allows 10/minute unauthenticated and 30/minute with a token.
         * Deliberately under both: a sync that trips the limit loses the
         * request *and* poisons the window for everything after it.
         */
        fun search(token: String?): RequestBudget =
            if (token.isNullOrBlank()) {
                RequestBudget(total = 9, minIntervalMs = 6_500)
            } else {
                RequestBudget(total = 27, minIntervalMs = 2_100)
            }

        /**
         * The core API — org listing — allows 60/hour unauthenticated and
         * 5000/hour with a token. The unauthenticated figure is per hour, not
         * per minute, so a sync takes only a third of it and leaves room for
         * the user to refresh again shortly after.
         */
        fun core(token: String?): RequestBudget =
            if (token.isNullOrBlank()) {
                RequestBudget(total = 20, minIntervalMs = 1_000)
            } else {
                RequestBudget(total = 200, minIntervalMs = 200)
            }
    }
}
