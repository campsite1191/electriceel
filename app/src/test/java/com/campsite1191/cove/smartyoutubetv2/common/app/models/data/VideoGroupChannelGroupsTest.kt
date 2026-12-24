package com.campsite1191.cove.model

import android.content.Context
import com.campsite1191.cove.config.prefs.ChannelGroupFilterData
import com.campsite1191.cove.config.prefs.HomeRowsData.Row
import com.campsite1191.cove.di.ChannelGroupFilterDataEntryPoint
import com.campsite1191.cove.di.ChannelGroupServiceWrapperEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.manager.SubscriptionsManagerTesting
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.presenter.dialogs.menu.providers.channelgroup.ChannelGroupServiceWrapper
import com.campsite1191.cove.util.Utils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The channels in the subscription groups, hidden from the areas picked for them (see ChannelGroupFilterData)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class VideoGroupChannelGroupsTest {
    private lateinit var service: ChannelGroupServiceWrapper
    private lateinit var data: ChannelGroupFilterData
    private val groups = ArrayList<ItemGroup>()
    private lateinit var climbing: ItemGroup

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(context)
        service = ChannelGroupServiceWrapperEntryPoint.from(context)
        data = ChannelGroupFilterDataEntryPoint.from(context)
        climbing = createGroup("Climbing", "UCclimbing", "World Climbing", "UCifsc", "IFSC")
    }

    @After
    fun tearDown() {
        for (group in groups) {
            service.removeChannelGroup(group)
        }

        // The defaults
        for (area in 0..ChannelGroupFilterData.AREA_HOME_SUBSCRIPTIONS_ROW) {
            data.setHidden(area, false)
            data.setSubscribedHidden(area, false)
        }

        SubscriptionsManagerTesting.reset(RuntimeEnvironment.getApplication())

        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun nothingIsHiddenByDefault() {
        val home = createRow(HOME, null, createVideo("UCclimbing", "World Climbing"))

        assertEquals(1, home.getSize())
    }

    @Test
    fun channelsAreHiddenOnlyFromThePickedSections() {
        data.setHidden(MediaGroup.TYPE_HOME, true)

        val home = createRow(
            HOME,
            null,
            createVideo("UCclimbing", "World Climbing"),
            createVideo("UCifsc", "IFSC"),
            createVideo("UCcooking", "Cooking")
        )
        val gaming = createRow(GAMING, null, createVideo("UCclimbing", "World Climbing"))
        val subscriptions = createRow(SUBSCRIPTIONS, null, createVideo("UCclimbing", "World Climbing"))

        assertEquals(listOf("Cooking"), getAuthors(home))
        assertEquals(1, gaming.getSize())
        assertEquals(1, subscriptions.getSize())
    }

    @Test
    fun channelsAreHiddenFromTheSubscriptionsSection() {
        data.setHidden(MediaGroup.TYPE_SUBSCRIPTIONS, true)

        val subscriptions = createGrid(SUBSCRIPTIONS, createVideo("UCclimbing", "World Climbing"), createVideo("UCcooking", "Cooking"))
        val home = createRow(HOME, null, createVideo("UCclimbing", "World Climbing"))

        assertEquals(listOf("Cooking"), getAuthors(subscriptions))
        assertEquals(1, home.getSize())
    }

    /**
     * Most TV cards have only the channel name: the name the channel had when it was added to the group
     */
    @Test
    fun channelIsFoundByItsNameWhenTheCardHasNoId() {
        data.setHidden(MediaGroup.TYPE_HOME, true)

        val home = createRow(HOME, null, createVideo(null, "World Climbing"), createVideo(null, "world climbing"))

        assertEquals(listOf("world climbing"), getAuthors(home))
    }

    /**
     * Another channel of the same name, or the channel after it was renamed
     */
    @Test
    fun idWinsOverTheName() {
        data.setHidden(MediaGroup.TYPE_HOME, true)

        val home = createRow(HOME, null, createVideo("UCimpostor", "World Climbing"), createVideo("UCclimbing", "Climbing TV"))

        assertEquals(listOf("World Climbing"), getAuthors(home))
    }

    /**
     * The card has only "X and Y": hidden by either channel
     */
    @Test
    fun collaborationIsHiddenByEitherChannel() {
        data.setHidden(MediaGroup.TYPE_HOME, true)

        val home = createRow(HOME, null, createVideo(null, "Cooking and IFSC"), createVideo(null, "Cooking and Baking"))

        assertEquals(listOf("Cooking and Baking"), getAuthors(home))
    }

    /**
     * The Subscriptions row added to Home is an area of its own: Home is YouTube's rows
     */
    @Test
    fun subscriptionsRowOfHomeIsAnAreaOfItsOwn() {
        data.setHidden(ChannelGroupFilterData.AREA_HOME_SUBSCRIPTIONS_ROW, true)

        val subscriptionsRow = createRow(HOME, Row.subscriptions(), createVideo("UCclimbing", "World Climbing"), createVideo("UCcooking", "Cooking"))
        val youTubeRow = createRow(HOME, null, createVideo("UCclimbing", "World Climbing"))

        assertEquals(listOf("Cooking"), getAuthors(subscriptionsRow))
        assertEquals(1, youTubeRow.getSize())

        data.setHidden(ChannelGroupFilterData.AREA_HOME_SUBSCRIPTIONS_ROW, false)
        data.setHidden(MediaGroup.TYPE_HOME, true)

        assertEquals(1, createRow(HOME, Row.subscriptions(), createVideo("UCclimbing", "World Climbing")).getSize())
    }

    /**
     * Added to Home on purpose: the row of a group would hide its own channels
     */
    @Test
    fun otherRowsAddedToHomeKeepTheirVideos() {
        data.setHidden(MediaGroup.TYPE_HOME, true)
        data.setHidden(ChannelGroupFilterData.AREA_HOME_SUBSCRIPTIONS_ROW, true)

        val groupRow = createRow(HOME, Row.channelGroup(climbing.id, "Climbing"), createVideo("UCclimbing", "World Climbing"))
        val channelRow = createRow(HOME, Row.channel("UCifsc", "IFSC"), createVideo("UCifsc", "IFSC"))

        assertEquals(1, groupRow.getSize())
        assertEquals(1, channelRow.getSize())
    }

    @Test
    fun pagesAddedLaterAreFilteredToo() {
        data.setHidden(ChannelGroupFilterData.AREA_HOME_SUBSCRIPTIONS_ROW, true)

        val subscriptionsRow = createRow(HOME, Row.subscriptions(), createVideo("UCcooking", "Cooking"))
        VideoGroup.from(subscriptionsRow, TestMediaGroup(createVideo("UCclimbing", "World Climbing"), createVideo("UCbaking", "Baking")))

        assertEquals(listOf("Cooking", "Baking"), getAuthors(subscriptionsRow))
    }

    /**
     * Read again after the group is changed (see ChannelGroupServiceWrapper.addChannelGroup)
     */
    @Test
    fun channelAddedToTheGroupLaterIsHidden() {
        data.setHidden(MediaGroup.TYPE_HOME, true)

        assertEquals(1, createRow(HOME, null, createVideo("UCbouldering", "Bouldering")).getSize())

        climbing.add(service.createChannel("Bouldering", null, "UCbouldering"))
        service.addChannelGroup(climbing)

        assertEquals(0, createRow(HOME, null, createVideo("UCbouldering", "Bouldering")).getSize())
        assertEquals(0, createRow(HOME, null, createVideo(null, "Bouldering")).getSize())

        climbing.remove("UCbouldering")
        service.addChannelGroup(climbing)

        assertEquals(1, createRow(HOME, null, createVideo("UCbouldering", "Bouldering")).getSize())
    }

    @Test
    fun channelsOfEveryGroupAreHidden() {
        createGroup("Cooking", "UCcooking", "Cooking")
        data.setHidden(MediaGroup.TYPE_HOME, true)

        val home = createRow(
            HOME,
            null,
            createVideo("UCclimbing", "World Climbing"),
            createVideo("UCcooking", "Cooking"),
            createVideo("UCbaking", "Baking")
        )

        assertEquals(listOf("Baking"), getAuthors(home))
    }

    /**
     * Read again after a group is gone (see ChannelGroupServiceWrapper.removeChannelGroup): the areas stay, for the other groups
     */
    @Test
    fun channelsOfARemovedGroupAreShownAgain() {
        createGroup("Cooking", "UCcooking", "Cooking")
        data.setHidden(MediaGroup.TYPE_HOME, true)

        assertEquals(0, createRow(HOME, null, createVideo("UCclimbing", "World Climbing")).getSize())

        service.removeChannelGroup(climbing)

        assertTrue(data.isHidden(MediaGroup.TYPE_HOME))
        assertNull(service.findChannelGroupById(climbing.id))
        assertEquals(1, createRow(HOME, null, createVideo("UCclimbing", "World Climbing")).getSize())
        assertEquals(0, createRow(HOME, null, createVideo("UCcooking", "Cooking")).getSize())
    }

    /**
     * Only videos: a channel card (e.g. a row of channels) and a playlist are left alone
     */
    @Test
    fun cardsWithoutAVideoAreLeftAlone() {
        data.setHidden(MediaGroup.TYPE_HOME, true)

        val channel = createVideo("UCclimbing", "World Climbing")
        channel.videoId = null
        channel.itemType = MediaItem.TYPE_CHANNEL

        val home = createRow(HOME, null, channel)

        assertEquals(1, home.getSize())
        assertEquals("UCclimbing", home.get(0)!!.channelId)
    }

    /**
     * A pinned item (its section has a hash id), the player's suggestions and search aren't areas
     */
    @Test
    fun groupsOutOfTheSectionsKeepTheirVideos() {
        for (area in 0..ChannelGroupFilterData.AREA_HOME_SUBSCRIPTIONS_ROW) {
            data.setHidden(area, true)
        }

        val pinned = createGrid(createSection("Climbing".hashCode()), createVideo("UCclimbing", "World Climbing"))
        val suggestions = VideoGroup.from(ArrayList<Video>())
        suggestions.setType(MediaGroup.TYPE_SUGGESTIONS)
        suggestions.add(createVideo("UCclimbing", "World Climbing"))
        val search = VideoGroup.from(ArrayList<Video>())
        search.setType(MediaGroup.TYPE_SEARCH)
        search.add(createVideo("UCclimbing", "World Climbing"))

        assertEquals(1, pinned.getSize())
        assertEquals(1, suggestions.getSize())
        assertEquals(1, search.getSize())
    }

    /**
     * Forgotten Weapons was added to the group from the card of a collaboration: the group has it under "X and Y".
     * A card with the name alone is of it by the id of the subscribed channel of the name.
     */
    @Test
    fun channelAddedUnderACollaborationNameIsFoundByItsSubscribedName() {
        createGroup("Guns", "UCfw", "Forgotten Weapons and Jackson Crawford")
        data.setHidden(MediaGroup.TYPE_HOME, true)

        // Not known before the subscriptions are
        assertEquals(1, createRow(HOME, null, createVideo(null, "Forgotten Weapons")).getSize())

        setSubscriptions("UCfw", "Forgotten Weapons", "UCjc", "Jackson Crawford")

        val home = createRow(
            HOME,
            null,
            createVideo(null, "Forgotten Weapons"),
            createVideo("UCfw", "Forgotten Weapons"),
            createVideo(null, "Jackson Crawford"),
            createVideo(null, "Forgotten Weapons and Ian McCollum")
        )

        assertEquals(listOf("Jackson Crawford"), getAuthors(home))
    }

    /**
     * The rows YouTube recommends: Recommended and the others, not the user's own
     */
    @Test
    fun subscribedChannelsAreHiddenFromTheRowsYouTubeRecommends() {
        setSubscriptions("UCfexl", "Fexl", "UCsteve", "Steve Mould")
        data.setSubscribedHidden(MediaGroup.TYPE_HOME, true)

        val recommended = createRow(
            HOME,
            null,
            MediaGroup.ROW_KIND_RECOMMENDED,
            createVideo(null, "Fexl"),
            createVideo("UCsteve", "Steve"),
            createVideo(null, "Fexl and Fexl Doc"),
            createVideo("UCcooking", "Cooking"),
            createVideo(null, "Cooking and Baking")
        )
        val topic = createRow(HOME, null, MediaGroup.ROW_KIND_NONE, createVideo(null, "Fexl"), createVideo(null, "Cooking"))

        assertEquals(listOf("Cooking", "Cooking and Baking"), getAuthors(recommended))
        assertEquals(listOf("Cooking"), getAuthors(topic))
        // Not the channels of the groups: their areas are apart
        assertEquals(1, createRow(HOME, null, createVideo("UCclimbing", "World Climbing")).getSize())
    }

    /**
     * Recently uploaded is the subscriptions' videos, Continue watching and Watch later are the user's own: the pages added later too
     */
    @Test
    fun subscribedChannelsStayInTheUsersOwnRows() {
        setSubscriptions("UCfexl", "Fexl")
        data.setSubscribedHidden(MediaGroup.TYPE_HOME, true)

        for (kind in intArrayOf(MediaGroup.ROW_KIND_RECENTLY_UPLOADED, MediaGroup.ROW_KIND_CONTINUE_WATCHING, MediaGroup.ROW_KIND_WATCH_LATER)) {
            val row = createRow(HOME, null, kind, createVideo(null, "Fexl"))
            VideoGroup.from(row, TestMediaGroup(createVideo("UCfexl", "Fexl")))

            assertEquals(listOf("Fexl", "Fexl"), getAuthors(row))
        }

        val recommended = createRow(HOME, null, MediaGroup.ROW_KIND_RECOMMENDED, createVideo(null, "Cooking"))
        VideoGroup.from(recommended, TestMediaGroup(createVideo("UCfexl", "Fexl")))

        assertEquals(listOf("Cooking"), getAuthors(recommended))
    }

    /**
     * Only the sections picked. Never Subscriptions or the rows added to Home: they'd be left with nothing.
     */
    @Test
    fun subscribedChannelsStayOutOfThePickedSections() {
        setSubscriptions("UCfexl", "Fexl")

        for (area in 0..ChannelGroupFilterData.AREA_HOME_SUBSCRIPTIONS_ROW) {
            data.setSubscribedHidden(area, area != MediaGroup.TYPE_GAMING)
        }

        assertEquals(1, createRow(GAMING, null, createVideo("UCfexl", "Fexl")).getSize())
        assertEquals(1, createGrid(SUBSCRIPTIONS, createVideo("UCfexl", "Fexl")).getSize())
        assertEquals(1, createRow(HOME, Row.subscriptions(), createVideo("UCfexl", "Fexl")).getSize())
        assertEquals(1, createRow(HOME, Row.channel("UCfexl", "Fexl"), createVideo("UCfexl", "Fexl")).getSize())
        assertEquals(0, createRow(HOME, null, createVideo("UCfexl", "Fexl")).getSize())
    }

    private fun createGroup(title: String, vararg channels: String): ItemGroup {
        val items = ArrayList<ItemGroup.Item>()

        for (i in channels.indices step 2) {
            items.add(service.createChannel(channels[i + 1], null, channels[i]))
        }

        val group = service.createChannelGroup(title, null, items)
        service.addChannelGroup(group)
        groups.add(group)

        return group
    }

    private companion object {
        private val HOME = createSection(MediaGroup.TYPE_HOME)
        private val GAMING = createSection(MediaGroup.TYPE_GAMING)
        private val SUBSCRIPTIONS = createSection(MediaGroup.TYPE_SUBSCRIPTIONS)
        private var videoCount = 0

        private fun setSubscriptions(vararg channels: String) {
            val namesById = HashMap<String, String>()

            for (i in channels.indices step 2) {
                namesById[channels[i]] = channels[i + 1]
            }

            SubscriptionsManagerTesting.setChannels(RuntimeEnvironment.getApplication(), namesById)
        }

        private fun createRow(section: BrowseSection, addedHomeRow: Row?, vararg videos: Video): VideoGroup = VideoGroup.from(TestMediaGroup(*videos), section, 0, null, addedHomeRow)

        private fun createRow(section: BrowseSection, addedHomeRow: Row?, rowKind: Int, vararg videos: Video): VideoGroup = VideoGroup.from(TestMediaGroup(rowKind, *videos), section, 0, null, addedHomeRow)

        private fun createGrid(section: BrowseSection, vararg videos: Video): VideoGroup {
            val group = VideoGroup.from(section)

            for (video in videos) {
                group.add(video)
            }

            return group
        }

        private fun createSection(id: Int): BrowseSection = BrowseSection(id, "Section", BrowseSection.TYPE_ROW, 0)

        private fun getAuthors(group: VideoGroup): List<String?> {
            val result = ArrayList<String?>()

            for (video in group.videos) {
                result.add(video.author)
            }

            return result
        }

        private fun createVideo(channelId: String?, author: String): Video {
            videoCount++
            val video = Video()
            video.itemType = MediaItem.TYPE_VIDEO
            video.videoId = "video$videoCount"
            video.title = "Video $videoCount"
            video.channelId = channelId
            video.author = author
            return video
        }
    }

    private class TestMediaGroup(kind: Int, vararg videos: Video) : MediaGroup {
        private val mRowKind = kind
        private val items = ArrayList<MediaItem?>()

        constructor(vararg videos: Video) : this(MediaGroup.ROW_KIND_NONE, *videos)

        init {
            for (video in videos) {
                items.add(SimpleMediaItem.from(video))
            }
        }

        override val type: Int get() = MediaGroup.TYPE_HOME

        override val mediaItems: List<MediaItem?> get() = items

        override val title: String? get() = "Row"

        override val channelId: String? get() = null

        override val params: String? get() = null

        override val reloadPageKey: String? get() = null

        override val nextPageKey: String? get() = null

        override val channelUrl: String? get() = null

        override fun isEmpty(): Boolean = items.isEmpty()

        override val topic: Int get() = MediaGroup.TOPIC_NONE

        override val isChannelRow: Boolean get() = false

        override val isSearchTopicRow: Boolean get() = false

        override val rowKind: Int get() = mRowKind

        override val filteredVideoCount: Int get() = 0
    }
}
