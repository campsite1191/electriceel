package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.service

import android.annotation.SuppressLint
import android.content.Context
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AppPrefs
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AppPrefs.ProfileChangeListener
import com.campsite1191.cove.smartyoutubetv2.common.prefs.GeneralData
import java.util.Collections
import java.util.function.Function

class SidebarService private constructor(appContext: Context) : ProfileChangeListener {
    private val context: Context = appContext.applicationContext
    private val prefs: AppPrefs = AppPrefs.instance(appContext)
    private var pinnedItems: MutableList<Video?> = mutableListOf()
    private val defaultSections: MutableMap<Int, Int> = LinkedHashMap()
    private var isSettingsSectionEnabled = false
    private var bootSectionId = 0

    init {
        prefs.addListener(this)
        initSections()
        restoreState()
    }

    fun getPinnedItems(): Collection<Video?> = Collections.unmodifiableList(pinnedItems)

    fun addPinnedItem(item: Video): Int {
        if (pinnedItems.contains(item)) {
            return -1
        }

        val idx = Helpers.indexOfFirst(pinnedItems) { obj -> obj != null && obj.getId() > RESERVED_ID }

        if (idx != -1) {
            pinnedItems.add(idx, item)
        } else {
            pinnedItems.add(item)
        }
        persistState()

        // Not idx: appended, it's moved before Settings (see keepSettingsLast)
        return pinnedItems.indexOf(item)
    }

    fun removePinnedItem(item: Video) {
        pinnedItems.remove(item)
        persistState()
    }

    fun enableSection(sectionId: Int, enabled: Boolean) {
        if (enabled) {
            if (sectionId == MediaGroup.TYPE_SETTINGS) {
                isSettingsSectionEnabled = true // prevent Settings lock
            }

            val section = Helpers.findFirst(pinnedItems) { item -> item != null && item.sectionId == sectionId }

            if (section != null) { // don't reorder if item already exists
                return
            }

            val item = Video()
            item.sectionId = sectionId

            pinnedItems.add(getInsertIndex(sectionId), item)
        } else {
            Helpers.removeIf(pinnedItems) { item -> item == null || item.sectionId == sectionId }
        }

        persistState()
    }

    fun getDefaultSections(): Map<Int, Int> = defaultSections

    /**
     * Right after the closest section before it in the default order (see initSections) that's in the sidebar, at the top
     * when there's none. Not its index in the default order: the sidebar may lack sections before it (e.g. Notifications)
     * or be reordered.
     */
    private fun getInsertIndex(sectionId: Int): Int {
        var index = 0

        for (defaultId in defaultSections.values) {
            if (defaultId == sectionId) {
                break
            }

            val found = Helpers.indexOfFirst(pinnedItems) { item -> item != null && item.sectionId == defaultId }

            if (found != -1) {
                index = found + 1
            }
        }

        return index
    }

    private fun getDefaultSectionIndex(sectionId: Int): Int {
        var index = -1

        for (item in defaultSections.values) {
            index++
            if (item == sectionId) {
                break
            }
        }

        return index
    }

    /**
     * The pinned item is in the sidebar (e.g. a subscription group, see Video.from(ItemGroup))
     */
    fun isPinned(item: Video): Boolean = pinnedItems.contains(item)

    /**
     * Contains sections and pinned items!
     */
    fun isSectionPinned(sectionId: Int): Boolean {
        val section = Helpers.findFirst(pinnedItems) { item -> getSectionId(item) == sectionId }
        return section != null // by default enable all pinned items
    }

    fun getSectionIndex(sectionId: Int): Int {
        // 1) Distinguish section from pinned item
        // 2) Add pinned items after the sections
        return findPinnedItemIndex(sectionId)
    }

    fun renameSection(sectionId: Int, newTitle: String) {
        val index = findPinnedItemIndex(sectionId)
        if (index != -1) {
            val video = pinnedItems[index] ?: return
            video.title = newTitle
            persistState()
        }
    }

    /**
     * The ones not in it (e.g. Settings) come after them, Settings last (see keepSettingsLast)
     */
    fun setPinnedItemsOrder(items: List<Video>) {
        val result = ArrayList<Video?>()

        for (item in items) {
            // Not there anymore (e.g. disabled since or another profile's)
            if (pinnedItems.contains(item) && !result.contains(item)) {
                result.add(item)
            }
        }

        for (item in pinnedItems) {
            if (!result.contains(item)) {
                result.add(item)
            }
        }

        pinnedItems = result
        persistState()
    }

    fun moveSectionUp(sectionId: Int) {
        shiftSection(sectionId, -1)
    }

    fun moveSectionDown(sectionId: Int) {
        shiftSection(sectionId, 1)
    }

    fun canMoveSectionUp(sectionId: Int): Boolean = canShiftSection(sectionId, -1)

    fun canMoveSectionDown(sectionId: Int): Boolean = canShiftSection(sectionId, 1)

    /**
     * The sections in the default order (see initSections), then the pinned items as they were, and Settings last
     */
    fun sortSectionsByDefault() {
        // Stable: the pinned items keep their order
        pinnedItems.sortWith(Comparator { o1: Video?, o2: Video? ->
            getDefaultOrder(o1).compareTo(getDefaultOrder(o2))
        })
        persistState()
    }

    private fun getDefaultOrder(item: Video?): Int =
        if (item == null || item.sectionId == -1) Int.MAX_VALUE else getDefaultSectionIndex(item.sectionId)

    private fun canShiftSection(sectionId: Int, shift: Int): Boolean {
        val index = findPinnedItemIndex(sectionId)

        return if (index != -1) {
            index + shift >= 0 && index + shift < pinnedItems.size
        } else {
            false
        }
    }

    private fun shiftSection(sectionId: Int, shift: Int) {
        if (!canShiftSection(sectionId, shift)) {
            return
        }

        val index = findPinnedItemIndex(sectionId)

        if (index != -1) {
            val current = pinnedItems[index]
            pinnedItems.removeAt(index)
            pinnedItems.add(index + shift, current)
            persistState()
        }
    }

    private fun findPinnedItemIndex(sectionId: Int): Int {
        var index = -1

        for (item in pinnedItems) {
            // Distinguish pinned items by hashCode or extra field (default section)!
            if (getSectionId(item) == sectionId) {
                index = pinnedItems.indexOf(item)
                break
            }
        }

        return index
    }

    fun setBootSectionId(sectionId: Int) {
        bootSectionId = sectionId
        persistState()
    }

    fun getBootSectionId(): Int = bootSectionId

    fun enableSettingsSection(enabled: Boolean) {
        isSettingsSectionEnabled = enabled
        persistState()
    }

    fun isSettingsSectionEnabled(): Boolean = isSettingsSectionEnabled

    private fun getSectionId(item: Video?): Int {
        if (item == null) {
            return -1
        }

        return if (item.sectionId == -1) item.getId() else item.sectionId
    }

    private fun initSections() {
        defaultSections[R.string.header_home] = MediaGroup.TYPE_HOME
        defaultSections[R.string.header_shorts] = MediaGroup.TYPE_SHORTS
        defaultSections[R.string.header_kids_home] = MediaGroup.TYPE_KIDS_HOME
        defaultSections[R.string.header_sports] = MediaGroup.TYPE_SPORTS
        defaultSections[R.string.badge_live] = MediaGroup.TYPE_LIVE
        defaultSections[R.string.header_gaming] = MediaGroup.TYPE_GAMING
        defaultSections[R.string.header_news] = MediaGroup.TYPE_NEWS
        defaultSections[R.string.header_music] = MediaGroup.TYPE_MUSIC
        defaultSections[R.string.header_channels] = MediaGroup.TYPE_CHANNEL_UPLOADS
        defaultSections[R.string.header_subscriptions] = MediaGroup.TYPE_SUBSCRIPTIONS
        defaultSections[R.string.header_history] = MediaGroup.TYPE_HISTORY
        defaultSections[R.string.watch_later] = MediaGroup.TYPE_WATCH_LATER
        defaultSections[R.string.header_notifications] = MediaGroup.TYPE_NOTIFICATIONS
        defaultSections[R.string.header_blocked_channels] = MediaGroup.TYPE_BLOCKED_CHANNELS
        defaultSections[R.string.header_blocked_ai_channels] = MediaGroup.TYPE_BLOCKED_AI_CHANNELS
        defaultSections[R.string.unhide] = MediaGroup.TYPE_HIDDEN_VIDEOS
        defaultSections[R.string.header_playlists] = MediaGroup.TYPE_USER_PLAYLISTS
        defaultSections[R.string.my_videos] = MediaGroup.TYPE_MY_VIDEOS
        defaultSections[R.string.playback_queue_category_title] = MediaGroup.TYPE_PLAYBACK_QUEUE
        defaultSections[R.string.header_settings] = MediaGroup.TYPE_SETTINGS
    }

    private fun initPinnedItems() {
        // A new sidebar, in this order: Home, History, Subscriptions, Playlists, Watch later, News, Settings. The other sections
        // are turned on in the settings.
        for (sectionId in intArrayOf(
            MediaGroup.TYPE_HOME, MediaGroup.TYPE_HISTORY, MediaGroup.TYPE_SUBSCRIPTIONS, MediaGroup.TYPE_USER_PLAYLISTS,
            MediaGroup.TYPE_WATCH_LATER, MediaGroup.TYPE_NEWS, MediaGroup.TYPE_SETTINGS
        )) {
            val item = Video()
            item.sectionId = sectionId
            pinnedItems.add(item)
        }
    }

    private fun cleanupPinnedItems() {
        Helpers.removeDuplicates(pinnedItems)

        Helpers.removeIf(pinnedItems) { item ->
            if (item == null) {
                true
            } else {
                item.videoId = null

                when {
                    // Fix id collision between pinned and default sections
                    item.getId() < RESERVED_ID && item.getId() >= -1 && item.sectionId == -1 -> true
                    // A section that isn't there anymore (e.g. Trending)
                    item.sectionId != -1 && !defaultSections.containsValue(item.sectionId) -> true
                    else -> !item.hasPlaylist() && item.channelId == null && item.sectionId == -1 &&
                        item.channelGroupId == null && !item.hasReloadPageKey()
                }
            }
        }
    }

    /**
     * @param isSynced the data was changed by another device (see onProfileDataSynced)
     */
    private fun restoreState(isSynced: Boolean = false) {
        val data = prefs.getSidebarData()

        val split = Helpers.splitData(data)

        pinnedItems = Helpers.parseList(split, 0) { video -> Video.fromString(video) }
        bootSectionId = Helpers.parseInt(split, 1, MediaGroup.TYPE_HOME)

        // A section that isn't there anymore (e.g. Trending). Pinned items have ids past RESERVED_ID (see cleanupPinnedItems).
        if (bootSectionId >= 0 && bootSectionId < RESERVED_ID && bootSectionId != BOOT_SECTION_FIRST &&
            !defaultSections.containsValue(bootSectionId)
        ) {
            bootSectionId = MediaGroup.TYPE_HOME
        }

        isSettingsSectionEnabled = Helpers.parseBoolean(split, 2, true)

        transferOldPinnedItems()

        if (pinnedItems.isEmpty()) {
            initPinnedItems()
        }

        // Backward compatibility: Settings is among the sections. Turns the Settings section on too (prevent Settings lock).
        val wasSettingsSectionEnabled = isSettingsSectionEnabled
        val count = pinnedItems.size
        enableSection(MediaGroup.TYPE_SETTINGS, true)
        val isPinned = pinnedItems.size != count // saved already

        if (isSynced) {
            // Another device's choice, taken as it is: its open settings show it, and a change back here is sent. Shown again
            // at the next start, as on that device.
            isSettingsSectionEnabled = wasSettingsSectionEnabled

            if (isPinned) {
                persistState()
            }
        } else if (!wasSettingsSectionEnabled && !isPinned) {
            // Shown again at each start: saved so, or the data would say hidden while it's shown (and a sync couldn't tell)
            persistState()
        }

        cleanupPinnedItems()

        keepSettingsLast()
    }

    private fun transferOldPinnedItems() {
        if (pinnedItems.isNotEmpty()) {
            return
        }

        val oldPinnedItems = GeneralData.instance(context).getOldPinnedItems()

        if (!oldPinnedItems.isNullOrEmpty()) {
            pinnedItems = ArrayList<Video?>(oldPinnedItems)
        }
    }

    /**
     * Settings is always the last section: the sections and pinned items are added at the end, e.g. all of them again when
     * Child mode is turned off, and a sidebar saved before kept it first.
     */
    private fun keepSettingsLast() {
        val index = findPinnedItemIndex(MediaGroup.TYPE_SETTINGS)

        if (index != -1 && index != pinnedItems.size - 1) {
            pinnedItems.add(pinnedItems.removeAt(index))
        }
    }

    fun persistState() {
        keepSettingsLast()
        prefs.setSidebarData(Helpers.mergeData(pinnedItems, bootSectionId, isSettingsSectionEnabled))
    }

    /**
     * The pinned subscription groups and playlists kept on the device refer to them by the ids they have now (see
     * GroupReferences). A section is known by the item's hash, which has the id: the boot section follows it. Saved when an item
     * changed.
     * @return the sections whose id changed: the old id to the new one
     */
    fun normalizeGroupIds(
        channelGroupId: Function<String, String>,
        playlistId: Function<String, String>
    ): Map<Int, Int> {
        val sectionIds = HashMap<Int, Int>()
        var isChanged = false
        val result = ArrayList<Video?>()

        for (item in pinnedItems) {
            if (item != null) {
                val oldSectionId = getSectionId(item)

                if (item.normalizeGroupIds(channelGroupId, playlistId)) {
                    val sectionId = getSectionId(item) // the hash again, saved with the item
                    isChanged = true

                    if (sectionId != oldSectionId) {
                        sectionIds[oldSectionId] = sectionId

                        if (bootSectionId == oldSectionId) {
                            bootSectionId = sectionId
                        }
                    }
                }
            }

            // Two of one group, made by two devices before
            if (result.contains(item)) {
                isChanged = true
            } else {
                result.add(item)
            }
        }

        if (isChanged) {
            pinnedItems = result
            persistState()
        }

        return sectionIds
    }

    override fun onProfileChanged() {
        restoreState()
    }

    override fun onProfileDataSynced(keys: Set<String>) {
        if (keys.contains(AppPrefs.SIDEBAR_DATA)) {
            restoreState(true)
        }
    }

    companion object {
        private const val RESERVED_ID = 100

        /**
         * Boot to the section at the top of the sidebar, whichever it is. Below RESERVED_ID, so no pinned item has it (see
         * cleanupPinnedItems), and past the ids of the sections (MediaGroup.TYPE_...).
         */
        @JvmField
        val BOOT_SECTION_FIRST = RESERVED_ID - 1

        @SuppressLint("StaticFieldLeak")
        private var serviceInstance: SidebarService? = null

        @JvmStatic
        fun instance(context: Context): SidebarService =
            serviceInstance ?: SidebarService(context.applicationContext).also { serviceInstance = it }

        /**
         * The one made, without making it: null while nothing has read the sidebar
         */
        @JvmStatic
        fun peekInstance(): SidebarService? = serviceInstance

        /**
         * The next instance reads the saved values again. This one isn't told of the profile changes anymore: it would write its
         * sidebar into another test's profiles (see restoreState).
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            serviceInstance?.let {
                it.prefs.removeListener(it)
                serviceInstance = null
            }
        }
    }
}
