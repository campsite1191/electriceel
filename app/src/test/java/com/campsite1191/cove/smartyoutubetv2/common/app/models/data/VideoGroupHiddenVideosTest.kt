package com.campsite1191.cove.model

import android.content.Context
import com.campsite1191.cove.config.prefs.HiddenVideosData
import com.campsite1191.cove.config.prefs.HomeRowsData.Row
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.HiddenVideosEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.util.Utils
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
 * The videos hidden with the Hide (local) of the context menu: from every section, whichever it was hidden in, but not from the
 * playlists (see HiddenVideosData)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class VideoGroupHiddenVideosTest {
    private lateinit var data: HiddenVideosData
    private val hiddenIds = ArrayList<String>()
    private var videoCount = 0

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(context)
        data = HiddenVideosEntryPoint.from(context)
    }

    @After
    fun tearDown() {
        // Kept by the instance past the test
        for (videoId in hiddenIds) {
            data.unhide(videoId)
        }

        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun hiddenVideoIsLeftOutOfEverySection() {
        val video = createVideo()
        hide(MediaGroup.TYPE_HOME, video)

        assertEquals(0, createSection(MediaGroup.TYPE_HOME, copy(video)).getSize())
        assertEquals(0, createSection(MediaGroup.TYPE_SUBSCRIPTIONS, copy(video)).getSize())
        assertEquals(0, createPage(MediaGroup.TYPE_SEARCH, copy(video)).getSize())
    }

    @Test
    fun hiddenFromAnySectionIsLeftOutOfTheOthers() {
        val sections = intArrayOf(
            MediaGroup.TYPE_HOME,
            MediaGroup.TYPE_SHORTS,
            MediaGroup.TYPE_GAMING,
            MediaGroup.TYPE_SUBSCRIPTIONS,
            MediaGroup.TYPE_HISTORY,
            MediaGroup.TYPE_NOTIFICATIONS,
            MediaGroup.TYPE_CHANNEL_UPLOADS,
            "Pinned channel".hashCode()
        )

        for (sectionId in sections) {
            val video = createVideo()
            hide(sectionId, video)

            assertEquals("section $sectionId", 0, createSection(sectionId, copy(video)).getSize())
            assertEquals("section $sectionId", 0, createSection(MediaGroup.TYPE_MUSIC, copy(video)).getSize())
            assertEquals("section $sectionId", 0, createPage(MediaGroup.TYPE_SUGGESTIONS, copy(video)).getSize())
        }
    }

    /**
     * Search, the player's suggestions: hidden there, it's left out of the sections too
     */
    @Test
    fun pagesHideFromEverySection() {
        val types = intArrayOf(MediaGroup.TYPE_SEARCH, MediaGroup.TYPE_SUGGESTIONS)

        for (type in types) {
            val page = createPage(type)

            assertEquals("type $type", type, page.getHiddenVideosSection())

            val video = createVideo()
            hide(type, video)
            page.add(copy(video))

            assertEquals("type $type", 0, page.getSize())
            assertEquals("type $type", 0, createSection(MediaGroup.TYPE_HOME, copy(video)).getSize())
        }
    }

    /**
     * A channel page shows all of the channel's videos, as SmartTube's Hide of Subscriptions left them (#178): its rows and its
     * uploads. Nothing can be hidden from it either.
     */
    @Test
    fun channelPageKeepsHiddenVideos() {
        val types = intArrayOf(MediaGroup.TYPE_CHANNEL, MediaGroup.TYPE_CHANNEL_UPLOADS)

        for (type in types) {
            assertEquals("type $type", MediaGroup.TYPE_UNDEFINED, createPage(type).getHiddenVideosSection())
            assertFalse("type $type", HiddenVideosData.isSupportedSection(createPage(type).getHiddenVideosSection()))

            val video = createVideo()
            hide(MediaGroup.TYPE_SUBSCRIPTIONS, video)

            assertEquals("type $type", 1, createPage(type, copy(video)).getSize())
            assertEquals("type $type", 0, createSection(MediaGroup.TYPE_SUBSCRIPTIONS, copy(video)).getSize())
        }
    }

    /**
     * Hidden from a channel page before it kept them (#178): still left out of the sections, but not of the channel pages
     */
    @Test
    fun hiddenFromChannelPageBeforeIsLeftOutOfTheSections() {
        val video = createVideo()
        hide(MediaGroup.TYPE_CHANNEL, video)

        assertEquals(1, createPage(MediaGroup.TYPE_CHANNEL, copy(video)).getSize())
        assertEquals(0, createSection(MediaGroup.TYPE_HOME, copy(video)).getSize())
        assertEquals(0, createPage(MediaGroup.TYPE_SEARCH, copy(video)).getSize())
    }

    /**
     * Unlike a channel page, a channel pinned to the sidebar and the Channels section are sections: they leave a hidden video out
     */
    @Test
    fun pinnedChannelAndChannelsSectionHide() {
        val video = createVideo()
        hide(MediaGroup.TYPE_SUBSCRIPTIONS, video)

        assertEquals(0, createSection(MediaGroup.TYPE_CHANNEL_UPLOADS, copy(video)).getSize())
        assertEquals(0, createPinnedChannel("UCclimbing", MediaGroup.TYPE_CHANNEL, copy(video)).getSize())
        assertEquals(0, createPinnedChannel("UCcooking", MediaGroup.TYPE_CHANNEL_UPLOADS, copy(video)).getSize())
    }

    /**
     * E.g. a playlist page: no section to hide a video from, and the hidden ones are kept
     */
    @Test
    fun playlistPageIsNoSection() {
        assertEquals(MediaGroup.TYPE_UNDEFINED, createPage(MediaGroup.TYPE_USER_PLAYLISTS).getHiddenVideosSection())
        assertFalse(HiddenVideosData.isSupportedSection(createPage(MediaGroup.TYPE_USER_PLAYLISTS).getHiddenVideosSection()))

        val video = createVideo()
        hide(MediaGroup.TYPE_HOME, video)

        assertEquals(1, createPage(MediaGroup.TYPE_USER_PLAYLISTS, copy(video)).getSize())
    }

    /**
     * The user's own lists keep a video hidden elsewhere, as SmartTube's Hide of Subscriptions left them (#126): Playlists, Watch
     * later and a pinned playlist, by its id or opened as a channel. Nothing can be hidden from them either.
     */
    @Test
    fun playlistsKeepHiddenVideos() {
        val video = createVideo()
        hide(MediaGroup.TYPE_SUBSCRIPTIONS, video)

        val playlists = ArrayList<VideoGroup>()
        playlists.add(createSection(MediaGroup.TYPE_USER_PLAYLISTS, copy(video)))
        playlists.add(createSection(MediaGroup.TYPE_WATCH_LATER, copy(video)))
        playlists.add(createPinnedPlaylist("PLclimbing", null, copy(video)))
        playlists.add(createPinnedPlaylist(null, "VLPLcooking", copy(video)))

        for (playlist in playlists) {
            assertEquals(1, playlist.getSize())
            assertFalse(playlist.isHiddenNow(playlist.get(0)))
            assertFalse(HiddenVideosData.isSupportedSection(playlist.getHiddenVideosSection(playlist.get(0))))
        }

        assertEquals(0, createSection(MediaGroup.TYPE_SUBSCRIPTIONS, copy(video)).getSize())
        assertEquals(0, createSection(MediaGroup.TYPE_HOME, copy(video)).getSize())
    }

    /**
     * A pinned channel isn't a playlist: hidden there, as from the other sections
     */
    @Test
    fun pinnedChannelIsNoPlaylist() {
        val channel = Video()
        channel.channelId = "UCclimbing"
        val pinned = VideoGroup.from(BrowseSection("Climbing".hashCode(), "Climbing", BrowseSection.TYPE_GRID, 0, false, channel))

        assertEquals("Climbing".hashCode(), pinned.getHiddenVideosSection())

        val video = createVideo()
        hide(MediaGroup.TYPE_HOME, video)
        pinned.add(copy(video))

        assertEquals(0, pinned.getSize())
    }

    /**
     * The player's suggestions: the playlist playing there (its videos have its id) keeps a hidden video, as on its page, and Hide
     * isn't offered for it. The other suggestions leave it out.
     */
    @Test
    fun playlistPlayingInTheSuggestionsKeepsHiddenVideos() {
        val video = createVideo()
        hide(MediaGroup.TYPE_HOME, video)

        val inPlaylist = copy(video)
        inPlaylist.playlistId = "PLclimbing"
        val playlistRow = createPage(MediaGroup.TYPE_SUGGESTIONS, inPlaylist)

        assertEquals(1, playlistRow.getSize())
        assertFalse(playlistRow.isHiddenNow(playlistRow.get(0)))
        assertEquals(MediaGroup.TYPE_UNDEFINED, playlistRow.getHiddenVideosSection(playlistRow.get(0)))
        assertEquals(MediaGroup.TYPE_SUGGESTIONS, playlistRow.getHiddenVideosSection(createVideo()))

        assertEquals(0, createPage(MediaGroup.TYPE_SUGGESTIONS, copy(video)).getSize())
    }

    /**
     * The row of the Unhide section: the subscription groups are one, their sections and their rows of Home. The Subscriptions row of
     * Home is Subscriptions. The other rows of Home are Home's. Hidden from one, it's left out of all of them.
     */
    @Test
    fun rowsOfHomeAreTheirSections() {
        assertEquals(SectionFilterData.SECTION_CHANNEL_GROUPS, createGroupGrid("Climbing").getHiddenVideosSection())
        assertEquals(SectionFilterData.SECTION_CHANNEL_GROUPS, createRow(Row.channelGroup("group", "Cooking")).getHiddenVideosSection())
        assertEquals(MediaGroup.TYPE_SUBSCRIPTIONS, createRow(Row.subscriptions()).getHiddenVideosSection())
        assertEquals(MediaGroup.TYPE_HOME, createRow(null).getHiddenVideosSection())

        val video = createVideo()
        hide(SectionFilterData.SECTION_CHANNEL_GROUPS, video)

        val climbing = createGroupGrid("Climbing")
        climbing.add(copy(video))
        val cookingRow = createRow(Row.channelGroup("group", "Cooking"))
        cookingRow.add(copy(video))
        val youTubeRow = createRow(null)
        youTubeRow.add(copy(video))

        assertEquals(0, climbing.getSize())
        assertEquals(0, cookingRow.getSize())
        assertEquals(0, youTubeRow.getSize())
    }

    /**
     * A playlist's video id is its first video's, a channel card or a show isn't a video
     */
    @Test
    fun onlyVideoCardsAreHidden() {
        val video = createVideo()
        hide(MediaGroup.TYPE_HOME, video)

        val playlist = copy(video)
        playlist.itemType = MediaItem.TYPE_PLAYLIST
        val show = copy(video)
        show.isShow = true
        val chapter = copy(video)
        chapter.isChapter = true

        // A row apart for each: the same video id twice is taken for a duplicate (see VideoGroup.add)
        assertEquals(1, createSection(MediaGroup.TYPE_HOME, playlist).getSize())
        assertEquals(1, createSection(MediaGroup.TYPE_HOME, show).getSize())
        assertEquals(1, createSection(MediaGroup.TYPE_HOME, chapter).getSize())
        assertFalse(VideoGroup.isHideableCard(playlist))
        assertFalse(VideoGroup.isHideableCard(show))
        assertFalse(VideoGroup.isHideableCard(chapter))
        assertTrue(VideoGroup.isHideableCard(video))
    }

    /**
     * The rows already shown let it go when the filters are applied again (see VideoGroupObjectAdapter.refilterAll), whichever section
     * they're of
     */
    @Test
    fun shownVideoIsRemovedOnceHidden() {
        val video = createVideo()
        val home = createSection(MediaGroup.TYPE_HOME, video)
        val subscriptions = createSection(MediaGroup.TYPE_SUBSCRIPTIONS, copy(video))

        assertFalse(home.isHiddenNow(home.get(0)))
        assertFalse(subscriptions.isHiddenNow(subscriptions.get(0)))

        hide(MediaGroup.TYPE_HOME, video)

        assertTrue(home.isHiddenNow(home.get(0)))
        assertTrue(subscriptions.isHiddenNow(subscriptions.get(0)))
    }

    /**
     * A row left with only cards without a video isn't shown (see BrowsePresenter)
     */
    @Test
    fun hiddenVideosAreCounted() {
        val video = createVideo()
        hide(MediaGroup.TYPE_HOME, video)

        val channel = Video()
        channel.itemType = MediaItem.TYPE_CHANNEL
        channel.channelId = "UCclimbing"
        channel.title = "Climbing"

        assertTrue(createSection(MediaGroup.TYPE_HOME, copy(video), channel).hasOnlyHiddenVideos())
    }

    /**
     * Its cards are the hidden ones: nothing hides them there
     */
    @Test
    fun unhideSectionShowsTheHiddenVideos() {
        val video = createVideo()
        hide(MediaGroup.TYPE_HOME, video)

        val unhide = BrowseSection(MediaGroup.TYPE_HIDDEN_VIDEOS, "Unhide", BrowseSection.TYPE_ROW, 0)
        val row = VideoGroup.from(data.getSections()[0].videos, unhide, -1)

        assertEquals(1, row.getSize())
        assertTrue(row.get(0)!!.belongsToHiddenVideos())
        assertFalse(row.isHiddenNow(row.get(0)))
    }

    private fun hide(sectionId: Int, video: Video) {
        data.hide(sectionId, null, video)
        hiddenIds.add(video.videoId!!)
    }

    /**
     * Ids of their own: the hidden ones outlive the test, unless unhidden
     */
    private fun createVideo(): Video {
        videoCount++
        val video = Video()
        video.itemType = MediaItem.TYPE_VIDEO
        video.videoId = "hiddenVideo$videoCount"
        video.title = "Video $videoCount"
        return video
    }

    private companion object {
        private val HOME = BrowseSection(MediaGroup.TYPE_HOME, "Home", BrowseSection.TYPE_ROW, 0)

        private fun createSection(sectionId: Int, vararg videos: Video): VideoGroup {
            val group = VideoGroup.from(BrowseSection(sectionId, "Section", BrowseSection.TYPE_GRID, 0))

            for (video in videos) {
                group.add(video)
            }

            return group
        }

        /**
         * A channel pinned to the sidebar, its rows or its uploads
         */
        private fun createPinnedChannel(channelId: String, type: Int, vararg videos: Video): VideoGroup {
            val pinned = Video()
            pinned.channelId = channelId
            pinned.itemType = MediaItem.TYPE_CHANNEL
            val group = VideoGroup.from(BrowseSection(channelId.hashCode(), channelId, BrowseSection.TYPE_GRID, 0, false, pinned))
            group.setType(type)

            for (video in videos) {
                group.add(video)
            }

            return group
        }

        /**
         * Search, a channel page or the player's suggestions: no sidebar section
         */
        private fun createPage(type: Int): VideoGroup {
            val group = VideoGroup.from(ArrayList<Video>())
            group.setType(type)
            return group
        }

        private fun createPage(type: Int, vararg videos: Video): VideoGroup {
            val group = createPage(type)

            for (video in videos) {
                group.add(video)
            }

            return group
        }

        /**
         * A playlist pinned to the sidebar: by its id, or opened as a channel "VL" + its id
         */
        private fun createPinnedPlaylist(playlistId: String?, channelId: String?, vararg videos: Video): VideoGroup {
            val pinned = Video()
            pinned.playlistId = playlistId
            pinned.channelId = channelId
            pinned.itemType = MediaItem.TYPE_PLAYLIST
            val title = playlistId ?: channelId!!
            val group = VideoGroup.from(BrowseSection(title.hashCode(), title, BrowseSection.TYPE_GRID, 0, false, pinned))

            for (video in videos) {
                group.add(video)
            }

            return group
        }

        private fun createGroupGrid(title: String): VideoGroup {
            val pinned = Video()
            pinned.channelGroupId = title
            return VideoGroup.from(BrowseSection(title.hashCode(), title, BrowseSection.TYPE_GRID, 0, false, pinned))
        }

        private fun createRow(addedHomeRow: Row?): VideoGroup = VideoGroup.from(EmptyMediaGroup(), HOME, 0, null, addedHomeRow)

        /**
         * The same video in another row: a card belongs to one
         */
        private fun copy(video: Video): Video {
            val copy = Video()
            copy.itemType = video.itemType
            copy.videoId = video.videoId
            copy.title = video.title
            return copy
        }
    }

    /**
     * A feed without a type, as the one of a subscription group: the cards are added after
     */
    private class EmptyMediaGroup : MediaGroup {
        override val type: Int get() = MediaGroup.TYPE_UNDEFINED

        override val mediaItems: List<MediaItem?> get() = ArrayList()

        override val title: String? get() = null

        override val channelId: String? get() = null

        override val params: String? get() = null

        override val reloadPageKey: String? get() = null

        override val nextPageKey: String? get() = null

        override val channelUrl: String? get() = null

        override fun isEmpty(): Boolean = true

        override val topic: Int get() = MediaGroup.TOPIC_NONE

        override val isChannelRow: Boolean get() = false

        override val isSearchTopicRow: Boolean get() = false

        override val rowKind: Int get() = MediaGroup.ROW_KIND_NONE

        override val filteredVideoCount: Int get() = 0
    }
}
