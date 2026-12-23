package com.campsite1191.cove.playback.exoplayer.other

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.playback.models.manager.PlayerConstants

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

private val PERIOD_UID = Any()

/**
 * The buffer's limits by the user's buffer size (see PlayerFactory#createLoadControl)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class PlayerFactoryTest {
    private var savedBufferType = 0

    @Before
    fun setUp() {
        savedBufferType = playerData().videoBufferType
    }

    @After
    fun tearDown() {
        playerData().setVideoBufferType(savedBufferType)
    }

    /**
     * HD8DF2S4 #2: High kept 50 s ahead and 50 s behind with no byte limit, and a 4K60 video at 44 Mbps ran a 384 MB heap out of
     * memory. Held to the heap's bytes, below the minimum duration too.
     */
    @Test
    fun highIsHeldToTheHeapsBytes() {
        playerData().setVideoBufferType(PlayerConstants.BUFFER_HIGH)
        val initializer = PlayerFactory(RuntimeEnvironment.getApplication())

        val control = createLoadControl(initializer)

        assertEquals(maxBufferBytes(initializer), getField(control, "targetBufferBytesOverwrite"))
        assertFalse(getField(control, "prioritizeTimeOverSizeThresholds") as Boolean)
        assertEquals(50_000_000L, getField(control, "minBufferUs") as Long)
    }

    /**
     * Highest's limit applied only past 50 s: now below it too
     */
    @Test
    fun highestIsHeldToTheHeapsBytesBelowItsMinimumToo() {
        playerData().setVideoBufferType(PlayerConstants.BUFFER_HIGHEST)
        val initializer = PlayerFactory(RuntimeEnvironment.getApplication())

        val control = createLoadControl(initializer)

        assertEquals(maxBufferBytes(initializer), getField(control, "targetBufferBytesOverwrite"))
        assertFalse(getField(control, "prioritizeTimeOverSizeThresholds") as Boolean)
        assertEquals(100_000_000L, getField(control, "maxBufferUs") as Long)
    }

    /**
     * Medium is held to the heap's bytes as High: the time alone would let a 4K60 video hold more than the heap has room for
     */
    @Test
    fun mediumIsHeldToTheHeapsBytesToo() {
        playerData().setVideoBufferType(PlayerConstants.BUFFER_MEDIUM)
        val initializer = PlayerFactory(RuntimeEnvironment.getApplication())

        val control = createLoadControl(initializer)

        assertEquals(maxBufferBytes(initializer), getField(control, "targetBufferBytesOverwrite"))
        assertFalse(getField(control, "prioritizeTimeOverSizeThresholds") as Boolean)
        assertEquals(30_000_000L, getField(control, "maxBufferUs") as Long)
    }

    /**
     * 20TP218P: with the highest buffer, a dash+hls source never loaded the HLS segment it needs to be prepared ("loading held,
     * buffered 0.0 s, 0 MB" for up to 59 s): DefaultLoadControl's byte target was 0 till the tracks are selected, and the high buffers
     * put the bytes first. It loads till they are, then the byte target holds as before.
     * Media3's DefaultLoadControl applies the byte target from the prepare (see resetPlayerLoadingState), so its own loading
     * already continues here; the timed wrapper's forcing (see TimedLoadControl) is now belt and braces, kept for its timing.
     */
    @Test
    fun aSourceStillPreparingLoadsWithTheHighBuffers() {
        playerData().setVideoBufferType(PlayerConstants.BUFFER_HIGHEST)
        val initializer = PlayerFactory(RuntimeEnvironment.getApplication())
        val control = createLoadControl(initializer)
        val timed = TimedLoadControl(control)

        timed.onPrepared(PlayerId.UNSET)

        assertTrue(control.shouldContinueLoading(parameters(0)))
        assertTrue(timed.shouldContinueLoading(parameters(0)))

        timed.onTracksSelected(parameters(0), TrackGroupArray.EMPTY, emptyArray<ExoTrackSelection>())

        assertTrue(timed.shouldContinueLoading(parameters(0)))
        // Past the longest duration: held, as before
        assertFalse(timed.shouldContinueLoading(parameters(101_000_000L)))

        timed.onStopped(PlayerId.UNSET)
        // A stopped player's loading state is gone in Media3's DefaultLoadControl: prepared again, it loads till tracks are selected again
        timed.onPrepared(PlayerId.UNSET)

        assertTrue(timed.shouldContinueLoading(parameters(0)))
    }

    private fun parameters(bufferedDurationUs: Long): LoadControl.Parameters =
        LoadControl.Parameters(
            PlayerId.UNSET, timeline(), MediaSource.MediaPeriodId(PERIOD_UID), 0, bufferedDurationUs, 1f, false, false, 0, 0
        )

    /**
     * A timeline of one period (the parameters' own): DefaultLoadControl looks the period up by its uid to tell a local
     * playback (see DefaultLoadControl#isLocalPlayback), which an empty timeline can't answer.
     */
    private fun timeline(): Timeline = object : Timeline() {
        override fun getWindowCount(): Int = 1

        override fun getWindow(windowIndex: Int, window: Timeline.Window, defaultPositionUs: Long): Timeline.Window {
            window.mediaItem = MediaItem.fromUri("https://example.com/videoplayback")
            return window
        }

        override fun getPeriodCount(): Int = 1

        override fun getPeriod(periodIndex: Int, period: Timeline.Period, useLazyPlaceholder: Boolean): Timeline.Period {
            period.uid = PERIOD_UID
            return period
        }

        override fun getIndexOfPeriod(periodUid: Any): Int = if (periodUid === PERIOD_UID) 0 else C.INDEX_UNSET

        override fun getUidOfPeriod(periodIndex: Int): Any = PERIOD_UID
    }

    private fun createLoadControl(initializer: PlayerFactory): DefaultLoadControl {
        val method = PlayerFactory::class.java.getDeclaredMethod("createLoadControl")
        method.isAccessible = true

        return method.invoke(initializer) as DefaultLoadControl
    }

    private fun maxBufferBytes(initializer: PlayerFactory): Int = getField(initializer, "maxBufferBytes") as Int

    private fun getField(target: Any, name: String): Any? {
        val field = target.javaClass.getDeclaredField(name)
        field.isAccessible = true

        return field.get(target)
    }

    private fun playerData(): PlayerData = PlayerDataEntryPoint.from(RuntimeEnvironment.getApplication())
}
