package com.campsite1191.cove.playback.models.controllers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveEdgeTest {
    companion object {
        private const val WINDOW_MS = 4 * 60 * 60 * 1_000L
    }

    @Test
    fun playedFromTheOfficialBufferByDefaultAndFromTheEndWithoutIt() {
        assertEquals(15_000L, LiveEdge.getBufferMs(false))
        assertEquals(0L, LiveEdge.getBufferMs(true))
    }

    @Test
    fun theStartPositionIsAtTheLivePosition() {
        assertFalse(LiveEdge.isBehind(WINDOW_MS, WINDOW_MS - LiveEdge.getBufferMs(false), false))
        assertFalse(LiveEdge.isBehind(WINDOW_MS, WINDOW_MS - LiveEdge.getBufferMs(true), true))
    }

    @Test
    fun behindOnlyPastFiveSecondsMoreThanTheBuffer() {
        assertFalse(LiveEdge.isBehind(WINDOW_MS, WINDOW_MS - 20_000, false))
        assertTrue(LiveEdge.isBehind(WINDOW_MS, WINDOW_MS - 20_001, false))

        assertFalse(LiveEdge.isBehind(WINDOW_MS, WINDOW_MS - 5_000, true))
        assertTrue(LiveEdge.isBehind(WINDOW_MS, WINDOW_MS - 5_001, true))
    }

    /**
     * A "Station" (DVR off): eight rewinds of 10 s were each answered with the live position, the picture held for 3.8 s and it played
     * on from the live edge (upstream SmartTube #6597, 2026-12-09)
     */
    @Test
    fun aSeekBackIsRefusedOnAStreamPlayedAtOnePositionOnly() {
        val positionMs = WINDOW_MS - 13_000

        assertTrue(LiveEdge.isRewindRefused(true, positionMs - 10_000, positionMs))
        assertTrue(LiveEdge.isRewindRefused(true, positionMs - 1, positionMs))
        assertTrue(LiveEdge.isRewindRefused(true, 0L, positionMs))
        // To where it is: answered with the live position too (the seek bar confirmed where it began, paused meanwhile)
        assertTrue(LiveEdge.isRewindRefused(true, positionMs, positionMs))
    }

    /**
     * Ahead goes to its live position, as a jump to live does: e.g. back to it after a pause
     */
    @Test
    fun aSeekAheadIsMadeOnAStreamPlayedAtOnePositionOnly() {
        val positionMs = WINDOW_MS - 60_000

        assertFalse(LiveEdge.isRewindRefused(true, positionMs + 1, positionMs))
        assertFalse(LiveEdge.isRewindRefused(true, WINDOW_MS - LiveEdge.getBufferMs(false), positionMs))
        assertFalse(LiveEdge.isRewindRefused(true, WINDOW_MS, positionMs))
    }

    @Test
    fun aSeekBackIsMadeOnAStreamThatCanBeRewound() {
        val positionMs = WINDOW_MS - 13_000

        assertFalse(LiveEdge.isRewindRefused(false, positionMs - 10_000, positionMs))
        assertFalse(LiveEdge.isRewindRefused(false, 0L, positionMs))
    }

    @Test
    fun unknownDurationOrPositionIsntBehind() {
        // Not prepared yet: the controls show -1 for both
        assertFalse(LiveEdge.isBehind(-1L, -1L, false))
        assertFalse(LiveEdge.isBehind(-1L, 0L, false))
    }
}
