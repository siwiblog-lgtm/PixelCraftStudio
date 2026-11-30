package com.pixelcraft.studio.core.ads

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InterstitialPolicyTest {

    private val interval = InterstitialPolicy.MIN_INTERVAL_MS

    @Test
    fun blocksDuringFirstFiveMinutesOfSession() {
        assertFalse(
            InterstitialPolicy.canShow(nowMs = interval - 1, appStartMs = 0L, lastShownMs = null)
        )
    }

    @Test
    fun allowsAfterFiveMinutesWhenNeverShown() {
        assertTrue(
            InterstitialPolicy.canShow(nowMs = interval, appStartMs = 0L, lastShownMs = null)
        )
    }

    @Test
    fun blocksWithinFiveMinutesOfLastAd() {
        val last = 10 * interval
        assertFalse(
            InterstitialPolicy.canShow(nowMs = last + interval - 1, appStartMs = 0L, lastShownMs = last)
        )
    }

    @Test
    fun allowsExactlyFiveMinutesAfterLastAd() {
        val last = 10 * interval
        assertTrue(
            InterstitialPolicy.canShow(nowMs = last + interval, appStartMs = 0L, lastShownMs = last)
        )
    }
}
