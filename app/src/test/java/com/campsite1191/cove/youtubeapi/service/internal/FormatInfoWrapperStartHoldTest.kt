package com.campsite1191.cove.media.youtubeapi.service.internal

import android.os.Looper
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import java.time.Duration
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowSystemClock

/**
 * The TV poToken's refresh builds BotGuard's WebView on the main thread: due 15 s after a warm-up, it fired 4.2 s into a 10 s start, its
 * 1.86 s on the main thread came with 166 of 226 frames dropped (Q9Z128AF #1). One that falls due while a start runs waits for its end
 * (see FormatInfoWrapper#setStartInProgress). The refresh is the one fallen due (see refreshPoTokenLater): it holds mPoTokenRefresh till it
 * runs (see refreshPoTokenNow).
 */
@RunWith(RobolectricTestRunner::class)
class FormatInfoWrapperStartHoldTest {
    @Before
    fun setUp() {
        resetStartHold()
        refreshing().set(true)
    }

    @After
    fun tearDown() {
        resetStartHold()
        refreshing().set(false)
    }

    @Test
    fun aRefreshDueWhileAStartRunsWaitsForItsEnd() {
        YouTubeServiceManager.instance.updateStartInProgress(true)

        refreshPoTokenUnlessStarting()

        assertTrue(isPostponed())
        assertTrue("ran while the start ran", refreshing().get())

        YouTubeServiceManager.instance.updateStartInProgress(false)

        assertFalse(isPostponed())
        // Not at once: the start's end is its first frames
        assertTrue("ran as the video began to play", refreshing().get())
        advanceBy(getStaticLong("REFRESH_DELAY_MS") - 1)
        assertTrue(refreshing().get())

        advanceBy(1)
        awaitRefreshEnded()
        assertFalse("didn't run once the start ended", refreshing().get())
    }

    /**
     * Its end never told (e.g. a start given up on a path that doesn't say so): a start told running for longer than a minute is taken as
     * ended, and the refresh isn't held up longer
     */
    @Test
    fun aStartRunningForOverAMinuteIsTakenAsEnded() {
        val holdMaxMs = getStaticLong("START_HOLD_MAX_MS")
        YouTubeServiceManager.instance.updateStartInProgress(true)
        refreshPoTokenUnlessStarting()
        assertTrue(isPostponed())

        advanceBy(holdMaxMs - 1)
        assertTrue(refreshing().get())

        advanceBy(1)
        awaitRefreshEnded()
        assertFalse("still held after a minute", refreshing().get())
        assertFalse(isPostponed())
    }

    /**
     * Run REFRESH_DELAY_MS after a start's end: the next start may have begun meanwhile, and it waits for that one's end
     */
    @Test
    fun theNextStartBegunMeanwhileHoldsItToo() {
        YouTubeServiceManager.instance.updateStartInProgress(true)
        refreshPoTokenUnlessStarting()
        YouTubeServiceManager.instance.updateStartInProgress(false)
        YouTubeServiceManager.instance.updateStartInProgress(true)

        advanceBy(getStaticLong("REFRESH_DELAY_MS"))
        awaitPostponed()

        assertTrue(isPostponed())
        assertTrue("ran while the next start ran", refreshing().get())
    }

    /**
     * Both clocks: the start's (SystemClock#elapsedRealtime) and the delays'
     */
    private fun advanceBy(ms: Long) {
        ShadowSystemClock.advanceBy(Duration.ofMillis(ms))
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    }

    /**
     * Lets the refresh run: its end comes on the io pool, then on the main thread
     */
    private fun awaitRefreshEnded() {
        val deadline = System.currentTimeMillis() + 5_000

        while (refreshing().get() && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
    }

    private fun awaitPostponed() {
        val deadline = System.currentTimeMillis() + 5_000

        while (!isPostponed() && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
    }

    private fun refreshPoTokenUnlessStarting() {
        FormatInfoWrapper::class.java.getDeclaredMethod("refreshPoTokenUnlessStarting")
            .apply { isAccessible = true }
            .invoke(FormatInfoWrapper)
    }

    private fun isPostponed(): Boolean = field("isPoTokenRefreshPostponed").getBoolean(null)

    private fun refreshing(): AtomicBoolean = field("poTokenRefresh").get(null) as AtomicBoolean

    private fun resetStartHold() {
        field("startBeganMsValue").setLong(null, -1)
        field("isPoTokenRefreshPostponed").setBoolean(null, false)
    }

    private fun getStaticLong(name: String): Long = field(name).getLong(null)

    private fun field(name: String) = FormatInfoWrapper::class.java.getDeclaredField(name).apply { isAccessible = true }
}
