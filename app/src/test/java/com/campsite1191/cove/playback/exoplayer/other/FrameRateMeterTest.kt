package com.campsite1191.cove.playback.exoplayer.other

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import com.campsite1191.cove.util.Utils
import kotlin.random.Random
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class FrameRateMeterTest {
    @After
    fun tearDown() {
        FrameRateMeter.updateOnMeasured(null)
        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    /**
     * A WebM's frame times are whole ms: 59.94 against 60 is 3 ms in 3 s, so it's timed over 3 s
     */
    @Test
    fun a5994VideoOfWholeMsIsTimedOver3Seconds() {
        val meter = FrameRateMeter()

        queue(meter, FORMAT_60, NTSC_60, 0, 170, true, false)

        assertEquals(0f, meter.getFrameRate("299", 60f), 0f) // 2.8 s

        queue(meter, FORMAT_60, NTSC_60, 170, 200, true, false)

        assertEquals(59.94f, meter.getFrameRate("299", 60f), 0f)
    }

    @Test
    fun a60VideoOfWholeMsIsTimedAs60() {
        val meter = FrameRateMeter()

        queue(meter, FORMAT_60, 60f, 0, 200, true, false)

        assertEquals(60f, meter.getFrameRate("299", 60f), 0f)
    }

    /**
     * Finer times (e.g. an MP4's) are timed over 1 s, B-frames coming before the frames they're shown after
     */
    @Test
    fun a5994VideoWithBFramesIsTimedOverASecond() {
        val meter = FrameRateMeter()

        queue(meter, FORMAT_60, NTSC_60, 0, 50, false, true)

        assertEquals(0f, meter.getFrameRate("299", 60f), 0f)

        queue(meter, FORMAT_60, NTSC_60, 50, 80, false, true)

        assertEquals(59.94f, meter.getFrameRate("299", 60f), 0f)
    }

    /**
     * Over a long run the frames a B-frame is shown before aren't missed either: 2 of 2,000 missed took 60 fps for 59.94, then back
     */
    @Test
    fun a60VideoWithBFramesStays60OverALongRun() {
        val told = ArrayList<Float>()
        val meter = FrameRateMeter()
        FrameRateMeter.updateOnMeasured { told.add(meter.getFrameRate("299", 60f)) }

        for (i in 0 until 3_000 step 100) {
            queue(meter, FORMAT_60, 60f, i, i + 100, false, true)
            ShadowLooper.idleMainLooper()
        }

        assertEquals(listOf(60f), told)
    }

    @Test
    fun theFilmAndTvRatesAreTimed() {
        val rates = floatArrayOf(NTSC_24, 24f, 25f, NTSC_30, 30f, 50f, 60f)
        val expected = floatArrayOf(23.976f, 24f, 25f, 29.97f, 30f, 50f, 60f)

        for (i in rates.indices) {
            val meter = FrameRateMeter()
            queue(meter, FORMAT_60, rates[i], 0, Math.round(rates[i] * 3.5f), true, true)

            assertEquals(expected[i], meter.getFrameRate("299", 60f), 0f)
        }
    }

    /**
     * Frames before the first keyframe (e.g. ones a frame shown after it came before) aren't timed
     */
    @Test
    fun theTimingStartsAtAKeyframe() {
        val meter = FrameRateMeter()
        // Before the keyframe at 0: would be 2 frames too many
        meter.onSampleQueued(500_000L, 0, FORMAT_60)
        meter.onSampleQueued(600_000L, 0, FORMAT_60)

        queue(meter, FORMAT_60, NTSC_60, 0, 80, false, false)

        assertEquals(59.94f, meter.getFrameRate("299", 60f), 0f)
    }

    @Test
    fun eachFormatIsTimedOnItsOwn() {
        val meter = FrameRateMeter()

        for (i in 0 until 80) {
            queue(meter, FORMAT_60, NTSC_60, i, i + 1, false, false)

            if (i < 40) {
                queue(meter, FORMAT_30, 30f, i, i + 1, false, false)
            }
        }

        assertEquals(59.94f, meter.getFrameRate("299", 60f), 0f)
        assertEquals(30f, meter.getFrameRate("134", 30f), 0f)
    }

    /**
     * The frames of the format after a gap (e.g. it loaded again from later on) aren't timed with the ones before: 0.6 s, then from 10 s
     */
    @Test
    fun aGapStartsTheTimingAgain() {
        val meter = FrameRateMeter()
        queue(meter, FORMAT_60, NTSC_60, 0, 36, false, false)

        queue(meter, FORMAT_60, NTSC_60, 600, 680, false, false) // from 10 s

        assertEquals(59.94f, meter.getFrameRate("299", 60f), 0f)
    }

    /**
     * After a seek, or frames let go to be loaded again, the timing starts again: the frames loaded again aren't counted twice
     */
    @Test
    fun aResetStartsTheTimingAgain() {
        val meter = FrameRateMeter()
        queue(meter, FORMAT_60, NTSC_60, 0, 50, false, false)

        meter.onReset()
        queue(meter, FORMAT_60, NTSC_60, 0, 80, false, false)

        assertEquals(59.94f, meter.getFrameRate("299", 60f), 0f)
    }

    /**
     * The rates known stay: the formats', whatever time they're played from
     */
    @Test
    fun aResetKeepsTheRatesKnown() {
        val meter = FrameRateMeter()
        queue(meter, FORMAT_60, NTSC_60, 0, 80, false, false)

        meter.onReset()

        assertEquals(59.94f, meter.getFrameRate("299", 60f), 0f)
    }

    /**
     * Frames 13 to 17 ms apart: about 66.7 fps, of no common rate (e.g. a variable one)
     */
    @Test
    fun aRateOfNoCommonOneIsntDecided() {
        val meter = FrameRateMeter()
        val random = Random(1)
        var timeUs = 0L

        for (i in 0 until 400) {
            meter.onSampleQueued(timeUs, if (i % GOP == 0) C.BUFFER_FLAG_KEY_FRAME else 0, FORMAT_60)
            timeUs += 13_000 + random.nextInt(4_000)
        }

        assertEquals(0f, meter.getFrameRate("299", 60f), 0f)
    }

    /**
     * A video's formats are made from one source: the rate timed for one told as 60 fps is the one of another told as 60 (e.g. the
     * 720p of the 1080p), not of one told as 30, nor of one of unknown rate
     */
    @Test
    fun aRateTimedIsTakenForAnotherFormatToldAtTheSameRate() {
        val meter = FrameRateMeter()
        queue(meter, FORMAT_60, NTSC_60, 0, 80, false, false)

        assertEquals(59.94f, meter.getFrameRate("298", 60f), 0f)
        assertEquals(0f, meter.getFrameRate("134", 30f), 0f)
        assertEquals(0f, meter.getFrameRate("160", -1f), 0f)
    }

    @Test
    fun theListenerIsToldOnceARateIsKnown() {
        val told = ArrayList<Boolean>()
        FrameRateMeter.updateOnMeasured { told.add(true) }
        val meter = FrameRateMeter()

        queue(meter, FORMAT_60, NTSC_60, 0, 80, false, false)
        ShadowLooper.idleMainLooper()
        queue(meter, FORMAT_60, NTSC_60, 80, 300, false, false)
        ShadowLooper.idleMainLooper()

        assertEquals(1, told.size)
    }

    @Test
    fun aRateIsSnappedToACommonOneNearIt() {
        assertEquals(59.94f, FrameRateMeter.snap(59.95f), 0f)
        assertEquals(60f, FrameRateMeter.snap(59.99f), 0f)
        assertEquals(23.976f, FrameRateMeter.snap(23.98f), 0f)
        // 59.97: as near 59.94 as 60, not taken for either
        assertEquals(0f, FrameRateMeter.snap(59.97f), 0f)
        assertEquals(0f, FrameRateMeter.snap(55f), 0f)
    }

    /**
     * Queues frames from..until (not it) of the rate, a keyframe every GOP of them
     *
     * @param wholeMs the times in whole ms, as a WebM's
     * @param bFrames each two frames after a keyframe or P-frame come after the next P-frame, as AVC's B-frames
     */
    private fun queue(meter: FrameRateMeter, format: Format, rate: Float, from: Int, until: Int, wholeMs: Boolean, bFrames: Boolean) {
        for (i in from until until) {
            var frame = i

            if (bFrames && i % GOP != 0) {
                // Decode order 0, 3, 1, 2, 6, 4, 5, ...: within a GOP, the P-frame first
                val group = (i - 1) % GOP / 3 * 3 + 1 + i / GOP * GOP
                val index = (i - 1) % GOP % 3
                frame = if (index == 0) Math.min(group + 2, i / GOP * GOP + GOP - 1) else group + index - 1
            }

            val timeUs = frame * 1_000_000.0 / rate
            val time = if (wholeMs) Math.round(timeUs / 1_000) * 1_000 else Math.round(timeUs)
            meter.onSampleQueued(time, if (frame % GOP == 0) C.BUFFER_FLAG_KEY_FRAME else 0, format)
        }
    }

    private companion object {
        private val NTSC_60 = 60_000f / 1_001f
        private val NTSC_30 = 30_000f / 1_001f
        private val NTSC_24 = 24_000f / 1_001f

        /**
         * Told as 60 fps, as YouTube tells 59.94 too
         */
        private val FORMAT_60 = videoFormat("299", 60f)
        private val FORMAT_30 = videoFormat("134", 30f)

        /**
         * A keyframe every this many frames
         */
        private const val GOP = 120

        private fun videoFormat(id: String, frameRate: Float): Format = Format.Builder().setId(id).setSampleMimeType(MimeTypes.VIDEO_H264).setCodecs(null).setAverageBitrate(Format.NO_VALUE).setMaxInputSize(Format.NO_VALUE).setWidth(1920).setHeight(1080).setFrameRate(frameRate).build()
    }
}
