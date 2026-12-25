package com.campsite1191.cove.playback.exoplayer.other

import android.content.Context
import android.content.SharedPreferences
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

/**
 * 27XPFNZC and Y36K953Z, runs apart: AV1 and AVC 1080p50 dropped frames on that Sansui at 1.5x, each run paying two videos of drops to
 * learn it again. Kept across runs, by codec, size and the rate it's decoded at (the video's times the speed: none dropped at 1x).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class FrameDropCodecsTest {
    private val now = longArrayOf(1_800_000_000_000L)

    @Before
    fun setUp() {
        FrameDropCodecs.clock = { now[0] }
        FrameDropCodecs.resetForTesting()
    }

    @After
    fun tearDown() {
        FrameDropCodecs.clock = { System.currentTimeMillis() }
    }

    @Test
    fun aKindIsItsCodecSizeAndFrameRate() {
        assertEquals("av1 1080p50", AV1_1080P50)
        assertEquals("avc 1080p30", FrameDropCodecs.kindOf("avc", 1080, 29.97f, 1f))
    }

    /**
     * 0HCC641V: a 1080p50 video at 1.5x is 75 frames a second to decode, its drops aren't the 1x video's (27XPFNZC: none at 1x)
     */
    @Test
    fun aKindIsTheRateItsDecodedAt() {
        assertEquals("av1 1080p75", FrameDropCodecs.kindOf("av1", 1080, 50f, 1.5f))
        assertEquals("vp9 1080p63", FrameDropCodecs.kindOf("vp9", 1080, 50f, 1.25f))
        // Not known: the normal speed
        assertEquals("av1 1080p50", FrameDropCodecs.kindOf("av1", 1080, 50f, 0f))
    }

    @Test
    fun theVideosOfAKindAreCounted() {
        assertEquals(0, FrameDropCodecs.count(contextValue, AV1_1080P50))
        FrameDropCodecs.add(contextValue, AV1_1080P50, "1YKvmLD3QW4")
        FrameDropCodecs.add(contextValue, AV1_1080P50, "g1T4NT2f_dA")

        assertEquals(2, FrameDropCodecs.count(contextValue, AV1_1080P50))
        assertEquals(0, FrameDropCodecs.count(null, AV1_1080P50))
    }

    /**
     * What the apps before kept by the video's own frame rate wasn't known to be of 1x: it's cleared, not read
     */
    @Test
    fun theKindsKeptByTheVideosFrameRateAreCleared() {
        val old: SharedPreferences = contextValue.getSharedPreferences("frame_drop_codecs", Context.MODE_PRIVATE)
        old.edit().putString(AV1_1080P50, "1YKvmLD3QW4:${now[0]},g1T4NT2f_dA:${now[0]}").commit()

        assertFalse(FrameDropCodecs.hasDropped(contextValue, AV1_1080P50))
        assertTrue(old.all.isEmpty())
    }

    /**
     * What the apps before kept counted the drops of a device that held too: a start's burst at a 0.5-1.1 s main-thread hold put VP9
     * and AVC 720p60 here (A82ZMX0Z #9-#12, #15). It's cleared once, not read; what's kept since is read in the next run.
     */
    @Test
    fun theKindsKeptWithTheDropsOfADeviceThatHeldAreClearedOnce() {
        val old: SharedPreferences = contextValue.getSharedPreferences("frame_drop_rates", Context.MODE_PRIVATE)
        old.edit().putString(AV1_1080P50, "1YKvmLD3QW4:${now[0]},g1T4NT2f_dA:${now[0]}").commit()

        assertFalse(FrameDropCodecs.hasDropped(contextValue, AV1_1080P50))
        assertTrue(old.all.isEmpty())

        FrameDropCodecs.add(contextValue, AV1_1080P50, "1YKvmLD3QW4")
        // Another run of the app
        FrameDropCodecs.resetForTesting()

        assertTrue(FrameDropCodecs.hasDropped(contextValue, AV1_1080P50))
    }

    @Test
    fun eachVideoCountsOnce() {
        assertEquals(1, FrameDropCodecs.add(contextValue, AV1_1080P50, "1YKvmLD3QW4"))
        assertEquals(1, FrameDropCodecs.add(contextValue, AV1_1080P50, "1YKvmLD3QW4"))
        assertEquals(2, FrameDropCodecs.add(contextValue, AV1_1080P50, "g1T4NT2f_dA"))
        assertTrue(FrameDropCodecs.hasDropped(contextValue, AV1_1080P50))
        assertFalse(FrameDropCodecs.hasDropped(contextValue, FrameDropCodecs.kindOf("vp9", 1080, 50f, 1f)))
    }

    /**
     * FBHSKBXY #1: VP9 720p dropped at 2.05x, then at 2.15x its kind had no history. A decoder that drops at a rate drops at higher ones,
     * not at lower ones (27XPFNZC: none at 1x).
     */
    @Test
    fun dropsAtARateCountAtHigherRates() {
        FrameDropCodecs.add(contextValue, FrameDropCodecs.kindOf("vp9", 720, 30f, 2.05f), "NBePim5sHNQ")

        assertEquals(1, FrameDropCodecs.count(contextValue, FrameDropCodecs.kindOf("vp9", 720, 30f, 2.15f)))
        assertEquals(0, FrameDropCodecs.count(contextValue, FrameDropCodecs.kindOf("vp9", 720, 30f, 1f)))
        assertEquals(0, FrameDropCodecs.count(contextValue, FrameDropCodecs.kindOf("avc", 720, 30f, 2.15f)))
        // A bigger size of the codec at a rate no lower drops too (see dropsAtARateCountAtBiggerSizesOfTheCodec)
        assertEquals(1, FrameDropCodecs.count(contextValue, FrameDropCodecs.kindOf("vp9", 1080, 30f, 2.15f)))
        assertEquals(0, FrameDropCodecs.count(contextValue, FrameDropCodecs.kindOf("vp9", 480, 30f, 2.15f)))
        // The same video at both counts once
        assertEquals(1, FrameDropCodecs.add(contextValue, FrameDropCodecs.kindOf("vp9", 720, 30f, 2.15f), "NBePim5sHNQ"))
        assertEquals(2, FrameDropCodecs.add(contextValue, FrameDropCodecs.kindOf("vp9", 720, 30f, 2.15f), "djYK6lMheNs"))
    }

    /**
     * QERERR7C: AV1 720p dropped at 2x ("av1 720p120"), and the next run went straight to AV1 1440p at 2x ("av1 1440p120", no history).
     * A bigger size of the codec doesn't keep up at a rate a smaller one dropped at; a smaller size may, and another codec is its own.
     */
    @Test
    fun dropsAtARateCountAtBiggerSizesOfTheCodec() {
        FrameDropCodecs.add(contextValue, FrameDropCodecs.kindOf("av1", 720, 60f, 2f), "A0pu-h9qjDc")

        assertEquals(1, FrameDropCodecs.count(contextValue, FrameDropCodecs.kindOf("av1", 1440, 60f, 2f)))
        assertEquals(1, FrameDropCodecs.count(contextValue, FrameDropCodecs.kindOf("av1", 2160, 60f, 2.5f)))
        assertEquals(0, FrameDropCodecs.count(contextValue, FrameDropCodecs.kindOf("av1", 480, 60f, 2f)))
        assertEquals(0, FrameDropCodecs.count(contextValue, FrameDropCodecs.kindOf("av1", 1440, 60f, 1f)))
        assertEquals(0, FrameDropCodecs.count(contextValue, FrameDropCodecs.kindOf("vp9", 1440, 60f, 2f)))
        assertTrue(FrameDropCodecs.hasVideo(contextValue, FrameDropCodecs.kindOf("av1", 1440, 60f, 2f), "A0pu-h9qjDc"))
        assertFalse(FrameDropCodecs.hasVideo(contextValue, FrameDropCodecs.kindOf("av1", 1440, 60f, 2f), "TIJtak4XU94"))
    }

    /**
     * The latest few of a kind are kept
     */
    @Test
    fun aKindKeepsItsLatestVideos() {
        for (i in 0 until FrameDropCodecs.MAX_VIDEOS + 3) {
            now[0] += 1_000
            FrameDropCodecs.add(contextValue, AV1_1080P50, "video$i")
        }

        assertEquals(
            FrameDropCodecs.MAX_VIDEOS,
            FrameDropCodecs.add(contextValue, AV1_1080P50, "video" + (FrameDropCodecs.MAX_VIDEOS + 2))
        )
    }

    /**
     * Long ago, it's tried again (e.g. a firmware update mended the decoder)
     */
    @Test
    fun dropsLongAgoAreForgotten() {
        FrameDropCodecs.add(contextValue, AV1_1080P50, "1YKvmLD3QW4")
        now[0] += FrameDropCodecs.KEEP_MS + 1

        assertFalse(FrameDropCodecs.hasDropped(contextValue, AV1_1080P50))
        assertEquals(1, FrameDropCodecs.add(contextValue, AV1_1080P50, "g1T4NT2f_dA"))
    }

    /**
     * Past MAX_KINDS, the kind whose latest drops are the oldest goes
     */
    @Test
    fun theStalestKindGoesPastTheLimit() {
        for (i in 0 until FrameDropCodecs.MAX_KINDS) {
            now[0] += 1_000
            FrameDropCodecs.add(contextValue, FrameDropCodecs.kindOf("av1", 1080 + i, 50f, 1f), "video")
        }

        now[0] += 1_000
        FrameDropCodecs.add(contextValue, "$AV1_1080P50 new", "video")

        assertFalse(FrameDropCodecs.hasDropped(contextValue, FrameDropCodecs.kindOf("av1", 1080, 50f, 1f)))
        assertTrue(FrameDropCodecs.hasDropped(contextValue, FrameDropCodecs.kindOf("av1", 1081, 50f, 1f)))
        assertTrue(FrameDropCodecs.hasDropped(contextValue, "$AV1_1080P50 new"))
    }

    private val contextValue: Context get() = RuntimeEnvironment.getApplication()

    private companion object {
        val AV1_1080P50 = FrameDropCodecs.kindOf("av1", 1080, 50f, 1f)
    }
}
