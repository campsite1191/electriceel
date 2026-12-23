package com.campsite1191.cove.manager

import android.os.Looper

import com.campsite1191.cove.util.Utils

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

import java.time.Duration

/**
 * The long stall: 20 s of buffering in all within a minute (see BufferingDetector)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class BufferingDetectorTest {
    private var stalls = 0
    private val detector = BufferingDetector { stalls++ }

    @After
    fun tearDown() {
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    /**
     * XH499Y5E #2: a 29.8 s start's 18 s of loading counted, and a format switch's 1.2 s rebuffer 15 s later was called a stall. The
     * start's loading has its own timer: the stalls after it are added up from its first play.
     */
    @Test
    fun theStartsLoadingDoesntCountTowardTheStalls() {
        detector.start()
        detector.onStartBuffering()
        idle(Duration.ofSeconds(18))
        detector.onStopBuffering()
        idle(Duration.ofSeconds(15))

        detector.onStartBuffering()
        idle(Duration.ofSeconds(3))
        assertEquals(0, stalls)

        idle(Duration.ofSeconds(18))
        assertEquals(1, stalls)
    }

    /**
     * Played since: a stall after the start is timed, as before
     */
    @Test
    fun aStallAfterTheStartIsTimed() {
        detector.start()
        detector.onStopBuffering()

        detector.onStartBuffering()
        idle(Duration.ofSeconds(19))
        assertEquals(0, stalls)

        idle(Duration.ofSeconds(2))
        assertEquals(1, stalls)
    }

    /**
     * Stalls within a minute add up, as before
     */
    @Test
    fun stallsAfterTheStartAddUp() {
        detector.start()
        detector.onStopBuffering()

        detector.onStartBuffering()
        idle(Duration.ofSeconds(15))
        detector.onStopBuffering()
        idle(Duration.ofSeconds(5))
        detector.onStartBuffering()
        idle(Duration.ofSeconds(4))
        assertEquals(0, stalls)

        idle(Duration.ofSeconds(2))
        assertEquals(1, stalls)
    }

    /**
     * DMSTNYZ2 #1, WJC1078J #1: a start whose request hung waited 20 s, and its reload played in 0.8 s. Found hung, it's acted on from
     * 10 s, checked every 2 s on; the stalls after it aren't checked so.
     */
    @Test
    fun aHungStartIsActedOnFrom10Seconds() {
        val isHung = booleanArrayOf(false)
        val hungStartMs = longArrayOf(0)
        val detectors = arrayOfNulls<BufferingDetector>(1)
        val detector = BufferingDetector(object : BufferingDetector.OnLongBuffering {
            override fun onLongBuffering() {
                stalls++
                hungStartMs[0] = detectors[0]!!.takeHungStartMs()
            }

            override fun isStartHung(): Boolean = isHung[0]
        })
        detectors[0] = detector
        detector.start()
        detector.onStartBuffering()
        idle(Duration.ofSeconds(11))
        assertEquals(0, stalls)

        isHung[0] = true
        idle(Duration.ofMillis(999))
        assertEquals(0, stalls)
        idle(Duration.ofMillis(1))
        assertEquals(1, stalls)
        assertEquals(12_000L, hungStartMs[0])
        // Read once, in the long buffering it came with
        assertEquals(-1L, detector.takeHungStartMs())

        // Played: a stall after it is timed in full
        detector.onStartBuffering()
        detector.onStopBuffering()
        detector.onStartBuffering()
        idle(Duration.ofMillis(19_999))
        assertEquals(1, stalls)
        idle(Duration.ofMillis(1))
        assertEquals(2, stalls)
        assertEquals(-1L, hungStartMs[0])
    }

    /**
     * 0A4V80D1 #1: a 4K60 stalled 21.7 s on a load that came at a quarter of real time, lowered only at 20 s. A stall whose loads can't
     * keep up is acted on from 10 s, checked every 2 s on; a start isn't checked so.
     */
    @Test
    fun aHopelessStallIsActedOnFrom10Seconds() {
        val isHopeless = booleanArrayOf(true)
        val stallMs = longArrayOf(0)
        val detectors = arrayOfNulls<BufferingDetector>(1)
        val detector = BufferingDetector(object : BufferingDetector.OnLongBuffering {
            override fun onLongBuffering() {
                stalls++
                stallMs[0] = detectors[0]!!.takeHopelessStallMs()
            }

            override fun isStallHopeless(): Boolean = isHopeless[0]
        })
        detectors[0] = detector
        detector.start()
        detector.onStartBuffering()
        idle(Duration.ofSeconds(19))
        // The start's: not checked so
        assertEquals(0, stalls)
        detector.onStopBuffering()

        isHopeless[0] = false
        detector.onStartBuffering()
        idle(Duration.ofSeconds(11))
        assertEquals(0, stalls)

        isHopeless[0] = true
        idle(Duration.ofMillis(999))
        assertEquals(0, stalls)
        idle(Duration.ofMillis(1))
        assertEquals(1, stalls)
        assertEquals(12_000L, stallMs[0])
        // Read once, in the long buffering it came with
        assertEquals(-1L, detector.takeHopelessStallMs())
    }

    /**
     * YBVDMEDF #14: a start's 20 s ran out 0.3 s after its first frame, as it sought to its keyframe, and the reload played in 0.22 s.
     * Seeking on after a frame, it has at least 5 s left; one with more left keeps its time (PB228QS1: a keyframe seek 9.8 s in).
     */
    @Test
    fun aStartSeekingOnAfterAFrameHasSomeTimeLeft() {
        detector.start()
        detector.onStartBuffering()
        idle(Duration.ofMillis(19_700))
        detector.onStartSeekAfterFrame()
        idle(Duration.ofMillis(4_999))
        assertEquals(0, stalls)
        idle(Duration.ofMillis(1))
        assertEquals(1, stalls)

        detector.start()
        detector.onStartBuffering()
        idle(Duration.ofMillis(9_800))
        detector.onStartSeekAfterFrame()
        idle(Duration.ofMillis(10_200))
        assertEquals(2, stalls)
    }

    private companion object {
        private fun idle(duration: Duration) {
            shadowOf(Looper.getMainLooper()).idleFor(duration)
        }
    }
}
