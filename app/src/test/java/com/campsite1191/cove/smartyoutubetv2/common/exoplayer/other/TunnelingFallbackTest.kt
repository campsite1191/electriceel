package com.campsite1191.cove.playback.exoplayer.other

import android.content.Context
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Tunneling turned off for the run when its decoder froze the picture, and for good on a device where it did in two runs, till the
 * user sets the setting again (Z55WD4E0, 0J159Z0Z: the same freeze 14 minutes apart, an app restart between them)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class TunnelingFallbackTest {
    @Before
    fun setUp() {
        TunnelingFallback.clearForTesting(contextValue)
        TunnelingFallback.newRunForTesting()
    }

    @After
    fun tearDown() {
        TunnelingFallback.clearForTesting(contextValue)
        TunnelingFallback.newRunForTesting()
        TunnelingFallback.clock = { System.currentTimeMillis() }
    }

    @Test
    fun turnedOffItsOffForTheRunOnly() {
        assertTrue(TunnelingFallback.turnOff(contextValue))

        assertTrue(TunnelingFallback.isOff(contextValue))
        assertFalse(TunnelingFallback.isSuspended(contextValue))

        TunnelingFallback.newRunForTesting()

        assertFalse(TunnelingFallback.isOff(contextValue))
    }

    @Test
    fun turnedOffInTwoRunsItsSuspendedInTheNextOnes() {
        TunnelingFallback.turnOff(contextValue)
        TunnelingFallback.newRunForTesting()
        TunnelingFallback.turnOff(contextValue)

        assertTrue(TunnelingFallback.isSuspended(contextValue))

        TunnelingFallback.newRunForTesting()

        assertTrue(TunnelingFallback.isOff(contextValue))
        // Already off: nothing a restart would change
        assertFalse(TunnelingFallback.turnOff(contextValue))
    }

    @Test
    fun aRunCountsOnce() {
        TunnelingFallback.turnOff(contextValue)
        TunnelingFallback.turnOff(contextValue)

        assertFalse(TunnelingFallback.isSuspended(contextValue))
    }

    /**
     * The user set the setting before it was suspended: tried anew, the runs counted from none
     */
    @Test
    fun aResetTriesItAgain() {
        TunnelingFallback.turnOff(contextValue)

        TunnelingFallback.reset(contextValue)

        assertFalse(TunnelingFallback.isOff(contextValue))
        TunnelingFallback.newRunForTesting()
        TunnelingFallback.turnOff(contextValue)
        assertFalse(TunnelingFallback.isSuspended(contextValue))
        assertEquals(-1L, TunnelingFallback.getSuspendedResetAt(contextValue))
    }

    /**
     * H5B64KBE #1 suspended it, the user turned the setting off and on, and the very next tunneled start froze (Y1D66CNW #1): tried
     * again, but that one frozen run suspends it again, in the run the user set it in too. When the user set it is kept, the first of
     * the two.
     */
    @Test
    fun aResetOfASuspendedOneSuspendsItAgainAtTheNextFreeze() {
        TunnelingFallback.turnOff(contextValue)
        TunnelingFallback.newRunForTesting()
        TunnelingFallback.turnOff(contextValue)
        TunnelingFallback.newRunForTesting()

        TunnelingFallback.clock = { 1_795_545_600_000L }
        TunnelingFallback.reset(contextValue)
        TunnelingFallback.clock = { 1_795_545_605_000L }
        TunnelingFallback.reset(contextValue)

        assertFalse(TunnelingFallback.isOff(contextValue))
        assertEquals(1_795_545_600_000L, TunnelingFallback.getSuspendedResetAt(contextValue))

        assertTrue(TunnelingFallback.turnOff(contextValue))
        assertTrue(TunnelingFallback.isSuspended(contextValue))
    }

    private val contextValue: Context get() = RuntimeEnvironment.getApplication()
}
