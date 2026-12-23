package com.campsite1191.cove.playback.exoplayer.other

import org.junit.Before
import org.junit.Test

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/**
 * A resume goes back to the keyframe before its position only when the decoder would take longer to get there than going back costs
 */
class KeyframeResumeTest {
    @Before
    fun setUp() {
        KeyframeResume.resetForTesting()
    }

    /**
     * MR5Y9GWG: the TV's AVC decoder took 56 frames 1067 ms to get to a resume's position. Told "319 ms to go" by the usual pace, the
     * next resume of the run is told by the device's own, and goes back to its keyframe.
     */
    @Test
    fun theDevicesPaceToldByAResumeIsTheNextOnesUsual() {
        assertEquals(319L, KeyframeResume.getRemainingMs(2_340L, 24f, 1080, 3, 0L))
        assertFalse(KeyframeResume.isWorthIt(2_340L, 24f, 1080, 3, 0L))

        KeyframeResume.onReached(1080, 56, 1_067L)

        assertEquals(1_013L, KeyframeResume.getRemainingMs(2_340L, 24f, 1080, 3, 0L))
        assertTrue(KeyframeResume.isWorthIt(2_340L, 24f, 1080, 3, 0L))
        // Of its size: a larger video's is its own
        assertEquals(505L, KeyframeResume.getRemainingMs(2_340L, 24f, 2160, 0, 0L))
    }

    /**
     * KX3NEPNX: 29 frames took 1588 ms with the first chunk still loading. The least told is the decoder's, and too few frames tell none.
     */
    @Test
    fun aResumeThatWaitedForItsMediaIsntTheDecodersPace() {
        KeyframeResume.onReached(1080, 29, 1_588L)
        KeyframeResume.onReached(1080, 60, 300L)
        KeyframeResume.onReached(1080, 10, 5_000L)

        // 5 ms a frame: the 60 frames of a second
        assertEquals(300L, KeyframeResume.getRemainingMs(1_000L, 60f, 1080, 0, 0L))
    }

    /**
     * 6EZTNXBF: a 1080p60 resume 967 ms past its keyframe. Its 58 frames took 320 ms to decode, and going back to the keyframe made it
     * play 282 ms later.
     */
    @Test
    fun aKeyframeTheDecoderGetsFromSoonIsntGoneBackTo() {
        assertEquals(342L, KeyframeResume.getRemainingMs(967L, 60f, 1080, 1, 0L))
        assertFalse(KeyframeResume.isWorthIt(967L, 60f, 1080, 1, 0L))
    }

    /**
     * AWHPECZK: a 4K60 resume whose 210 frames took 1661 ms to decode unseen
     */
    @Test
    fun aKeyframeFarBeforeThePositionIsGoneBackTo() {
        assertTrue(KeyframeResume.isWorthIt(3_500L, 60f, 2160, 1, 0L))
        assertTrue(KeyframeResume.isWorthIt(2_000L, 60f, 1080, 1, 0L))
    }

    /**
     * Larger frames take longer each: the same gap is worth it sooner
     */
    @Test
    fun aLargerVideosFramesTakeLonger() {
        assertFalse(KeyframeResume.isWorthIt(1_200L, 60f, 1080, 0, 0L))
        assertTrue(KeyframeResume.isWorthIt(1_200L, 60f, 2160, 0, 0L))
    }

    /**
     * Once the decoder has shown its pace, that's what the rest is told by
     */
    @Test
    fun theDecodersOwnPaceIsGoneBy() {
        // 2 ms a frame: the 90 left take 180 ms
        assertEquals(180L, KeyframeResume.getRemainingMs(2_000L, 60f, 1080, 30, 60L))
        assertFalse(KeyframeResume.isWorthIt(2_000L, 60f, 1080, 30, 60L))
        // 20 ms a frame: 1.8 s
        assertTrue(KeyframeResume.isWorthIt(2_000L, 60f, 1080, 30, 600L))
        // Too few frames to tell a pace by: the usual one
        assertEquals(696L, KeyframeResume.getRemainingMs(2_000L, 60f, 1080, 4, 400L))
    }

    /**
     * The decoder went on while the decision waited for the main thread: with nearly all of it decoded, nothing is saved
     */
    @Test
    fun aDecoderNearlyThereIsntGoneBackFrom() {
        assertFalse(KeyframeResume.isWorthIt(2_000L, 60f, 1080, 115, 600L))
        assertEquals(0L, KeyframeResume.getRemainingMs(2_000L, 60f, 1080, 130, 600L))
    }

    /**
     * NBFFQG45 G1hi8wvhDjk: an Amlogic box's AV1 decoder gave a 1080p25 resume's first 14 frames at 4.5 ms each, then 13 ms each. Paced
     * by them, 408 ms was told left where 1.3 s was. Too few frames to tell a pace by, the usual one says it's worth going back.
     */
    @Test
    fun aDecodersFirstFramesDontTellItsPace() {
        assertEquals(546L, KeyframeResume.getRemainingMs(4_200L, 25f, 1080, 14, 63L))
        assertTrue(KeyframeResume.isWorthIt(4_200L, 25f, 1080, 14, 63L))
    }

    /**
     * A resume not gone back to is asked again once the time told left is up, and a margin
     */
    @Test
    fun aResumeIsAskedAgainOnceTheTimeToldLeftIsUp() {
        assertEquals(408L + KeyframeResume.RECHECK_MARGIN_MS, KeyframeResume.getRecheckDelayMs(408L))
        assertEquals(KeyframeResume.RECHECK_MARGIN_MS, KeyframeResume.getRecheckDelayMs(-5L))
    }

    /**
     * A video that doesn't tell its frame rate is taken for 30 a second
     */
    @Test
    fun aVideoWithNoFrameRateIsTakenForThirty() {
        assertEquals(360L, KeyframeResume.getRemainingMs(2_000L, -1f, 1080, 0, 0L))
        assertTrue(KeyframeResume.isWorthIt(4_000L, -1f, -1, 0, 0L))
    }
}
