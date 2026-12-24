package com.campsite1191.cove.config.prefs

import android.app.Activity
import com.campsite1191.cove.config.prefs.MainUIData.ColorScheme
import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.presenter.dialogs.menu.providers.ContextMenuManager
import com.campsite1191.cove.presenter.dialogs.menu.providers.ContextMenuProvider
import com.campsite1191.cove.presenter.dialogs.menu.providers.channelgroup.ChannelGroupMenuProvider
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers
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
import org.robolectric.shadows.ShadowLooper

private const val DATA_KEY = "main_ui_data2"
private val FIRST_ACCOUNT: Account = TestAccounts.FIRST
private val SECOND_ACCOUNT: Account = TestAccounts.SECOND
private val CARD_MENUS = intArrayOf(
    MainUIData.MENU_VIDEOS,
    MainUIData.MENU_SUBSCRIPTIONS,
    MainUIData.MENU_HISTORY,
    MainUIData.MENU_PLAYLISTS
)

/**
 * The profile was used before (e.g. by a version before this one): it isn't new (each test starts with a new one)
 */
private fun setUsed() {
    getPrefs().setNewProfileForTesting(false)
}

private fun getPrefs(): AppPrefs = AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication())

private var sData: MainUIData? = null

/**
 * The next instance reads the saved values again. This one stops following the profiles: it would read them again on each
 * change and save its values into them before the account changes (see AppPrefs.persistPendingData).
 */
private fun resetData() {
    sData?.let {
        getPrefs().removeListener(it)
        sData = null
    }
}

private fun getData(): MainUIData {
    if (sData == null) {
        sData = MainUIData(RuntimeEnvironment.getApplication(), getPrefs())
    }

    return sData!!
}

private fun clearSaved() {
    TestAccounts.clearProfiles(getPrefs())
    // As at the first start
    getPrefs().setNewProfileForTesting(true)
    resetData()
}

private fun assertAboveTheSidebarOne(data: MainUIData, menu: Int) {
    assertEquals(
        "menu $menu",
        data.getMenuItemIndex(menu, MainUIData.MENU_ITEM_PIN_TO_SIDEBAR) - 1,
        data.getMenuItemIndex(menu, MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP)
    )
}

/**
 * Right below Rename playlist in the Playlists menu, Add/Remove from playlist in the others
 */
private fun assertBelowItsNeighbour(data: MainUIData, menu: Int) {
    val neighbour = if (menu == MainUIData.MENU_PLAYLISTS) MainUIData.MENU_ITEM_RENAME_PLAYLIST else MainUIData.MENU_ITEM_ADD_TO_PLAYLIST
    assertEquals(
        "menu $menu",
        data.getMenuItemIndex(menu, neighbour) + 1,
        data.getMenuItemIndex(menu, MainUIData.MENU_ITEM_SAVE_REMOVE_PLAYLIST)
    )
}

/**
 * Where Add to Playlists/Delete playlist was by default
 */
private fun putBelowHomeScreen(order: MutableList<Long>) {
    order.remove(MainUIData.MENU_ITEM_SAVE_REMOVE_PLAYLIST)
    order.add(order.indexOf(MainUIData.MENU_ITEM_ADD_TO_HOME_ROWS) + 1, MainUIData.MENU_ITEM_SAVE_REMOVE_PLAYLIST)
}

private fun assertMenus(menuItem: Long, vararg menus: Int) {
    for (menu in 0 until MainUIData.MENU_COUNT) {
        assertEquals(
            "menu $menu item $menuItem",
            contains(menus, menu),
            getData().getMenuItemsOrdered(menu).contains(menuItem)
        )
    }
}

/**
 * Saved like MainUIData did before each menu had its own items and order
 */
private fun oldMenuSettings(menuItems: Long, menuItemsOrdered: List<Long>): String {
    val data = arrayOfNulls<Any>(18)
    data[12] = menuItems
    data[17] = Helpers.mergeList(menuItemsOrdered)
    return Helpers.mergeData(*data)
}

/**
 * Saved like MainUIData does, the values after the color scheme left out: the defaults
 */
private fun sharedSettings(scheme: ColorScheme): String = Helpers.mergeData(null, 1.0f, 1.0f, scheme.id)

private fun setColorScheme(data: MainUIData, id: Int) {
    for (scheme in data.getColorSchemes()) {
        if (scheme.id == id) {
            data.setColorScheme(scheme)
            return
        }
    }

    throw AssertionError("No color scheme $id")
}

private fun getOtherScheme(data: MainUIData, vararg ids: Int): ColorScheme {
    for (scheme in data.getColorSchemes()) {
        if (!contains(ids, scheme.id)) {
            return scheme
        }
    }

    throw AssertionError("No other color scheme")
}

private fun contains(ids: IntArray, id: Int): Boolean {
    for (item in ids) {
        if (item == id) {
            return true
        }
    }

    return false
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class MainUIDataTest {
    @Before
    fun setUp() {
        getPrefs().onAccountChanged(null) // the anonymous account
        getPrefs().resetSharedSettingsProfileForTesting()
        clearSaved()
    }

    @After
    fun tearDown() {
        Utils.mainHandler.removeCallbacksAndMessages(null)
        getPrefs().onAccountChanged(null)
        getPrefs().resetSharedSettingsProfileForTesting()
        clearSaved()
    }

    /**
     * The shared settings are the first account's (e.g. from before each account had its own): an added account doesn't get them
     */
    @Test
    fun addedAccountStartsFromTheDefaultColorScheme() {
        val prefs = getPrefs()
        val data = getData()
        val defaultId = data.colorScheme.id

        prefs.setData(DATA_KEY, sharedSettings(getOtherScheme(data, defaultId)))
        prefs.onAccountChanged(SECOND_ACCOUNT)

        assertEquals(defaultId, data.colorScheme.id)
    }

    /**
     * SmartTube's backup or a version before this one: the shared settings are the account's they were made with
     */
    @Test
    fun accountTheSharedSettingsWereMadeWithKeepsThem() {
        setUsed() // None too, by a version before this one: it has no settings of this version to give the account
        val prefs = getPrefs()
        val data = getData()
        val defaultId = data.colorScheme.id
        val picked = getOtherScheme(data, defaultId)

        prefs.setData(DATA_KEY, sharedSettings(picked))
        prefs.onAccountChanged(FIRST_ACCOUNT)
        prefs.initSharedSettingsProfile() // the app starts with these settings
        prefs.onAccountChanged(FIRST_ACCOUNT)

        assertEquals(picked.id, data.colorScheme.id)

        prefs.onAccountChanged(SECOND_ACCOUNT)

        // A new account: the default of new users, not the shared settings
        assertEquals(MainUIData.COLOR_SCHEME_DARK_GREY_OLED, data.colorScheme.id)

        // Copied to the account's own: a later change of the shared ones doesn't reach it
        prefs.setData(DATA_KEY, sharedSettings(getOtherScheme(data, defaultId, picked.id)))
        prefs.onAccountChanged(FIRST_ACCOUNT)

        assertEquals(picked.id, data.colorScheme.id)
    }

    /**
     * "Use separate settings per each account" was off: every account used the shared settings, and keeps them
     */
    @Test
    fun sharedSettingsInUseStayWithEachAccount() {
        val prefs = getPrefs()
        val data = getData()
        val defaultId = data.colorScheme.id
        val picked = getOtherScheme(data, defaultId)
        val stale = sharedSettings(getOtherScheme(data, defaultId, picked.id))

        prefs.setData(DATA_KEY, sharedSettings(picked))
        prefs.setData(FIRST_ACCOUNT.name + "_" + DATA_KEY, stale) // from before the switch was turned off
        prefs.setData(SECOND_ACCOUNT.name + "_" + DATA_KEY, stale)
        prefs.putBoolean("multi_profiles", false)

        prefs.migrateSharedSettings() // the app starts with these settings

        prefs.onAccountChanged(FIRST_ACCOUNT)

        assertEquals(picked.id, data.colorScheme.id)

        prefs.onAccountChanged(SECOND_ACCOUNT)

        assertEquals(picked.id, data.colorScheme.id)
    }

    @Test
    fun eachAccountHasItsOwnColorScheme() {
        val prefs = getPrefs()
        val data = getData()
        val defaultId = data.colorScheme.id
        val picked = getOtherScheme(data, defaultId)

        prefs.onAccountChanged(FIRST_ACCOUNT)
        data.setColorScheme(picked)
        ShadowLooper.shadowMainLooper().idle()

        prefs.onAccountChanged(SECOND_ACCOUNT)

        assertEquals(defaultId, data.colorScheme.id)

        prefs.onAccountChanged(FIRST_ACCOUNT)

        assertEquals(picked.id, data.colorScheme.id)
    }

    /**
     * A used profile that never saved these settings gets Electric Blue
     */
    @Test
    fun usedProfileWithoutSettingsIsElectricBlue() {
        setUsed()
        resetData()

        assertEquals(MainUIData.COLOR_SCHEME_ELECTRIC_BLUE, getData().colorScheme.id)
    }

    /**
     * A saved color scheme stays
     */
    @Test
    fun colorSchemeSavedStays() {
        val data = arrayOfNulls<Any>(33)
        data[3] = MainUIData.COLOR_SCHEME_ELECTRIC_BLUE
        getPrefs().setProfileData(DATA_KEY, Helpers.mergeData(*data))
        resetData()

        assertEquals(MainUIData.COLOR_SCHEME_ELECTRIC_BLUE, getData().colorScheme.id)
    }

    /**
     * Saved after the context menus (slots 25 - 31): they're kept along with it
     */
    @Test
    fun menuPickedIsKept() {
        getData().setMenuItemDisabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_MARK_AS_WATCHED)
        ShadowLooper.shadowMainLooper().idle()
        resetData()

        assertFalse(getData().isMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_MARK_AS_WATCHED))
    }

    /**
     * Settings saved before there was a choice keep the playlists of Add/Remove from playlist by title, as they were
     */
    @Test
    fun addToPlaylistSortingIsByTitleInSettingsSavedBefore() {
        getPrefs().setProfileData(DATA_KEY, sharedSettings(getData().getColorSchemes()[0]))
        resetData()

        assertEquals(MainUIData.ADD_TO_PLAYLIST_SORTING_NAME, getData().getAddToPlaylistSorting())
    }

    /**
     * Saved after the skin slot (32) and the menu marker (33): they're kept along with it
     */
    @Test
    fun addToPlaylistSortingPickedIsKept() {
        getData().setAddToPlaylistSorting(MainUIData.ADD_TO_PLAYLIST_SORTING_LAST_EDITED)
        ShadowLooper.shadowMainLooper().idle()
        resetData()

        assertEquals(MainUIData.ADD_TO_PLAYLIST_SORTING_LAST_EDITED, getData().getAddToPlaylistSorting())
    }

    /**
     * Settings saved before there was a choice keep the Playlists section by title, as it was
     */
    @Test
    fun playlistsSortingIsByTitleInSettingsSavedBefore() {
        getPrefs().setProfileData(DATA_KEY, sharedSettings(getData().getColorSchemes()[0]))
        resetData()

        assertEquals(MainUIData.PLAYLISTS_SORTING_NAME, getData().getPlaylistsSorting())
    }

    /**
     * Saved after Add/Remove from playlist sorting (slot 34): it's kept along with it
     */
    @Test
    fun playlistsSortingPickedIsKept() {
        getData().setAddToPlaylistSorting(MainUIData.ADD_TO_PLAYLIST_SORTING_LAST_EDITED)
        getData().setPlaylistsSorting(MainUIData.PLAYLISTS_SORTING_LAST_EDITED)
        ShadowLooper.shadowMainLooper().idle()
        resetData()

        assertEquals(MainUIData.PLAYLISTS_SORTING_LAST_EDITED, getData().getPlaylistsSorting())
        assertEquals(MainUIData.ADD_TO_PLAYLIST_SORTING_LAST_EDITED, getData().getAddToPlaylistSorting())
    }

    @Test
    fun copiedSettingsReplaceTheAccountsOwn() {
        val prefs = getPrefs()
        val data = getData()
        val defaultId = data.colorScheme.id
        val picked = getOtherScheme(data, defaultId)
        val other = getOtherScheme(data, defaultId, picked.id)

        prefs.onAccountChanged(FIRST_ACCOUNT)
        data.setColorScheme(picked)
        ShadowLooper.shadowMainLooper().idle()
        prefs.onAccountChanged(SECOND_ACCOUNT)
        data.setColorScheme(other) // not saved yet

        prefs.copyProfileData(FIRST_ACCOUNT)
        ShadowLooper.shadowMainLooper().idle()

        assertEquals(picked.id, data.colorScheme.id)

        prefs.onAccountChanged(FIRST_ACCOUNT)

        assertEquals(picked.id, data.colorScheme.id)

        prefs.onAccountChanged(SECOND_ACCOUNT) // saved too

        assertEquals(picked.id, data.colorScheme.id)
    }

    @Test
    fun copiedFromAccountWithoutItsOwnGivesTheDefaults() {
        val prefs = getPrefs()
        val data = getData()
        val defaultId = data.colorScheme.id

        prefs.onAccountChanged(SECOND_ACCOUNT)
        data.setColorScheme(getOtherScheme(data, defaultId))
        ShadowLooper.shadowMainLooper().idle()

        prefs.copyProfileData(FIRST_ACCOUNT)

        // The defaults of an account that had settings of its own
        assertEquals(MainUIData.COLOR_SCHEME_ELECTRIC_BLUE, data.colorScheme.id)
    }

    @Test
    fun copiedFromTheAccountTheSharedSettingsWereMadeWith() {
        setUsed() // None too, by a version before this one: it has no settings of this version to give the account
        val prefs = getPrefs()
        val data = getData()
        val picked = getOtherScheme(data, data.colorScheme.id)

        prefs.setData(DATA_KEY, sharedSettings(picked))
        prefs.onAccountChanged(FIRST_ACCOUNT)
        prefs.initSharedSettingsProfile() // the app starts with these settings

        // The first account never read its settings since: none of them copied to its own yet
        prefs.onAccountChanged(SECOND_ACCOUNT)
        prefs.copyProfileData(FIRST_ACCOUNT)

        assertEquals(picked.id, data.colorScheme.id)
    }

    /**
     * Its settings are all the copied ones: none of the shared ones come back
     */
    @Test
    fun copiedIntoTheAccountTheSharedSettingsWereMadeWith() {
        setUsed() // None too, by a version before this one: it has no settings of this version to give the account
        val prefs = getPrefs()
        val data = getData()
        val defaultId = data.colorScheme.id
        val picked = getOtherScheme(data, defaultId)

        prefs.setData(DATA_KEY, sharedSettings(picked))
        prefs.onAccountChanged(SECOND_ACCOUNT)
        prefs.initSharedSettingsProfile() // the app starts with these settings
        prefs.onAccountChanged(SECOND_ACCOUNT)

        assertEquals(picked.id, data.colorScheme.id)

        prefs.copyProfileData(FIRST_ACCOUNT)

        assertEquals(defaultId, data.colorScheme.id)
    }

    @Test
    fun markAsWatchedIsNotInTheMenuByDefault() {
        assertFalse(getData().isMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_MARK_AS_WATCHED))
    }

    @Test
    fun markAsWatchedTurnedOnStaysOn() {
        getData().setMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_MARK_AS_WATCHED)
        ShadowLooper.shadowMainLooper().idle()
        resetData()

        assertTrue(getData().isMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_MARK_AS_WATCHED))
    }

    @Test
    fun likeIsNotInTheMenuByDefault() {
        assertFalse(getData().isMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_LIKE))
    }

    @Test
    fun likeComesAfterWatchLater() {
        val data = getData()

        assertEquals(
            data.getMenuItemIndex(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_ADD_TO_WATCH_LATER) + 1,
            data.getMenuItemIndex(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_LIKE)
        )
    }

    @Test
    fun likeTurnedOnStaysOn() {
        getData().setMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_LIKE)
        ShadowLooper.shadowMainLooper().idle()
        resetData()

        assertTrue(getData().isMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_LIKE))
    }

    /**
     * In the menu of every card, off: it's turned on in the settings
     */
    @Test
    fun playAsRegularVideoIsInEveryCardMenuOffByDefault() {
        val data = getData()

        for (menu in CARD_MENUS) {
            assertFalse("menu $menu", data.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_PLAY_AS_REGULAR_VIDEO))
        }

        assertMenus(MainUIData.MENU_ITEM_PLAY_AS_REGULAR_VIDEO, *CARD_MENUS)
    }

    @Test
    fun playAsRegularVideoComesAfterPlayFromStart() {
        val data = getData()

        for (menu in CARD_MENUS) {
            assertEquals(
                "menu $menu",
                data.getMenuItemIndex(menu, MainUIData.MENU_ITEM_PLAY_FROM_START) + 1,
                data.getMenuItemIndex(menu, MainUIData.MENU_ITEM_PLAY_AS_REGULAR_VIDEO)
            )
        }
    }

    /**
     * Saved before there was one: it's new to the card menus, off, after Play from start
     */
    @Test
    fun playAsRegularVideoIsAddedToTheSavedCardMenusOff() {
        val saved = SavedMenus.oldDefaults()

        for (menu in CARD_MENUS) {
            saved.orders[menu].remove(MainUIData.MENU_ITEM_PLAY_AS_REGULAR_VIDEO)
            saved.items[menu] = saved.items[menu] and MainUIData.MENU_ITEM_PLAY_AS_REGULAR_VIDEO.inv()
        }

        saved.save()

        val data = getData()

        for (menu in CARD_MENUS) {
            assertFalse("menu $menu", data.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_PLAY_AS_REGULAR_VIDEO))
            assertEquals(
                "menu $menu",
                data.getMenuItemIndex(menu, MainUIData.MENU_ITEM_PLAY_FROM_START) + 1,
                data.getMenuItemIndex(menu, MainUIData.MENU_ITEM_PLAY_AS_REGULAR_VIDEO)
            )
        }
    }

    @Test
    fun playAsRegularVideoTurnedOnStaysOn() {
        getData().setMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_PLAY_AS_REGULAR_VIDEO)
        ShadowLooper.shadowMainLooper().idle()
        resetData()

        assertTrue(getData().isMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_PLAY_AS_REGULAR_VIDEO))
        assertFalse(getData().isMenuItemEnabled(MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_ITEM_PLAY_AS_REGULAR_VIDEO))
    }

    /**
     * In the menu of every card, off: a channel's hidden videos have none, any other card of it does
     */
    @Test
    fun excludeChannelFromHidingIsOffInEveryCardMenuByDefault() {
        val data = getData()

        for (menu in CARD_MENUS) {
            assertFalse("menu $menu", data.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_EXCLUDE_CHANNEL_FROM_HIDING))
        }

        assertFalse(data.isMenuItemEnabled(MainUIData.MENU_SIDEBAR, MainUIData.MENU_ITEM_EXCLUDE_CHANNEL_FROM_HIDING))
    }

    @Test
    fun excludeChannelFromHidingComesAfterHideKeywords() {
        val data = getData()

        assertEquals(
            data.getMenuItemIndex(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_HIDE_KEYWORDS) + 1,
            data.getMenuItemIndex(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_EXCLUDE_CHANNEL_FROM_HIDING)
        )
    }

    @Test
    fun excludeChannelFromHidingTurnedOnStaysOn() {
        getData().setMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_EXCLUDE_CHANNEL_FROM_HIDING)
        ShadowLooper.shadowMainLooper().idle()
        resetData()

        assertTrue(getData().isMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_EXCLUDE_CHANNEL_FROM_HIDING))
    }

    /**
     * In the menu of every card. Not an item of the sidebar one: its own is always there (see SectionMenuPresenter).
     */
    @Test
    fun refreshSectionIsInEveryCardMenuByDefault() {
        val data = getData()

        for (menu in CARD_MENUS) {
            assertTrue("menu $menu", data.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_REFRESH_SECTION))
        }

        assertMenus(MainUIData.MENU_ITEM_REFRESH_SECTION, *CARD_MENUS)
    }

    @Test
    fun refreshSectionIsTheSecondItemOfEveryCardMenu() {
        val data = getData()

        for (menu in CARD_MENUS) {
            assertEquals("menu $menu", 0, data.getMenuItemIndex(menu, MainUIData.MENU_ITEM_PLAY_VIDEO))
            assertEquals("menu $menu", 1, data.getMenuItemIndex(menu, MainUIData.MENU_ITEM_REFRESH_SECTION))
        }
    }

    /**
     * Saved before there was one: it's new to the card menus, on and second there, whatever their order
     */
    @Test
    fun refreshSectionIsAddedToTheSavedCardMenusOnAndSecond() {
        val saved = SavedMenus.oldDefaults()

        for (menu in CARD_MENUS) {
            saved.orders[menu].remove(MainUIData.MENU_ITEM_REFRESH_SECTION)
            saved.items[menu] = saved.items[menu] and MainUIData.MENU_ITEM_REFRESH_SECTION.inv()
        }

        // In an order of its own
        val videos = saved.orders[MainUIData.MENU_VIDEOS]
        videos.remove(MainUIData.MENU_ITEM_OPEN_DESCRIPTION)
        videos.add(0, MainUIData.MENU_ITEM_OPEN_DESCRIPTION)
        saved.save()

        val data = getData()

        for (menu in CARD_MENUS) {
            assertTrue("menu $menu", data.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_REFRESH_SECTION))
            assertEquals("menu $menu", 1, data.getMenuItemIndex(menu, MainUIData.MENU_ITEM_REFRESH_SECTION))
        }

        assertEquals(0, data.getMenuItemIndex(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_OPEN_DESCRIPTION))
        assertEquals(-1, data.getMenuItemIndex(MainUIData.MENU_SIDEBAR, MainUIData.MENU_ITEM_REFRESH_SECTION))
    }

    @Test
    fun refreshSectionTurnedOffStaysOff() {
        getData().setMenuItemDisabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_REFRESH_SECTION)
        ShadowLooper.shadowMainLooper().idle()
        resetData()

        assertFalse(getData().isMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_REFRESH_SECTION))
        assertTrue(getData().isMenuItemEnabled(MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_ITEM_REFRESH_SECTION))
    }

    /**
     * Of a playlist kept on this device, in the Playlists section only, like Copy to YouTube
     */
    @Test
    fun mergePlaylistIsNotInThePlaylistsMenuByDefault() {
        assertFalse(getData().isMenuItemEnabled(MainUIData.MENU_PLAYLISTS, MainUIData.MENU_ITEM_MERGE_PLAYLIST))
        assertMenus(MainUIData.MENU_ITEM_MERGE_PLAYLIST, MainUIData.MENU_PLAYLISTS)
    }

    @Test
    fun mergePlaylistComesAfterCopyToYouTube() {
        val data = getData()

        assertEquals(
            data.getMenuItemIndex(MainUIData.MENU_PLAYLISTS, MainUIData.MENU_ITEM_COPY_PLAYLIST_TO_YOUTUBE) + 1,
            data.getMenuItemIndex(MainUIData.MENU_PLAYLISTS, MainUIData.MENU_ITEM_MERGE_PLAYLIST)
        )
    }

    /**
     * Saved before there was one: it's new to the Playlists menu, on there and right after Copy to YouTube
     */
    @Test
    fun mergePlaylistIsAddedToTheSavedPlaylistsMenuOn() {
        val saved = SavedMenus.oldDefaults()
        saved.orders[MainUIData.MENU_PLAYLISTS].remove(MainUIData.MENU_ITEM_MERGE_PLAYLIST)
        saved.items[MainUIData.MENU_PLAYLISTS] = saved.items[MainUIData.MENU_PLAYLISTS] and MainUIData.MENU_ITEM_MERGE_PLAYLIST.inv()
        saved.save()

        val data = getData()

        assertTrue(data.isMenuItemEnabled(MainUIData.MENU_PLAYLISTS, MainUIData.MENU_ITEM_MERGE_PLAYLIST))
        assertEquals(
            data.getMenuItemIndex(MainUIData.MENU_PLAYLISTS, MainUIData.MENU_ITEM_COPY_PLAYLIST_TO_YOUTUBE) + 1,
            data.getMenuItemIndex(MainUIData.MENU_PLAYLISTS, MainUIData.MENU_ITEM_MERGE_PLAYLIST)
        )
    }

    @Test
    fun mergePlaylistTurnedOnStaysOn() {
        getData().setMenuItemEnabled(MainUIData.MENU_PLAYLISTS, MainUIData.MENU_ITEM_MERGE_PLAYLIST)
        ShadowLooper.shadowMainLooper().idle()
        resetData()

        assertTrue(getData().isMenuItemEnabled(MainUIData.MENU_PLAYLISTS, MainUIData.MENU_ITEM_MERGE_PLAYLIST))
    }

    /**
     * Of a card of a playlist, in each card menu but Videos (#156), right after Open playlist, which opens the same playlist. Not of
     * a sidebar section.
     */
    @Test
    fun searchPlaylistIsInTheCardMenusAfterOpenPlaylist() {
        val data = getData()

        assertMenus(
            MainUIData.MENU_ITEM_SEARCH_PLAYLIST,
            MainUIData.MENU_VIDEOS,
            MainUIData.MENU_SUBSCRIPTIONS,
            MainUIData.MENU_HISTORY,
            MainUIData.MENU_PLAYLISTS
        )

        assertFalse(data.isMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_SEARCH_PLAYLIST))

        for (menu in intArrayOf(MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_HISTORY, MainUIData.MENU_PLAYLISTS)) {
            assertTrue("menu $menu", data.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_SEARCH_PLAYLIST))
            assertEquals(
                "menu $menu",
                data.getMenuItemIndex(menu, MainUIData.MENU_ITEM_OPEN_PLAYLIST) + 1,
                data.getMenuItemIndex(menu, MainUIData.MENU_ITEM_SEARCH_PLAYLIST)
            )
        }
    }

    /**
     * Saved before there was one: it's new to each card menu, on there and right after Open playlist
     */
    @Test
    fun searchPlaylistIsAddedToTheSavedMenusOn() {
        val saved = SavedMenus.oldDefaults()

        for (menu in 0 until MainUIData.MENU_COUNT) {
            saved.orders[menu].remove(MainUIData.MENU_ITEM_SEARCH_PLAYLIST)
            saved.items[menu] = saved.items[menu] and MainUIData.MENU_ITEM_SEARCH_PLAYLIST.inv()
        }

        saved.save()

        val data = getData()

        for (menu in intArrayOf(MainUIData.MENU_VIDEOS, MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_HISTORY, MainUIData.MENU_PLAYLISTS)) {
            assertTrue("menu $menu", data.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_SEARCH_PLAYLIST))
            assertEquals(
                "menu $menu",
                data.getMenuItemIndex(menu, MainUIData.MENU_ITEM_OPEN_PLAYLIST) + 1,
                data.getMenuItemIndex(menu, MainUIData.MENU_ITEM_SEARCH_PLAYLIST)
            )
        }
    }

    @Test
    fun searchPlaylistTurnedOffStaysOff() {
        getData().setMenuItemDisabled(MainUIData.MENU_PLAYLISTS, MainUIData.MENU_ITEM_SEARCH_PLAYLIST)
        ShadowLooper.shadowMainLooper().idle()
        resetData()

        assertFalse(getData().isMenuItemEnabled(MainUIData.MENU_PLAYLISTS, MainUIData.MENU_ITEM_SEARCH_PLAYLIST))
        assertTrue(getData().isMenuItemEnabled(MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_ITEM_SEARCH_PLAYLIST))
    }

    /**
     * Of a card of the History section (#187): in History's card menu only, on, right after Search in playlist
     */
    @Test
    fun searchHistoryIsInTheHistoryMenuAfterSearchPlaylist() {
        val data = getData()

        assertMenus(MainUIData.MENU_ITEM_SEARCH_HISTORY, MainUIData.MENU_HISTORY)
        assertTrue(data.isMenuItemEnabled(MainUIData.MENU_HISTORY, MainUIData.MENU_ITEM_SEARCH_HISTORY))
        assertEquals(
            data.getMenuItemIndex(MainUIData.MENU_HISTORY, MainUIData.MENU_ITEM_SEARCH_PLAYLIST) + 1,
            data.getMenuItemIndex(MainUIData.MENU_HISTORY, MainUIData.MENU_ITEM_SEARCH_HISTORY)
        )
    }

    /**
     * Saved before there was one: it's new to History's card menu, on there and right after Search in playlist
     */
    @Test
    fun searchHistoryIsAddedToTheSavedHistoryMenuOn() {
        val saved = SavedMenus.oldDefaults()

        for (menu in 0 until MainUIData.MENU_COUNT) {
            saved.orders[menu].remove(MainUIData.MENU_ITEM_SEARCH_HISTORY)
            saved.items[menu] = saved.items[menu] and MainUIData.MENU_ITEM_SEARCH_HISTORY.inv()
        }

        saved.save()

        val data = getData()

        assertTrue(data.isMenuItemEnabled(MainUIData.MENU_HISTORY, MainUIData.MENU_ITEM_SEARCH_HISTORY))
        assertEquals(
            data.getMenuItemIndex(MainUIData.MENU_HISTORY, MainUIData.MENU_ITEM_SEARCH_PLAYLIST) + 1,
            data.getMenuItemIndex(MainUIData.MENU_HISTORY, MainUIData.MENU_ITEM_SEARCH_HISTORY)
        )
    }

    @Test
    fun searchHistoryTurnedOffStaysOff() {
        getData().setMenuItemDisabled(MainUIData.MENU_HISTORY, MainUIData.MENU_ITEM_SEARCH_HISTORY)
        ShadowLooper.shadowMainLooper().idle()
        resetData()

        assertFalse(getData().isMenuItemEnabled(MainUIData.MENU_HISTORY, MainUIData.MENU_ITEM_SEARCH_HISTORY))
    }

    /**
     * Of a card of the Subscriptions section: in the Subscriptions card menu only, off, right after Search in playlist (Search history
     * is between them in the default order, not in that menu)
     */
    @Test
    fun searchSubscriptionsIsOffInTheSubscriptionsMenuByDefault() {
        val data = getData()

        assertMenus(MainUIData.MENU_ITEM_SEARCH_SUBSCRIPTIONS, MainUIData.MENU_SUBSCRIPTIONS)
        assertFalse(data.isMenuItemEnabled(MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_ITEM_SEARCH_SUBSCRIPTIONS))
        assertEquals(
            data.getMenuItemIndex(MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_ITEM_SEARCH_PLAYLIST) + 1,
            data.getMenuItemIndex(MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_ITEM_SEARCH_SUBSCRIPTIONS)
        )
    }

    /**
     * Saved before there was one: it's new to the Subscriptions card menu, on there and right after Search in playlist
     */
    @Test
    fun searchSubscriptionsIsAddedToTheSavedSubscriptionsMenuOn() {
        val saved = SavedMenus.oldDefaults()

        for (menu in 0 until MainUIData.MENU_COUNT) {
            saved.orders[menu].remove(MainUIData.MENU_ITEM_SEARCH_SUBSCRIPTIONS)
            saved.items[menu] = saved.items[menu] and MainUIData.MENU_ITEM_SEARCH_SUBSCRIPTIONS.inv()
        }

        saved.save()

        val data = getData()

        assertTrue(data.isMenuItemEnabled(MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_ITEM_SEARCH_SUBSCRIPTIONS))
        assertEquals(
            data.getMenuItemIndex(MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_ITEM_SEARCH_PLAYLIST) + 1,
            data.getMenuItemIndex(MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_ITEM_SEARCH_SUBSCRIPTIONS)
        )
    }

    @Test
    fun searchSubscriptionsTurnedOnStaysOn() {
        getData().setMenuItemEnabled(MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_ITEM_SEARCH_SUBSCRIPTIONS)
        ShadowLooper.shadowMainLooper().idle()
        resetData()

        assertTrue(getData().isMenuItemEnabled(MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_ITEM_SEARCH_SUBSCRIPTIONS))
    }

    /**
     * Of a card of the My videos section (#197), whose cards have the Videos menu: in that menu only, off, right after Search in
     * playlist (Search history and Search subscriptions are between them in the default order, not in that menu)
     */
    @Test
    fun searchMyVideosIsOffInTheVideosMenuByDefault() {
        val data = getData()

        assertMenus(MainUIData.MENU_ITEM_SEARCH_MY_VIDEOS, MainUIData.MENU_VIDEOS)
        assertFalse(data.isMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_SEARCH_MY_VIDEOS))
        assertEquals(
            data.getMenuItemIndex(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_SEARCH_PLAYLIST) + 1,
            data.getMenuItemIndex(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_SEARCH_MY_VIDEOS)
        )
    }

    /**
     * Saved before there was one: it's new to the Videos card menu, on there and right after Search in playlist
     */
    @Test
    fun searchMyVideosIsAddedToTheSavedVideosMenuOn() {
        val saved = SavedMenus.oldDefaults()

        for (menu in 0 until MainUIData.MENU_COUNT) {
            saved.orders[menu].remove(MainUIData.MENU_ITEM_SEARCH_MY_VIDEOS)
            saved.items[menu] = saved.items[menu] and MainUIData.MENU_ITEM_SEARCH_MY_VIDEOS.inv()
        }

        saved.save()

        val data = getData()

        assertTrue(data.isMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_SEARCH_MY_VIDEOS))
        assertEquals(
            data.getMenuItemIndex(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_SEARCH_PLAYLIST) + 1,
            data.getMenuItemIndex(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_SEARCH_MY_VIDEOS)
        )
    }

    @Test
    fun searchMyVideosTurnedOnStaysOn() {
        getData().setMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_SEARCH_MY_VIDEOS)
        ShadowLooper.shadowMainLooper().idle()
        resetData()

        assertTrue(getData().isMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_SEARCH_MY_VIDEOS))
    }

    @Test
    fun subscriptionGroupIsTheItemOfItsProvider() {
        for (provider in ContextMenuManager(RuntimeEnvironment.getApplication()).getProviders()) {
            if (provider is ChannelGroupMenuProvider) {
                assertEquals(MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP, provider.id)
                return
            }
        }

        throw AssertionError("No ChannelGroupMenuProvider")
    }

    @Test
    fun subscriptionGroupIsOffAboveTheSidebarOneInEveryCardMenuByDefault() {
        val data = getData()

        for (menu in CARD_MENUS) {
            assertFalse("menu $menu", data.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP))
            assertAboveTheSidebarOne(data, menu)
        }
    }

    /**
     * It was last and off by default: put above the sidebar one and on, wherever that one is
     */
    @Test
    fun subscriptionGroupLastAndOffIsMovedAboveTheSidebarOne() {
        val saved = SavedMenus.oldDefaults()
        val videos = saved.orders[MainUIData.MENU_VIDEOS]
        videos.remove(MainUIData.MENU_ITEM_PIN_TO_SIDEBAR)
        videos.add(0, MainUIData.MENU_ITEM_PIN_TO_SIDEBAR)
        saved.save()

        val data = getData()

        for (menu in CARD_MENUS) {
            assertTrue("menu $menu", data.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP))
            assertAboveTheSidebarOne(data, menu)
        }

        assertEquals(0, data.getMenuItemIndex(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP))
    }

    /**
     * Turned on, or moved, it isn't like it was by default: left as it is
     */
    @Test
    fun subscriptionGroupChangedFromItsOldDefaultStaysAsItIs() {
        val saved = SavedMenus.oldDefaults()
        saved.items[MainUIData.MENU_VIDEOS] = saved.items[MainUIData.MENU_VIDEOS] or MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP
        val history = saved.orders[MainUIData.MENU_HISTORY]
        history.remove(MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP)
        history.add(0, MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP)
        saved.save()

        val data = getData()

        assertTrue(data.isMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP))
        assertEquals(
            data.getMenuItemsOrdered(MainUIData.MENU_VIDEOS).size - 1,
            data.getMenuItemIndex(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP)
        )
        assertFalse(data.isMenuItemEnabled(MainUIData.MENU_HISTORY, MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP))
        assertEquals(0, data.getMenuItemIndex(MainUIData.MENU_HISTORY, MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP))
        assertTrue(data.isMenuItemEnabled(MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP))
        assertAboveTheSidebarOne(data, MainUIData.MENU_SUBSCRIPTIONS)
    }

    /**
     * Once: last and off again after it was moved, it stays like that
     */
    @Test
    fun subscriptionGroupIsMovedOnce() {
        SavedMenus.oldDefaults().save()
        var data = getData()
        val order = ArrayList(data.getMenuItemsOrdered(MainUIData.MENU_VIDEOS))
        order.remove(MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP)

        data.setMenuItemDisabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP)
        data.setMenuItemsOrder(MainUIData.MENU_VIDEOS, order) // the others first: it comes after them
        ShadowLooper.shadowMainLooper().idle()
        resetData()

        data = getData()

        assertFalse(data.isMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP))
        assertEquals(
            data.getMenuItemsOrdered(MainUIData.MENU_VIDEOS).size - 1,
            data.getMenuItemIndex(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP)
        )
    }

    /**
     * Saved before each menu had its own: last and off there too
     */
    @Test
    fun subscriptionGroupLastAndOffInTheSettingsOfAllMenusIsMoved() {
        val order = ArrayList<Long>()
        for (menu in 0 until MainUIData.MENU_COUNT) {
            for (menuItem in getData().getMenuItemsOrdered(menu)) {
                if (!order.contains(menuItem) && menuItem != MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP) {
                    order.add(menuItem)
                }
            }
        }
        order.add(MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP)
        getPrefs().setProfileData(DATA_KEY, oldMenuSettings(MainUIData.MENU_ITEM_DEFAULT and MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP.inv(), order))
        resetData()

        val data = getData()

        for (menu in CARD_MENUS) {
            assertTrue("menu $menu", data.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP))
            assertAboveTheSidebarOne(data, menu)
        }
    }

    @Test
    fun saveRemovePlaylistIsBelowItsNeighbourByDefault() {
        val data = getData()

        for (menu in CARD_MENUS) {
            assertBelowItsNeighbour(data, menu)
        }
    }

    /**
     * It was down by Add/Remove from the home screen: put right below its default neighbour
     */
    @Test
    fun saveRemovePlaylistInItsOldPlaceIsMovedUp() {
        val saved = SavedMenus.oldDefaults()
        for (menu in CARD_MENUS) {
            putBelowHomeScreen(saved.orders[menu])
        }
        saved.save()

        val data = getData()

        for (menu in CARD_MENUS) {
            assertBelowItsNeighbour(data, menu)
        }
    }

    /**
     * Put above its neighbour, it isn't moved down
     */
    @Test
    fun saveRemovePlaylistAboveItsNeighbourStaysAsItIs() {
        val saved = SavedMenus.oldDefaults()
        val videos = saved.orders[MainUIData.MENU_VIDEOS]
        videos.remove(MainUIData.MENU_ITEM_SAVE_REMOVE_PLAYLIST)
        videos.add(0, MainUIData.MENU_ITEM_SAVE_REMOVE_PLAYLIST)
        putBelowHomeScreen(saved.orders[MainUIData.MENU_PLAYLISTS])
        saved.save()

        val data = getData()

        assertEquals(0, data.getMenuItemIndex(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_SAVE_REMOVE_PLAYLIST))
        assertBelowItsNeighbour(data, MainUIData.MENU_PLAYLISTS)
    }

    /**
     * Once: put last after it was moved, it stays there
     */
    @Test
    fun saveRemovePlaylistIsMovedOnce() {
        val saved = SavedMenus.oldDefaults()
        putBelowHomeScreen(saved.orders[MainUIData.MENU_PLAYLISTS])
        saved.save()
        var data = getData()
        assertBelowItsNeighbour(data, MainUIData.MENU_PLAYLISTS)
        val order = ArrayList(data.getMenuItemsOrdered(MainUIData.MENU_PLAYLISTS))
        order.remove(MainUIData.MENU_ITEM_SAVE_REMOVE_PLAYLIST)

        data.setMenuItemsOrder(MainUIData.MENU_PLAYLISTS, order) // the others first: it comes after them
        ShadowLooper.shadowMainLooper().idle()
        resetData()

        data = getData()

        assertEquals(
            data.getMenuItemsOrdered(MainUIData.MENU_PLAYLISTS).size - 1,
            data.getMenuItemIndex(MainUIData.MENU_PLAYLISTS, MainUIData.MENU_ITEM_SAVE_REMOVE_PLAYLIST)
        )
    }

    /**
     * The enabled ones put in order: the others come after them, in their order
     */
    @Test
    fun menuItemsOrderPutsTheOthersAfterThem() {
        val data = getData()
        val rest = ArrayList(data.getMenuItemsOrdered(MainUIData.MENU_VIDEOS))
        val order = listOf(MainUIData.MENU_ITEM_LIKE, MainUIData.MENU_ITEM_PIN_TO_SIDEBAR)
        rest.removeAll(order)

        data.setMenuItemsOrder(MainUIData.MENU_VIDEOS, order)

        val result = data.getMenuItemsOrdered(MainUIData.MENU_VIDEOS)
        assertEquals(order, result.subList(0, order.size))
        assertEquals(rest, result.subList(order.size, result.size))
    }

    @Test
    fun menuItemsOrderStaysAfterReload() {
        val order = listOf(MainUIData.MENU_ITEM_LIKE, MainUIData.MENU_ITEM_PIN_TO_SIDEBAR)

        getData().setMenuItemsOrder(MainUIData.MENU_VIDEOS, order)
        ShadowLooper.shadowMainLooper().idle()
        resetData()

        assertEquals(order, getData().getMenuItemsOrdered(MainUIData.MENU_VIDEOS).subList(0, order.size))
    }

    @Test
    fun menuItemsOrderWithAnUnknownItemIsIgnored() {
        val data = getData()
        val before = ArrayList(data.getMenuItemsOrdered(MainUIData.MENU_VIDEOS))

        data.setMenuItemsOrder(MainUIData.MENU_VIDEOS, listOf(MainUIData.MENU_ITEM_LIKE, 0L)) // no item has it

        assertEquals(before, data.getMenuItemsOrdered(MainUIData.MENU_VIDEOS))
    }

    @Test
    fun menuItemsOrderWithAnItemTwiceIsIgnored() {
        val data = getData()
        val before = ArrayList(data.getMenuItemsOrdered(MainUIData.MENU_VIDEOS))

        data.setMenuItemsOrder(MainUIData.MENU_VIDEOS, listOf(MainUIData.MENU_ITEM_LIKE, MainUIData.MENU_ITEM_LIKE))

        assertEquals(before, data.getMenuItemsOrdered(MainUIData.MENU_VIDEOS))
    }

    @Test
    fun menuItemsOrderWithAnItemOfAnotherMenuIsIgnored() {
        val data = getData()
        val before = ArrayList(data.getMenuItemsOrdered(MainUIData.MENU_VIDEOS))

        data.setMenuItemsOrder(MainUIData.MENU_VIDEOS, listOf(MainUIData.MENU_ITEM_LIKE, MainUIData.MENU_ITEM_MOVE_SECTION_UP))

        assertEquals(before, data.getMenuItemsOrdered(MainUIData.MENU_VIDEOS))
    }

    @Test
    fun eachMenuHasItsOwnItemsOn() {
        val data = getData()

        data.setMenuItemDisabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_OPEN_PLAYLIST)

        assertFalse(data.isMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_OPEN_PLAYLIST))
        assertTrue(data.isMenuItemEnabled(MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_ITEM_OPEN_PLAYLIST))
        assertTrue(data.isMenuItemEnabled(MainUIData.MENU_HISTORY, MainUIData.MENU_ITEM_OPEN_PLAYLIST))
        assertTrue(data.isMenuItemEnabled(MainUIData.MENU_PLAYLISTS, MainUIData.MENU_ITEM_OPEN_PLAYLIST))
    }

    @Test
    fun eachMenuHasItsOwnOrder() {
        val data = getData()
        val before = ArrayList(data.getMenuItemsOrdered(MainUIData.MENU_HISTORY))
        val order = listOf(MainUIData.MENU_ITEM_LIKE, MainUIData.MENU_ITEM_PIN_TO_SIDEBAR)

        data.setMenuItemsOrder(MainUIData.MENU_VIDEOS, order)

        assertEquals(order, data.getMenuItemsOrdered(MainUIData.MENU_VIDEOS).subList(0, order.size))
        assertEquals(before, data.getMenuItemsOrdered(MainUIData.MENU_HISTORY))
    }

    /**
     * It's new there: not on until it's turned on
     */
    @Test
    fun notInterestedIsOffInSubscriptionsByDefault() {
        val data = getData()

        assertTrue(data.isMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_NOT_INTERESTED))
        assertTrue(data.getMenuItemsOrdered(MainUIData.MENU_SUBSCRIPTIONS).contains(MainUIData.MENU_ITEM_NOT_INTERESTED))
        assertFalse(data.isMenuItemEnabled(MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_ITEM_NOT_INTERESTED))
    }

    @Test
    fun notInterestedTurnedOnInSubscriptionsStaysOn() {
        getData().setMenuItemEnabled(MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_ITEM_NOT_INTERESTED)
        ShadowLooper.shadowMainLooper().idle()
        resetData()

        assertTrue(getData().isMenuItemEnabled(MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_ITEM_NOT_INTERESTED))
    }

    /**
     * Each menu lists only the items that can show up in it
     */
    @Test
    fun menusHaveOnlyTheirItems() {
        assertMenus(MainUIData.MENU_ITEM_NOT_INTERESTED, MainUIData.MENU_VIDEOS, MainUIData.MENU_SUBSCRIPTIONS)
        assertMenus(MainUIData.MENU_ITEM_NOT_RECOMMEND_CHANNEL, MainUIData.MENU_VIDEOS)
        assertMenus(MainUIData.MENU_ITEM_HIDE, MainUIData.MENU_VIDEOS, MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_HISTORY)
        assertMenus(MainUIData.MENU_ITEM_REMOVE_FROM_HISTORY, MainUIData.MENU_HISTORY)
        assertMenus(MainUIData.MENU_ITEM_CLEAR_HISTORY, MainUIData.MENU_HISTORY, MainUIData.MENU_SIDEBAR)
        assertMenus(MainUIData.MENU_ITEM_RENAME_PLAYLIST, MainUIData.MENU_PLAYLISTS)
        assertMenus(MainUIData.MENU_ITEM_CREATE_PLAYLIST, MainUIData.MENU_PLAYLISTS, MainUIData.MENU_SIDEBAR)
        assertMenus(MainUIData.MENU_ITEM_MOVE_SECTION_UP, MainUIData.MENU_SIDEBAR)
        assertMenus(
            MainUIData.MENU_ITEM_PIN_TO_SIDEBAR,
            MainUIData.MENU_VIDEOS,
            MainUIData.MENU_SUBSCRIPTIONS,
            MainUIData.MENU_HISTORY,
            MainUIData.MENU_PLAYLISTS,
            MainUIData.MENU_SIDEBAR
        )
        assertMenus(
            MainUIData.MENU_ITEM_OPEN_DESCRIPTION,
            MainUIData.MENU_VIDEOS,
            MainUIData.MENU_SUBSCRIPTIONS,
            MainUIData.MENU_HISTORY,
            MainUIData.MENU_PLAYLISTS
        )
    }

    /**
     * Saved when Hide was only in Subscriptions: it's new to the other card menus, on there. Subscriptions keeps it as it was.
     */
    @Test
    fun hideIsAddedToTheOtherCardMenusOn() {
        val saved = SavedMenus.oldDefaults()

        for (menu in CARD_MENUS) {
            saved.orders[menu].remove(MainUIData.MENU_ITEM_HIDE)
            saved.items[menu] = saved.items[menu] and MainUIData.MENU_ITEM_HIDE.inv()
        }

        // Turned off in Subscriptions
        saved.orders[MainUIData.MENU_SUBSCRIPTIONS].add(MainUIData.MENU_ITEM_HIDE)
        saved.save()

        val data = getData()

        for (menu in intArrayOf(MainUIData.MENU_VIDEOS, MainUIData.MENU_HISTORY)) {
            assertTrue("menu $menu", data.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_HIDE))
            // Where it is by default: right above Mark as watched
            assertEquals(
                "menu $menu",
                data.getMenuItemIndex(menu, MainUIData.MENU_ITEM_MARK_AS_WATCHED) - 1,
                data.getMenuItemIndex(menu, MainUIData.MENU_ITEM_HIDE)
            )
        }

        assertFalse(data.isMenuItemEnabled(MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_ITEM_HIDE))
        // The playlists keep the hidden videos: not an item of their menu
        assertFalse(data.isMenuItemEnabled(MainUIData.MENU_PLAYLISTS, MainUIData.MENU_ITEM_HIDE))
    }

    /**
     * Saved while the playlists had Hide: it's gone from their menu, the other menus keep it as it was
     */
    @Test
    fun hideIsDroppedFromThePlaylistsMenu() {
        val saved = SavedMenus.oldDefaults()
        saved.orders[MainUIData.MENU_PLAYLISTS].add(MainUIData.MENU_ITEM_HIDE)
        saved.items[MainUIData.MENU_PLAYLISTS] = saved.items[MainUIData.MENU_PLAYLISTS] or MainUIData.MENU_ITEM_HIDE
        saved.save()

        val data = getData()

        assertFalse(data.getMenuItemsOrdered(MainUIData.MENU_PLAYLISTS).contains(MainUIData.MENU_ITEM_HIDE))
        assertFalse(data.isMenuItemEnabled(MainUIData.MENU_PLAYLISTS, MainUIData.MENU_ITEM_HIDE))
        assertTrue(data.isMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_HIDE))
        assertTrue(data.isMenuItemEnabled(MainUIData.MENU_HISTORY, MainUIData.MENU_ITEM_HIDE))
    }

    @Test
    fun providersAreInTheMenusOfTheirType() {
        for (provider in ContextMenuManager(RuntimeEnvironment.getApplication()).getProviders()) {
            if (provider.getMenuType() == ContextMenuProvider.MENU_TYPE_SECTION) {
                assertMenus(provider.id, MainUIData.MENU_SIDEBAR)
            } else {
                assertMenus(
                    provider.id,
                    MainUIData.MENU_VIDEOS,
                    MainUIData.MENU_SUBSCRIPTIONS,
                    MainUIData.MENU_HISTORY,
                    MainUIData.MENU_PLAYLISTS
                )
            }
        }
    }

    @Test
    fun anItemOfAnotherMenuIsNotTurnedOn() {
        val data = getData()

        data.setMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_REMOVE_FROM_HISTORY)

        assertFalse(data.isMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_REMOVE_FROM_HISTORY))
    }

    /**
     * In the order it had before it followed one
     */
    @Test
    fun sidebarMenuStartsInItsOldOrder() {
        val order = getData().getMenuItemsOrdered(MainUIData.MENU_SIDEBAR)

        assertEquals(
            listOf(
                MainUIData.MENU_ITEM_PIN_TO_SIDEBAR,
                MainUIData.MENU_ITEM_ADD_TO_HOME_ROWS, MainUIData.MENU_ITEM_SELECT_ACCOUNT, MainUIData.MENU_ITEM_MOVE_SECTION_UP,
                MainUIData.MENU_ITEM_MOVE_SECTION_DOWN, MainUIData.MENU_ITEM_RENAME_SECTION, MainUIData.MENU_ITEM_CREATE_PLAYLIST,
                MainUIData.MENU_ITEM_CREATE_LOCAL_PLAYLIST, MainUIData.MENU_ITEM_TOGGLE_HISTORY, MainUIData.MENU_ITEM_CLEAR_HISTORY
            ),
            order.subList(0, 10)
        )
    }

    /**
     * Saved before each menu had its own: the items on and the order of all of them, as far as the menu has them.
     * The sidebar one keeps its fixed order. Not interested is new to Subscriptions: off there.
     */
    @Test
    fun menusStartFromTheSettingsOfAllOfThem() {
        val menuItems = (MainUIData.MENU_ITEM_DEFAULT or MainUIData.MENU_ITEM_LIKE) and MainUIData.MENU_ITEM_MOVE_SECTION_UP.inv()
        // All the items, or the missing ones would be added with their default
        val order = ArrayList<Long>()
        order.add(MainUIData.MENU_ITEM_OPEN_DESCRIPTION)
        for (menu in 0 until MainUIData.MENU_COUNT) {
            for (menuItem in getData().getMenuItemsOrdered(menu)) {
                if (!order.contains(menuItem)) {
                    order.add(menuItem)
                }
            }
        }
        getPrefs().setProfileData(DATA_KEY, oldMenuSettings(menuItems, order))
        resetData()

        val data = getData()

        for (menu in intArrayOf(MainUIData.MENU_VIDEOS, MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_HISTORY, MainUIData.MENU_PLAYLISTS)) {
            assertTrue("menu $menu", data.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_LIKE))
            assertFalse("menu $menu", data.isMenuItemEnabled(menu, MainUIData.MENU_ITEM_PLAY_AS_REGULAR_VIDEO))
            assertEquals("menu $menu", 0, data.getMenuItemIndex(menu, MainUIData.MENU_ITEM_OPEN_DESCRIPTION))
            assertEquals("menu $menu", -1, data.getMenuItemIndex(menu, MainUIData.MENU_ITEM_MOVE_SECTION_UP))
        }

        assertTrue(data.isMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_NOT_INTERESTED))
        assertFalse(data.isMenuItemEnabled(MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_ITEM_NOT_INTERESTED))
        assertFalse(data.isMenuItemEnabled(MainUIData.MENU_SIDEBAR, MainUIData.MENU_ITEM_MOVE_SECTION_UP))
        assertTrue(data.isMenuItemEnabled(MainUIData.MENU_SIDEBAR, MainUIData.MENU_ITEM_MOVE_SECTION_DOWN))
        assertEquals(0, data.getMenuItemIndex(MainUIData.MENU_SIDEBAR, MainUIData.MENU_ITEM_PIN_TO_SIDEBAR))
        assertEquals(-1, data.getMenuItemIndex(MainUIData.MENU_SIDEBAR, MainUIData.MENU_ITEM_OPEN_DESCRIPTION))
    }

    /**
     * Child mode: all off, then its own on in each menu that has them, and back to the defaults
     */
    @Test
    fun allMenusAtOnce() {
        val data = getData()

        data.setAllMenuItemsDisabled()
        data.setMenuItemsEnabled(MainUIData.MENU_ITEM_PLAY_NEXT)

        assertTrue(data.isMenuItemEnabled(MainUIData.MENU_HISTORY, MainUIData.MENU_ITEM_PLAY_NEXT))
        assertFalse(data.isMenuItemEnabled(MainUIData.MENU_HISTORY, MainUIData.MENU_ITEM_REMOVE_FROM_HISTORY))
        assertFalse(data.isMenuItemEnabled(MainUIData.MENU_SIDEBAR, MainUIData.MENU_ITEM_PLAY_NEXT))

        // None but its own, the ones past the int bits too
        for (menu in 0 until MainUIData.MENU_COUNT) {
            for (menuItem in data.getMenuItemsOrdered(menu)) {
                assertEquals(
                    "menu $menu item $menuItem",
                    menuItem == MainUIData.MENU_ITEM_PLAY_NEXT,
                    data.isMenuItemEnabled(menu, menuItem)
                )
            }
        }

        data.setDefaultMenuItemsEnabled()

        assertTrue(data.isMenuItemEnabled(MainUIData.MENU_HISTORY, MainUIData.MENU_ITEM_REMOVE_FROM_HISTORY))
        assertFalse(data.isMenuItemEnabled(MainUIData.MENU_HISTORY, MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP))
        assertTrue(data.isMenuItemEnabled(MainUIData.MENU_VIDEOS, MainUIData.MENU_ITEM_NOT_INTERESTED))
        assertFalse(data.isMenuItemEnabled(MainUIData.MENU_SUBSCRIPTIONS, MainUIData.MENU_ITEM_NOT_INTERESTED))
    }

    /**
     * Each menu's items on and their order, saved like MainUIData did before the subscription group item was on by default
     */
    private class SavedMenus {
        val items = LongArray(MainUIData.MENU_COUNT)
        val orders: MutableList<MutableList<Long>> = ArrayList()

        /**
         * Without the value after the menus (31): that it was moved
         */
        fun save() {
            val data = arrayOfNulls<Any>(31)
            val menuItems = ArrayList<Long>()

            for (menuItem in items) {
                menuItems.add(menuItem)
            }

            data[25] = Helpers.mergeList(menuItems)

            for (menu in 0 until MainUIData.MENU_COUNT) {
                data[26 + menu] = Helpers.mergeList(orders[menu])
            }

            getPrefs().setProfileData(DATA_KEY, Helpers.mergeData(*data))
            resetData()
        }

        companion object {
            /**
             * The defaults then: the subscription group item last and off in each card menu
             */
            fun oldDefaults(): SavedMenus {
                val data = getData()
                val result = SavedMenus()

                for (menu in 0 until MainUIData.MENU_COUNT) {
                    val order = ArrayList(data.getMenuItemsOrdered(menu))

                    for (menuItem in order) {
                        if (data.isMenuItemEnabled(menu, menuItem)) {
                            result.items[menu] = result.items[menu] or menuItem
                        }
                    }

                    if (order.remove(MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP)) {
                        order.add(MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP)
                        result.items[menu] = result.items[menu] and MainUIData.MENU_ITEM_SUBSCRIPTION_GROUP.inv()
                    }

                    result.orders.add(order)
                }

                return result
            }
        }
    }
}
