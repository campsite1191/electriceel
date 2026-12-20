package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks

import kotlin.math.min

/**
 * The step of a seek made with the keys: the seek interval of the settings, growing only while a key is held.<br></br>
 * A key press starts again from the interval. The repeats of a held key grow the step by 1.5 after each second of holding.
 */
internal class SeekAccelerator(private val clock: Clock) {
    fun interface Clock {
        /**
         * A time that only moves forward, e.g. the uptime: the wall clock can be set (by the network) in the middle of a seek
         */
        fun nowMs(): Long
    }

    private var stepMs = NO_STEP
    private var lastIncreaseMs = 0L

    /**
     * The seek has ended: the next step starts again from the interval, the repeat of a key that is still held too
     */
    fun reset() {
        stepMs = NO_STEP
    }

    /**
     * @param intervalMs the seek interval of the settings
     * @param isKeyRepeat the step comes from the auto repeat of a held key. False for a key press, and for a step that no
     * key made (e.g. an accessibility action): these are never sped up, however fast they follow each other.
     * @return how far this step seeks
     */
    fun nextStepMs(intervalMs: Long, isKeyRepeat: Boolean): Long {
        val nowMs = clock.nowMs()

        if (!isKeyRepeat || stepMs == NO_STEP) {
            stepMs = intervalMs
            lastIncreaseMs = nowMs
        } else if (nowMs - lastIncreaseMs >= SPEED_INCREASE_PERIOD_MS) {
            // Not only when exactly one period has passed: a repeat that comes late would leave the step as it is for good
            stepMs = min((stepMs * SPEED_INCREASE_FACTOR).toLong(), MAX_STEP_MS)
            lastIncreaseMs = nowMs
        }

        return stepMs
    }

    companion object {
        private const val SPEED_INCREASE_PERIOD_MS = 1000L
        private const val SPEED_INCREASE_FACTOR = 1.5
        /**
         * A key held for more than a minute stops here: a position plus or minus the step never overflows
         */
        @JvmField
        val MAX_STEP_MS = Long.MAX_VALUE / 2
        private const val NO_STEP = -1L
    }
}
