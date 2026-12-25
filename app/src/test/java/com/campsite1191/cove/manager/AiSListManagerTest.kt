package com.campsite1191.cove.manager

import android.content.Context
import com.campsite1191.cove.config.prefs.AiSListFilterData
import com.campsite1191.cove.coroutines.TestFlows
import com.campsite1191.cove.coroutines.TestSubject
import com.campsite1191.cove.di.AiSListEntryPoint
import com.campsite1191.cove.di.AiSListFilterDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.VideoChannel
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.model.BrowseSection
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.util.Utils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class AiSListManagerTest {
    private lateinit var filterData: AiSListFilterData

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(context)
        filterData = AiSListFilterDataEntryPoint.from(context)
        disableAll()

        // Lists are stored lowercased
        val blocklist = hashSetOf(AI_HANDLE.lowercase())
        val warnlist = hashSetOf(WARN_HANDLE.lowercase())
        AiSListEntryPoint.from(context).setListsForTesting(blocklist, warnlist)
    }

    @After
    fun tearDown() {
        disableAll()
        MediaServiceData.instance.dataApiKey = null
        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun nothingIsMarkedWhileFiltersAreOff() {
        val home = createGroup(MediaGroup.TYPE_HOME)

        addVideos(home)

        assertEquals(3, home.size)
        assertTrue(home.videos.all { it.aiMarkList == -1 })
    }

    @Test
    fun blocklistedChannelIsMarkedOnlyInEnabledSection() {
        filterData.setSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)

        val home = createGroup(MediaGroup.TYPE_HOME)
        val search = createGroup(MediaGroup.TYPE_SEARCH)
        addVideos(home)
        addVideos(search)

        assertEquals(3, home.size)
        assertEquals(AiSListFilterData.LIST_BLOCKLIST, home.markOf(AI_HANDLE))
        assertEquals(-1, home.markOf(WARN_HANDLE))
        assertEquals(-1, home.markOf(HUMAN_HANDLE))
        assertEquals(3, search.size)
        assertTrue(search.videos.all { it.aiMarkList == -1 })
    }

    @Test
    fun warnlistIsIndependentOfBlocklist() {
        filterData.setSectionEnabled(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.SECTION_SUBSCRIPTIONS, true)

        val subscriptions = createGroup(MediaGroup.TYPE_SUBSCRIPTIONS)
        addVideos(subscriptions)

        assertEquals(3, subscriptions.size)
        assertEquals(-1, subscriptions.markOf(AI_HANDLE))
        assertEquals(AiSListFilterData.LIST_WARNLIST, subscriptions.markOf(WARN_HANDLE))
        assertEquals(-1, subscriptions.markOf(HUMAN_HANDLE))
    }

    @Test
    fun channelPageIsMarkedInChannelsSection() {
        filterData.setSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_CHANNELS, true)

        // Sidebar Channels section
        val channelsSection = createGroup(MediaGroup.TYPE_CHANNEL_UPLOADS)
        addVideos(channelsSection)
        assertEquals(3, channelsSection.size)
        assertEquals(AiSListFilterData.LIST_BLOCKLIST, channelsSection.markOf(AI_HANDLE))
        assertEquals(-1, channelsSection.markOf(WARN_HANDLE))

        // The channel page has no browse section
        val channelPage = VideoGroup.from(ArrayList<Video>())
        channelPage.type = MediaGroup.TYPE_CHANNEL_UPLOADS
        addVideos(channelPage)
        assertEquals(3, channelPage.size)
        assertEquals(AiSListFilterData.LIST_BLOCKLIST, channelPage.markOf(AI_HANDLE))
        assertEquals(-1, channelPage.markOf(WARN_HANDLE))
    }

    @Test
    fun historyPlaylistsAndWatchLaterAreMarked() {
        assertEquals(AiSListFilterData.SECTION_HISTORY, AiSListManager.getSection(MediaGroup.TYPE_HISTORY, true))
        assertEquals(AiSListFilterData.SECTION_PLAYLISTS, AiSListManager.getSection(MediaGroup.TYPE_USER_PLAYLISTS, true))
        // The sidebar section, as the playlist opened as a channel
        assertEquals(AiSListFilterData.SECTION_WATCH_LATER, AiSListManager.getSection(MediaGroup.TYPE_WATCH_LATER, true))
        // A playlist page is opened like a channel page
        assertEquals(AiSListFilterData.SECTION_PLAYLISTS, AiSListManager.getSection(MediaGroup.TYPE_CHANNEL_UPLOADS, false, "VLPLxxxx"))
        assertEquals(AiSListFilterData.SECTION_WATCH_LATER, AiSListManager.getSection(MediaGroup.TYPE_CHANNEL_UPLOADS, false, "VLWL"))
        assertEquals(AiSListManager.SECTION_CHANNEL_PAGE, AiSListManager.getSection(MediaGroup.TYPE_CHANNEL_UPLOADS, false, "UCxxxx"))
        assertEquals(AiSListFilterData.SECTION_WATCH_LATER, AiSListManager.getSection(MediaGroup.TYPE_USER_PLAYLISTS, true, "VLWL"))
        // The Home row "From your Watch later playlist"
        assertEquals(AiSListFilterData.SECTION_HOME, AiSListManager.getSection(MediaGroup.TYPE_HOME, true, "VLWL"))

        filterData.setSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HISTORY, true)
        filterData.setSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_PLAYLISTS, true)
        filterData.setSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_WATCH_LATER, true)

        val history = createGroup(MediaGroup.TYPE_HISTORY)
        val playlists = createGroup(MediaGroup.TYPE_USER_PLAYLISTS)
        val watchLater = createGroup(MediaGroup.TYPE_WATCH_LATER)
        addVideos(history)
        addVideos(playlists)
        addVideos(watchLater)
        assertEquals(3, history.size)
        assertEquals(3, playlists.size)
        assertEquals(3, watchLater.size)
        assertEquals(AiSListFilterData.LIST_BLOCKLIST, history.markOf(AI_HANDLE))
        assertEquals(AiSListFilterData.LIST_BLOCKLIST, playlists.markOf(AI_HANDLE))
        assertEquals(AiSListFilterData.LIST_BLOCKLIST, watchLater.markOf(AI_HANDLE))
        assertEquals(-1, history.markOf(WARN_HANDLE))
    }

    @Test
    fun newSectionsDontShiftSavedSettings() {
        filterData.setSectionEnabled(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.SECTION_WATCH_LATER, true)

        assertEquals(AiSListFilterData.MARK_COLOR_OFF, filterData.getMarkColor(AiSListFilterData.LIST_BLOCKLIST))
        assertEquals(AiSListFilterData.MARK_COLOR_OFF, filterData.getMarkColor(AiSListFilterData.LIST_WARNLIST))
        for (section in 0 until AiSListFilterData.SECTION_COUNT) {
            assertEquals(section == AiSListFilterData.SECTION_WATCH_LATER, filterData.isSectionChecked(AiSListFilterData.LIST_WARNLIST, section))
            assertEquals(section == AiSListFilterData.SECTION_WATCH_LATER, filterData.isSectionEnabled(AiSListFilterData.LIST_WARNLIST, section))
            assertFalse(filterData.isSectionChecked(AiSListFilterData.LIST_BLOCKLIST, section))
            assertFalse(filterData.isSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, section))
        }
    }

    @Test
    fun everythingCoversEverySectionWithoutTouchingItsSwitches() {
        filterData.setEverythingEnabled(AiSListFilterData.LIST_BLOCKLIST, true)

        val search = createGroup(MediaGroup.TYPE_SEARCH)
        addVideos(search)
        assertEquals(3, search.size)
        assertEquals(AiSListFilterData.LIST_BLOCKLIST, search.markOf(AI_HANDLE))
        // The warnlist is still off
        assertEquals(-1, search.markOf(WARN_HANDLE))

        for (section in 0 until AiSListFilterData.SECTION_COUNT) {
            assertTrue(filterData.isSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, section))
            assertFalse(filterData.isSectionChecked(AiSListFilterData.LIST_BLOCKLIST, section))
        }

        filterData.setEverythingEnabled(AiSListFilterData.LIST_BLOCKLIST, false)
        val search2 = createGroup(MediaGroup.TYPE_SEARCH)
        addVideos(search2)
        assertEquals(3, search2.size)
        assertTrue(search2.videos.all { it.aiMarkList == -1 })
    }

    @Test
    fun eachListHasItsOwnMarkerColor() {
        filterData.setMarkColor(AiSListFilterData.LIST_BLOCKLIST, 0xFFFF0000.toInt())
        filterData.setMarkColor(AiSListFilterData.LIST_WARNLIST, 0xFF2196F3.toInt())
        assertEquals(0xFFFF0000.toInt(), filterData.getMarkColor(AiSListFilterData.LIST_BLOCKLIST))
        assertEquals(0xFF2196F3.toInt(), filterData.getMarkColor(AiSListFilterData.LIST_WARNLIST))

        // The same color for both is fine
        filterData.setMarkColor(AiSListFilterData.LIST_WARNLIST, 0xFFFF0000.toInt())
        assertEquals(0xFFFF0000.toInt(), filterData.getMarkColor(AiSListFilterData.LIST_WARNLIST))

        // A warnlisted channel is marked for the warnlist
        filterData.setSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)
        filterData.setSectionEnabled(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.SECTION_HOME, true)
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        assertEquals(AiSListFilterData.LIST_BLOCKLIST, manager.getMarkedList(AI_HANDLE, AiSListFilterData.SECTION_HOME))
        assertEquals(AiSListFilterData.LIST_WARNLIST, manager.getMarkedList(WARN_HANDLE, AiSListFilterData.SECTION_HOME))

        filterData.setMarkColor(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.MARK_COLOR_OFF)
        filterData.setMarkColor(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.MARK_COLOR_OFF)
    }

    @Test
    fun markerShadeDependsOnTheCardState() {
        // Red is fire engine red on both cards
        assertEquals(0xFFCE2029.toInt(), AiSListFilterData.getMarkShade(AiSListFilterData.MARK_COLOR_RED, false))
        assertEquals(0xFFCE2029.toInt(), AiSListFilterData.getMarkShade(AiSListFilterData.MARK_COLOR_RED, true))

        val colors = intArrayOf(
            AiSListFilterData.MARK_COLOR_ORANGE,
            AiSListFilterData.MARK_COLOR_YELLOW,
            AiSListFilterData.MARK_COLOR_GREEN,
            AiSListFilterData.MARK_COLOR_BLUE,
            AiSListFilterData.MARK_COLOR_PURPLE
        )

        for (color in colors) {
            val normal = AiSListFilterData.getMarkShade(color, false)
            val selected = AiSListFilterData.getMarkShade(color, true)
            assertTrue(normal != selected)
            // The selected card is light, so its shade is darker
            assertTrue(luminance(selected) < luminance(normal))
        }

        // Unknown colors are used as is
        assertEquals(0xFF123456.toInt(), AiSListFilterData.getMarkShade(0xFF123456.toInt(), true))
    }

    private fun luminance(color: Int): Double = 0.2126 * ((color shr 16) and 0xFF) + 0.7152 * ((color shr 8) and 0xFF) + 0.0722 * (color and 0xFF)

    @Test
    fun eachListMarksOnItsOwn() {
        filterData.setSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)
        filterData.setSectionEnabled(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.SECTION_HOME, true)

        val home = createGroup(MediaGroup.TYPE_HOME)
        addVideos(home)

        assertEquals(3, home.size)
        assertEquals(AiSListFilterData.LIST_BLOCKLIST, home.markOf(AI_HANDLE))
        assertEquals(AiSListFilterData.LIST_WARNLIST, home.markOf(WARN_HANDLE))
        assertEquals(-1, home.markOf(HUMAN_HANDLE))
    }

    @Test
    fun blocklistWinsWhenAChannelIsOnBothLists() {
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        manager.setListsForTesting(
            hashSetOf(AI_HANDLE.lowercase()),
            hashSetOf(AI_HANDLE.lowercase(), WARN_HANDLE.lowercase())
        )
        filterData.setSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)
        filterData.setSectionEnabled(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.SECTION_HOME, true)

        assertEquals(AiSListFilterData.LIST_BLOCKLIST, manager.getMarkedList(AI_HANDLE, AiSListFilterData.SECTION_HOME))
        assertEquals(AiSListFilterData.LIST_WARNLIST, manager.getMarkedList(WARN_HANDLE, AiSListFilterData.SECTION_HOME))

        val home = createGroup(MediaGroup.TYPE_HOME)
        addVideos(home)
        assertEquals(3, home.size)
        assertEquals(AiSListFilterData.LIST_BLOCKLIST, home.markOf(AI_HANDLE))
        assertEquals(AiSListFilterData.LIST_WARNLIST, home.markOf(WARN_HANDLE))
    }

    @Test
    fun handleMatchIsCaseInsensitive() {
        filterData.setSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())

        assertTrue(manager.isMarked("@AISLOPCHANNEL", AiSListFilterData.SECTION_HOME))
        assertEquals(AiSListFilterData.LIST_BLOCKLIST, manager.getMarkedList("@aislopchannel", AiSListFilterData.SECTION_HOME))
        assertFalse(manager.isMarked(null, AiSListFilterData.SECTION_HOME))
        assertFalse(manager.isMarked("@AISLOPCHANNEL", AiSListFilterData.SECTION_SEARCH))
    }

    @Test
    fun unrelatedGroupsAreNeverFiltered() {
        assertEquals(-1, AiSListManager.getSection(MediaGroup.TYPE_NOTIFICATIONS, true))
        assertEquals(-1, AiSListManager.getSection(MediaGroup.TYPE_MY_VIDEOS, true))
        assertEquals(-1, AiSListManager.getSection(MediaGroup.TYPE_PLAYBACK_QUEUE, false))
        assertEquals(AiSListFilterData.SECTION_HOME, AiSListManager.getSection(MediaGroup.TYPE_GAMING, true))
        assertEquals(AiSListManager.SECTION_CHANNEL_PAGE, AiSListManager.getSection(MediaGroup.TYPE_CHANNEL, false))
    }

    @Test
    fun sectionEnabledCoversEitherListAndTheChannelsSwitch() {
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())

        assertFalse(manager.isSectionEnabled(AiSListFilterData.SECTION_HOME))

        filterData.setSectionEnabled(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.SECTION_HOME, true)
        assertTrue(manager.isSectionEnabled(AiSListFilterData.SECTION_HOME))
        assertFalse(manager.isSectionEnabled(AiSListFilterData.SECTION_SEARCH))

        filterData.setSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_CHANNELS, true)
        assertTrue(manager.isSectionEnabled(AiSListFilterData.SECTION_CHANNELS))
        assertTrue(manager.isSectionEnabled(AiSListManager.SECTION_CHANNEL_PAGE))
        assertFalse(manager.isSectionEnabled(-1))

        // Everything turns every section on
        filterData.setEverythingEnabled(AiSListFilterData.LIST_BLOCKLIST, true)
        assertTrue(manager.isSectionEnabled(AiSListFilterData.SECTION_SEARCH))
        assertTrue(manager.isSectionEnabled(AiSListFilterData.SECTION_HOME))
    }

    @Test
    fun marksDoNotHideVideos() {
        filterData.setSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)

        val home = createGroup(MediaGroup.TYPE_HOME)
        addVideos(home)

        assertEquals(3, home.size)
        assertEquals(AiSListFilterData.LIST_BLOCKLIST, home.markOf(AI_HANDLE))
        assertEquals(-1, home.markOf(WARN_HANDLE))
        assertTrue(containsMarked(home))
    }

    /**
     * A channel card is marked too, but not a playlist or a show that opens like a channel
     */
    @Test
    fun channelCardIsMarked() {
        filterData.setSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_SEARCH, true)

        val search = createGroup(MediaGroup.TYPE_SEARCH)
        search.add(createChannel(AI_HANDLE))
        search.add(createChannel(HUMAN_HANDLE))
        addVideos(search)
        assertEquals(5, search.size)
        assertEquals(AiSListFilterData.LIST_BLOCKLIST, search.get(0)!!.aiMarkList)
        assertEquals(-1, search.get(1)!!.aiMarkList)
        assertTrue(containsVideo(search, "1"))
        assertEquals(AiSListFilterData.LIST_BLOCKLIST, search.markOf(AI_HANDLE, videoOnly = true))
        assertEquals(-1, search.markOf(WARN_HANDLE, videoOnly = true))

        // Not where the list is off
        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createChannel(AI_HANDLE))
        assertEquals(1, home.size)
        assertEquals(-1, home.get(0)!!.aiMarkList)
    }

    /**
     * A playlist or a show opens like a channel, but it isn't one
     */
    @Test
    fun playlistAndShowCardsAreNotChannelCards() {
        filterData.setSectionEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_SEARCH, true)

        val playlist = createChannel(AI_HANDLE)
        playlist.itemType = MediaItem.TYPE_PLAYLIST
        playlist.channelId = "VLPLplaylist"
        val show = createChannel(AI_HANDLE)
        show.isShow = true
        show.channelId = "VLPLshow"
        val search = createGroup(MediaGroup.TYPE_SEARCH)
        search.add(playlist)
        search.add(show)

        assertEquals(2, search.size)
        assertEquals(-1, search.get(0)!!.aiMarkList)
        assertEquals(-1, search.get(1)!!.aiMarkList)
    }

    @Test
    fun savedHandlesKeepEveryChannelInOrder() {
        val handles = handleMap("@uploader" to "UCuploader", "@guest" to null)

        assertEquals("@uploader:UCuploader,@guest", AiSListManager.formatHandles(handles))
        assertEquals(handles, AiSListManager.parseHandles("@uploader:UCuploader,@guest"))
        assertEquals(listOf("@uploader", "@guest"), ArrayList(AiSListManager.parseHandles("@uploader:UCuploader,@guest")!!.keys))
        // Saved before collaborations had them all
        assertEquals(handleMap("@handle" to null), AiSListManager.parseHandles("@handle"))
        // Not handles
        assertNull(AiSListManager.parseHandles("Channel Name"))
        assertNull(AiSListManager.parseHandles("@handle,Channel"))
        assertNull(AiSListManager.parseHandles("@"))
        assertNull(AiSListManager.parseHandles(""))
    }

    @Test
    fun blocklistedWhateverTheSections() {
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())

        // Every filter is off
        assertTrue(manager.isBlocklisted(AI_HANDLE))
        assertTrue(manager.isBlocklisted(AI_HANDLE.uppercase()))
        assertFalse(manager.isBlocklisted(WARN_HANDLE))
        assertFalse(manager.isBlocklisted(HUMAN_HANDLE))
        assertFalse(manager.isBlocklisted(null))
    }

    @Test
    fun reportedChannelIsRemembered() {
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())

        assertFalse(manager.isReported("@ReportedOnce"))

        manager.onReported("@ReportedOnce")

        assertTrue(manager.isReported("@reportedonce"))

        // Not a handle
        manager.onReported("Channel Name")

        assertFalse(manager.isReported("Channel Name"))
        assertFalse(manager.isReported(null))
    }

    @Test
    fun onlyTheLastReportedChannelsAreRemembered() {
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())

        manager.onReported("@ReportedFirst")
        manager.onReported("@ReportedSecond")
        manager.onReported("@ReportedFirst") // again: the most recent now

        for (i in 0 until 149) {
            manager.onReported("@Report$i")
        }

        assertTrue(manager.isReported("@ReportedFirst"))
        assertFalse(manager.isReported("@ReportedSecond"))
        assertTrue(manager.isReported("@Report0"))
        assertTrue(manager.isReported("@Report148"))
    }

    @Test
    fun handleOfTheCardIsUsedWithoutLookup() {
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        val lookedUp = ArrayList<String?>()
        manager.updateHandleLookupForTesting { videoId ->
            lookedUp.add(videoId)
            TestFlows.just(handleMap("@Other" to null))
        }
        val video = createVideo("1", HUMAN_HANDLE)
        video.channelId = "UCreal"

        assertEquals(mapOf(HUMAN_HANDLE to "UCreal"), TestFlows.first(manager.getChannelHandles(video)))
        assertTrue(lookedUp.isEmpty())
    }

    @Test
    fun everyChannelOfCollaborationIsFound() {
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        val handles = handleMap("@fexl" to "UCFlnKDqG512KkbDvPa2ybRw", "@Frequensyt" to null)
        val lookedUp = ArrayList<String?>()
        manager.updateHandleLookupForTesting { videoId ->
            lookedUp.add(videoId)
            TestFlows.just(handles)
        }
        val video = createVideo("collab", null)
        video.author = "Fexl and Frequensi"

        assertEquals(handles, TestFlows.first(manager.getChannelHandles(video)))

        // Kept: the card that has the handle of one of them gets both, without another lookup
        video.channelHandle = "@fexl"

        assertEquals(handles, TestFlows.first(manager.getChannelHandles(video)))
        assertEquals(listOf("collab"), lookedUp)
    }

    @Test
    fun cardWithoutChannelNameIsLookedUpByVideo() {
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        manager.updateHandleLookupForTesting { videoId -> TestFlows.just(handleMap("@$videoId" to null)) }

        assertEquals(handleMap("@nameless" to null), TestFlows.first(manager.getChannelHandles(createVideo("nameless", null))))
    }

    @Test
    fun noHandleWhenLookupFails() {
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        manager.updateHandleLookupForTesting { TestFlows.error(IllegalStateException("Offline")) }
        val video = createVideo("1", null)
        video.author = "Someone"

        assertTrue(TestFlows.first(manager.getChannelHandles(video)).isEmpty())

        // A card without a video has nothing to look up with
        val channel = Video()
        channel.author = "Someone Else"

        assertTrue(TestFlows.first(manager.getChannelHandles(channel)).isEmpty())
    }

    @Test
    fun channelsAreLookedUpTogetherWithDataApiKey() {
        MediaServiceData.instance.dataApiKey = "key"
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        val lookedUp = ArrayList<String?>()
        manager.updateHandleLookupForTesting { videoId ->
            lookedUp.add(videoId)
            TestFlows.just(handleMap("@$videoId" to null))
        }
        val batches = ArrayList<List<String>>()
        manager.updateBatchHandleLookupForTesting { videoIds ->
            batches.add(videoIds)
            val found = LinkedHashMap<String, VideoChannel>()
            found["a"] = createChannel("UCalpha", "@Alpha", "Alpha")
            found["b"] = createChannel("UCbeta", "@Beta", "Beta")
            TestFlows.just(found)
        }
        val videoIdByKey = LinkedHashMap<String, String>()
        videoIdByKey["Alpha"] = "a"
        videoIdByKey["Beta"] = "b"
        videoIdByKey["Gamma"] = "g"
        // its channel has no handle the Data API knows
        TestFlows.first(manager.resolveHandles(videoIdByKey))

        assertEquals(listOf(listOf("a", "b", "g")), batches)
        // The one the batch didn't find is looked up on its own
        assertEquals(listOf("g"), lookedUp)
        assertEquals("@Alpha", manager.getCachedHandle("Alpha", -1))
        assertEquals("@Beta", manager.getCachedHandle("Beta", -1))
        assertEquals("@g", manager.getCachedHandle("Gamma", -1))

        // Known now: no lookup at all
        TestFlows.first(manager.resolveHandles(videoIdByKey))

        assertEquals(1, batches.size)
        assertEquals(1, lookedUp.size)
    }

    /**
     * "Dan and Phil" is one channel: the uploader is called that
     */
    @Test
    fun channelWithAndInItsNameIsLookedUpTogether() {
        MediaServiceData.instance.dataApiKey = "key"
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        val lookedUp = ArrayList<String?>()
        manager.updateHandleLookupForTesting { videoId ->
            lookedUp.add(videoId)
            TestFlows.just(handleMap("@$videoId" to null))
        }
        manager.updateBatchHandleLookupForTesting {
            TestFlows.just(mapOf("duo" to createChannel("UCdanandphil", "@danandphil", "Dan and Phil")))
        }

        TestFlows.first(manager.resolveHandles(mapOf("Dan and Phil" to "duo")))

        assertTrue(lookedUp.isEmpty())
        assertEquals("@danandphil", manager.getCachedHandle("Dan and Phil", -1))
    }

    /**
     * The uploader is one side of the "and", the other side's handle was found on its own cards
     */
    @Test
    fun collaborationOfKnownChannelNeedsNoWatchNext() {
        MediaServiceData.instance.dataApiKey = "key"
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        val lookedUp = ArrayList<String?>()
        manager.updateHandleLookupForTesting { videoId ->
            lookedUp.add(videoId)
            TestFlows.just(handleMap("@$videoId" to null))
        }
        val found = LinkedHashMap<String, VideoChannel>()
        found["solo"] = createChannel("UCfrequensi", "@Frequensyt", "Frequensi")
        found["collab"] = createChannel("UCfexl", "@fexl", "Fexl")
        manager.updateBatchHandleLookupForTesting { TestFlows.just(found) }

        TestFlows.first(manager.resolveHandles(mapOf("Frequensi" to "solo")))
        TestFlows.first(manager.resolveHandles(mapOf("Fexl and Frequensi" to "collab")))

        val handles = handleMap("@fexl" to "UCfexl", "@Frequensyt" to "UCfrequensi") // the uploader first
        val video = createVideo("collab", null)
        video.author = "Fexl and Frequensi"

        assertEquals(handles, TestFlows.first(manager.getChannelHandles(video)))
        assertTrue(lookedUp.isEmpty())
    }

    /**
     * Only watch-next has the channel the uploader collaborated with
     */
    @Test
    fun collaborationOfUnknownChannelIsLookedUpByWatchNext() {
        MediaServiceData.instance.dataApiKey = "key"
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        val lookedUp = ArrayList<String?>()
        val collaborators = handleMap("@fexl" to "UCfexl", "@Frequensyt" to null)
        manager.updateHandleLookupForTesting { videoId ->
            lookedUp.add(videoId)
            TestFlows.just(collaborators)
        }
        manager.updateBatchHandleLookupForTesting {
            TestFlows.just(mapOf("collab" to createChannel("UCfexl", "@fexl", "Fexl")))
        }

        TestFlows.first(manager.resolveHandles(mapOf("Fexl and Frequensi" to "collab")))

        assertEquals(listOf("collab"), lookedUp)
        val video = createVideo("collab", null)
        video.author = "Fexl and Frequensi"
        assertEquals(collaborators, TestFlows.first(manager.getChannelHandles(video)))
    }

    @Test
    fun channelsAreLookedUpOneByOneWithoutDataApiKey() {
        MediaServiceData.instance.dataApiKey = null
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        val lookedUp = ArrayList<String?>()
        manager.updateHandleLookupForTesting { videoId ->
            lookedUp.add(videoId)
            TestFlows.just(handleMap("@$videoId" to null))
        }
        val batches = ArrayList<List<String>>()
        manager.updateBatchHandleLookupForTesting { videoIds ->
            batches.add(videoIds)
            TestFlows.just(emptyMap<String, VideoChannel>())
        }
        val videoIdByKey = LinkedHashMap<String, String>()
        videoIdByKey["Alpha"] = "a"
        videoIdByKey["Beta"] = "b"

        TestFlows.first(manager.resolveHandles(videoIdByKey))

        assertTrue(batches.isEmpty())
        assertEquals(listOf("a", "b"), lookedUp)
    }

    @Test
    fun failedBatchFallsBackToOneLookupPerChannel() {
        MediaServiceData.instance.dataApiKey = "key"
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        val lookedUp = ArrayList<String?>()
        manager.updateHandleLookupForTesting { videoId ->
            lookedUp.add(videoId)
            TestFlows.just(handleMap("@$videoId" to null))
        }
        manager.updateBatchHandleLookupForTesting { TestFlows.error(IllegalStateException("Offline")) }
        val videoIdByKey = LinkedHashMap<String, String>()
        videoIdByKey["Alpha"] = "a"
        videoIdByKey["Beta"] = "b"

        TestFlows.first(manager.resolveHandles(videoIdByKey))

        assertEquals(listOf("a", "b"), lookedUp)
        assertEquals("@a", manager.getCachedHandle("Alpha", -1))
    }

    @Test
    fun channelBeingLookedUpIsNotBatchedAgain() {
        MediaServiceData.instance.dataApiKey = "key"
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        manager.updateHandleLookupForTesting { videoId -> TestFlows.just(handleMap("@$videoId" to null)) }
        val firstBatch = TestSubject<Map<String, VideoChannel>>() // ends when the test says
        val batches = ArrayList<List<String>>()
        manager.updateBatchHandleLookupForTesting { videoIds ->
            batches.add(videoIds)
            if (batches.size == 1) firstBatch else TestFlows.just(emptyMap<String, VideoChannel>())
        }
        val resolved = ArrayList<Boolean>()

        TestFlows.subscribe(manager.resolveHandles(mapOf("Alpha" to "a"))) { resolved.add(it) }

        val videoIdByKey = LinkedHashMap<String, String>()
        videoIdByKey["Alpha"] = "a"
        videoIdByKey["Beta"] = "b"
        TestFlows.subscribe(manager.resolveHandles(videoIdByKey)) { resolved.add(it) }

        // The second waits for the first's lookup of Alpha
        assertEquals(listOf(listOf("a"), listOf("b")), batches)
        assertTrue(resolved.isEmpty())

        firstBatch.onNext(mapOf("a" to createChannel("UCalpha", "@Alpha", "Alpha")))
        firstBatch.onComplete()

        assertEquals(listOf(true, true), resolved)
        assertEquals("@Alpha", manager.getCachedHandle("Alpha", -1))
    }

    private fun createChannel(id: String, handle: String?, title: String?): VideoChannel = object : VideoChannel {
        override val channelId: String
            get() = id

        override val handle: String?
            get() = handle

        override val title: String?
            get() = title
    }

    private fun disableAll() {
        for (list in intArrayOf(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.LIST_WARNLIST)) {
            filterData.setEverythingEnabled(list, false)
            for (section in 0 until AiSListFilterData.SECTION_COUNT) {
                filterData.setSectionEnabled(list, section, false)
            }
        }
    }

    private fun createGroup(type: Int): VideoGroup = VideoGroup.from(BrowseSection(type, "Section", BrowseSection.TYPE_GRID, 0))

    private fun addVideos(group: VideoGroup) {
        group.add(createVideo("1", AI_HANDLE))
        group.add(createVideo("2", WARN_HANDLE))
        group.add(createVideo("3", HUMAN_HANDLE))
    }

    private fun createVideo(videoId: String, handle: String?): Video {
        val video = Video()
        video.videoId = videoId
        video.title = "Video $videoId"
        video.channelHandle = handle
        return video
    }

    /**
     * A channel search result: no video, the channel's handle
     */
    private fun createChannel(handle: String): Video {
        val video = Video()
        video.channelId = "UC" + handle.substring(1)
        video.title = handle.substring(1)
        video.channelHandle = handle
        return video
    }

    private fun VideoGroup.markOf(handle: String, videoOnly: Boolean = false): Int =
        videos.first { handle == it.channelHandle && (!videoOnly || it.videoId != null) }.aiMarkList

    private fun containsVideo(group: VideoGroup, videoId: String): Boolean {
        for (video in group.videos) {
            if (videoId == video.videoId) {
                return true
            }
        }

        return false
    }

    private fun containsMarked(group: VideoGroup): Boolean {
        for (video in group.videos) {
            if (video.aiMarkList != -1) {
                return true
            }
        }

        return false
    }

    private fun containsHandle(group: VideoGroup, handle: String): Boolean {
        for (video in group.videos) {
            if (handle == video.channelHandle) {
                return true
            }
        }

        return false
    }

    /**
     * A map of handles to channel ids where a channel's id may not be known yet, as the Java tests had them
     */
    @Suppress("UNCHECKED_CAST")
    private fun handleMap(vararg entries: Pair<String, String?>): MutableMap<String, String> = entries.associateTo(LinkedHashMap()) { (handle, channelId) -> handle to channelId } as MutableMap<String, String>

    private companion object {
        private const val AI_HANDLE = "@AiSlopChannel"
        private const val WARN_HANDLE = "@MaybeAi"
        private const val HUMAN_HANDLE = "@RealPerson"
    }
}
