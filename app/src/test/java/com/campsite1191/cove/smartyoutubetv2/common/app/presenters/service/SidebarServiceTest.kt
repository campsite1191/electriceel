package com.campsite1191.cove.presenter.service

import com.campsite1191.cove.config.prefs.AppPrefs
import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.GeneralDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.model.Video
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
import java.util.function.Function

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class SidebarServiceTest {
    @Before
    fun setUp() {
        resetSidebar()
    }

    @After
    fun tearDown() {
        Utils.sHandler.removeCallbacksAndMessages(null)
        resetService()
        AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication()).setSidebarData("")
    }

    /**
     * A new sidebar: the sections picked for a fresh install, Settings last
     */
    @Test
    fun newSidebarHasThePickedSections() {
        assertEquals(
            listOf(
                MediaGroup.TYPE_HOME, MediaGroup.TYPE_HISTORY, MediaGroup.TYPE_SUBSCRIPTIONS,
                MediaGroup.TYPE_USER_PLAYLISTS, MediaGroup.TYPE_WATCH_LATER, MediaGroup.TYPE_NEWS, MediaGroup.TYPE_SETTINGS
            ),
            getSectionIds()
        )
    }

    /**
     * Put in order without Settings (see MainUISettingsPresenter.showSidebarOrder): the others keep theirs after them, Settings
     * last, and it's kept
     */
    @Test
    fun orderedItemsFirstOthersAfterThemSettingsLast() {
        val before = getSectionIds()

        getService().setPinnedItemsOrder(listOf(section(MediaGroup.TYPE_SUBSCRIPTIONS), section(MediaGroup.TYPE_HISTORY)))

        val expected = ArrayList<Int>()
        expected.add(MediaGroup.TYPE_SUBSCRIPTIONS)
        expected.add(MediaGroup.TYPE_HISTORY)
        for (id in before) {
            if (!expected.contains(id)) {
                expected.add(id)
            }
        }

        assertEquals(expected, getSectionIds())
        assertEquals(MediaGroup.TYPE_SETTINGS, expected.last())

        getService().onProfileChanged() // read again

        assertEquals(expected, getSectionIds())
    }

    /**
     * Put in order with Settings first, and with a section that isn't in the sidebar (disabled while the order was open):
     * Settings stays last, the other isn't added
     */
    @Test
    fun settingsStaysLastAndMissingSectionNotAdded() {
        val before = getSectionIds()

        getService().setPinnedItemsOrder(listOf(section(MediaGroup.TYPE_SETTINGS), section(MediaGroup.TYPE_PLAYBACK_QUEUE)))

        assertEquals(before, getSectionIds())
    }

    /**
     * First section isn't a section, but it's kept like one (not Home, as for a section that isn't there anymore)
     */
    @Test
    fun firstSectionBootKept() {
        getService().setBootSectionId(SidebarService.BOOT_SECTION_FIRST)
        getService().onProfileChanged() // read again

        assertEquals(SidebarService.BOOT_SECTION_FIRST, getService().getBootSectionId())
    }

    /**
     * A subscription group is known by its id, whatever its title (it can be renamed): out of the sidebar once unpinned
     */
    @Test
    fun groupIsPinnedByItsId() {
        getService().addPinnedItem(group("group1", "Climbing"))

        assertTrue(getService().isPinned(group("group1", "Bouldering")))
        assertFalse(getService().isPinned(group("group2", "Climbing")))

        getService().removePinnedItem(group("group1", "Climbing"))

        assertFalse(getService().isPinned(group("group1", "Climbing")))
    }

    /**
     * A pinned group by an id the group had before takes its id now (see ChannelGroupServiceWrapper.normalizeReferences), the boot
     * section with it; two of one group become one; saved
     */
    @Test
    fun pinnedGroupTakesTheGroupsIdNow() {
        getService().addPinnedItem(group("Ab12Cd34Ef56", "Music"))
        getService().addPinnedItem(group("Gh78Ij90Kl12", "Music"))
        getService().addPinnedItem(group("t-1111111111111111", "Climbing"))
        getService().setBootSectionId(group("Ab12Cd34Ef56", "Music").getId())

        val oldSectionId = group("Ab12Cd34Ef56", "Music").getId()
        val ids = HashMap<String, String>()
        ids["Ab12Cd34Ef56"] = "t-2222222222222222"
        ids["Gh78Ij90Kl12"] = "t-2222222222222222"
        val sectionIds = getService().normalizeGroupIds(
            Function { channelGroupId -> platform(ids[channelGroupId]) },
            Function { platform<String>(null) }
        )

        assertEquals(group("t-2222222222222222", "Music").getId(), sectionIds.getValue(oldSectionId))

        for (i in 0 until 2) {
            assertEquals(listOf("t-1111111111111111", "t-2222222222222222"), getGroupIds())
            assertFalse(getService().isPinned(group("Ab12Cd34Ef56", "Music")))
            assertEquals(group("t-2222222222222222", "Music").getId(), getService().getBootSectionId())

            getService().onProfileChanged() // read again
        }
    }

    /**
     * A pinned playlist kept on the device by its old random id takes the playlist's id now, as its playlist id and its channel id
     * (see BrowseService2Wrapper.getCachedPlaylists); a YouTube playlist keeps its own
     */
    @Test
    fun pinnedPlaylistTakesThePlaylistsIdNow() {
        getService().addPinnedItem(playlist("Ab12Cd34Ef56", "Climbing"))
        getService().addPinnedItem(playlist("PLyoutubeplaylist", "Music"))
        val oldSectionId = playlist("Ab12Cd34Ef56", "Climbing").getId()

        val ids = HashMap<String, String>()
        ids["Ab12Cd34Ef56"] = "p-3333333333333333"
        ids["PLyoutubeplaylist"] = "PLyoutubeplaylist"
        val sectionIds = getService().normalizeGroupIds(
            Function { platform<String>(null) },
            Function { playlistId -> platform(ids[playlistId]) }
        )

        assertEquals(mapOf(oldSectionId to playlist("p-3333333333333333", "Climbing").getId()), sectionIds)
        assertTrue(getService().isPinned(playlist("p-3333333333333333", "Climbing")))
        assertTrue(getService().isPinned(playlist("PLyoutubeplaylist", "Music")))
        assertFalse(getService().isPinned(playlist("Ab12Cd34Ef56", "Climbing")))

        for (item in getService().getPinnedItems()) {
            if ("p-3333333333333333" == item!!.playlistId) {
                assertEquals("p-3333333333333333", item.channelId)
            }
        }
    }

    /**
     * Settings hidden on another device: taken as it is (it used to be shown again at once in memory while the data said hidden,
     * so the open settings showed it shown and a change back here wasn't sent). Shown again at the next start, and saved so.
     */
    @Test
    fun syncedHiddenSettingsKeptUntilTheNextStart() {
        val service = getService()
        assertTrue(service.isSettingsSectionEnabled())
        service.persistState()
        val prefs = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())
        val hidden = prefs.getSidebarData()!!.replaceFirst(Regex("%OB%true$"), "%OB%false")
        assertTrue(hidden.endsWith("%OB%false"))

        prefs.setSidebarData(hidden)
        service.onProfileDataSynced(setOf(AppPrefs.SIDEBAR_DATA))
        assertFalse(service.isSettingsSectionEnabled())
        assertTrue(prefs.getSidebarData()!!.endsWith("%OB%false"))
        assertTrue(getSectionIds().contains(MediaGroup.TYPE_SETTINGS))

        // The next start: shown again (prevent Settings lock), the data saying so
        resetService()
        assertTrue(getService().isSettingsSectionEnabled())
        assertTrue(prefs.getSidebarData()!!.endsWith("%OB%true"))
    }

    companion object {
        private var mService: SidebarService? = null

        /**
         * Java's Function may return null here: Kotlin's type says it can't, the value is passed through as it is
         */
        @Suppress("UNCHECKED_CAST")
        private fun <T> platform(value: T?): T = value as T

        private fun section(sectionId: Int): Video {
            val item = Video()
            item.sectionId = sectionId
            return item
        }

        private fun playlist(playlistId: String, title: String): Video {
            val item = Video()
            item.playlistId = playlistId
            item.channelId = playlistId
            item.title = title
            return item
        }

        private fun getGroupIds(): List<String> {
            val result = ArrayList<String>()

            for (item in getService().getPinnedItems()) {
                val channelGroupId = item!!.channelGroupId
                if (channelGroupId != null) {
                    result.add(channelGroupId)
                }
            }

            result.sort()
            return result
        }

        private fun group(channelGroupId: String, title: String): Video {
            val item = Video()
            item.channelGroupId = channelGroupId
            item.title = title
            return item
        }

        private fun getSectionIds(): List<Int> {
            val result = ArrayList<Int>()

            for (item in getService().getPinnedItems()) {
                result.add(item!!.sectionId)
            }

            return result
        }

        /**
         * A new sidebar (see SidebarService.initPinnedItems)
         */
        private fun resetSidebar() {
            resetService()
            AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication()).setSidebarData("") // not null: it isn't written, the old data stays
            getService()
        }

        private fun getService(): SidebarService {
            return mService ?: SidebarService(
                RuntimeEnvironment.getApplication(),
                AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication()),
                GeneralDataEntryPoint.from(RuntimeEnvironment.getApplication())
            ).also { mService = it }
        }

        /**
         * The next one reads the saved values again. This one isn't told of the profile changes anymore: it would write its sidebar
         * into another test's profiles (see SidebarService.restoreState).
         */
        private fun resetService() {
            mService?.let {
                AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication()).removeListener(it)
                mService = null
            }
        }
    }
}
