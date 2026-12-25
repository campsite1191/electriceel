package com.campsite1191.cove.media.youtubeapi.browse

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.youtubeapi.browse.gen.*
import com.campsite1191.cove.media.youtubeapi.browse.gen.BrowseResultKids
import com.campsite1191.cove.media.youtubeapi.browse.gen.BrowseResultTV
import com.campsite1191.cove.media.youtubeapi.browse.gen.GuideResult
import com.campsite1191.cove.media.youtubeapi.browse.mock.HomeApiMock
import com.campsite1191.cove.media.youtubeapi.browse.mock.HomeApiMock2
import com.campsite1191.cove.media.youtubeapi.browse.mock.SubscriptionsApiMock
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.common.models.gen.feedbackEndpointValue
import com.campsite1191.cove.media.youtubeapi.common.models.gen.feedbackTokenProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.feedbackToken2
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.KidsSectionMediaGroup
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.MediaGroupOptions
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.ShelfSectionMediaGroup
import com.campsite1191.cove.media.youtubeapi.next.gen.WatchNextResultContinuation
import com.campsite1191.cove.media.youtubeapi.next.gen.continuationToken
import com.campsite1191.cove.media.youtubeapi.next.gen.items
import com.campsite1191.cove.media.youtubeapi.next.gen.shelves
import com.campsite1191.cove.media.youtubeapi.next.mock.MockUtils
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
class BrowseApiSignedTest {
    /**
     * Authorization should be updated each hour
     */
    private lateinit var mBrowseService: BrowseApi
    private lateinit var mHomeMockService: BrowseApi
    private lateinit var mHomeMockService2: BrowseApi
    private lateinit var mSubscriptionsMockService: BrowseApi

    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")
        ShadowLog.stream = System.out // catch Log class output
        mBrowseService = RetrofitHelper.create(BrowseApi::class.java)
        mHomeMockService = MockUtils.mockWithJson(HomeApiMock::class.java)
        mHomeMockService2 = MockUtils.mockWithJson(HomeApiMock2::class.java)
        mSubscriptionsMockService = MockUtils.mockWithJson(SubscriptionsApiMock::class.java)
        RetrofitOkHttpHelper.authHeaders.clear()
        RetrofitOkHttpHelper.disableCompression = true
    }

    @org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
    @Test
    fun testThatSubsNotEmpty() {
        val subs = subscriptionsValue

        assertNotNull("Contains videos", subs?.items?.getOrNull(0))
    }

    @org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
    @Test
    fun testThatSubsContainShorts() {
        val subs = subscriptionsValue

        assertNotNull("Contains videos", subs?.shortItems?.getOrNull(0))
    }

    @org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
    @Test
    fun testThatSubContainsFeedbackToken() {
        val subs = subscriptionsValue

        assertNotNull("Contains feedback token", subs?.items?.getOrNull(0)?.feedbackTokenProp)
    }

    @org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
    @Test
    fun testThatSubsCanBeContinued() {
        val subs = subscriptionsValue

        assertNotNull("Contains continuation token", subs?.continuationToken)

        checkContinuationTV(subs?.continuationToken)
    }

    @Test
    fun testThatSubsMockContainsMoreThan3ItemsAndContinuation() {
        val subs = getSubscriptionsMock()

        assertTrue("Contains more than 3 items", (subs?.items?.size ?: 0) > 3)
        assertNotNull("Contains continuation token", subs?.continuationToken)
    }

    @Test
    fun testThatSubsMockContinuationContainsMoreThan3Items() {
        val continuation = getSubscriptionsMockContinuation()

        assertTrue("Contains more than 3 items", (continuation?.items?.size ?: 0) > 3)
        assertNotNull("Contains continuation token", continuation?.continuationToken)
    }

    @Test
    fun testThatSubsMockContainsShorts() {
        val subs = getSubscriptionsMock()

        assertTrue("Contains shorts", (subs?.shortItems?.size ?: 0) > 3)
    }

    @Test
    fun testThatTVHomeMockNotEmpty() {
        val home = getHomeMock()

        assertNotNull("Home not empty", home?.shelves?.get(3)?.items?.get(2))
    }

    @Test
    fun testThatTVHome2MockNotEmpty() {
        val home = getHome2Mock()

        assertNotNull("Home not empty", home?.shelves?.get(2)?.items?.get(1))
    }

    @Test
    fun testThatTVHome2MockHasAllContent() {
        val home = getHome2Mock()

        val rowsOptions = createOptions(MediaGroup.TYPE_HOME)

        home?.shelves?.forEachIndexed { index, element ->
            val group = ShelfSectionMediaGroup(element!!, rowsOptions)
            assertTrue("Group $index not empty", !YouTubeHelper.isEmpty(group.mediaItems?.last()))
            if (index == 0) {
                assertTrue("Recommended contains more than two items", (group.mediaItems?.size ?: 0) > 5)
            }
        }
    }

    @Test
    fun testThatTVHomeContinuationMockNotEmpty() {
        val home = getHomeContinuationMock()

        assertNotNull("Home not empty", home?.shelves?.get(3)?.items?.get(2))
    }

    @Test
    fun testThatTVHome2ContinuationMockNotEmpty() {
        val home = getHome2ContinuationMock()

        val rowsOptions = createOptions(MediaGroup.TYPE_HOME)

        home?.shelves?.forEachIndexed { index, element ->
            val group = ShelfSectionMediaGroup(element!!, rowsOptions)
            assertTrue("Group $index not empty", !YouTubeHelper.isEmpty(group.mediaItems?.last()))
            if (index == 2) {
                assertTrue("Top channels you watch contains more than two items", (group.mediaItems?.size ?: 0) > 5)
            }
        }
    }

    @Test
    fun testThatTVHome2ContinuationHasAllContent() {
        val home = getHome2ContinuationMock()

        assertNotNull("Home not empty", home?.shelves?.get(3)?.items?.get(1))
    }

    @org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
    @Test
    fun testThatHomeNotEmpty() {
        val home = homeValue

        assertNotNull("Contains videos", home?.items?.getOrNull(0))
    }

    @org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
    @Test
    fun testThatHomeCanBeContinued() {
        val home = homeValue

        assertNotNull("Contains continuation token", home?.continuationToken)

        checkContinuationTV(home?.continuationToken)
    }

    @org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
    @Test
    fun testThatHomeContainsAllTokens() {
        val home = homeValue

        val item = home?.items?.firstOrNull { it?.feedbackTokenProp != null || it?.feedbackEndpointValue != null }

        if (item?.feedbackEndpointValue == null) {
            assertNotNull("Home contains feedback token 1", item?.feedbackTokenProp)
            assertNotNull("Home contains feedback token 2", item?.feedbackToken2)
        }
    }

    @org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
    @Test
    fun testThatHomeContainsSections() {
        val home = homeValue

        val sections = home?.shelves

        val section = sections?.firstOrNull()

        assertNotNull("Section contains title", section?.titleProp)
        assertNotNull("Section contains items", section?.items?.firstOrNull())
    }

    @org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
    @Test
    fun testThatKidsHomeNotEmpty() {
        val kidsHome = kidsHome

        assertNotNull("Contains sections", kidsHome?.sections)
    }

    @org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
    @Test
    fun testThatKidsHomeCanBeContinued() {
        val kidsHome = kidsHome

        kidsHome?.sections?.forEach {
            if (it?.items == null) {
                val home = getKidsHome(it?.paramsProp)
                assertNotNull("Section not empty", home?.rootSection?.items)
            }
        }
    }

    @org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
    @Test
    fun testKidsMediaItemConversion() {
        val kidsHome = kidsHome

        val mediaGroup = KidsSectionMediaGroup(kidsHome?.rootSection!!, createOptions(MediaGroup.TYPE_KIDS_HOME))

        BrowseTestHelper.checkMediaItem(mediaGroup.mediaItems?.getOrNull(0)!!)
    }

    @Ignore("This row absent on some accounts")
    @org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
    @Test
    fun testLikedMusicNotEmpty() {
        val likedMusic = likedMusic

        assertNotNull("List not empty", likedMusic?.items)
    }

    @org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
    @Test
    fun testMyPlaylists() {
        authorize()
        val client = AppClient.TV
        val browse = mBrowseService.getBrowseResultTV(browseQuery = BrowseApiHelper.getMyPlaylistQuery(client))

        val result = RetrofitHelper.get(browse)

        assertNotNull("Has playlist", result?.items)
    }

    @Ignore("Doesn't work with tv")
    @org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
    @Test
    fun testThatGuideNotEmpty() {
        val guide = getGuide()

        assertNotNull("Guide contains suggest token", guide?.suggestToken)
        assertTrue("Guide contains channels", guide?.firstSubs?.isNotEmpty() == true)
        assertTrue("Guide collapse contains channels", (guide?.collapsibleSubs?.size ?: 0) > 20)
    }

    private fun getGuide(): GuideResult? {
        val guideResult = mBrowseService.getGuideResult(BrowseApiHelper.getGuideQuery(AppClient.TV))

        return RetrofitHelper.get(guideResult)
    }

    private fun checkContinuationTV(token: String?, checkNextToken: Boolean = true) {
        val continuationResult = mBrowseService.getContinuationResultTV(BrowseApiHelper.getContinuationQuery(AppClient.TV, token!!))

        val continuation = RetrofitHelper.get(continuationResult)

        assertNotNull("Contains items", (continuation?.items ?: continuation?.shelves?.get(0)?.items)?.getOrNull(0))

        if (checkNextToken) {
            assertNotNull("Contains next token", continuation?.continuationToken)
        }
    }

    private val subscriptionsValue: BrowseResultTV? get() {
        authorize()
        val subsResult = mBrowseService.getBrowseResultTV(BrowseApiHelper.getSubscriptionsQuery(AppClient.TV))

        return RetrofitHelper.get(subsResult)
    }

    private fun getSubscriptionsMock(): BrowseResultTV? {
        val subsResult = mSubscriptionsMockService.getBrowseResultTV(BrowseApiHelper.getSubscriptionsQuery(AppClient.TV))

        return RetrofitHelper.get(subsResult)
    }

    private fun getSubscriptionsMockContinuation(): WatchNextResultContinuation? {
        val subsResult = mSubscriptionsMockService.getContinuationResultTV(BrowseApiHelper.getSubscriptionsQuery(AppClient.TV))

        return RetrofitHelper.get(subsResult)
    }

    private val homeValue: BrowseResultTV? get() {
        authorize()
        val homeResult = mBrowseService.getBrowseResultTV(BrowseApiHelper.getHomeQuery(AppClient.TV))

        return RetrofitHelper.get(homeResult)
    }

    private fun getHomeMock(): BrowseResultTV? {
        val homeResult = mHomeMockService.getBrowseResultTV(BrowseApiHelper.getHomeQuery(AppClient.TV))

        return RetrofitHelper.get(homeResult)
    }

    private fun getHome2Mock(): BrowseResultTV? {
        val homeResult = mHomeMockService2.getBrowseResultTV(BrowseApiHelper.getHomeQuery(AppClient.TV))

        return RetrofitHelper.get(homeResult)
    }

    private fun getHomeContinuationMock(): WatchNextResultContinuation? {
        val homeResult = mHomeMockService.getContinuationResultTV(BrowseApiHelper.getHomeQuery(AppClient.TV))

        return RetrofitHelper.get(homeResult)
    }

    private fun getHome2ContinuationMock(): WatchNextResultContinuation? {
        val homeResult = mHomeMockService2.getContinuationResultTV(BrowseApiHelper.getHomeQuery(AppClient.TV))

        return RetrofitHelper.get(homeResult)
    }

    private val kidsHome: BrowseResultKids? get() {
        authorize()
        val kidsResult = mBrowseService.getBrowseResultKids(BrowseApiHelper.kidsHomeQuery)

        return RetrofitHelper.get(kidsResult)
    }

    private fun getKidsHome(params: String?): BrowseResultKids? {
        val kidsResult = mBrowseService.getBrowseResultKids(BrowseApiHelper.getKidsHomeQuery(params!!))

        return RetrofitHelper.get(kidsResult)
    }

    private val likedMusic: WatchNextResultContinuation? get() {
        val result = mBrowseService.getContinuationResultTV(BrowseApiHelper.getLikedMusicContinuation(AppClient.TV))

        return RetrofitHelper.get(result)
    }

    private fun authorize() {
        RetrofitOkHttpHelper.authHeaders["Authorization"] = TestHelpers.authorizationValue
    }

    private fun createOptions(groupType: Int = MediaGroup.TYPE_SUBSCRIPTIONS): MediaGroupOptions = MediaGroupOptions.create(
        groupType = groupType
    )
}
