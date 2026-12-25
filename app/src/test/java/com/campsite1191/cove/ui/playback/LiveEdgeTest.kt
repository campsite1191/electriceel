package com.campsite1191.cove.ui.playback

import com.campsite1191.cove.playback.models.controllers.LiveEdge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveEdgeTest {
    @Test
    fun behindLiveAndThresholdBehaveCorrectly() {
        assertEquals(0L, behindLiveMs(10_000L, 20_000L, isLive = false))
        assertEquals(0L, behindLiveMs(10_000L, 0L, isLive = true))
        assertEquals(25_000L, behindLiveMs(75_000L, 100_000L, isLive = true))
        assertEquals(0L, behindLiveMs(105_000L, 100_000L, isLive = true))

        assertFalse(LiveEdge.isBehind(100_000L, 85_000L, isBufferDisabled = false))
        assertTrue(LiveEdge.isBehind(100_000L, 75_000L, isBufferDisabled = false))
        assertTrue(LiveEdge.isBehind(100_000L, 90_000L, isBufferDisabled = true))
        assertEquals("-00:25", formatBehindLive(25_000L))
    }
}
