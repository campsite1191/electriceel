package com.campsite1191.cove.playback.exoplayer.other

import android.content.Context

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull

/**
 * B9RHP23Z #1 lowered a 4K25 to 1440p on a 5.5 Mbps line; the process ended, and HAHBEMM7 #1 started a 4K60 on the same line 22 min
 * later. The line's cap is kept across runs, while it holds, on the network it was measured on.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class LineCapsTest {
    private var now = 1_800_000_000_000L

    @Before
    fun setUp() {
        LineCaps.clock = LineCaps.Clock { now }
        LineCaps.resetForTesting(context)
    }

    @After
    fun tearDown() {
        LineCaps.clock = LineCaps.Clock { System.currentTimeMillis() }
    }

    @Test
    fun aCapIsKeptWhileItHoldsOnItsNetwork() {
        assertNull(LineCaps.get(context, "wifi"))

        LineCaps.remember(context, "2560,1440,60,vp9", HOUR_MS, "wifi")
        now += 22 * 60 * 1_000

        val cap = LineCaps.get(context, "wifi")
        assertNotNull(cap)
        assertEquals("2560,1440,60,vp9", cap!!.limit)
        assertEquals(HOUR_MS, cap.keepMs)
        assertEquals(38 * 60 * 1_000L, cap.leftMs)
        // Another network (e.g. the box on Ethernet now) has its own speed
        assertNull(LineCaps.get(context, "ethernet"))

        now += 38 * 60 * 1_000
        assertNull(LineCaps.get(context, "wifi"))
    }

    @Test
    fun aForgottenCapIsGone() {
        LineCaps.remember(context, "2560,1440,60,vp9", HOUR_MS, "wifi")
        LineCaps.forget(context)

        assertNull(LineCaps.get(context, "wifi"))
    }

    /**
     * A clock set back since gives more than it was kept for: not trusted
     */
    @Test
    fun aClockSetBackIsntTrusted() {
        LineCaps.remember(context, "2560,1440,60,vp9", HOUR_MS, "wifi")
        now -= 5 * 60 * 1_000

        assertNull(LineCaps.get(context, "wifi"))
    }

    private val context: Context
        get() = RuntimeEnvironment.getApplication()

    private companion object {
        const val HOUR_MS = 60 * 60 * 1_000L
    }
}
