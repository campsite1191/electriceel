package com.campsite1191.cove.ui.browse

import com.campsite1191.cove.model.Video
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedFilterTest {
    @Test
    fun feedFilterPredicatesMatchExpectedVideos() {
        val normal = Video().apply { isShorts = false; isLive = false; percentWatched = 0f }
        val watched = Video().apply { isShorts = false; isLive = false; percentWatched = 55f }
        val short = Video().apply { isShorts = true; isLive = false; percentWatched = 0f }
        val live = Video().apply { isShorts = false; isLive = true; percentWatched = 0f }

        assertTrue(FeedFilter.ALL.matches(normal))
        assertTrue(FeedFilter.ALL.matches(watched))
        assertTrue(FeedFilter.ALL.matches(short))
        assertTrue(FeedFilter.ALL.matches(live))

        assertTrue(FeedFilter.VIDEOS.matches(normal))
        assertFalse(FeedFilter.VIDEOS.matches(short))
        assertFalse(FeedFilter.VIDEOS.matches(live))

        assertTrue(FeedFilter.SHORTS.matches(short))
        assertFalse(FeedFilter.SHORTS.matches(normal))

        assertTrue(FeedFilter.UNWATCHED.matches(normal))
        assertFalse(FeedFilter.UNWATCHED.matches(watched))

        assertTrue(FeedFilter.LIVE.matches(live))
        assertFalse(FeedFilter.LIVE.matches(normal))
    }
}
