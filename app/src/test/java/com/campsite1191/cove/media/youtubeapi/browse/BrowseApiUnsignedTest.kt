package com.campsite1191.cove.media.youtubeapi.browse

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.youtubeapi.browse.gen.*
import com.campsite1191.cove.media.youtubeapi.browse.gen.BrowseResult
import com.campsite1191.cove.media.youtubeapi.browse.gen.BrowseResultTV
import com.campsite1191.cove.media.youtubeapi.browse.gen.GuideResult
import com.campsite1191.cove.media.youtubeapi.browse.gen.ReelContinuationResult
import com.campsite1191.cove.media.youtubeapi.browse.gen.ReelResult
import com.campsite1191.cove.media.youtubeapi.browse.gen.ReelWatchEndpoint
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.models.gen.feedbackTokenProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.feedbackToken2
import com.campsite1191.cove.media.youtubeapi.common.models.gen.paramsProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.titleProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.isLive
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.MediaGroupOptions
import com.campsite1191.cove.media.youtubeapi.next.gen.continuationToken
import com.campsite1191.cove.media.youtubeapi.next.gen.items
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
@RunWith(RobolectricTestRunner::class)
class BrowseApiUnsignedTest {
    /**
     * Authorization should be updated each hour
     */
    private lateinit var mService: BrowseApi

    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")
        ShadowLog.stream = System.out // catch Log class output
        mService = RetrofitHelper.create(BrowseApi::class.java)
        RetrofitOkHttpHelper.authHeaders.clear()
        RetrofitOkHttpHelper.disableCompression = true
    }

    @Ignore("Needs setup")
    @Test
    fun testThatHomeNotEmpty() {
        val home = homeValue

        assertNotNull("Contains videos", home?.items?.getOrNull(0))
    }

    @Ignore("Needs setup")
    @Test
    fun testThatHomeCanBeContinued() {
        val home = homeValue

        assertNotNull("Contains continuation token", home?.continuationToken)

        checkContinuationWeb(home?.continuationToken)
    }

    @Ignore("Needs setup")
    @Test
    fun testThatHomeContainsAllTokens() {
        val home = homeValue

        val item = home?.items?.firstOrNull { it?.feedbackTokenProp != null }

        assertNotNull("Home contains feedback token 1", item?.feedbackTokenProp)
        assertNotNull("Home contains feedback token 2", item?.feedbackToken2)
    }

    @Ignore("Needs setup")
    @Test
    fun testThatHomeContainsSections() {
        val home = homeValue

        val sections = home?.sections
        val tabs = home?.tabs
        val chips = home?.chips

        val section = sections?.firstOrNull()
        val tab = tabs?.firstOrNull()
        val chip = chips?.firstOrNull()

        assertTrue("Result contains either sections, tabs or chips", section != null || tab != null || chip != null)

        if (section != null) {
            assertNotNull("Section contains title", section.titleProp)
            assertNotNull("Section contains items", section.items?.firstOrNull())
        }

        if (tab != null) {
            // assertNotNull("Section contains title", tab.getTitle())
            assertNotNull("Section contains items", tab.items?.firstOrNull())
        }

        if (chip != null) {
            assertNotNull("Section contains title", chip.titleProp)
            assertNotNull("Section contains items", chip.continuationToken != null)
        }
    }

    @Ignore("Needs setup")
    @Test
    fun testThatChipsCanBeContinued() {
        val home = homeValue

        val chips = home?.chips

        assertNotNull("Contains chips", chips)

        val chip = chips?.getOrNull(2) // first chip is empty, second one is Posts

        assertNotNull("Chip has title", chip?.titleProp)

        checkContinuationWeb(chip?.continuationToken, false) // Chips usually don't support multiple continuation
    }

    @Ignore("Doesn't contains chips")
    @Test
    fun testThatAltHomeNotEmpty() {
        val home = getAltHome()

        assertNotNull("Contains videos", home?.items?.getOrNull(0))
    }

    @Test
    fun testThatSportsNotEmpty() {
        val sports = sports

        assertNotNull("Contains sections", sports?.shelves)
        assertNotNull("Contains title", sports?.shelves?.firstOrNull()?.titleProp)
        assertNotNull("Contains content", sports?.shelves?.firstOrNull()?.items)
    }

    @Test
    fun testThatSportsCanBeContinued() {
        val sports = sports

        // recommended
        val nextPageKey = sports?.shelves?.lastOrNull()?.continuationToken

        checkContinuationTV(nextPageKey, true)
    }

    @Ignore("Don't work anymore")
    @Test
    fun testThatGuideNotEmpty() {
        val guide = getGuide()

        assertTrue("Guide contains channels", guide?.firstSubs?.isNotEmpty() == true)
        assertTrue("Guide collapse contains channels", guide?.collapsibleSubs?.size ?: 0 > 20)
    }

    @Test
    fun testThatReelsNotEmpty() {
        val reel = getReel()

        testFirstReelResult(reel)
    }

    @Test
    fun testThatReelDetailsNotEmpty() {
        val reels = getReel()

        val continuation = getReelContinuation(reels?.continuationToken)

        testReelContinuation(continuation)

        val next = getReelContinuation(continuation?.continuationToken)

        testReelContinuation(next)
    }

    @Ignore("Don't work anymore")
    @Test
    fun testLikedMusicNotEmpty() {
        val likedMusic = likedMusic

        assertNotNull("List not empty", likedMusic?.items)
        assertNotNull("List has title", likedMusic?.titleProp)
    }

    @Test
    fun testNewMusicNotEmpty() {
        val newMusic = newMusicAlbums

        assertNotNull("List not empty", newMusic?.items)
        assertNotNull("List has title", newMusic?.titleProp)
    }

    @Test
    fun testThatChannelTabsNotEmpty() {
        val home = getChannelHome(TestHelpers.CHANNEL_ID_3)

        val firstTab = home?.tabs?.get(0)

        assertNotNull("Tab has param", firstTab?.paramsProp)
    }

    @Test
    fun testThatChannelVideosTabNotEmpty() {
        val videos = getChannelVideos("UC1vCu8GeDC7_UfY7PKqsAzg")

        assertTrue("Contains videos", videos?.items?.size ?: 0 > 10)
        assertNotNull("Has continuation", videos?.continuationToken)
    }

    @Test
    fun testThatChannelLiveTabNotEmpty() {
        val videos = getChannelLive("UCjLdcql-zKjeviGljM1RMHA")

        assertTrue("Contains videos", videos?.items?.filter { it?.isLive() == true }?.size ?: 0 > 1)
        assertNotNull("Has continuation", videos?.continuationToken)
    }

    @Test
    fun testThatChannelLiveTabEmpty() {
        val videos = getChannelLive(TestHelpers.CHANNEL_ID_3)

        assertTrue("Contains videos", videos?.items?.filter { it?.isLive() == true }?.size ?: 0 == 0)
    }

    @Test
    fun testThatChannelHomeTabNotEmpty() {
        val result = getChannelHome(TestHelpers.CHANNEL_ID_2)

        val firstShelve = result?.nestedShelves?.get(0)
        // assertNotNull("Contains title", firstShelve?.getTitle())
        assertNotNull("Contains nested items", firstShelve?.items)
    }

    @Test
    fun testThatChannelReleasesTabNotEmpty() {
        val result = getChannelReleases(TestHelpers.CHANNEL_ID_3)

        val first = result?.items?.getOrNull(0)

        assertNotNull("Contains title", result?.titleProp)
        assertNotNull("Contains items", first?.titleProp)
    }

    @Test
    fun testThatChannelVideosNotEmpty() {
        val channelId = "UCkjot4p29KLU0pwc0srHeGg" // Till Lindemann all videos

        val videos = getChannelVideos(channelId)

        assertTrue("Playlist not empty", (videos?.items?.size ?: 0) > 0)
    }

    @Test
    fun testThatChannelVideosHasContinuation() {
        val channelId = "UCkjot4p29KLU0pwc0srHeGg" // Till Lindemann all videos

        val videos = getChannelVideos(channelId)

        assertNotNull("Playlist has continuation", videos?.continuationToken)

        checkContinuationWeb(videos?.continuationToken)
    }

    @Test
    fun testThatChannelSearchNotEmpty() {
        val channelId = TestHelpers.CHANNEL_ID_3

        val videos = getChannelSearch(channelId, "in the army now")

        assertTrue("Has content", (videos?.items?.size ?: 0) > 5)
    }

    @Test
    fun testThatPlaylistNotEmpty() {
        // Starfield songs
        val channelId = "VLPL3irMzbdU-v1liRStfWBD9i9i3AvmLpY5"

        val videos = getChannelPlaylist(channelId)

        assertNotNull("Not empty", videos?.items)
        // assertNotNull("Has title", videos?.getTitle())
    }

    @Test
    fun testChannelTopicContinuation() {
        // World of tanks recently uploaded
        val browse = mService.getBrowseResult(BrowseApiHelper.getChannelQuery(AppClient.WEB, "UC1dGjtlDiiDM0gc_ghB1nTQ", "EgZyZWNlbnQ%3D"))

        val result = RetrofitHelper.get(browse)

        assertTrue("Topic has continuation token", result?.continuationToken != null)

        val continuation =
            mService.getContinuationResult(BrowseApiHelper.getContinuationQuery(AppClient.WEB, result?.continuationToken!!))

        val continuationResult = RetrofitHelper.get(continuation)

        assertTrue("Topic can be continued", continuationResult?.items != null)
    }

    private fun testReelContinuation(continuation: ReelContinuationResult?) {
        val firstEntry = continuation?.items?.getOrNull(0)
        val details = getReelDetails(firstEntry?.videoId, firstEntry?.params)

        assertNotNull("Contains continuation", continuation?.continuationToken)

        testReelWatchEndpoint(firstEntry)
        testReelResult(details)
    }

    private fun testFirstReelResult(details: ReelResult?) {
        // Not present
        assertNotNull("Contains video id", details?.videoIdProp)
        assertNotNull("Contains thumbs", details?.thumbnailsProp)
        assertNotNull("Contains title", details?.titleProp)
        assertNotNull("Contains subtitle", details?.subtitle)
        assertNotNull("Contains continuation", details?.continuationToken)
        // assertNotNull("Contains feedback", details?.getFeedbackTokens()?.firstOrNull())
    }

    private fun testReelWatchEndpoint(firstEntry: ReelWatchEndpoint?) {
        assertNotNull("Contains video id", firstEntry?.videoIdProp)
        assertNotNull("Contains thumbs", firstEntry?.thumbnailsProp)
    }

    private fun testReelResult(details: ReelResult?) {
        // Not present
        assertNotNull("Contains title", details?.titleProp)
        assertNotNull("Contains subtitle", details?.subtitle)
        // assertNotNull("Contains feedback", details?.getFeedbackTokens()?.firstOrNull())
    }

    private fun checkContinuationWeb(token: String?, checkNextToken: Boolean = false) {
        val continuationResult = mService.getContinuationResult(BrowseApiHelper.getContinuationQuery(AppClient.WEB, token!!))

        val continuation = RetrofitHelper.get(continuationResult)

        assertNotNull("Contains items", continuation?.items?.getOrNull(0))

        if (checkNextToken) {
            assertNotNull("Contains next token", continuation?.continuationToken)
        }
    }

    private fun checkContinuationTV(token: String?, checkNextToken: Boolean = true) {
        val continuationResult = mService.getContinuationResultTV(BrowseApiHelper.getContinuationQuery(AppClient.TV, token!!))

        val continuation = RetrofitHelper.get(continuationResult)

        assertNotNull("Contains items", continuation?.items?.getOrNull(0))

        if (checkNextToken) {
            assertNotNull("Contains next token", continuation?.continuationToken)
        }
    }

    private val subscriptionsValue: BrowseResult? get() {
        val subsResult = mService.getBrowseResult(BrowseApiHelper.getSubscriptionsQuery(AppClient.WEB))

        return RetrofitHelper.get(subsResult)
    }

    private val homeValue: BrowseResult? get() {
        val homeResult = mService.getBrowseResult(BrowseApiHelper.getHomeQuery(AppClient.WEB))

        return RetrofitHelper.get(homeResult)
    }

    private fun getAltHome(): BrowseResult? {
        val homeResult = mService.getBrowseResultMobile(BrowseApiHelper.getHomeQuery(AppClient.MWEB))

        return RetrofitHelper.get(homeResult)
    }

    private fun getChannelSearch(channelId: String?, query: String?): BrowseResult? {
        val homeResult = mService.getBrowseResult(BrowseApiHelper.getChannelSearchQuery(AppClient.WEB, channelId!!, query!!))

        return RetrofitHelper.get(homeResult)
    }

    private fun getChannelVideos(channelId: String?): BrowseResult? {
        val result = mService.getBrowseResult(BrowseApiHelper.getChannelVideosQuery(AppClient.WEB, channelId!!))

        return RetrofitHelper.get(result)
    }

    private fun getChannelLive(channelId: String?): BrowseResult? {
        val result = mService.getBrowseResult(BrowseApiHelper.getChannelLiveQuery(AppClient.WEB, channelId!!))

        return RetrofitHelper.get(result)
    }

    private fun getChannelHome(channelId: String?): BrowseResult? {
        val result = mService.getBrowseResult(BrowseApiHelper.getChannelHomeQuery(AppClient.WEB, channelId!!))

        return RetrofitHelper.get(result)
    }

    private fun getChannelReleases(channelId: String?): BrowseResult? {
        val result = mService.getBrowseResult(BrowseApiHelper.getChannelReleasesQuery(AppClient.WEB, channelId!!))

        return RetrofitHelper.get(result)
    }

    private fun getChannelPlaylist(channelId: String?): BrowseResult? {
        val result = mService.getBrowseResult(BrowseApiHelper.getChannelQuery(AppClient.WEB, channelId!!))

        return RetrofitHelper.get(result)
    }

    private fun getGuide(): GuideResult? {
        val guideResult = mService.getGuideResult(BrowseApiHelper.getGuideQuery(AppClient.WEB))

        return RetrofitHelper.get(guideResult)
    }

    private val sports: BrowseResultTV? get() {
        val kidsResult = mService.getBrowseResultTV(BrowseApiHelper.getSportsQuery(AppClient.TV))

        return RetrofitHelper.get(kidsResult)
    }

    private fun getReel(): ReelResult? {
        val reelsResult = mService.getReelResult(BrowseApiHelper.reelQuery)

        return RetrofitHelper.get(reelsResult)
    }

    private val likedMusic: BrowseResult? get() {
        val result = mService.getBrowseResult(BrowseApiHelper.getLikedMusicQuery(AppClient.WEB))

        return RetrofitHelper.get(result)
    }

    private val newMusicAlbums: BrowseResult? get() {
        val result = mService.getBrowseResult(BrowseApiHelper.newMusicAlbumsQuery)

        return RetrofitHelper.get(result)
    }

    private fun getReelDetails(videoId: String?, params: String?): ReelResult? {
        val details = mService.getReelResult(BrowseApiHelper.getReelDetailsQuery(AppClient.WEB, videoId!!, params!!))

        return RetrofitHelper.get(details)
    }

    private fun getReelContinuation(sequenceParams: String?): ReelContinuationResult? {
        val continuation = mService.getReelContinuationResult(BrowseApiHelper.getReelContinuationQuery(AppClient.WEB, sequenceParams!!))

        return RetrofitHelper.get(continuation)
    }

    private fun getReelContinuation2(nextPageKey: String?): ReelContinuationResult? {
        val continuation = mService.getReelContinuationResult(BrowseApiHelper.getReelContinuation2Query(AppClient.WEB, nextPageKey!!))

        return RetrofitHelper.get(continuation)
    }

    private fun createOptions(groupType: Int = MediaGroup.TYPE_SUBSCRIPTIONS): MediaGroupOptions = MediaGroupOptions.create(
        groupType = groupType
    )
}
