package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.text.TextUtils
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.ContextMenuManager
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.ContextMenuProvider
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AppPrefs.ProfileChangeListener
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataChangeBase
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.PendingSave
import com.campsite1191.cove.smartyoutubetv2.common.utils.ClickbaitRemover
import java.util.Collections
import java.util.HashSet

class MainUIData private constructor(context: Context) : DataChangeBase(), ProfileChangeListener {
    private val context: Context = context
    private val prefs: AppPrefs = AppPrefs.instance(context)
    private var mIsCardMultilineTitleEnabled = false
    private var mIsCardMultilineSubtitleEnabled = false
    private var mIsCardTextAutoScrollEnabled = false
    private var cardTitleLinesNum = 0
    private var uiScale = 0f
    private var mVideoGridScale = 0f
    private val colorSchemes: MutableList<ColorScheme> = ArrayList()
    private var colorSchemeId = 0
    private var channelCategorySorting = 0
    private var addToPlaylistSorting = 0
    private var playlistsSorting = 0
    private var playlistsStyle = 0
    private var isUploadsOldLookEnabled = false
    private var mIsUploadsAutoLoadEnabled = false
    private var mCardTextScrollSpeed = 0f

    // The items of all the menus, from before each had its own (see restoreMenus)
    private var menuItems: Long = 0
    private var topButtons = 0
    private var mThumbQuality = 0
    private var menuItemsOrdered: MutableList<Long> = ArrayList()

    // By the menu (see MENU_VIDEOS...): the items on, and all of its items in their order
    private val menuItemsByMenu = LongArray(MENU_COUNT)
    private val menuItemsOrderedByMenu: MutableList<MutableList<Long>> = ArrayList()
    private var mIsChannelsFilterEnabled = false
    private var mIsChannelSearchBarEnabled = false
    private var isPinnedChannelRowsEnabled = false
    private var mCardPreviewType = 0
    private val pendingSave = PendingSave { persistStateInt() }
    private var isUnlocalizedTitlesEnabled = false
    private var uiTweaks: Long = 0
    private var isShortsDateEnabled = false

    init {
        prefs.addListener(this)
        initColorSchemes()
        restoreState()
    }

    val isCardMultilineTitleEnabled: Boolean get() = mIsCardMultilineTitleEnabled

    fun setCardMultilineTitleEnabled(enable: Boolean) {
        mIsCardMultilineTitleEnabled = enable
        persistState()
    }

    val isCardMultilineSubtitleEnabled: Boolean get() = mIsCardMultilineSubtitleEnabled

    fun setCardMultilineSubtitleEnabled(enable: Boolean) {
        mIsCardMultilineSubtitleEnabled = enable
        persistState()
    }

    val isCardTextAutoScrollEnabled: Boolean get() = mIsCardTextAutoScrollEnabled

    fun setCardTextAutoScrollEnabled(enable: Boolean) {
        mIsCardTextAutoScrollEnabled = enable
        persistState()
    }

    fun getCardTitleLinesNum(): Int = cardTitleLinesNum

    fun setCartTitleLinesNum(lines: Int) {
        cardTitleLinesNum = lines
        persistState()
    }

    val thumbQuality: Int get() = mThumbQuality

    fun setThumbQuality(quality: Int) {
        mThumbQuality = quality
        persistState()
    }

    val videoGridScale: Float
        get() {
            // Fixing the bug with chaotic cards positioning on Android 4.4 devices.
            return if (Build.VERSION.SDK_INT <= 19) 1.2f else mVideoGridScale
        }

    fun setVideoGridScale(scale: Float) {
        mVideoGridScale = scale

        persistState()
    }

    fun getUIScale(): Float = uiScale

    fun setUIScale(scale: Float) {
        uiScale = scale

        persistState()
    }

    fun getColorSchemes(): List<ColorScheme> = colorSchemes

    /**
     * The one picked.
     */
    val colorScheme: ColorScheme
        get() {
            for (scheme in colorSchemes) {
                if (scheme.id == colorSchemeId) {
                    return scheme
                }
            }

            return colorSchemes[0]
        }

    fun setColorScheme(scheme: ColorScheme) {
        colorSchemeId = scheme.id
        persistState()
    }

    fun getChannelCategorySorting(): Int = channelCategorySorting

    fun setChannelCategorySorting(type: Int) {
        channelCategorySorting = type
        persistState()
    }

    fun getAddToPlaylistSorting(): Int = addToPlaylistSorting

    fun setAddToPlaylistSorting(type: Int) {
        addToPlaylistSorting = type
        persistState()
    }

    fun getPlaylistsSorting(): Int = playlistsSorting

    fun setPlaylistsSorting(type: Int) {
        playlistsSorting = type
        persistState()
    }

    fun getPlaylistsStyle(): Int = playlistsStyle

    fun setPlaylistsStyle(type: Int) {
        playlistsStyle = type
        persistState()
    }

    fun isUploadsOldLookEnabled(): Boolean = isUploadsOldLookEnabled

    fun setUploadsOldLookEnabled(enable: Boolean) {
        isUploadsOldLookEnabled = enable
        persistState()
    }

    val isChannelsFilterEnabled: Boolean get() = mIsChannelsFilterEnabled

    fun setChannelsFilterEnabled(enable: Boolean) {
        mIsChannelsFilterEnabled = enable
        persistState()
    }

    fun isPinnedChannelRowsEnabled(): Boolean = isPinnedChannelRowsEnabled

    fun setPinnedChannelRowsEnabled(enable: Boolean) {
        isPinnedChannelRowsEnabled = enable
        persistState()
    }

    val isChannelSearchBarEnabled: Boolean get() = mIsChannelSearchBarEnabled

    fun setChannelSearchBarEnabled(enable: Boolean) {
        mIsChannelSearchBarEnabled = enable
        persistState()
    }

    val isUploadsAutoLoadEnabled: Boolean get() = mIsUploadsAutoLoadEnabled

    fun setUploadsAutoLoadEnabled(enable: Boolean) {
        mIsUploadsAutoLoadEnabled = enable
        persistState()
    }

    val cardTextScrollSpeed: Float get() = mCardTextScrollSpeed

    fun setCardTextScrollSpeed(factor: Float) {
        mCardTextScrollSpeed = factor

        setCardTextAutoScrollEnabled(true)

        persistState()
    }

    /**
     * In the menu (see MENU_VIDEOS...). One it doesn't have isn't.
     */
    fun isMenuItemEnabled(menu: Int, menuItems: Long): Boolean = (menuItemsByMenu[menu] and menuItems) == menuItems

    /**
     * In the menu, the ones it has
     */
    fun setMenuItemEnabled(menu: Int, menuItems: Long) {
        menuItemsByMenu[menu] = menuItemsByMenu[menu] or (menuItems and getMenuItems(menu))
        persistState()
    }

    fun setMenuItemDisabled(menu: Int, menuItems: Long) {
        menuItemsByMenu[menu] = menuItemsByMenu[menu] and menuItems.inv()
        persistState()
    }

    /**
     * In each menu that has them, e.g. for Child mode
     */
    fun setMenuItemsEnabled(menuItems: Long) {
        for (menu in 0 until MENU_COUNT) {
            menuItemsByMenu[menu] = menuItemsByMenu[menu] or (menuItems and getMenuItems(menu))
        }
        persistState()
    }

    /**
     * In each menu
     */
    fun setMenuItemsDisabled(menuItems: Long) {
        for (menu in 0 until MENU_COUNT) {
            menuItemsByMenu[menu] = menuItemsByMenu[menu] and menuItems.inv()
        }
        persistState()
    }

    /**
     * Every item of each menu, e.g. for Child mode. The ones past the int bits too (see MENU_ITEM_SUBSCRIPTION_GROUP).
     */
    fun setAllMenuItemsDisabled() {
        setMenuItemsDisabled(-1L) // ~0L
    }

    /**
     * The ones each menu has on by default (see getFreshMenuItems)
     */
    fun setDefaultMenuItemsEnabled() {
        for (menu in 0 until MENU_COUNT) {
            menuItemsByMenu[menu] = menuItemsByMenu[menu] or (getFreshMenuItems(menu) and getMenuItems(menu))
        }
        persistState()
    }

    /**
     * All the items of the menu, the ones off too
     */
    fun getMenuItemsOrdered(menu: Int): List<Long> = Collections.unmodifiableList(menuItemsOrderedByMenu[menu])

    fun getMenuItemIndex(menu: Int, menuItem: Long): Int = menuItemsOrderedByMenu[menu].indexOf(menuItem)

    /**
     * Items of the menu in a new order, e.g. the enabled ones. The others come after them, in their order.
     * Left as they are when one isn't an item of the menu or one is there twice.
     */
    fun setMenuItemsOrder(menu: Int, menuItems: List<Long>?) {
        val menuItemsOrdered = menuItemsOrderedByMenu[menu]

        if (menuItems == null || !menuItemsOrdered.containsAll(menuItems) || HashSet(menuItems).size != menuItems.size) {
            return
        }

        val result = ArrayList(menuItems)

        for (menuItem in menuItemsOrdered) {
            if (!result.contains(menuItem)) {
                result.add(menuItem)
            }
        }

        if (result == menuItemsOrdered) {
            return
        }

        menuItemsOrdered.clear()
        menuItemsOrdered.addAll(result)

        persistState()
    }

    /**
     * All the items of the menu, at once
     */
    private fun getMenuItems(menu: Int): Long {
        var result = 0L

        for (menuItem in menuItemsOrderedByMenu[menu]) {
            result = result or menuItem
        }

        return result
    }

    fun isTopButtonEnabled(button: Int): Boolean = (topButtons and button) == button

    fun setTopButtonEnabled(button: Int) {
        topButtons = topButtons or button
        persistState()
    }

    fun setTopButtonDisabled(button: Int) {
        topButtons = topButtons and button.inv()
        persistState()
    }

    val cardPreviewType: Int get() = mCardPreviewType

    fun setCardPreviewType(type: Int) {
        mCardPreviewType = type
        persistState()
    }

    fun isUnlocalizedTitlesEnabled(): Boolean = isUnlocalizedTitlesEnabled

    fun setUnlocalizedTitlesEnabled(enabled: Boolean) {
        isUnlocalizedTitlesEnabled = enabled
        persistState()
    }

    /**
     * The cards of shorts show the date, looked up since they come without it (see ShortsDateManager)
     */
    fun isShortsDateEnabled(): Boolean = isShortsDateEnabled

    fun setShortsDateEnabled(enabled: Boolean) {
        isShortsDateEnabled = enabled
        persistState()
    }

    fun isUiTweakEnabled(uiTweaks: Long): Boolean = (this.uiTweaks and uiTweaks) == uiTweaks

    fun setUiTweakEnabled(uiTweaks: Long) {
        this.uiTweaks = this.uiTweaks or uiTweaks
        persistState()
    }

    fun setUiTweakDisabled(uiTweaks: Long) {
        this.uiTweaks = this.uiTweaks and uiTweaks.inv()
        persistState()
    }

    // Listed in display order. The id is what gets persisted, so never change or reuse one.
    private fun initColorSchemes() {
        colorSchemes.add(
            ColorScheme(
                8,
                R.string.color_scheme_electric_blue,
                "App.Theme.ElectricBlue.Player",
                "App.Theme.ElectricBlue.Browse",
                "App.Theme.ElectricBlue.Preferences",
                context
            )
        )
        colorSchemes.add(
            ColorScheme(
                2,
                R.string.color_scheme_red,
                "App.Theme.Red.Player",
                "App.Theme.Red.Browse",
                "App.Theme.Red.Preferences",
                context
            )
        )
        colorSchemes.add(
            ColorScheme(
                1,
                R.string.color_scheme_dark_grey,
                "App.Theme.DarkGrey.Player",
                "App.Theme.DarkGrey.Browse",
                "App.Theme.DarkGrey.Preferences",
                context
            )
        )
        colorSchemes.add(
            ColorScheme(
                0,
                R.string.color_scheme_teal,
                null,
                null,
                null,
                context
            )
        )
        colorSchemes.add(
            ColorScheme(
                6,
                R.string.color_scheme_dark_blue,
                "App.Theme.Leanback.Blue.Player",
                "App.Theme.Leanback.Blue.Browse",
                "App.Theme.Leanback.Blue.Preferences",
                context
            )
        )
        colorSchemes.add(
            ColorScheme(
                5,
                R.string.color_scheme_dark_grey_monochrome,
                "App.Theme.DarkGrey2.OLED.Player",
                "App.Theme.DarkGrey2.OLED.Browse",
                "App.Theme.DarkGrey.Preferences",
                context
            )
        )
        colorSchemes.add(
            ColorScheme(
                3,
                R.string.color_scheme_dark_grey_oled,
                "App.Theme.DarkGrey.OLED.Player",
                "App.Theme.DarkGrey.OLED.Browse",
                "App.Theme.DarkGrey.Preferences",
                context
            )
        )
        colorSchemes.add(
            ColorScheme(
                4,
                R.string.color_scheme_teal_oled,
                "App.Theme.Leanback.OLED.Player",
                "App.Theme.Leanback.OLED.Browse",
                null,
                context
            )
        )
        colorSchemes.add(
            ColorScheme(
                7,
                R.string.color_scheme_dark_blue_oled,
                "App.Theme.Leanback.Blue.OLED.Player",
                "App.Theme.Leanback.Blue.OLED.Browse",
                "App.Theme.Leanback.Blue.Preferences",
                context
            )
        )

        // The gradients of the modern and hybrid skins, Dark Grey in the classic one (see GradientThemes)
        for (theme in GradientThemes.getAll()) {
            colorSchemes.add(
                ColorScheme(
                    theme.id,
                    theme.nameResId,
                    "App.Theme.DarkGrey.Player",
                    "App.Theme.DarkGrey.Browse",
                    "App.Theme.DarkGrey.Preferences",
                    context
                )
            )
        }
    }

    private fun restoreState() {
        val data = prefs.getProfileData(MAIN_UI_DATA)

        val split = Helpers.splitData(data)

        //isCardAnimatedPreviewsEnabled = Helpers.parseBoolean(split, 0, true);
        mVideoGridScale = Helpers.parseFloat(split, 1, 1.0f) // 4 cards in a row
        uiScale = Helpers.parseFloat(split, 2, 1.0f)
        // 3: below, its default is the skin's
        mIsCardMultilineTitleEnabled = Helpers.parseBoolean(split, 4, true)
        channelCategorySorting = Helpers.parseInt(split, 5, CHANNEL_SORTING_NEW_CONTENT)
        playlistsStyle = Helpers.parseInt(split, 6, PLAYLISTS_STYLE_ROWS)
        cardTitleLinesNum = Helpers.parseInt(split, 7, 1)
        mIsCardTextAutoScrollEnabled = Helpers.parseBoolean(split, 8, true)
        isUploadsOldLookEnabled = Helpers.parseBoolean(split, 9, false)
        mIsUploadsAutoLoadEnabled = Helpers.parseBoolean(split, 10, true)
        mCardTextScrollSpeed = Helpers.parseFloat(split, 11, 2f)
        menuItems = Helpers.parseLong(split, 12, MENU_ITEM_DEFAULT)
        topButtons = Helpers.parseInt(split, 13, TOP_BUTTON_DEFAULT)
        // The language top button is gone (see FR-008): a profile that had only it shows the default button
        if (topButtons == TOP_BUTTON_LANGUAGE_REMOVED) {
            topButtons = TOP_BUTTON_DEFAULT
        }
        // 14
        mThumbQuality = Helpers.parseInt(split, 15, ClickbaitRemover.THUMB_QUALITY_DEFAULT)
        mIsCardMultilineSubtitleEnabled = Helpers.parseBoolean(split, 16, true)
        menuItemsOrdered = Helpers.parseLongList(split, 17)
        mIsChannelsFilterEnabled = Helpers.parseBoolean(split, 18, true)
        mIsChannelSearchBarEnabled = Helpers.parseBoolean(split, 19, true)
        isPinnedChannelRowsEnabled = Helpers.parseBoolean(split, 20, true)
        mCardPreviewType = Helpers.parseInt(split, 21, CARD_PREVIEW_MUTED)
        isUnlocalizedTitlesEnabled = Helpers.parseBoolean(split, 22, false)
        uiTweaks = Helpers.parseLong(split, 23, UI_TWEAK_DEFAULT)
        isShortsDateEnabled = Helpers.parseBoolean(split, 24, true)
        // 25 - 31: restoreMenus
        val isNewUser = TextUtils.isEmpty(data) && prefs.isNewProfile()
        // 32: the skin, when there were several: modern is the only one now
        colorSchemeId = Helpers.parseInt(split, 3, if (isNewUser) COLOR_SCHEME_DARK_GREY_OLED else getDefaultColorSchemeId())
        // 33: restoreMenus
        addToPlaylistSorting = Helpers.parseInt(split, 34, if (isNewUser) ADD_TO_PLAYLIST_SORTING_LAST_EDITED else ADD_TO_PLAYLIST_SORTING_NAME)
        playlistsSorting = Helpers.parseInt(split, 35, if (isNewUser) PLAYLISTS_SORTING_LAST_EDITED else PLAYLISTS_SORTING_NAME)
        // 36: the user-created custom theme, when there was one (removed, see FR-008)

        var idx = -1
        for (menuItem in MENU_ITEM_DEFAULT_ORDER) {
            idx++
            if (!menuItemsOrdered.contains(menuItem)) {
                if (idx < menuItemsOrdered.size) {
                    menuItemsOrdered.add(idx, menuItem)
                } else {
                    menuItemsOrdered.add(menuItem)
                }

                val isEnabled = (MENU_ITEM_DEFAULT and menuItem) == menuItem
                if (isEnabled) {
                    menuItems = menuItems or menuItem
                }
            }
        }

        for (provider in ContextMenuManager(context).getProviders()) {
            if (!menuItemsOrdered.contains(provider.id)) {
                menuItemsOrdered.add(provider.id)
            }
        }

        updateDefaultValues()

        restoreMenus(split)

        // A fresh install: each menu has the items picked for it as its defaults (see getFreshMenuItems)
        if (TextUtils.isEmpty(data)) {
            for (menu in 0 until MENU_COUNT) {
                menuItemsByMenu[menu] = getFreshMenuItems(menu) and getMenuItems(menu)
            }
        }

        if (isNewUser) {
            pendingSave.post()
        }
    }

    /**
     * Of an account that never saved a color scheme: Electric Blue Gradient
     */
    private fun getDefaultColorSchemeId(): Int = COLOR_SCHEME_ELECTRIC_BLUE_GRADIENT

    /**
     * The items of each menu and their order. Saved before each menu had its own: the ones of all of them, as far as the menu
     * has them, in their order. The sidebar one had a fixed order: it keeps it. Not interested is new to Subscriptions: it's off there.
     * The subscription group one was last and off: it's put above the sidebar one and on, once, where it's still like that.
     * Hide was only in Subscriptions: it's new to the other card menus, so it's on there as by default.
     * Add to Playlists/Delete playlist was down by Add/Remove from the home screen: it's put right below its default neighbour,
     * once, where it's still below it.
     */
    private fun restoreMenus(split: Array<String>?) {
        val savedMenuItems = Helpers.parseLongList(split, 25)
        val isSubscriptionGroupPlaced = Helpers.parseBoolean(split, 31, false)
        val isSaveRemovePlaylistPlaced = Helpers.parseBoolean(split, 33, false)
        val providers = ContextMenuManager(context).getProviders()

        menuItemsOrderedByMenu.clear()

        for (menu in 0 until MENU_COUNT) {
            val defaultOrder = getDefaultMenuItemsOrder(menu)
            val order: MutableList<Long>

            if (menu < savedMenuItems.size) {
                order = Helpers.parseLongList(split, 26 + menu)
                menuItemsByMenu[menu] = savedMenuItems[menu]
            } else {
                order = ArrayList(if (menu == MENU_SIDEBAR) defaultOrder else menuItemsOrdered)
                menuItemsByMenu[menu] =
                    if (menu == MENU_SUBSCRIPTIONS) this.menuItems and MENU_ITEM_NOT_INTERESTED.inv() else this.menuItems
            }

            val items = ArrayList(defaultOrder)

            for (provider in providers) {
                if (provider.getMenuType() == getProviderMenuType(menu) && !items.contains(provider.id)) {
                    items.add(provider.id)
                }
            }

            order.retainAll(items)

            val isSubscriptionGroupMoved = !isSubscriptionGroupPlaced && order.isNotEmpty()
                && order[order.size - 1] == MENU_ITEM_SUBSCRIPTION_GROUP
                && (menuItemsByMenu[menu] and MENU_ITEM_SUBSCRIPTION_GROUP) == 0L

            // The ones new to the menu
            var idx = -1
            for (menuItem in defaultOrder) {
                idx++
                if (!order.contains(menuItem)) {
                    if (idx < order.size) {
                        order.add(idx, menuItem)
                    } else {
                        order.add(menuItem)
                    }

                    menuItemsByMenu[menu] = menuItemsByMenu[menu] or (getDefaultMenuItems(menu) and menuItem)
                }
            }

            for (menuItem in items) {
                if (!order.contains(menuItem)) {
                    order.add(menuItem)
                }
            }

            if (isSubscriptionGroupMoved) {
                order.remove(MENU_ITEM_SUBSCRIPTION_GROUP)
                order.add(order.indexOf(MENU_ITEM_PIN_TO_SIDEBAR), MENU_ITEM_SUBSCRIPTION_GROUP)
                menuItemsByMenu[menu] = menuItemsByMenu[menu] or MENU_ITEM_SUBSCRIPTION_GROUP
            }

            if (!isSaveRemovePlaylistPlaced) {
                placeAfterDefaultNeighbour(order, defaultOrder, MENU_ITEM_SAVE_REMOVE_PLAYLIST)
            }

            menuItemsOrderedByMenu.add(order)
            menuItemsByMenu[menu] = menuItemsByMenu[menu] and getMenuItems(menu)
        }
    }

    /**
     * Right below the item above it in the default order, where it's below that one
     */
    private fun placeAfterDefaultNeighbour(order: MutableList<Long>, defaultOrder: List<Long>, menuItem: Long) {
        val defaultIdx = defaultOrder.indexOf(menuItem)

        if (defaultIdx < 1) {
            return
        }

        val neighbourIdx = order.indexOf(defaultOrder[defaultIdx - 1])

        if (neighbourIdx == -1 || order.indexOf(menuItem) <= neighbourIdx) {
            return
        }

        order.remove(menuItem)
        order.add(neighbourIdx + 1, menuItem)
    }

    fun persistNow() {
        pendingSave.post()
    }

    private fun persistState() {
        onDataChange()
        // Saved right away: a save still pending when the account changes is dropped (see onProfileChanged),
        // so e.g. a color scheme picked just before switching the account was lost
        pendingSave.post()
    }

    private fun persistStateInt() {
        val menuItems = ArrayList<Long>()

        for (items in menuItemsByMenu) {
            menuItems.add(items)
        }

        prefs.setProfileData(
            MAIN_UI_DATA, Helpers.mergeData(
                null,
                mVideoGridScale, uiScale, colorSchemeId, mIsCardMultilineTitleEnabled,
                channelCategorySorting, playlistsStyle, cardTitleLinesNum, mIsCardTextAutoScrollEnabled,
                isUploadsOldLookEnabled, mIsUploadsAutoLoadEnabled, mCardTextScrollSpeed, this.menuItems, topButtons,
                null, mThumbQuality, mIsCardMultilineSubtitleEnabled, Helpers.mergeList(menuItemsOrdered),
                mIsChannelsFilterEnabled, mIsChannelSearchBarEnabled, isPinnedChannelRowsEnabled, mCardPreviewType,
                isUnlocalizedTitlesEnabled, uiTweaks, isShortsDateEnabled, Helpers.mergeList(menuItems),
                Helpers.mergeList(menuItemsOrderedByMenu[MENU_VIDEOS]),
                Helpers.mergeList(menuItemsOrderedByMenu[MENU_SUBSCRIPTIONS]),
                Helpers.mergeList(menuItemsOrderedByMenu[MENU_HISTORY]),
                Helpers.mergeList(menuItemsOrderedByMenu[MENU_PLAYLISTS]),
                Helpers.mergeList(menuItemsOrderedByMenu[MENU_SIDEBAR]),
                true, // the subscription group item placed (see restoreMenus)
                null, // the skin, when there were several
                true, // the Add to Playlists/Delete playlist item placed (see restoreMenus)
                addToPlaylistSorting, playlistsSorting,
                null
            )
        )
    }

    class ColorScheme(
        @JvmField val id: Int,
        @JvmField val nameResId: Int,
        playerTheme: String?,
        browseTheme: String?,
        settingsTheme: String?,
        context: Context
    ) {
        @JvmField
        val playerThemeResId: Int = Helpers.getResourceId(playerTheme, "style", context)

        @JvmField
        val browseThemeResId: Int = Helpers.getResourceId(browseTheme, "style", context)

        @JvmField
        val settingsThemeResId: Int = Helpers.getResourceId(settingsTheme, "style", context)

        /**
         * A gradient behind the screens of the modern and hybrid skins (see GradientThemes)
         */
        fun isGradient(): Boolean = GradientThemes.find(id) != null
    }

    private fun updateDefaultValues() {
        // Enable only certain items (not all, like it was)
        if (menuItems ushr 30 == 1L) { // check leftmost bit (old format)
            val bits = 32 - 27
            menuItems = menuItems shl bits ushr bits // remove auto enabled bits
        }

        if (channelCategorySorting == CHANNEL_SORTING_NAME2) {
            channelCategorySorting = CHANNEL_SORTING_NAME
        }

        if (channelCategorySorting == CHANNEL_SORTING_DEFAULT) {
            channelCategorySorting = CHANNEL_SORTING_LAST_VIEWED
        }
    }

    override fun onProfileChanged() {
        // Already the new account: a pending save would put the old account's values there
        pendingSave.cancel()
        restoreState()
        onDataChange()
    }

    override fun persistPendingData() {
        pendingSave.flush()
    }

    override fun onProfileDataSynced(keys: Set<String>) {
        if (keys.contains(MAIN_UI_DATA)) {
            onProfileChanged()
        }
    }

    companion object {
        const val MAIN_UI_DATA = "main_ui_data2"
        const val CARD_PREVIEW_DISABLED = 0
        const val CARD_PREVIEW_MUTED = 1
        const val CARD_PREVIEW_FULL = 2
        const val CHANNEL_SORTING_NEW_CONTENT = 0
        const val CHANNEL_SORTING_NAME = 1
        const val CHANNEL_SORTING_DEFAULT = 2
        const val CHANNEL_SORTING_LAST_VIEWED = 3
        const val CHANNEL_SORTING_NAME2 = 4

        /**
         * The playlists of Add/Remove from playlist by title, so that they don't move around
         */
        const val ADD_TO_PLAYLIST_SORTING_NAME = 0

        /**
         * The playlists of Add/Remove from playlist as YouTube gives them, the latest edited first
         */
        const val ADD_TO_PLAYLIST_SORTING_LAST_EDITED = 1

        /**
         * The Playlists section by title, so that they don't move around
         */
        const val PLAYLISTS_SORTING_NAME = 0

        /**
         * The Playlists section as YouTube gives it, the latest edited first
         */
        const val PLAYLISTS_SORTING_LAST_EDITED = 1
        const val PLAYLISTS_STYLE_GRID = 0
        const val PLAYLISTS_STYLE_ROWS = 1
        const val MENU_ITEM_RECENT_PLAYLIST = 1L
        const val MENU_ITEM_ADD_TO_QUEUE = 1L shl 1
        const val MENU_ITEM_PIN_TO_SIDEBAR = 1L shl 2
        const val MENU_ITEM_SELECT_ACCOUNT = 1L shl 4
        const val MENU_ITEM_NOT_INTERESTED = 1L shl 5
        const val MENU_ITEM_REMOVE_FROM_HISTORY = 1L shl 6
        const val MENU_ITEM_MOVE_SECTION_UP = 1L shl 7
        const val MENU_ITEM_MOVE_SECTION_DOWN = 1L shl 8
        const val MENU_ITEM_OPEN_DESCRIPTION = 1L shl 9
        const val MENU_ITEM_RENAME_SECTION = 1L shl 10
        const val MENU_ITEM_PLAY_VIDEO = 1L shl 11
        const val MENU_ITEM_SAVE_REMOVE_PLAYLIST = 1L shl 12
        const val MENU_ITEM_ADD_TO_PLAYLIST = 1L shl 13
        const val MENU_ITEM_SUBSCRIBE = 1L shl 14
        const val MENU_ITEM_CREATE_PLAYLIST = 1L shl 15
        const val MENU_ITEM_ADD_TO_NEW_PLAYLIST = 1L shl 17
        const val MENU_ITEM_SHOW_QUEUE = 1L shl 19
        const val MENU_ITEM_PLAYLIST_ORDER = 1L shl 20
        const val MENU_ITEM_TOGGLE_HISTORY = 1L shl 21
        const val MENU_ITEM_CLEAR_HISTORY = 1L shl 22
        const val MENU_ITEM_OPEN_CHANNEL = 1L shl 24

        // Hide (local), the app's own (see HiddenVideosData). Was the Hide of Subscriptions and Notifications only: saved by its bit, as it was.
        const val MENU_ITEM_HIDE = 1L shl 25
        const val MENU_ITEM_PLAY_VIDEO_INCOGNITO = 1L shl 26
        const val MENU_ITEM_MARK_AS_WATCHED = 1L shl 27
        const val MENU_ITEM_OPEN_PLAYLIST = 1L shl 29
        const val MENU_ITEM_OPEN_COMMENTS = 1L shl 31
        const val MENU_ITEM_PLAY_NEXT = 1L shl 33
        const val MENU_ITEM_RENAME_PLAYLIST = 1L shl 34
        const val MENU_ITEM_NOT_RECOMMEND_CHANNEL = 1L shl 35
        const val MENU_ITEM_PLAY_FROM_START = 1L shl 36
        const val MENU_ITEM_BLOCK_CHANNEL = 1L shl 37
        const val MENU_ITEM_ADD_TO_WATCH_LATER = 1L shl 38
        const val MENU_ITEM_HIDE_KEYWORDS = 1L shl 39
        const val MENU_ITEM_COPY_PLAYLIST_TO_YOUTUBE = 1L shl 40
        const val MENU_ITEM_CREATE_LOCAL_PLAYLIST = 1L shl 41
        const val MENU_ITEM_REPORT_AI_CHANNEL = 1L shl 43
        const val MENU_ITEM_ADD_TO_HOME_ROWS = 1L shl 44
        const val MENU_ITEM_LIKE = 1L shl 45
        const val MENU_ITEM_EXCLUDE_CHANNEL_FROM_HIDING = 1L shl 46

        // Refresh section, of a card. The one of a section of the sidebar is always there (see SectionMenuPresenter).
        const val MENU_ITEM_REFRESH_SECTION = 1L shl 47

        // Play as regular video, of a Short's card (see VideoMenuPresenter.appendPlayAsRegularVideoButton). Not on by default.
        const val MENU_ITEM_PLAY_AS_REGULAR_VIDEO = 1L shl 48
        const val MENU_ITEM_MERGE_PLAYLIST = 1L shl 49

        // The id of ChannelGroupMenuProvider (see ContextMenuManager), not an item of its own
        const val MENU_ITEM_SUBSCRIPTION_GROUP = 1L shl 50

        // Search in playlist, of a card of a playlist (see VideoMenuPresenter.appendSearchPlaylistButton). From the top down: the bits from
        // 1L << 50 up are the ids of the menu providers (see ContextMenuProvider), the bits below it all taken.
        const val MENU_ITEM_SEARCH_PLAYLIST = 1L shl 62

        // Search history, of a card of the History section (see VideoMenuPresenter.appendSearchHistoryButton). The next bit down from
        // Search in playlist's.
        const val MENU_ITEM_SEARCH_HISTORY = 1L shl 61

        // Search subscriptions, of a card of the Subscriptions section (see VideoMenuPresenter.appendSearchSubscriptionsButton). The next
        // bit down from Search history's.
        const val MENU_ITEM_SEARCH_SUBSCRIPTIONS = 1L shl 60

        // Search My videos, of a card of the My videos section (see VideoMenuPresenter.appendSearchMyVideosButton). The next bit down from
        // Search subscriptions'.
        const val MENU_ITEM_SEARCH_MY_VIDEOS = 1L shl 59
        const val TOP_BUTTON_BROWSE_ACCOUNTS = 1
        const val TOP_BUTTON_SEARCH = 1 shl 2
        const val TOP_BUTTON_DEFAULT = TOP_BUTTON_SEARCH

        /**
         * The language top button, removed (see FR-008): read from old profiles only, to migrate them
         */
        private const val TOP_BUTTON_LANGUAGE_REMOVED = 1 shl 1
        const val UI_TWEAK_ROUNDED_CORNERS = 1L
        const val MENU_ITEM_DEFAULT = (MENU_ITEM_PIN_TO_SIDEBAR or MENU_ITEM_NOT_INTERESTED or MENU_ITEM_NOT_RECOMMEND_CHANNEL
            or MENU_ITEM_REMOVE_FROM_HISTORY or MENU_ITEM_BLOCK_CHANNEL or MENU_ITEM_MOVE_SECTION_UP or MENU_ITEM_MOVE_SECTION_DOWN
            or MENU_ITEM_RENAME_SECTION or MENU_ITEM_SAVE_REMOVE_PLAYLIST or MENU_ITEM_ADD_TO_PLAYLIST or MENU_ITEM_CREATE_PLAYLIST
            or MENU_ITEM_RENAME_PLAYLIST or MENU_ITEM_ADD_TO_NEW_PLAYLIST or MENU_ITEM_PLAYLIST_ORDER
            or MENU_ITEM_OPEN_CHANNEL or MENU_ITEM_HIDE or MENU_ITEM_PLAY_NEXT or MENU_ITEM_OPEN_PLAYLIST
            or MENU_ITEM_SUBSCRIBE or MENU_ITEM_CLEAR_HISTORY or MENU_ITEM_HIDE_KEYWORDS or MENU_ITEM_COPY_PLAYLIST_TO_YOUTUBE
            or MENU_ITEM_CREATE_LOCAL_PLAYLIST or MENU_ITEM_REPORT_AI_CHANNEL or MENU_ITEM_ADD_TO_HOME_ROWS
            or MENU_ITEM_MARK_AS_WATCHED or MENU_ITEM_EXCLUDE_CHANNEL_FROM_HIDING or MENU_ITEM_SUBSCRIPTION_GROUP
            or MENU_ITEM_REFRESH_SECTION or MENU_ITEM_MERGE_PLAYLIST or MENU_ITEM_SEARCH_PLAYLIST or MENU_ITEM_SEARCH_HISTORY
            or MENU_ITEM_SEARCH_SUBSCRIPTIONS or MENU_ITEM_SEARCH_MY_VIDEOS)

        /**
         * The items on in each menu of a fresh install, the rest off until turned on in the settings (see getFreshMenuItems). Of the
         * app's own they are the ones used most: Like, Share and Mark as watched are off.
         */
        private const val MENU_VIDEOS_DEFAULT = (MENU_ITEM_REFRESH_SECTION or MENU_ITEM_ADD_TO_WATCH_LATER or MENU_ITEM_BLOCK_CHANNEL
            or MENU_ITEM_PLAY_FROM_START or MENU_ITEM_NOT_RECOMMEND_CHANNEL or MENU_ITEM_OPEN_PLAYLIST or MENU_ITEM_PLAY_VIDEO_INCOGNITO
            or MENU_ITEM_HIDE or MENU_ITEM_OPEN_CHANNEL or MENU_ITEM_NOT_INTERESTED)
        private const val MENU_SUBSCRIPTIONS_DEFAULT = (MENU_ITEM_REFRESH_SECTION or MENU_ITEM_SEARCH_PLAYLIST
            or MENU_ITEM_OPEN_PLAYLIST or MENU_ITEM_OPEN_CHANNEL or MENU_ITEM_SUBSCRIBE or MENU_ITEM_PIN_TO_SIDEBAR)
        private const val MENU_HISTORY_DEFAULT = (MENU_ITEM_REFRESH_SECTION or MENU_ITEM_SEARCH_PLAYLIST or MENU_ITEM_SEARCH_HISTORY
            or MENU_ITEM_OPEN_PLAYLIST or MENU_ITEM_HIDE or MENU_ITEM_OPEN_CHANNEL
            or MENU_ITEM_CLEAR_HISTORY or MENU_ITEM_SUBSCRIBE or MENU_ITEM_REMOVE_FROM_HISTORY)
        private const val MENU_PLAYLISTS_DEFAULT = (MENU_ITEM_REFRESH_SECTION or MENU_ITEM_SEARCH_PLAYLIST or MENU_ITEM_PLAY_FROM_START
            or MENU_ITEM_OPEN_PLAYLIST or MENU_ITEM_PLAY_VIDEO_INCOGNITO or MENU_ITEM_OPEN_CHANNEL or MENU_ITEM_PLAYLIST_ORDER
            or MENU_ITEM_SUBSCRIBE or MENU_ITEM_PLAY_VIDEO)
        private const val MENU_SIDEBAR_DEFAULT = (MENU_ITEM_ADD_TO_HOME_ROWS
            or MENU_ITEM_MOVE_SECTION_DOWN or MENU_ITEM_MOVE_SECTION_UP or MENU_ITEM_PIN_TO_SIDEBAR)

        // Refresh section is the second item of each card menu (see CARD_MENU_ITEMS): Return to background video isn't one of theirs
        private val MENU_ITEM_DEFAULT_ORDER = arrayOf(
            MENU_ITEM_PLAY_VIDEO, MENU_ITEM_REFRESH_SECTION, MENU_ITEM_PLAY_VIDEO_INCOGNITO, MENU_ITEM_PLAY_FROM_START,
            MENU_ITEM_PLAY_AS_REGULAR_VIDEO, MENU_ITEM_REMOVE_FROM_HISTORY,
            MENU_ITEM_RECENT_PLAYLIST, MENU_ITEM_ADD_TO_WATCH_LATER, MENU_ITEM_LIKE, MENU_ITEM_ADD_TO_PLAYLIST, MENU_ITEM_CREATE_PLAYLIST,
            MENU_ITEM_CREATE_LOCAL_PLAYLIST, MENU_ITEM_RENAME_PLAYLIST, MENU_ITEM_SAVE_REMOVE_PLAYLIST, MENU_ITEM_COPY_PLAYLIST_TO_YOUTUBE, MENU_ITEM_MERGE_PLAYLIST, MENU_ITEM_ADD_TO_NEW_PLAYLIST, MENU_ITEM_NOT_INTERESTED, MENU_ITEM_NOT_RECOMMEND_CHANNEL, MENU_ITEM_BLOCK_CHANNEL, MENU_ITEM_REPORT_AI_CHANNEL, MENU_ITEM_HIDE_KEYWORDS,
            MENU_ITEM_EXCLUDE_CHANNEL_FROM_HIDING, MENU_ITEM_HIDE, MENU_ITEM_MARK_AS_WATCHED, MENU_ITEM_PLAYLIST_ORDER, MENU_ITEM_PLAY_NEXT, MENU_ITEM_ADD_TO_QUEUE,
            MENU_ITEM_SHOW_QUEUE, MENU_ITEM_OPEN_CHANNEL, MENU_ITEM_OPEN_PLAYLIST, MENU_ITEM_SEARCH_PLAYLIST, MENU_ITEM_SEARCH_HISTORY,
            MENU_ITEM_SEARCH_SUBSCRIPTIONS, MENU_ITEM_SEARCH_MY_VIDEOS, MENU_ITEM_SUBSCRIBE,
            MENU_ITEM_SUBSCRIPTION_GROUP, MENU_ITEM_PIN_TO_SIDEBAR, MENU_ITEM_ADD_TO_HOME_ROWS, MENU_ITEM_OPEN_DESCRIPTION, MENU_ITEM_OPEN_COMMENTS,
            MENU_ITEM_SELECT_ACCOUNT, MENU_ITEM_TOGGLE_HISTORY, MENU_ITEM_CLEAR_HISTORY,
            MENU_ITEM_MOVE_SECTION_UP, MENU_ITEM_MOVE_SECTION_DOWN, MENU_ITEM_RENAME_SECTION
        )

        // The context menus, each with its own items and their order. The one of a card is by where it is (see VideoMenuPresenter.getCardMenu).
        const val MENU_VIDEOS = 0 // the cards of the other places: Home, Search, the channels, the player...
        const val MENU_SUBSCRIPTIONS = 1 // Subscriptions, the subscription groups (sections or rows of Home) and Notifications
        const val MENU_HISTORY = 2
        const val MENU_PLAYLISTS = 3
        const val MENU_SIDEBAR = 4 // a section of the sidebar
        const val MENU_COUNT = 5

        // The items of the menu of any card. Not Return to background video: it's always there.
        private const val CARD_MENU_ITEMS = (MENU_ITEM_PLAY_VIDEO or MENU_ITEM_REFRESH_SECTION or MENU_ITEM_PLAY_VIDEO_INCOGNITO or MENU_ITEM_PLAY_FROM_START
            or MENU_ITEM_PLAY_AS_REGULAR_VIDEO or MENU_ITEM_RECENT_PLAYLIST or MENU_ITEM_ADD_TO_WATCH_LATER or MENU_ITEM_LIKE or MENU_ITEM_ADD_TO_PLAYLIST
            or MENU_ITEM_ADD_TO_NEW_PLAYLIST or MENU_ITEM_BLOCK_CHANNEL or MENU_ITEM_REPORT_AI_CHANNEL or MENU_ITEM_HIDE_KEYWORDS
            or MENU_ITEM_EXCLUDE_CHANNEL_FROM_HIDING or MENU_ITEM_HIDE or MENU_ITEM_MARK_AS_WATCHED or MENU_ITEM_PLAY_NEXT or MENU_ITEM_ADD_TO_QUEUE
            or MENU_ITEM_SHOW_QUEUE or MENU_ITEM_OPEN_CHANNEL or MENU_ITEM_OPEN_PLAYLIST or MENU_ITEM_SEARCH_PLAYLIST or MENU_ITEM_SUBSCRIBE
            or MENU_ITEM_SUBSCRIPTION_GROUP
            or MENU_ITEM_PIN_TO_SIDEBAR or MENU_ITEM_ADD_TO_HOME_ROWS or MENU_ITEM_SAVE_REMOVE_PLAYLIST or MENU_ITEM_OPEN_DESCRIPTION
            or MENU_ITEM_OPEN_COMMENTS
            or MENU_ITEM_SELECT_ACCOUNT or MENU_ITEM_TOGGLE_HISTORY)

        // In the order the menu of a section had before it followed one
        private val SIDEBAR_MENU_DEFAULT_ORDER = arrayOf(
            MENU_ITEM_PIN_TO_SIDEBAR, MENU_ITEM_ADD_TO_HOME_ROWS, MENU_ITEM_SELECT_ACCOUNT,
            MENU_ITEM_MOVE_SECTION_UP, MENU_ITEM_MOVE_SECTION_DOWN, MENU_ITEM_RENAME_SECTION, MENU_ITEM_CREATE_PLAYLIST,
            MENU_ITEM_CREATE_LOCAL_PLAYLIST, MENU_ITEM_TOGGLE_HISTORY, MENU_ITEM_CLEAR_HISTORY
        )
        const val UI_TWEAK_DEFAULT = UI_TWEAK_ROUNDED_CORNERS

        /**
         * The default color scheme for existing profiles without a saved one
         */
        const val COLOR_SCHEME_ELECTRIC_BLUE = 8

        /**
         * The default color scheme of new profiles
         */
        const val COLOR_SCHEME_DARK_GREY_OLED = 3

        /**
         * Electric Blue's colors as a gradient (GradientThemes)
         */
        const val COLOR_SCHEME_ELECTRIC_BLUE_GRADIENT = 46

        @SuppressLint("StaticFieldLeak")
        private var instance: MainUIData? = null

        @JvmStatic
        fun instance(context: Context?): MainUIData =
            instance ?: MainUIData(checkNotNull(context).applicationContext).also { instance = it }

        /**
         * The items the menu can have, the ones of the providers aside (see ContextMenuManager)
         */
        private fun getDefaultMenuItemsOrder(menu: Int): List<Long> {
            if (menu == MENU_SIDEBAR) {
                return SIDEBAR_MENU_DEFAULT_ORDER.toList()
            }

            var menuItems = CARD_MENU_ITEMS

            when (menu) {
                MENU_SUBSCRIPTIONS -> menuItems = menuItems or MENU_ITEM_NOT_INTERESTED or MENU_ITEM_SEARCH_SUBSCRIPTIONS
                MENU_HISTORY -> menuItems =
                    menuItems or MENU_ITEM_REMOVE_FROM_HISTORY or MENU_ITEM_CLEAR_HISTORY or MENU_ITEM_SEARCH_HISTORY

                MENU_PLAYLISTS -> {
                    menuItems = (menuItems or MENU_ITEM_CREATE_PLAYLIST or MENU_ITEM_CREATE_LOCAL_PLAYLIST or MENU_ITEM_RENAME_PLAYLIST
                        or MENU_ITEM_COPY_PLAYLIST_TO_YOUTUBE or MENU_ITEM_MERGE_PLAYLIST or MENU_ITEM_PLAYLIST_ORDER)
                    // The playlists keep the hidden videos: nothing is hidden there (see HiddenVideosData.isSupportedSection)
                    menuItems = menuItems and MENU_ITEM_HIDE.inv()
                }

                else ->
                    // Search My videos: My videos' cards have this menu
                    menuItems = menuItems or MENU_ITEM_NOT_INTERESTED or MENU_ITEM_NOT_RECOMMEND_CHANNEL or MENU_ITEM_SEARCH_MY_VIDEOS
            }

            val result = ArrayList<Long>()

            for (menuItem in MENU_ITEM_DEFAULT_ORDER) {
                if ((menuItems and menuItem) == menuItem) {
                    result.add(menuItem)
                }
            }

            return result
        }

        /**
         * The ones new to a menu of settings saved before it had them: the app's old defaults, the same for every menu
         */
        private fun getDefaultMenuItems(menu: Int): Long =
            if (menu == MENU_SUBSCRIPTIONS) MENU_ITEM_DEFAULT and MENU_ITEM_NOT_INTERESTED.inv() else MENU_ITEM_DEFAULT

        /**
         * The ones each menu has on in a fresh install, or when the defaults are put back (see setDefaultMenuItemsEnabled)
         */
        private fun getFreshMenuItems(menu: Int): Long = when (menu) {
            MENU_VIDEOS -> MENU_VIDEOS_DEFAULT
            MENU_SUBSCRIPTIONS -> MENU_SUBSCRIPTIONS_DEFAULT
            MENU_HISTORY -> MENU_HISTORY_DEFAULT
            MENU_PLAYLISTS -> MENU_PLAYLISTS_DEFAULT
            MENU_SIDEBAR -> MENU_SIDEBAR_DEFAULT
            else -> 0
        }

        private fun getProviderMenuType(menu: Int): Int =
            if (menu == MENU_SIDEBAR) ContextMenuProvider.MENU_TYPE_SECTION else ContextMenuProvider.MENU_TYPE_VIDEO

        /**
         * The next instance reads the saved values again. This one stops following the profiles: it would read them again on each
         * change and save its values into them before the account changes (see AppPrefs.persistPendingData).
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            instance?.let { current ->
                current.prefs.removeListener(current)
            }

            instance = null
        }
    }
}
