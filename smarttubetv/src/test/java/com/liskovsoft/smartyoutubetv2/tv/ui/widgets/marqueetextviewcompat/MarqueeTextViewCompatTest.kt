package com.liskovsoft.smartyoutubetv2.tv.ui.widgets.marqueetextviewcompat

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/**
 * How far a title scrolls a step (see MarqueeTextViewCompat#getFrames): by the time since the previous one, whatever the refresh rate
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], application = Application::class)
// The app's Conscrypt has no native library here, and no TLS is used
@ConscryptMode(ConscryptMode.Mode.OFF)
class MarqueeTextViewCompatTest {
    @Test
    fun firstStep_isAFrame() {
        assertEquals(1f, MarqueeTextViewCompat.getFrames(0L, START_NANOS), DELTA)
    }

    /**
     * A second scrolls the same at 60 Hz and at 30 Hz (Auto Frame Rate playing a 30 fps video), not twice as far at one of them
     */
    @Test
    fun aSecondScrollsTheSameAtAnyRefreshRate() {
        assertEquals(60f, scrolledInASecond(60), DELTA)
        assertEquals(60f, scrolledInASecond(30), DELTA)
        assertEquals(60f, scrolledInASecond(24), DELTA)
    }

    /**
     * A stall (e.g. a long layout) doesn't jump the text
     */
    @Test
    fun stall_isCapped() {
        assertEquals(4f, MarqueeTextViewCompat.getFrames(START_NANOS, START_NANOS + 1_000_000_000L), DELTA)
    }

    private fun scrolledInASecond(refreshRate: Int): Float {
        val frameNanos = 1_000_000_000L / refreshRate
        var frames = 0f

        for (i in 1..refreshRate) {
            frames += MarqueeTextViewCompat.getFrames(START_NANOS + (i - 1) * frameNanos, START_NANOS + i * frameNanos)
        }

        return frames
    }

    companion object {
        private const val START_NANOS = 5_000_000_000L
        private const val DELTA = 0.001f
    }
}
