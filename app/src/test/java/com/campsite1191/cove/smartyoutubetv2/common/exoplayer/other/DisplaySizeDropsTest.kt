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
 * MR5Y9GWG #1: an HKC 720p TV dropped frames on AVC 1080p60 for the seventh time in two days, five hours after the lowering before it,
 * each run learning it again. Kept across runs, for the display it was told on.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class DisplaySizeDropsTest {
    private val mNow = longArrayOf(1_800_000_000_000L)

    @Before
    fun setUp() {
        DisplaySizeDrops.clock = { mNow[0] }
        DisplaySizeDrops.resetForTesting(getContext())
    }

    @After
    fun tearDown() {
        DisplaySizeDrops.clock = { System.currentTimeMillis() }
    }

    @Test
    fun aDropIsKeptForItsDisplay() {
        assertNull(DisplaySizeDrops.get(getContext(), 1280))

        DisplaySizeDrops.remember(getContext(), "avc", 1080, 59.94f, 1280)

        val drop = DisplaySizeDrops.get(getContext(), 1280)
        assertNotNull(drop)
        assertEquals("avc", drop!!.codec)
        assertEquals(1080, drop.size)
        assertEquals(59.94f, drop.frameRate, 0.001f)
        // Another display (e.g. the box moved to a 4K TV) has its own
        assertNull(DisplaySizeDrops.get(getContext(), 3840))
    }

    /**
     * The latest is the one kept: a lower frame rate of the size that dropped too starts lowered from then on
     */
    @Test
    fun theLatestDropIsTheOneKept() {
        DisplaySizeDrops.remember(getContext(), "avc", 1080, 60f, 1280)
        DisplaySizeDrops.remember(getContext(), "avc", 1080, 24f, 1280)

        assertEquals(24f, DisplaySizeDrops.get(getContext(), 1280)!!.frameRate, 0.001f)
    }

    @Test
    fun aDropIsForgottenAfterAWhile() {
        DisplaySizeDrops.remember(getContext(), "avc", 1080, 60f, 1280)
        mNow[0] += DisplaySizeDrops.KEEP_MS + 1

        assertNull(DisplaySizeDrops.get(getContext(), 1280))
    }

    @Test
    fun nothingIsKeptWithoutAContextOrASize() {
        DisplaySizeDrops.remember(null, "avc", 1080, 60f, 1280)
        DisplaySizeDrops.remember(getContext(), null, 1080, 60f, 1280)
        DisplaySizeDrops.remember(getContext(), "avc", 1080, 60f, -1)

        assertNull(DisplaySizeDrops.get(getContext(), 1280))
        assertNull(DisplaySizeDrops.get(null, 1280))
    }

    private fun getContext(): Context =
        RuntimeEnvironment.getApplication()
}
