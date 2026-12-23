package com.campsite1191.cove.media.youtubeapi.browse.v1

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid.GridTab
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid.GridTabContinuation
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid.GridTabList
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.guide.Guide
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.Chip
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.Section
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionContinuation
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionTab
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionTabContinuation
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionTabList
import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog
import retrofit2.Call
import retrofit2.Response

@Ignore("Old api")
@RunWith(RobolectricTestRunner::class)
class BrowseApiSignedTest : BrowseApiTestBase() {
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

        RetrofitOkHttpHelper.disableCompression = true
        RetrofitOkHttpHelper.authHeaders["Authorization"] = TestHelpers.getAuthorization()
    }

    @Test
    fun testThatSubscriptionsNotEmpty() {
        val wrapper = mService.getGridTabList(BrowseApiHelper.getSubscriptionsQuery())

        val browseResult = RetrofitHelper.get(wrapper)!!

        assertNotNull("Contains tabs", browseResult.getTabs())

        val firstTab = browseResult.getTabs()!![0]

        assertNotNull("Items not null", browseResult)
        assertTrue("List > 2", firstTab.getItemWrappers()!!.size > 2)

        val nextPageKey = firstTab.getNextPageKey()

        assertNotNull("Item not null", nextPageKey)

        val browseResult2 = mService.continueGridTab(BrowseApiHelper.getContinuationQuery(nextPageKey))
        val body = browseResult2.execute().body()

        assertNotNull("Items not null", body)
        assertTrue("List > 2", body!!.getItemWrappers()!!.size > 2)
    }

    @Test
    fun testThatSubscribedChannelsContainsRequiredFields() {
        val wrapper = mService.getGridTabList(BrowseApiHelper.getSubscriptionsQuery())

        val browseResult = RetrofitHelper.get(wrapper)!!

        assertNotNull("Contains tabs", browseResult.getTabs())

        // First tab is subscriptions. Others are channels.
        val tabs = browseResult.getTabs()!!
        for (tab in tabs.subList(1, tabs.size)) {
            checkChannelTab(tab)
        }
    }

    @Test
    fun testThatChannelHasContent() {
        val wrapper = mService.getGridTabList(BrowseApiHelper.getSubscriptionsQuery())

        val browseResult = RetrofitHelper.get(wrapper)!!

        val tabs = browseResult.getTabs()
        assertTrue("Contains tabs", tabs != null && tabs.size >= 10)

        val channel = tabs!![10]

        val wrapper2 = mService.continueGridTab(BrowseApiHelper.getContinuationQuery(channel.getReloadPageKey()))

        val continuation = RetrofitHelper.get(wrapper2)!!

        assertTrue("Channel hash content", continuation.getItemWrappers()!!.size > 10)
    }

    @Test
    fun testThatRequiredFieldsExist() {
        var videoItem = getSubscriptions()[0]

        testFields(videoItem)

        videoItem = getRecommended()[0]

        testFields(videoItem)
    }

    private fun getSubscriptions(): List<ItemWrapper> {
        val wrapper = mService.getGridTabList(BrowseApiHelper.getSubscriptionsQuery())

        val browseResult = wrapper.execute().body()!!

        assertNotNull("Contains tabs", browseResult.getTabs())

        val firstTab = browseResult.getTabs()!![0]

        assertNotNull("Items not null", firstTab)
        assertTrue("List > 2", firstTab.getItemWrappers()!!.size > 2)

        return firstTab.getItemWrappers()!!
    }

    private fun getRecommended(): List<ItemWrapper> {
        val wrapper = mService.getSectionTabList(BrowseApiHelper.getHomeQuery())

        val browseResult = wrapper.execute().body()!!

        assertNotNull("Items not null", browseResult)
        assertTrue("List > 2", browseResult.getTabs()!![0].getSections()!![0].getItemWrappers()!!.size > 2)

        return browseResult.getTabs()!![0].getSections()!![0].getItemWrappers()!!
    }

    @Test
    fun testThatHomeNotEmpty() {
        val wrapper = mService.getSectionTabList(BrowseApiHelper.getHomeQuery())

        val browseResult = wrapper.execute().body()

        tabbedResultNotEmpty(browseResult)

        assertNotNull("Contains tabs", browseResult!!.getTabs())

        val nextPageKey = browseResult.getTabs()!![0].getSections()!![0].getNextPageKey()
        assertNotNull("Next page key not null", nextPageKey)

        val next: Call<SectionContinuation> = mService.continueSection(BrowseApiHelper.getContinuationQuery(nextPageKey))
        val execute: Response<SectionContinuation> = next.execute()
        val browseResult2 = execute.body()

        tabbedNextResultNotEmpty(browseResult2)
    }

    @Test
    fun testThatGamesNotEmpty() {
        val wrapper = mService.getSectionTabList(BrowseApiHelper.getGamingQuery())

        val browseResult = wrapper.execute().body()

        tabbedResultNotEmpty(browseResult)

        assertNotNull("Contains tabs", browseResult!!.getTabs())

        val itemWrappers = browseResult.getTabs()!![0].getSections()!![0].getItemWrappers()
        assertNotNull("Items not null", itemWrappers)
    }

    @Test
    fun testThatPlaylistsNotEmpty() {
        val wrapper = mService.getGridTabList(BrowseApiHelper.getMyLibraryQuery())

        val gridTabResult = RetrofitHelper.get(wrapper)!!

        assertTrue("Contains playlists", gridTabResult.getTabs()!!.size > 3)

        var lastContinuation: GridTabContinuation? = null

        val tabs = gridTabResult.getTabs()!!
        for (i in 5 until tabs.size) { // starting from the users playlists
            val lastGridTab = tabs[i]
            val wrapper2 = mService.continueGridTab(BrowseApiHelper.getContinuationQuery(lastGridTab.getReloadPageKey()))
            val gridTabContinuation = RetrofitHelper.get(wrapper2)

            if (gridTabContinuation != null && gridTabContinuation.getItemWrappers()!!.size > 3 && gridTabContinuation.getNextPageKey() != null) {
                lastContinuation = gridTabContinuation
                break
            }
        }

        assertTrue("Grid tab not empty", lastContinuation != null && lastContinuation.getItemWrappers()!!.size > 3)
        assertNotNull("Contains next key", lastContinuation!!.getNextPageKey())
    }

    @Test
    fun testThatGuideNotEmpty() {
        val wrapper = mService.getGuide(BrowseApiHelper.getGuideQuery())
        val guide: Guide = RetrofitHelper.get(wrapper)!!

        assertNotNull("Guide not null", guide)
        assertTrue("Guide contains items", guide.getItems()!!.size > 5)

        // No SUGGEST param in the result (probably a bug!!!)
        // assertNotNull("Guide contains suggest token", guide.getSuggestToken());
    }

    @Ignore("Old api")
    @Test
    fun testThatHomeChipsNotEmpty() {
        val wrapper = mService.getSectionTabList(BrowseApiHelper.getHomeQuery())

        val browseResult = wrapper.execute().body()

        tabbedResultNotEmpty(browseResult)

        assertNotNull("Contains tabs", browseResult!!.getTabs())

        val section = getChipsSection(browseResult.getTabs()!![0])

        assertNotNull("Contains chips", section.getChips())

        val firstChip: Chip = section.getChips()!![0]

        assertNotNull("Chip contains title", firstChip.getTitle())
        assertNotNull("Chip contains reload key", firstChip.getReloadPageKey())

        val next = mService.continueSection(BrowseApiHelper.getContinuationQuery(firstChip.getReloadPageKey()))
        val execute = next.execute()
        val browseResult2 = execute.body()

        tabbedNextResultNotEmpty(browseResult2)
    }

    private fun getChipsSection(sectionTab: SectionTab): Section {
        for (section in sectionTab.getSections()!!) {
            if (section.getChips() != null) {
                return section
            }
        }

        val continuation = mService.continueSectionTab(BrowseApiHelper.getContinuationQuery(sectionTab.getNextPageKey()))

        return getChipsSection(continuation.execute().body()!!)
    }

    private fun getChipsSection(continuationTab: SectionTabContinuation): Section {
        for (section in continuationTab.getSections()!!) {
            if (section.getChips() != null) {
                return section
            }
        }

        val continuation = mService.continueSectionTab(BrowseApiHelper.getContinuationQuery(continuationTab.getNextPageKey()))

        return getChipsSection(continuation.execute().body()!!)
    }

    private fun tabbedNextResultNotEmpty(browseResult: SectionContinuation?) {
        assertNotNull("Tabbed result not empty", browseResult)

        val result = browseResult!!
        assertNotNull("Video list not empty", result.getItemWrappers())
        // assertNotNull("Next key not empty", browseResult.getNextPageKey());
        assertTrue("Video list > 2", result.getItemWrappers()!!.size > 2)
    }

    private fun tabbedResultNotEmpty(browseResult: SectionTabList?) {
        assertNotNull("Tabbed result not empty", browseResult)

        val result = browseResult!!
        assertNotNull("Tabs list not empty", result.getTabs())
        assertTrue("Tabs list > 2", result.getTabs()!!.size >= 1)
        assertTrue("Tabs sections > 2", result.getTabs()!![0].getSections()!!.size > 2)
    }

    private fun checkChannelTab(tab: GridTab) {
        if (tab.isUnselectable()) {
            return
        }

        assertNotNull("Contains title", tab.getTitle())
        assertNotNull("Contains alt title", tab.getTitleAlt())
        assertNotNull("Contains reload key", tab.getReloadPageKey())
        assertNotNull("Contains thumbs", tab.getThumbnails())
    }
}
