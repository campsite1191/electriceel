package com.campsite1191.cove.manager

import android.content.Context
import java.util.concurrent.atomic.AtomicLong
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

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
        VideoClientPicks.resetForTesting(contextValue, VideoClientPicks.Clock { mNow.get() })
    }

    @After
    fun tearDown() {
        VideoClientPicks.resetForTesting(contextValue, null)
    }

    @Test
    fun aVideoMovedIsAskedOfItsClient() {
        VideoClientPicks.remember(contextValue, "t4P-Axqv6GA", "TV_SAMSUNG")

        assertEquals("TV_SAMSUNG", VideoClientPicks.get(contextValue, "t4P-Axqv6GA"))
        assertNull(VideoClientPicks.get(contextValue, "another"))
    }

    /**
     * The client failed the video (H8ZP1GPV: TV_SAMSUNG answered 503 to every segment): that video's only
     */
    @Test
    fun aClientThatFailedItIsForgotten() {
        VideoClientPicks.remember(contextValue, "Hf-CqpBeDs0", "TV_SAMSUNG")
        VideoClientPicks.remember(contextValue, "another", "VISIONOS")

        VideoClientPicks.forget(contextValue, "Hf-CqpBeDs0")

        assertNull(VideoClientPicks.get(contextValue, "Hf-CqpBeDs0"))
        assertEquals("VISIONOS", VideoClientPicks.get(contextValue, "another"))
    }

    @Test
    fun aWeekOnItsForgotten() {
        VideoClientPicks.remember(contextValue, "t4P-Axqv6GA", "TV_SAMSUNG")

        mNow.addAndGet(VideoClientPicks.KEEP_MS + 1)

        assertNull(VideoClientPicks.get(contextValue, "t4P-Axqv6GA"))
    }

    @Test
    fun theOldestIsLeftOut() {
        for (i in 0 until VideoClientPicks.MAX_VIDEOS) {
            VideoClientPicks.remember(contextValue, "video$i", "TV_SAMSUNG")
            mNow.incrementAndGet()
        }

        VideoClientPicks.remember(contextValue, "newest", "VISIONOS")

        assertNull(VideoClientPicks.get(contextValue, "video0"))
        assertEquals("TV_SAMSUNG", VideoClientPicks.get(contextValue, "video1"))
        assertEquals("VISIONOS", VideoClientPicks.get(contextValue, "newest"))
    }

    private val contextValue: Context get() = RuntimeEnvironment.getApplication()
}
