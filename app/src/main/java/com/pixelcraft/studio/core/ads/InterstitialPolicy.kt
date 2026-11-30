package com.pixelcraft.studio.core.ads

/**
 * Pure rule for when a full-screen ad may be shown. Kept free of Android
 * classes so it can be unit-tested.
 *
 * - Never in the first [MIN_INTERVAL_MS] of a session (no ad on first launch).
 * - At least [MIN_INTERVAL_MS] between two ads.
 */
object InterstitialPolicy {

    const val MIN_INTERVAL_MS = 5 * 60 * 1000L

    fun canShow(
        nowMs: Long,
        appStartMs: Long,
        lastShownMs: Long?,
        minIntervalMs: Long = MIN_INTERVAL_MS
    ): Boolean {
        if (nowMs - appStartMs < minIntervalMs) return false
        val last = lastShownMs ?: return true
        return nowMs - last >= minIntervalMs
    }
}
