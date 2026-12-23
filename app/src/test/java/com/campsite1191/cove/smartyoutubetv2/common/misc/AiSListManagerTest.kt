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
import java.util.Collections

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class AiSListManagerTest {
    private lateinit var mFilterData: AiSListFilterData

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(context)
        mFilterData = AiSListFilterDataEntryPoint.from(context)
        disableAll()

        // Lists are stored lowercased
        val blocklist = hashSetOf(AI_HANDLE.lowercase())
        val warnlist = hashSetOf(WARN_HANDLE.lowercase())
        AiSListEntryPoint.from(context).setListsForTesting(blocklist, warnlist)
    }

    @After
    fun tearDown() {
        disableAll()
        MediaServiceData.instance().dataApiKey = null
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun nothingIsHiddenWhileFiltersAreOff() {
        val home = createGroup(MediaGroup.TYPE_HOME)

        addVideos(home)

        assertEquals(3, home.getSize())
    }

    @Test
    fun blocklistedChannelIsHiddenOnlyInEnabledSection() {
        mFilterData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)

        val home = createGroup(MediaGroup.TYPE_HOME)
        val search = createGroup(MediaGroup.TYPE_SEARCH)
        addVideos(home)
        addVideos(search)

        assertEquals(2, home.getSize())
        assertFalse(containsHandle(home, AI_HANDLE))
        assertTrue(containsHandle(home, WARN_HANDLE))
        assertEquals(3, search.getSize())
    }

    @Test
    fun warnlistIsIndependentOfBlocklist() {
        mFilterData.setHideEnabled(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.SECTION_SUBSCRIPTIONS, true)

        val subscriptions = createGroup(MediaGroup.TYPE_SUBSCRIPTIONS)
        addVideos(subscriptions)

        assertEquals(2, subscriptions.getSize())
        assertTrue(containsHandle(subscriptions, AI_HANDLE))
        assertFalse(containsHandle(subscriptions, WARN_HANDLE))
    }

    @Test
    fun channelPageIsNeverHidden() {
        mFilterData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_CHANNELS, true)

        // Sidebar Channels section is mark only too
        val channelsSection = createGroup(MediaGroup.TYPE_CHANNEL_UPLOADS)
        addVideos(channelsSection)
        assertEquals(3, channelsSection.getSize())

        // The channel page has no browse section
        val channelPage = VideoGroup.from(ArrayList<Video>())
        channelPage.setType(MediaGroup.TYPE_CHANNEL_UPLOADS)
        addVideos(channelPage)
        assertEquals(3, channelPage.getSize())
    }

    @Test
    fun channelPageIsMarkedInMarkMode() {
        mFilterData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_CHANNELS, true)
        setMarkEnabled(true)

        val channelPage = VideoGroup.from(ArrayList<Video>())
        channelPage.setType(MediaGroup.TYPE_CHANNEL_UPLOADS)
        addVideos(channelPage)

        assertEquals(3, channelPage.getSize())
        for (video in channelPage.videos) {
            assertEquals(
                if (AI_HANDLE == video.channelHandle) AiSListFilterData.LIST_BLOCKLIST else -1,
                video.aiMarkList
            )
        }
        // Marked, not blocked
        assertTrue(AiSListEntryPoint.from(RuntimeEnvironment.getApplication()).getBlockedChannels().isEmpty())
    }

    @Test
    fun historyPlaylistsAndWatchLaterAreMarkOnly() {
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

        mFilterData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HISTORY, true)

        // Never hidden, marked only in the mark mode
        val history = createGroup(MediaGroup.TYPE_HISTORY)
        addVideos(history)
        assertEquals(3, history.getSize())
        assertFalse(containsMarked(history))

        setMarkEnabled(true)
        val markedHistory = createGroup(MediaGroup.TYPE_HISTORY)
        addVideos(markedHistory)
        assertEquals(3, markedHistory.getSize())
        assertTrue(containsMarked(markedHistory))
    }

    @Test
    fun newSectionsDontShiftSavedSettings() {
        mFilterData.setHideEnabled(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.SECTION_WATCH_LATER, true)

        assertEquals(AiSListFilterData.MARK_MODE_OFF, mFilterData.getMarkMode(AiSListFilterData.LIST_BLOCKLIST))
        assertEquals(AiSListFilterData.MARK_MODE_OFF, mFilterData.getMarkMode(AiSListFilterData.LIST_WARNLIST))
        assertEquals(AiSListFilterData.MARK_COLOR_OFF, mFilterData.getMarkColor(AiSListFilterData.LIST_BLOCKLIST))
        assertEquals(AiSListFilterData.MARK_COLOR_OFF, mFilterData.getMarkColor(AiSListFilterData.LIST_WARNLIST))
        for (section in 0 until AiSListFilterData.SECTION_COUNT) {
            assertEquals(section == AiSListFilterData.SECTION_WATCH_LATER, mFilterData.isHideEnabled(AiSListFilterData.LIST_WARNLIST, section))
            assertFalse(mFilterData.isHideEnabled(AiSListFilterData.LIST_BLOCKLIST, section))
        }
    }

    @Test
    fun everythingCoversEverySectionWithoutTouchingItsSwitches() {
        mFilterData.setEverythingEnabled(AiSListFilterData.LIST_BLOCKLIST, true)

        val search = createGroup(MediaGroup.TYPE_SEARCH)
        addVideos(search)
        assertFalse(containsHandle(search, AI_HANDLE))
        // The warnlist is still off
        assertTrue(containsHandle(search, WARN_HANDLE))

        for (section in 0 until AiSListFilterData.SECTION_COUNT) {
            assertTrue(mFilterData.isHideEnabled(AiSListFilterData.LIST_BLOCKLIST, section))
            assertFalse(mFilterData.isSectionChecked(AiSListFilterData.LIST_BLOCKLIST, section))
        }

        mFilterData.setEverythingEnabled(AiSListFilterData.LIST_BLOCKLIST, false)
        val search2 = createGroup(MediaGroup.TYPE_SEARCH)
        addVideos(search2)
        assertTrue(containsHandle(search2, AI_HANDLE))
    }

    @Test
    fun eachListHasItsOwnMarkerColor() {
        mFilterData.setMarkColor(AiSListFilterData.LIST_BLOCKLIST, 0xFFFF0000.toInt())
        mFilterData.setMarkColor(AiSListFilterData.LIST_WARNLIST, 0xFF2196F3.toInt())
        assertEquals(0xFFFF0000.toInt(), mFilterData.getMarkColor(AiSListFilterData.LIST_BLOCKLIST))
        assertEquals(0xFF2196F3.toInt(), mFilterData.getMarkColor(AiSListFilterData.LIST_WARNLIST))

        // The same color for both is fine
        mFilterData.setMarkColor(AiSListFilterData.LIST_WARNLIST, 0xFFFF0000.toInt())
        assertEquals(0xFFFF0000.toInt(), mFilterData.getMarkColor(AiSListFilterData.LIST_WARNLIST))

        // A warnlisted channel is marked for the warnlist
        mFilterData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)
        mFilterData.setHideEnabled(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.SECTION_HOME, true)
        setMarkEnabled(true)
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        assertEquals(AiSListFilterData.LIST_BLOCKLIST, manager.getMarkedList(AI_HANDLE, AiSListFilterData.SECTION_HOME))
        assertEquals(AiSListFilterData.LIST_WARNLIST, manager.getMarkedList(WARN_HANDLE, AiSListFilterData.SECTION_HOME))

        mFilterData.setMarkColor(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.MARK_COLOR_OFF)
        mFilterData.setMarkColor(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.MARK_COLOR_OFF)
    }

    @Test
    fun markerShadeDependsOnTheCardState() {
        // Red is fire engine red on both cards
        assertEquals(0xFFCE2029.toInt(), AiSListFilterData.getMarkShade(AiSListFilterData.MARK_COLOR_RED, false))
        assertEquals(0xFFCE2029.toInt(), AiSListFilterData.getMarkShade(AiSListFilterData.MARK_COLOR_RED, true))

        val colors = intArrayOf(
            AiSListFilterData.MARK_COLOR_ORANGE, AiSListFilterData.MARK_COLOR_YELLOW,
            AiSListFilterData.MARK_COLOR_GREEN, AiSListFilterData.MARK_COLOR_BLUE, AiSListFilterData.MARK_COLOR_PURPLE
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

    private fun luminance(color: Int): Double =
        0.2126 * ((color shr 16) and 0xFF) + 0.7152 * ((color shr 8) and 0xFF) + 0.0722 * (color and 0xFF)

    @Test
    fun eachListMarksOrHidesOnItsOwn() {
        mFilterData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)
        mFilterData.setHideEnabled(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.SECTION_HOME, true)
        mFilterData.setMarkMode(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.MARK_MODE_ALL)

        val home = createGroup(MediaGroup.TYPE_HOME)
        addVideos(home)

        // The blocklisted channel is marked, the warnlisted one is hidden
        assertEquals(2, home.getSize())
        assertTrue(containsHandle(home, AI_HANDLE))
        assertFalse(containsHandle(home, WARN_HANDLE))

        // History is mark only: only the list with marking applies there
        mFilterData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HISTORY, true)
        mFilterData.setHideEnabled(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.SECTION_HISTORY, true)
        val history = createGroup(MediaGroup.TYPE_HISTORY)
        addVideos(history)
        assertEquals(3, history.getSize())
        for (video in history.videos) {
            assertEquals(
                if (AI_HANDLE == video.channelHandle) AiSListFilterData.LIST_BLOCKLIST else -1,
                video.aiMarkList
            )
        }
    }

    @Test
    fun markOnlySectionsModeStillHidesElsewhere() {
        setMarkMode(AiSListFilterData.MARK_MODE_MARK_ONLY_SECTIONS)
        mFilterData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)
        mFilterData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HISTORY, true)

        // Home hides and collects the channel
        val home = createGroup(MediaGroup.TYPE_HOME)
        addVideos(home)
        assertEquals(2, home.getSize())
        assertFalse(containsHandle(home, AI_HANDLE))
        assertFalse(containsMarked(home))
        assertEquals(1, AiSListEntryPoint.from(RuntimeEnvironment.getApplication()).getBlockedChannels().size)

        // History marks
        val history = createGroup(MediaGroup.TYPE_HISTORY)
        addVideos(history)
        assertEquals(3, history.getSize())
        assertTrue(containsMarked(history))
    }

    @Test
    fun handleMatchIsCaseInsensitive() {
        mFilterData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)

        assertTrue(AiSListEntryPoint.from(RuntimeEnvironment.getApplication()).isHidden("@AISLOPCHANNEL", AiSListFilterData.SECTION_HOME))
        assertFalse(AiSListEntryPoint.from(RuntimeEnvironment.getApplication()).isHidden(null, AiSListFilterData.SECTION_HOME))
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
    fun hiddenChannelsAreCollectedForTheSidebarSection() {
        mFilterData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)

        addVideos(createGroup(MediaGroup.TYPE_HOME))
        addVideos(createGroup(MediaGroup.TYPE_HOME)) // the same channel isn't added twice

        val blocked = AiSListEntryPoint.from(RuntimeEnvironment.getApplication()).getBlockedChannels()
        assertEquals(1, blocked.size)
        assertEquals(AI_HANDLE, blocked[0].channelHandle)
    }

    @Test
    fun markModeKeepsVideosAndDoesNotCountThemAsBlocked() {
        mFilterData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)
        setMarkEnabled(true)

        val home = createGroup(MediaGroup.TYPE_HOME)
        addVideos(home)

        assertEquals(3, home.getSize())
        for (video in home.videos) {
            assertEquals(
                if (AI_HANDLE == video.channelHandle) AiSListFilterData.LIST_BLOCKLIST else -1,
                video.aiMarkList
            )
        }
        assertTrue(AiSListEntryPoint.from(RuntimeEnvironment.getApplication()).getBlockedChannels().isEmpty())
    }

    @Test
    fun enablingMarkModeClearsBlockedChannels() {
        mFilterData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)
        addVideos(createGroup(MediaGroup.TYPE_HOME))

        setMarkEnabled(true)

        assertTrue(AiSListEntryPoint.from(RuntimeEnvironment.getApplication()).getBlockedChannels().isEmpty())
    }

    /**
     * A channel card is never hidden, only marked where the list marks anything
     */
    @Test
    fun channelCardIsOnlyMarked() {
        mFilterData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_SEARCH, true)

        // The list hides and marks nothing: the card is left alone
        val search = createGroup(MediaGroup.TYPE_SEARCH)
        search.add(createChannel(AI_HANDLE))
        assertEquals(1, search.getSize())
        assertEquals(-1, search.get(0)!!.aiMarkList)

        // The list hides here and marks in the mark only sections
        setMarkMode(AiSListFilterData.MARK_MODE_MARK_ONLY_SECTIONS)
        val search2 = createGroup(MediaGroup.TYPE_SEARCH)
        search2.add(createChannel(AI_HANDLE))
        search2.add(createChannel(HUMAN_HANDLE))
        addVideos(search2)
        assertEquals(4, search2.getSize())
        assertEquals(AiSListFilterData.LIST_BLOCKLIST, search2.get(0)!!.aiMarkList)
        assertEquals(-1, search2.get(1)!!.aiMarkList)
        assertFalse(containsVideo(search2, "1"))

        // Not where the list is off
        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createChannel(AI_HANDLE))
        assertEquals(-1, home.get(0)!!.aiMarkList)
    }

    /**
     * Off, the quick toggle marks the listed videos where they'd be hidden. A mark only section stays as the lists are set.
     */
    @Test
    fun quickToggleOffMarksInsteadOfHiding() {
        mFilterData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)
        mFilterData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HISTORY, true)
        mFilterData.setQuickToggleEnabled(true)
        mFilterData.setQuickToggleHiding(false)

        val home = createGroup(MediaGroup.TYPE_HOME)
        addVideos(home)

        assertEquals(3, home.getSize())
        for (video in home.videos) {
            assertEquals(
                if (AI_HANDLE == video.channelHandle) AiSListFilterData.LIST_BLOCKLIST else -1,
                video.aiMarkList
            )
        }
        // Marked, not blocked
        assertTrue(AiSListEntryPoint.from(RuntimeEnvironment.getApplication()).getBlockedChannels().isEmpty())

        // The lists mark nothing in History (mark mode Off), the quick toggle doesn't either
        val history = createGroup(MediaGroup.TYPE_HISTORY)
        addVideos(history)
        assertEquals(3, history.getSize())
        assertFalse(containsMarked(history))
    }

    @Test
    fun quickToggleOnHidesAsTheListsAreSet() {
        mFilterData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)
        mFilterData.setQuickToggleEnabled(true)

        val home = createGroup(MediaGroup.TYPE_HOME)
        addVideos(home)
        assertEquals(2, home.getSize())
        assertFalse(containsHandle(home, AI_HANDLE))

        // Disabled, the quick toggle's state doesn't count
        mFilterData.setQuickToggleHiding(false)
        mFilterData.setQuickToggleEnabled(false)

        val home2 = createGroup(MediaGroup.TYPE_HOME)
        addVideos(home2)
        assertEquals(2, home2.getSize())
        assertFalse(containsHandle(home2, AI_HANDLE))
    }

    @Test
    fun turningTheQuickToggleOffClearsBlockedChannels() {
        mFilterData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)
        mFilterData.setQuickToggleEnabled(true)
        addVideos(createGroup(MediaGroup.TYPE_HOME))
        assertEquals(1, AiSListEntryPoint.from(RuntimeEnvironment.getApplication()).getBlockedChannels().size)

        mFilterData.setQuickToggleHiding(false)

        assertTrue(AiSListEntryPoint.from(RuntimeEnvironment.getApplication()).getBlockedChannels().isEmpty())
    }

    /**
     * The list marks where it hid, so a channel card there is marked too
     */
    @Test
    fun channelCardIsMarkedWhileTheQuickToggleIsOff() {
        mFilterData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_SEARCH, true)
        mFilterData.setQuickToggleEnabled(true)
        mFilterData.setQuickToggleHiding(false)

        val search = createGroup(MediaGroup.TYPE_SEARCH)
        search.add(createChannel(AI_HANDLE))
        search.add(createChannel(HUMAN_HANDLE))

        assertEquals(AiSListFilterData.LIST_BLOCKLIST, search.get(0)!!.aiMarkList)
        assertEquals(-1, search.get(1)!!.aiMarkList)
    }

    /**
     * Where the quick toggle changes what a section shows
     */
    @Test
    fun setToHideWhateverTheQuickToggle() {
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())

        assertFalse(manager.isSetToHide(AiSListFilterData.SECTION_HOME))

        mFilterData.setHideEnabled(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.SECTION_HOME, true)
        assertTrue(manager.isSetToHide(AiSListFilterData.SECTION_HOME))
        assertFalse(manager.isSetToHide(AiSListFilterData.SECTION_SEARCH))

        mFilterData.setQuickToggleEnabled(true)
        mFilterData.setQuickToggleHiding(false)
        assertTrue(manager.isSetToHide(AiSListFilterData.SECTION_HOME))

        // Nothing is hidden from a mark only section
        mFilterData.setHideEnabled(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.SECTION_HISTORY, true)
        setMarkMode(AiSListFilterData.MARK_MODE_MARK_ONLY_SECTIONS)
        assertFalse(manager.isSetToHide(AiSListFilterData.SECTION_HISTORY))
        assertFalse(manager.isSetToHide(AiSListManager.SECTION_CHANNEL_PAGE))
        assertFalse(manager.isSetToHide(-1))

        // Nor by a list that marks everywhere
        setMarkEnabled(true)
        assertFalse(manager.isSetToHide(AiSListFilterData.SECTION_HOME))
    }

    /**
     * A playlist or a show opens like a channel, but it isn't one
     */
    @Test
    fun playlistAndShowCardsAreNotChannelCards() {
        mFilterData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_SEARCH, true)
        setMarkEnabled(true)

        val playlist = createChannel(AI_HANDLE)
        playlist.itemType = MediaItem.TYPE_PLAYLIST
        playlist.channelId = "VLPLplaylist"
        val show = createChannel(AI_HANDLE)
        show.isShow = true
        show.channelId = "VLPLshow"
        val search = createGroup(MediaGroup.TYPE_SEARCH)
        search.add(playlist)
        search.add(show)

        assertEquals(2, search.getSize())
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
        manager.setHandleLookupForTesting { videoId ->
            lookedUp.add(videoId)
            TestFlows.just(handleMap("@Other" to null))
        }
        val video = createVideo("1", HUMAN_HANDLE)
        video.channelId = "UCreal"

        assertEquals(Collections.singletonMap(HUMAN_HANDLE, "UCreal"), TestFlows.first(manager.getChannelHandles(video)))
        assertTrue(lookedUp.isEmpty())
    }

    @Test
    fun everyChannelOfCollaborationIsFound() {
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        val handles = handleMap("@fexl" to "UCFlnKDqG512KkbDvPa2ybRw", "@Frequensyt" to null)
        val lookedUp = ArrayList<String?>()
        manager.setHandleLookupForTesting { videoId ->
            lookedUp.add(videoId)
            TestFlows.just(handles)
        }
        val video = createVideo("collab", null)
        video.author = "Fexl and Frequensi"

        assertEquals(handles, TestFlows.first(manager.getChannelHandles(video)))

        // Kept: the card that has the handle of one of them gets both, without another lookup
        video.channelHandle = "@fexl"

        assertEquals(handles, TestFlows.first(manager.getChannelHandles(video)))
        assertEquals(Collections.singletonList("collab"), lookedUp)
    }

    @Test
    fun cardWithoutChannelNameIsLookedUpByVideo() {
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        manager.setHandleLookupForTesting { videoId -> TestFlows.just(handleMap("@$videoId" to null)) }

        assertEquals(handleMap("@nameless" to null), TestFlows.first(manager.getChannelHandles(createVideo("nameless", null))))
    }

    @Test
    fun noHandleWhenLookupFails() {
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        manager.setHandleLookupForTesting { TestFlows.error(IllegalStateException("Offline")) }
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
        MediaServiceData.instance().dataApiKey = "key"
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        val lookedUp = ArrayList<String?>()
        manager.setHandleLookupForTesting { videoId ->
            lookedUp.add(videoId)
            TestFlows.just(handleMap("@$videoId" to null))
        }
        val batches = ArrayList<List<String>>()
        manager.setBatchHandleLookupForTesting { videoIds ->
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
        MediaServiceData.instance().dataApiKey = "key"
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        val lookedUp = ArrayList<String?>()
        manager.setHandleLookupForTesting { videoId ->
            lookedUp.add(videoId)
            TestFlows.just(handleMap("@$videoId" to null))
        }
        manager.setBatchHandleLookupForTesting {
            TestFlows.just(Collections.singletonMap("duo", createChannel("UCdanandphil", "@danandphil", "Dan and Phil")))
        }

        TestFlows.first(manager.resolveHandles(Collections.singletonMap("Dan and Phil", "duo")))

        assertTrue(lookedUp.isEmpty())
        assertEquals("@danandphil", manager.getCachedHandle("Dan and Phil", -1))
    }

    /**
     * The uploader is one side of the "and", the other side's handle was found on its own cards
     */
    @Test
    fun collaborationOfKnownChannelNeedsNoWatchNext() {
        MediaServiceData.instance().dataApiKey = "key"
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        val lookedUp = ArrayList<String?>()
        manager.setHandleLookupForTesting { videoId ->
            lookedUp.add(videoId)
            TestFlows.just(handleMap("@$videoId" to null))
        }
        val found = LinkedHashMap<String, VideoChannel>()
        found["solo"] = createChannel("UCfrequensi", "@Frequensyt", "Frequensi")
        found["collab"] = createChannel("UCfexl", "@fexl", "Fexl")
        manager.setBatchHandleLookupForTesting { TestFlows.just(found) }

        TestFlows.first(manager.resolveHandles(Collections.singletonMap("Frequensi", "solo")))
        TestFlows.first(manager.resolveHandles(Collections.singletonMap("Fexl and Frequensi", "collab")))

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
        MediaServiceData.instance().dataApiKey = "key"
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        val lookedUp = ArrayList<String?>()
        val collaborators = handleMap("@fexl" to "UCfexl", "@Frequensyt" to null)
        manager.setHandleLookupForTesting { videoId ->
            lookedUp.add(videoId)
            TestFlows.just(collaborators)
        }
        manager.setBatchHandleLookupForTesting {
            TestFlows.just(Collections.singletonMap("collab", createChannel("UCfexl", "@fexl", "Fexl")))
        }

        TestFlows.first(manager.resolveHandles(Collections.singletonMap("Fexl and Frequensi", "collab")))

        assertEquals(Collections.singletonList("collab"), lookedUp)
        val video = createVideo("collab", null)
        video.author = "Fexl and Frequensi"
        assertEquals(collaborators, TestFlows.first(manager.getChannelHandles(video)))
    }

    @Test
    fun channelsAreLookedUpOneByOneWithoutDataApiKey() {
        MediaServiceData.instance().dataApiKey = null
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        val lookedUp = ArrayList<String?>()
        manager.setHandleLookupForTesting { videoId ->
            lookedUp.add(videoId)
            TestFlows.just(handleMap("@$videoId" to null))
        }
        val batches = ArrayList<List<String>>()
        manager.setBatchHandleLookupForTesting { videoIds ->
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
        MediaServiceData.instance().dataApiKey = "key"
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        val lookedUp = ArrayList<String?>()
        manager.setHandleLookupForTesting { videoId ->
            lookedUp.add(videoId)
            TestFlows.just(handleMap("@$videoId" to null))
        }
        manager.setBatchHandleLookupForTesting { TestFlows.error(IllegalStateException("Offline")) }
        val videoIdByKey = LinkedHashMap<String, String>()
        videoIdByKey["Alpha"] = "a"
        videoIdByKey["Beta"] = "b"

        TestFlows.first(manager.resolveHandles(videoIdByKey))

        assertEquals(listOf("a", "b"), lookedUp)
        assertEquals("@a", manager.getCachedHandle("Alpha", -1))
    }

    @Test
    fun channelBeingLookedUpIsNotBatchedAgain() {
        MediaServiceData.instance().dataApiKey = "key"
        val manager = AiSListEntryPoint.from(RuntimeEnvironment.getApplication())
        manager.setHandleLookupForTesting { videoId -> TestFlows.just(handleMap("@$videoId" to null)) }
        val firstBatch = TestSubject<Map<String, VideoChannel>>() // ends when the test says
        val batches = ArrayList<List<String>>()
        manager.setBatchHandleLookupForTesting { videoIds ->
            batches.add(videoIds)
            if (batches.size == 1) firstBatch else TestFlows.just(emptyMap<String, VideoChannel>())
        }
        val resolved = ArrayList<Boolean>()

        TestFlows.subscribe(manager.resolveHandles(Collections.singletonMap("Alpha", "a"))) { resolved.add(it) }

        val videoIdByKey = LinkedHashMap<String, String>()
        videoIdByKey["Alpha"] = "a"
        videoIdByKey["Beta"] = "b"
        TestFlows.subscribe(manager.resolveHandles(videoIdByKey)) { resolved.add(it) }

        // The second waits for the first's lookup of Alpha
        assertEquals(listOf(listOf("a"), listOf("b")), batches)
        assertTrue(resolved.isEmpty())

        firstBatch.onNext(Collections.singletonMap("a", createChannel("UCalpha", "@Alpha", "Alpha")))
        firstBatch.onComplete()

        assertEquals(listOf(true, true), resolved)
        assertEquals("@Alpha", manager.getCachedHandle("Alpha", -1))
    }

    private fun createChannel(id: String, handle: String?, title: String?): VideoChannel =
        object : VideoChannel {
            override val channelId: String
                get() = id

            override val handle: String?
                get() = handle

            override val title: String?
                get() = title
        }

    private fun setMarkEnabled(enable: Boolean) {
        setMarkMode(if (enable) AiSListFilterData.MARK_MODE_ALL else AiSListFilterData.MARK_MODE_OFF)
    }

    private fun setMarkMode(mode: Int) {
        mFilterData.setMarkMode(AiSListFilterData.LIST_BLOCKLIST, mode)
        mFilterData.setMarkMode(AiSListFilterData.LIST_WARNLIST, mode)
    }

    private fun disableAll() {
        mFilterData.setQuickToggleEnabled(false)
        mFilterData.setQuickToggleHiding(true)
        // Toggling the mark mode also clears the collected channels
        setMarkEnabled(true)
        setMarkEnabled(false)
        for (list in intArrayOf(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.LIST_WARNLIST)) {
            mFilterData.setEverythingEnabled(list, false)
            for (section in 0 until AiSListFilterData.SECTION_COUNT) {
                mFilterData.setHideEnabled(list, section, false)
            }
        }
    }

    private fun createGroup(type: Int): VideoGroup =
        VideoGroup.from(BrowseSection(type, "Section", BrowseSection.TYPE_GRID, 0))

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
    private fun handleMap(vararg entries: Pair<String, String?>): MutableMap<String, String> =
        entries.associateTo(LinkedHashMap()) { (handle, channelId) -> handle to channelId } as MutableMap<String, String>

    private companion object {
        private const val AI_HANDLE = "@AiSlopChannel"
        private const val WARN_HANDLE = "@MaybeAi"
        private const val HUMAN_HANDLE = "@RealPerson"
    }
}
