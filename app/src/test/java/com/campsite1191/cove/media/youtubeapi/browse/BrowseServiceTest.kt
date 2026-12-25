package com.campsite1191.cove.media.youtubeapi.browse

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
@RunWith(RobolectricTestRunner::class)
class BrowseServiceTest {
    private lateinit var mBrowseService: BrowseService

    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")
        ShadowLog.stream = System.out // catch Log class output
        RetrofitOkHttpHelper.authHeaders["Authorization"] = TestHelpers.authorizationValue
        RetrofitOkHttpHelper.disableCompression = true
        mBrowseService = BrowseService()
    }

    @Ignore("Shorts may be removed by the user")
    @Test
    fun testThatShortsNotEmpty() {
        val sections = mBrowseService.homeValue

        val shorts = sections?.first?.get(1)

        assertTrue("Shorts not empty", shorts?.mediaItems?.isNotEmpty() == true)
    }

    @Test
    fun testThatHomeContainsFeedbackTokens() {
        val sections = mBrowseService.homeValue

        val home = sections?.first?.get(0)

        val mediaItem = home?.mediaItems?.first { !YouTubeHelper.isEmpty(it) } // skip ad cards

        if (mediaItem?.feedbackEndpoint == null) {
            assertTrue("Home row contains token 1", mediaItem?.feedbackToken != null)
            assertTrue("Home row contains token 2", mediaItem?.feedbackToken2 != null)
        }
    }

    @Test
    fun testThatSubscribedChannelsNotEmpty() {
        val channels = mBrowseService.subscribedChannels

        assertTrue("Channel list not empty", channels?.mediaItems?.size ?: 0 > 30)

        assertTrue(
            "Contains new content",
            channels?.mediaItems?.fold(0) { acc, mediaItem -> acc + if (mediaItem!!.hasNewContent()) 1 else 0 } ?: 0 > 3
        )

        BrowseTestHelper.checkGuideMediaItem(channels?.mediaItems?.getOrNull(0)!!)
    }

    @Test
    fun testThatChannelSortingOptionsNotEmpty() {
        val sorting = mBrowseService.getChannelSortingOptions(TestHelpers.CHANNEL_ID_3)

        assertTrue("Has sorting entries", (sorting?.size ?: 0) == 3)
        assertTrue("Has continuations", sorting?.mapNotNull { it?.nextPageKey }?.size == 3)

        val continueGroup = mBrowseService.continueGroup(sorting?.firstOrNull())
        assertTrue("Can continue", (continueGroup?.mediaItems?.size ?: 0) > 3)
    }

    @Test
    fun testThatChannelSearchNotEmpty() {
        val search = mBrowseService.getChannelSearch(TestHelpers.CHANNEL_ID_3, "army now")

        assertTrue("Has items", (search?.mediaItems?.size ?: 0) > 3)
    }

    @Test
    fun testThatWatchLaterIdsAreLoaded() {
        // The test account's Watch later might be empty
        val ids = mBrowseService.watchLaterVideoIds

        assertTrue("Loaded", ids != null)
        assertTrue("Only video ids", ids?.all { it.length == 11 } == true)
    }

    @Test
    fun testThatPlaylistIdsAreReadPastTheFirstPage() {
        // A public playlist of 183 videos, opened as a channel. The TV pages have 15.
        val ids = mBrowseService.getPlaylistVideoIds("VLPLFgquLnL59alCl_2TQvOiD5Vgm1hCaGSI")

        assertTrue("Every page is read", (ids?.size ?: 0) > 100)
        assertTrue("Only video ids", ids?.all { it.length == 11 } == true)
        assertTrue("No duplicates across the pages", ids?.size == ids?.toSet()?.size)
    }
}
