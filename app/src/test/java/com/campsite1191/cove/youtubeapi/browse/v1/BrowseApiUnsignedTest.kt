package com.campsite1191.cove.media.youtubeapi.browse.v1

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.Section
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionContinuation
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionList
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionTab
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionTabContinuation
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.sections.SectionTabList
import com.campsite1191.cove.media.youtubeapi.common.models.V2.TileItem
import com.campsite1191.cove.media.youtubeapi.common.models.items.MusicItem
import com.campsite1191.cove.media.youtubeapi.common.models.items.VideoItem
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@Ignore("Old api")
@RunWith(RobolectricTestRunner::class)
class BrowseApiUnsignedTest : BrowseApiTestBase() {
    private lateinit var mService: BrowseApi

    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")

        ShadowLog.stream = System.out // catch Log class output

        mService = RetrofitHelper.create(BrowseApi::class.java)

        RetrofitOkHttpHelper.authHeaders.clear()
    }

    @Test
    fun testThatRequiredFieldsExist() {
        val recommended = getRecommended()

        val itemWrappers = recommended.getItemWrappers()!!

        var firstVideo: VideoItem? = null
        var firstMusic: MusicItem? = null

        for (itemWrapper in itemWrappers) {
            if (firstVideo != null && firstMusic != null) {
                break
            }

            if (firstVideo == null) {
                firstVideo = itemWrapper.getVideoItem()
            }

            if (firstMusic == null) {
                firstMusic = itemWrapper.getMusicItem()
            }
        }

        if (firstVideo != null) {
            testFields(firstVideo)
        }

        if (firstMusic != null) {
            testFields(firstMusic)
        }
    }

    private fun getRecommended(): Section {
        val wrapper = mService.getSectionTabList(BrowseApiHelper.getHomeQuery())

        val browseResult = RetrofitHelper.get(wrapper)!!

        assertNotNull("Items not null", browseResult)
        val section: Section = firstNotEmptyTab(browseResult)!!.getSections()!![0]
        assertTrue(
            "List > 2",
            section.getItemWrappers()!!.size > 2
        )

        return section
    }

    @Test
    fun testEnsureNextResultIsUnique() {
        val wrapper = mService.getSectionTabList(BrowseApiHelper.getHomeQuery())

        val browseResult = wrapper.execute().body()

        tabbedResultNotEmpty(browseResult)

        val firstSection: Section = firstNotEmptyTab(browseResult!!)!!.getSections()!![0]

        val nextPageKey = firstSection.getNextPageKey()
        assertNotNull("Next page key not null", nextPageKey)

        // String visitorId = browseResult.getVisitorData();
        // assertNotNull("Next page key not null", visitorId);

        val next = mService.continueSection(BrowseApiHelper.getContinuationQuery(nextPageKey))
        val execute = next.execute()
        val nextBrowseResult = execute.body()!!

        val videoItems = firstSection.getItemWrappers()!!
        val nextVideoItems = nextBrowseResult.getItemWrappers()!!

        for (first in videoItems) {
            for (second in nextVideoItems) {
                assertNotNull("Item not null $nextVideoItems", second)
                testThatItemsIsUnique(first, second)
            }
        }
    }

    @Test
    fun testThatTabbedResultNotEmpty() {
        val wrapper = mService.getSectionTabList(BrowseApiHelper.getHomeQuery())

        val browseResult1 = wrapper.execute().body()

        tabbedResultNotEmpty(browseResult1)

        val nextPageKey = firstNotEmptyTab(browseResult1!!)!!.getSections()!![0].getNextPageKey()
        assertNotNull("Next page key not null", nextPageKey)

        // String visitorId = browseResult1.getVisitorData();
        // assertNotNull("Next page key not null", visitorId);

        val next = mService.continueSection(BrowseApiHelper.getContinuationQuery(nextPageKey))
        val execute = next.execute()
        val browseResult2 = execute.body()

        nextSectionResultNotEmpty(browseResult2)

        val nextTabbedPageKey = firstNotEmptyTab(browseResult1)!!.getNextPageKey()
        val nextTabbed = mService.continueSectionTab(BrowseApiHelper.getContinuationQuery(nextTabbedPageKey))
        val executeTabbed = nextTabbed.execute()
        val browseTabbedResult2 = executeTabbed.body()

        nextTabbedResultNotEmpty(browseTabbedResult2)
    }

    @Test
    fun testThatAllTabsSectionHaveTitles() {
        val wrapper = mService.getSectionTabList(BrowseApiHelper.getHomeQuery())

        val execute = wrapper.execute()
        val browseResult = execute.body()

        tabbedResultNotEmpty(browseResult)

        val sections = firstNotEmptyTab(browseResult!!)!!.getSections()!!

        for (section in sections) {
            assertNotNull("All sections should have names", section.getTitle())
        }
    }

    @Test
    fun testThatMusicTabNotEmpty() {
        val wrapper = mService.getSectionTabList(BrowseApiHelper.getMusicQuery())

        val execute = wrapper.execute()
        val browseResult = execute.body()

        tabbedResultNotEmpty(browseResult)
    }

    @Test
    fun testThatChannelResultNotEmpty() {
        val wrapper = mService.getSectionList(BrowseApiHelper.getChannelQuery(TestHelpers.CHANNEL_ID_UNSUBSCRIBED))

        val execute = wrapper.execute()
        val browseResult = execute.body()

        sectionListResultNotEmpty(browseResult)
    }

    @Test
    fun testThatMusicTabContinuationIsUnique() {
        val browseResult = getMusicTab()

        val visitorData = browseResult.getVisitorData()

        val firstSection: Section = firstNotEmptyTab(browseResult)!!.getSections()!![0]

        val wrapper2 = mService.continueSection(
            BrowseApiHelper.getContinuationQuery(firstSection.getNextPageKey()),
            visitorData
        )

        val musicContinuation = RetrofitHelper.get(wrapper2)!!

        val itemWrapper = firstSection.getItemWrappers()!![0]

        val continuationItemWrapper = musicContinuation.getItemWrappers()!![0]

        testThatItemsIsUnique(itemWrapper, continuationItemWrapper)
    }

    @Test
    fun testThatPlaylistItemContainsRequiredFields() {
        val browseResult = getMusicTab()

        val playlistSection = findPlaylistSection(firstNotEmptyTab(browseResult)!!)

        if (playlistSection != null) {
            testFields(playlistSection.getItemWrappers()!![0])
        }
    }

    @Ignore("Previews removed on old api")
    @Test
    fun testThatVideoContainsAnimatedPreview() {
        val recommended = getRecommended()

        var videoItem: TileItem? = null

        for (itemWrapper in recommended.getItemWrappers()!!) {
            val tileItem = itemWrapper.getTileItem()
            if (tileItem != null && tileItem.getRichThumbnailUrl() != null && !tileItem.isLive()) {
                videoItem = tileItem
                break
            }
        }

        assertNotNull("Video contains animated previews", videoItem!!.getRichThumbnailUrl())
    }

    private fun findPlaylistSection(tab: SectionTab?): Section? {
        if (tab == null) {
            return null
        }

        for (section in tab.getSections()!!) {
            if (section.getItemWrappers() != null && section.getItemWrappers()!![0].getPlaylistItem() != null) {
                return section
            }
        }

        return null
    }

    private fun getMusicTab(): SectionTabList {
        val wrapper = mService.getSectionTabList(BrowseApiHelper.getMusicQuery())

        val browseResult = RetrofitHelper.get(wrapper)

        tabbedResultNotEmpty(browseResult)

        return browseResult!!
    }

    private fun firstNotEmptyTab(browseResult: SectionTabList?): SectionTab? {
        if (browseResult == null) {
            return null
        }

        for (tab in browseResult.getTabs()!!) {
            if (tab.getSections() != null) {
                return tab
            }
        }

        return null
    }

    private fun nextSectionResultNotEmpty(browseResult: SectionContinuation?) {
        assertNotNull("Next section result: not empty", browseResult)

        val result = browseResult!!
        assertTrue("Next section result: item list not empty", result.getItemWrappers() != null)
        // assertNotNull("Next key not empty", browseResult2.getNextPageKey());
        assertTrue("Next section result: item list > 2", result.getItemWrappers()!!.size > 2)
    }

    private fun nextTabbedResultNotEmpty(browseResult: SectionTabContinuation?) {
        assertNotNull("Tabbed result: not empty", browseResult)

        val result = browseResult!!
        assertNotNull("Tabbed result: media item list not empty", result.getSections())
        // assertNotNull("Next key not empty", browseResult2.getNextPageKey());
        val section = result.getSections()!![0]
        assertNotNull("Tabbed result: media item list not empty", section.getItemWrappers())
    }

    private fun tabbedResultNotEmpty(browseResult: SectionTabList?) {
        assertNotNull("Tabbed result not empty", browseResult)

        val result = browseResult!!
        assertNotNull("Tabs list not empty", result.getTabs())
        assertTrue("Tabs list > 2", result.getTabs()!!.size >= 1)

        val browseTab = firstNotEmptyTab(result)

        assertNotNull("Tab is not null", browseTab)
        assertTrue("Tabs sections > 2", browseTab!!.getSections()!!.size > 2)
    }

    private fun sectionListResultNotEmpty(sectionList: SectionList?) {
        assertNotNull("Section result not empty", sectionList)

        val result = sectionList!!
        assertNotNull("Section list not empty", result.getSections())
        assertTrue("Section list > 2", result.getSections()!!.size > 2)
    }
}
