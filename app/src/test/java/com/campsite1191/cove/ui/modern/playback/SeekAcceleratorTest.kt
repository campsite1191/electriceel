package com.campsite1191.cove.ui.modern.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeekAcceleratorTest {
    /**
     * The uptime when the seek starts
     */
    private var nowMs: Long = 0
    private val accelerator = SeekAccelerator { nowMs }

    /**
     * A seek that stays open between the presses: with "seek confirm" on the release of left/right doesn't end it, and nothing
     * ends the one an accessibility action starts.
     */
    @Test
    fun presses_neverSpeedUp() {
        var atMs = T0
        while (atMs <= T0 + 5_000) {
            assertEquals(INTERVAL_MS, press(atMs))
            atMs += 300
        }
    }

    @Test
    fun hold_speedsUpAfterEachSecond() {
        assertEquals(INTERVAL_MS, press(T0))

        var atMs = T0 + REPEAT_TIMEOUT_MS
        while (atMs < T0 + 1_000) {
            assertEquals(INTERVAL_MS, repeat(atMs))
            atMs += REPEAT_DELAY_MS
        }

        atMs = T0 + 1_000
        while (atMs < T0 + 2_000) {
            assertEquals(15_000, repeat(atMs))
            atMs += REPEAT_DELAY_MS
        }

        atMs = T0 + 2_000
        while (atMs < T0 + 3_000) {
            assertEquals(22_500, repeat(atMs))
            atMs += REPEAT_DELAY_MS
        }

        assertEquals(33_750, repeat(T0 + 3_000))
    }

    @Test
    fun pressAfterAHold_startsAgainFromTheInterval() {
        assertEquals(22_500, hold(T0, 2_100))

        assertEquals(INTERVAL_MS, press(T0 + 2_400))
    }

    /**
     * Not from the start of the seek: a tap shortly before the hold would speed it up too early
     */
    @Test
    fun hold_countsItsSecondsFromItsOwnPress() {
        press(T0)

        assertEquals(INTERVAL_MS, hold(T0 + 400, 950))
        assertEquals(15_000, repeat(T0 + 400 + 1_000))
    }

    /**
     * Two seconds or more after the start of the seek the step used to stay as it was until the seek ended
     */
    @Test
    fun holdAfterAPause_speedsUpAgain() {
        press(T0)

        assertEquals(15_000, hold(T0 + 3_000, 1_000))
        assertEquals(22_500, repeat(T0 + 3_000 + 2_000))
    }

    /**
     * E.g. the app was busy for two seconds while the key was held
     */
    @Test
    fun lateRepeat_stillSpeedsUp() {
        press(T0)

        assertEquals(15_000, repeat(T0 + 2_500))
        assertEquals(15_000, repeat(T0 + 3_450))
        assertEquals(22_500, repeat(T0 + 3_500))
    }

    /**
     * The seek ended (e.g. the controls reappeared) under a key that is still held: its next repeat starts a new one
     */
    @Test
    fun reset_startsAgainFromTheIntervalUnderAHeldKey() {
        assertEquals(15_000, hold(T0, 1_000))

        accelerator.reset()

        assertEquals(INTERVAL_MS, repeat(T0 + 1_050))
        assertEquals(INTERVAL_MS, repeat(T0 + 2_000))
        assertEquals(15_000, repeat(T0 + 2_050))
    }

    @Test
    fun longHold_stopsBeforeAPositionOverflows() {
        val dayMs = 24 * 60 * 60 * 1_000L
        var step = press(T0)

        for (second in 1..200) {
            val next = repeat(T0 + second * 1_000L)
            assertTrue("Never smaller than before: $next", next >= step)
            step = next
        }

        assertEquals(MAX_STEP_MS, step)
        assertTrue("A day plus the step overflows", dayMs + step > dayMs)
    }

    /**
     * A key press at this time, or a step that no key made
     */
    private fun press(atMs: Long): Long {
        nowMs = atMs
        return accelerator.nextStepMs(INTERVAL_MS, false)
    }

    /**
     * The auto repeat of a held key at this time
     */
    private fun repeat(atMs: Long): Long {
        nowMs = atMs
        return accelerator.nextStepMs(INTERVAL_MS, true)
    }

    /**
     * A key pressed at this time and held for this long: the press, then every repeat up to that moment (included)
     *
     * @return the step of the last one
     */
    private fun hold(pressedAtMs: Long, forMs: Long): Long {
        var step = press(pressedAtMs)

        var atMs = pressedAtMs + REPEAT_TIMEOUT_MS
        while (atMs <= pressedAtMs + forMs) {
            step = repeat(atMs)
            atMs += REPEAT_DELAY_MS
        }

        return step
    }

    companion object {
        private const val INTERVAL_MS = 10_000L

        /**
         * The step stops growing here: a very long hold doesn't reach a position that overflows
         */
        private const val MAX_STEP_MS = 60_000L

        /**
         * A held key repeats first after about half a second, then about twenty times a second
         */
        private const val REPEAT_TIMEOUT_MS = 500L
        private const val REPEAT_DELAY_MS = 50L
        private const val T0 = 7_654_321L
    }
}
