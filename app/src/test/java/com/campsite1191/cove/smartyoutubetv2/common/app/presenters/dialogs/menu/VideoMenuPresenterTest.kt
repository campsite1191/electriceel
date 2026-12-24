package com.campsite1191.cove.presenter.dialogs.menu

import android.content.Context
import com.campsite1191.cove.config.prefs.HiddenVideosData
import com.campsite1191.cove.config.prefs.HomeRowsData.Row
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.HiddenVideosEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.FeedbackEndpoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.model.BrowseSection
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.util.Utils
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class VideoMenuPresenterTest {
    private lateinit var mContext: Context
    private lateinit var mHiddenVideosData: HiddenVideosData

    // A card has a weak reference to its group: held until the test is done
    private val mGroups = ArrayList<VideoGroup>()
    private val mHiddenIds = ArrayList<String>()

    @Before
    fun setUp() {
        mContext = RuntimeEnvironment.getApplication()
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(mContext)
        mHiddenVideosData = HiddenVideosEntryPoint.from(mContext)
    }

    @After
    fun tearDown() {
        // Kept by the instance past the test
        for (videoId in mHiddenIds) {
            mHiddenVideosData.unhide(videoId)
        }

        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    /**
     * The row of Subscriptions added to Home is the same group as the section (see BrowsePresenter.createAddedHomeRowObserve)
     */
    @Test
    fun subscriptionsAndNotificationsHaveTheSubscriptionsMenu() {
        assertEquals(MainUIData.MENU_SUBSCRIPTIONS, VideoMenuPresenter.getCardMenu(createVideo(MediaGroup.TYPE_SUBSCRIPTIONS), false, false))
        assertEquals(MainUIData.MENU_SUBSCRIPTIONS, VideoMenuPresenter.getCardMenu(createVideo(MediaGroup.TYPE_NOTIFICATIONS), false, false))
    }

    @Test
    fun historyHasTheHistoryMenu() {
        assertEquals(MainUIData.MENU_HISTORY, VideoMenuPresenter.getCardMenu(createVideo(MediaGroup.TYPE_HISTORY), false, false))
        assertEquals(MainUIData.MENU_HISTORY, VideoMenuPresenter.getCardMenu(createVideo(MediaGroup.TYPE_HOME), true, false))
    }

    @Test
    fun playlistsSectionHasThePlaylistsMenu() {
        assertEquals(MainUIData.MENU_PLAYLISTS, VideoMenuPresenter.getCardMenu(createVideo(MediaGroup.TYPE_USER_PLAYLISTS), false, true))
    }

    /**
     * Home, Search, the channels, the player...
     */
    @Test
    fun otherPlacesHaveTheVideosMenu() {
        assertEquals(MainUIData.MENU_VIDEOS, VideoMenuPresenter.getCardMenu(createVideo(MediaGroup.TYPE_HOME), false, false))
        assertEquals(MainUIData.MENU_VIDEOS, VideoMenuPresenter.getCardMenu(createVideo(MediaGroup.TYPE_SEARCH), false, false))
        assertEquals(MainUIData.MENU_VIDEOS, VideoMenuPresenter.getCardMenu(createVideo(MediaGroup.TYPE_SUGGESTIONS), false, false))
        assertEquals(MainUIData.MENU_VIDEOS, VideoMenuPresenter.getCardMenu(createVideo(MediaGroup.TYPE_USER_PLAYLISTS), false, false))
        assertEquals(MainUIData.MENU_VIDEOS, VideoMenuPresenter.getCardMenu(Video(), false, false))
    }

    /**
     * Where it is wins over the section shown
     */
    @Test
    fun subscriptionsWinOverTheSectionShown() {
        assertEquals(MainUIData.MENU_SUBSCRIPTIONS, VideoMenuPresenter.getCardMenu(createVideo(MediaGroup.TYPE_SUBSCRIPTIONS), true, true))
    }

    /**
     * The section of a subscription group and its row added to Home: their feed has no type (see ChannelFeedService.getFeed)
     */
    @Test
    fun subscriptionGroupsHaveTheSubscriptionsMenu() {
        assertEquals(MainUIData.MENU_SUBSCRIPTIONS, VideoMenuPresenter.getCardMenu(createGroupGridVideo("Climbing"), false, false))
        assertEquals(MainUIData.MENU_SUBSCRIPTIONS, VideoMenuPresenter.getCardMenu(createRowVideo(Row.channelGroup("group", "Cooking")), false, false))
        assertEquals(MainUIData.MENU_SUBSCRIPTIONS, VideoMenuPresenter.getCardMenu(createRowVideo(Row.subscriptions()), false, false))
    }

    /**
     * A channel added to Home is a channel's uploads, not a subscription group
     */
    @Test
    fun channelRowOfHomeHasTheVideosMenu() {
        assertEquals(MainUIData.MENU_VIDEOS, VideoMenuPresenter.getCardMenu(createRowVideo(Row.channel("UCchannel", "Channel")), false, false))
    }

    /**
     * Marked "Not interested" in a subscription group, it stays gone from all of them, sections and rows of Home
     */
    @Test
    fun notInterestedHidesFromTheSubscriptionGroups() {
        val grid = createGroupGridVideo("Climbing")
        val row = createRowVideo(Row.channelGroup("group", "Cooking"))

        assertTrue(VideoMenuPresenter.hideFromSubscriptionGroups(mContext, grid))
        assertTrue(VideoMenuPresenter.hideFromSubscriptionGroups(mContext, row))

        assertTrue(mHiddenVideosData.isHidden(SectionFilterData.SECTION_CHANNEL_GROUPS, grid.videoId!!))
        assertTrue(mHiddenVideosData.isHidden(SectionFilterData.SECTION_CHANNEL_GROUPS, row.videoId!!))
    }

    /**
     * Subscriptions has YouTube take it out of its feed instead (see VideoMenuPresenter.removeFromSubscriptionsFeed)
     */
    @Test
    fun notInterestedHidesNothingOutOfTheSubscriptionGroups() {
        val subscriptions = createVideo(MediaGroup.TYPE_SUBSCRIPTIONS)
        val subscriptionsRow = createRowVideo(Row.subscriptions())
        val home = createVideo(MediaGroup.TYPE_HOME)

        assertFalse(VideoMenuPresenter.hideFromSubscriptionGroups(mContext, subscriptions))
        assertFalse(VideoMenuPresenter.hideFromSubscriptionGroups(mContext, subscriptionsRow))
        assertFalse(VideoMenuPresenter.hideFromSubscriptionGroups(mContext, home))
        assertFalse(VideoMenuPresenter.hideFromSubscriptionGroups(mContext, Video()))
        assertFalse(VideoMenuPresenter.hideFromSubscriptionGroups(mContext, null))

        for (video in arrayOf(subscriptions, subscriptionsRow, home)) {
            assertFalse(mHiddenVideosData.isHidden(SectionFilterData.SECTION_CHANNEL_GROUPS, video.videoId!!))
            assertFalse(mHiddenVideosData.isHidden(MediaGroup.TYPE_SUBSCRIPTIONS, video.videoId!!))
            assertFalse(mHiddenVideosData.isHidden(MediaGroup.TYPE_HOME, video.videoId!!))
        }
    }

    /**
     * The videos of Kids' Recommended have the Home feedback from the service: YouTube takes them out with it (SmartTube #4459)
     */
    @Test
    fun kidsRecommendedVideoHasNotInterested() {
        val kids = createVideo(MediaGroup.TYPE_KIDS_HOME)
        kids.mediaItem = mediaItem(object : FeedbackEndpoint {
            override val panelId: String = "PAcontext_menu"
            override val params: String = "params"
        })

        assertTrue(VideoMenuPresenter.hasNotInterested(kids, false))
    }

    /**
     * The other sections of Kids are YouTube's picks, which keep a video marked "Not interested": no feedback, no button
     */
    @Test
    fun otherKidsVideosHaveNoNotInterested() {
        val kids = createVideo(MediaGroup.TYPE_KIDS_HOME)

        assertFalse(VideoMenuPresenter.hasNotInterested(kids, false))

        kids.mediaItem = mediaItem(null)

        assertFalse(VideoMenuPresenter.hasNotInterested(kids, false))
    }

    @Test
    fun homeShortsAndSubscriptionsHaveNotInterested() {
        assertTrue(VideoMenuPresenter.hasNotInterested(createVideo(MediaGroup.TYPE_HOME), false))
        assertTrue(VideoMenuPresenter.hasNotInterested(createVideo(MediaGroup.TYPE_GAMING), false))
        assertTrue(VideoMenuPresenter.hasNotInterested(createVideo(MediaGroup.TYPE_SHORTS), false))
        assertTrue(VideoMenuPresenter.hasNotInterested(createVideo(MediaGroup.TYPE_SUBSCRIPTIONS), true))
        assertFalse(VideoMenuPresenter.hasNotInterested(createVideo(MediaGroup.TYPE_SEARCH), false))
    }

    /**
     * Played as a regular video, a Short of the Shorts section or of Home's Shorts row is none: not a Short, not of its group
     * (issue #133)
     */
    @Test
    fun shortPlayedAsRegularVideoIsNoShort() {
        for (type in intArrayOf(MediaGroup.TYPE_SHORTS, MediaGroup.TYPE_HOME, MediaGroup.TYPE_SUBSCRIPTIONS)) {
            val card = createVideo(type)
            card.isShorts = true

            val regular = VideoMenuPresenter.asRegularVideo(card)

            assertEquals("type $type", card.videoId, regular.videoId)
            assertFalse("type $type", regular.isShorts)
            assertFalse("type $type", regular.belongsToShortsGroup())
        }
    }

    /**
     * The card stays a Short: its badge and the row of Shorts it's on read it (see VideoGroup.isShorts)
     */
    @Test
    fun shortPlayedAsRegularVideoKeepsItsCardAShort() {
        val card = createVideo(MediaGroup.TYPE_SHORTS)
        card.isShorts = true

        val regular = VideoMenuPresenter.asRegularVideo(card)

        assertNotSame(card, regular)
        assertTrue(card.isShorts)
        assertTrue(card.belongsToShortsGroup())
    }

    private fun createVideo(type: Int): Video {
        val group = VideoGroup.from(arrayListOf<Video>())
        group.setType(type)
        return createVideo(group)
    }

    private fun createGroupGridVideo(title: String): Video {
        val pinned = Video()
        pinned.channelGroupId = title
        return createVideo(VideoGroup.from(BrowseSection(title.hashCode(), title, BrowseSection.TYPE_GRID, 0, false, pinned)))
    }

    /**
     * A row added to Home (see BrowsePresenter.createAddedHomeRowObserve)
     */
    private fun createRowVideo(addedHomeRow: Row): Video {
        val type = if (addedHomeRow.type == Row.TYPE_SUBSCRIPTIONS) MediaGroup.TYPE_SUBSCRIPTIONS else MediaGroup.TYPE_UNDEFINED
        return createVideo(VideoGroup.from(EmptyMediaGroup(type), HOME, 0, null, addedHomeRow))
    }

    /**
     * An id of its own: a hidden one outlives the test, unless unhidden
     */
    private fun createVideo(group: VideoGroup): Video {
        mGroups.add(group)
        val video = Video()
        video.itemType = MediaItem.TYPE_VIDEO
        val videoId = "menuVideo" + mGroups.size
        video.videoId = videoId
        video.setGroup(group)
        mHiddenIds.add(videoId)
        return video
    }

    /**
     * An item with the given feedback endpoint and the defaults (false, 0, null) for the rest
     */
    private fun mediaItem(feedbackEndpoint: FeedbackEndpoint?): MediaItem {
        return Proxy.newProxyInstance(
            MediaItem::class.java.classLoader,
            arrayOf<Class<*>>(MediaItem::class.java),
            InvocationHandler { _, method, _ ->
                if ("getFeedbackEndpoint" == method.name) {
                    return@InvocationHandler feedbackEndpoint
                }

                when (method.returnType) {
                    Boolean::class.javaPrimitiveType -> false
                    Int::class.javaPrimitiveType -> 0
                    Long::class.javaPrimitiveType -> 0L
                    Float::class.javaPrimitiveType -> 0f
                    else -> null
                }
            }
        ) as MediaItem
    }

    /**
     * A feed of the given type: the cards are added after
     */
    private class EmptyMediaGroup(private val mType: Int) : MediaGroup {
        override val type: Int
            get() = mType

        override val mediaItems: List<MediaItem?>?
            get() = ArrayList()

        override val title: String?
            get() = null

        override val channelId: String?
            get() = null

        override val params: String?
            get() = null

        override val reloadPageKey: String?
            get() = null

        override val nextPageKey: String?
            get() = null

        override val channelUrl: String?
            get() = null

        override fun isEmpty(): Boolean = true

        override val topic: Int
            get() = MediaGroup.TOPIC_NONE

        override val isChannelRow: Boolean
            get() = false

        override val isSearchTopicRow: Boolean
            get() = false

        override val rowKind: Int
            get() = MediaGroup.ROW_KIND_NONE

        override val filteredVideoCount: Int
            get() = 0
    }

    companion object {
        private val HOME = BrowseSection(MediaGroup.TYPE_HOME, "Home", BrowseSection.TYPE_ROW, 0)
    }
}
