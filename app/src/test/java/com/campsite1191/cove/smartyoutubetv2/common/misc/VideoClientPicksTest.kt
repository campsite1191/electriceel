package com.campsite1191.cove.manager

import android.content.Context

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import java.util.concurrent.atomic.AtomicLong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

/**
 * The client a refused video was moved to, remembered for when it's opened again (89HAAW4J, XWR8QQN7, F0SVV9N8: one video refused by
 * TV in four runs, relearned each time)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class VideoClientPicksTest {
    private val mNow = AtomicLong(1_000_000L)

    @Before
    fun setUp() {
        VideoClientPicks.resetForTesting(getContext(), VideoClientPicks.Clock { mNow.get() })
    }

    @After
    fun tearDown() {
        VideoClientPicks.resetForTesting(getContext(), null)
    }

    @Test
    fun aVideoMovedIsAskedOfItsClient() {
        VideoClientPicks.remember(getContext(), "t4P-Axqv6GA", "TV_SAMSUNG")

        assertEquals("TV_SAMSUNG", VideoClientPicks.get(getContext(), "t4P-Axqv6GA"))
        assertNull(VideoClientPicks.get(getContext(), "another"))
    }

    /**
     * The client failed the video (H8ZP1GPV: TV_SAMSUNG answered 503 to every segment): that video's only
     */
    @Test
    fun aClientThatFailedItIsForgotten() {
        VideoClientPicks.remember(getContext(), "Hf-CqpBeDs0", "TV_SAMSUNG")
        VideoClientPicks.remember(getContext(), "another", "VISIONOS")

        VideoClientPicks.forget(getContext(), "Hf-CqpBeDs0")

        assertNull(VideoClientPicks.get(getContext(), "Hf-CqpBeDs0"))
        assertEquals("VISIONOS", VideoClientPicks.get(getContext(), "another"))
    }

    @Test
    fun aWeekOnItsForgotten() {
        VideoClientPicks.remember(getContext(), "t4P-Axqv6GA", "TV_SAMSUNG")

        mNow.addAndGet(VideoClientPicks.KEEP_MS + 1)

        assertNull(VideoClientPicks.get(getContext(), "t4P-Axqv6GA"))
    }

    @Test
    fun theOldestIsLeftOut() {
        for (i in 0 until VideoClientPicks.MAX_VIDEOS) {
            VideoClientPicks.remember(getContext(), "video$i", "TV_SAMSUNG")
            mNow.incrementAndGet()
        }

        VideoClientPicks.remember(getContext(), "newest", "VISIONOS")

        assertNull(VideoClientPicks.get(getContext(), "video0"))
        assertEquals("TV_SAMSUNG", VideoClientPicks.get(getContext(), "video1"))
        assertEquals("VISIONOS", VideoClientPicks.get(getContext(), "newest"))
    }

    private fun getContext(): Context = RuntimeEnvironment.getApplication()
}
