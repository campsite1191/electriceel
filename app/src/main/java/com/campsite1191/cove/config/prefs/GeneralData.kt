package com.campsite1191.cove.config.prefs

import android.content.Context
import com.campsite1191.cove.config.prefs.AppPrefs.ProfileChangeListener
import com.campsite1191.cove.config.prefs.common.PendingSave
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.util.helpers.Helpers
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GeneralData @Inject constructor(
    @ApplicationContext context: Context,
    private val prefs: AppPrefs
) : ProfileChangeListener {
    var backupZipName: String? = null
        set(backupZipName) {
            field = backupZipName
            persistUnlessRestoring()
        }
    var appExitShortcut: Int = 0
        set(type) {
            field = type
            persistUnlessRestoring()
        }
    var playerExitShortcut: Int = 0
        set(type) {
            field = type
            persistUnlessRestoring()
        }
    var searchExitShortcut: Int = 0
        set(type) {
            field = type
            persistUnlessRestoring()
        }
    var isReturnToLauncherEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var backgroundPlaybackShortcut: Int = 0
        set(type) {
            field = type
            persistUnlessRestoring()
        }
    private var isHideShortsFromSubscriptionsEnabled = false
    private var isHideUpcomingEnabled = false
    var isBridgeCheckEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isOkButtonLongPressDisabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var lastPlaylistId: String? = null
        set(playlistId) {
            field = playlistId
            persistUnlessRestoring()
        }
    var lastPlaylistTitle: String? = null
        set(playlistTitle) {
            field = playlistTitle
            persistUnlessRestoring()
        }
    var isRemapNumbersToSpeedEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isRemapPlayToOKEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var dpadUpDownAction: Int = 0
        set(action) {
            field = action
            persistUnlessRestoring()
        }
    var nextPreviousAction: Int = 0
        set(action) {
            field = action
            persistUnlessRestoring()
        }
    var fastForwardRewindAction: Int = 0
        set(action) {
            field = action
            persistUnlessRestoring()
        }
    var pageUpDownAction: Int = 0
        set(action) {
            field = action
            persistUnlessRestoring()
        }
    var channelUpDownAction: Int = 0
        set(action) {
            field = action
            persistUnlessRestoring()
        }
    private var isHideShortsFromHomeEnabled = false
    private var isHideShortsFromHistoryEnabled = false
    var isVPNEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isGlobalClockEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isChildModeEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    private var isHistoryEnabled = false
    var historyState: Int = 0
        set(historyState) {
            field = historyState
            persistUnlessRestoring()
        }
    var isAltAppIconEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var versionCode: Int = 0
        set(code) {
            field = code
            persistUnlessRestoring()
        }
    var isSelectChannelSectionEnabled: Boolean = false
        set(enabled) {
            field = enabled
            persistUnlessRestoring()
        }
    var isOldUpdateNotificationsEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isRememberSubscriptionsPositionEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isRememberPinnedPositionEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isRemapDpadLeftToVolumeEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isHideWatchedFromNotificationsEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    private var changelog: List<String>? = null

    /**
     * The version the changelog is of (see #setChangelog), null for one saved before it was kept
     */
    private var changelogVersion: String? = null
    private var playlistOrder: MutableMap<String?, Int> = LinkedHashMap()
    var isFullscreenModeEnabled: Boolean = false
        get() = if (Helpers.isAndroidAuto()) {
            false
        } else {
            field
        }
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    private var selectedItems: MutableMap<Int, Video> = LinkedHashMap()
    var isFirstUseTooltipEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isDeviceSpecificBackupEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var oldPinnedItems: List<Video>? = null
        private set
    var isRemapSToSpeedToggleEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    private val pendingSave = PendingSave { persistStateInt() }
    private var isRestoring = false

    init {
        prefs.addListener(this)
        restoreState()
    }

    fun resetDpadLeftRightSettings() {
        isRemapDpadLeftToVolumeEnabled = false
        persistState()
    }

    fun getPlaylistOrder(playlistId: String?): Int = playlistOrder[playlistId] ?: -1 // default order unpredictable (depends on site prefs)

    fun setPlaylistOrder(playlistId: String?, playlistOrder: Int) {
        if (playlistOrder == -1) {
            this.playlistOrder.remove(playlistId)
        } else {
            this.playlistOrder[playlistId] = playlistOrder
        }
        persistState()
    }

    /**
     * This device sends no history, whether or not the account's was paused too
     */
    val isHistoryPaused: Boolean get() = historyState == HISTORY_DISABLED || historyState == HISTORY_PAUSED

    fun getSelectedItem(sectionId: Int): Video? = selectedItems[sectionId]

    fun setSelectedItem(sectionId: Int, item: Video?) {
        if (item == null) {
            return
        }

        selectedItems[sectionId] = item

        persistState()
    }

    fun removeSelectedItem(sectionId: Int) {
        selectedItems.remove(sectionId)
    }

    /**
     * The last playlist, the playlists' sort orders and the remembered positions refer to the subscription groups and the
     * playlists kept on the device by the ids they have now (see GroupReferences). Saved when one changed.
     * @param sectionIds the pinned sections whose id changed (see SidebarService.normalizeGroupIds)
     */
    fun normalizeGroupIds(
        channelGroupId: (String) -> String?,
        playlistId: (String) -> String?,
        sectionIds: Map<Int, Int>
    ) {
        var isChanged = false
        val currentLastPlaylistId = lastPlaylistId
        val newLastPlaylistId = if (currentLastPlaylistId != null) playlistId(currentLastPlaylistId) else null

        if (newLastPlaylistId != null && newLastPlaylistId != currentLastPlaylistId) {
            lastPlaylistId = newLastPlaylistId
            isChanged = true
        }

        // A key that already was the playlist's new id is the newer
        val playlistOrder = LinkedHashMap(this.playlistOrder)
        for ((key, value) in this.playlistOrder) {
            val newId = if (key != null) playlistId(key) else null

            if (newId != null && newId != key) {
                playlistOrder.remove(key)
                isChanged = true

                if (!this.playlistOrder.containsKey(newId)) {
                    playlistOrder[newId] = value
                }
            }
        }

        val selectedItems = LinkedHashMap(this.selectedItems)
        for ((key, value) in this.selectedItems) {
            val newId = sectionIds[key]

            if (newId != null) {
                selectedItems.remove(key)
                isChanged = true

                if (!this.selectedItems.containsKey(newId)) {
                    selectedItems[newId] = value
                }
            }
        }

        // The card of a playlist (e.g. in Playlists): found by its ids
        for (item in selectedItems.values) {
            if (item != null && item.normalizeGroupIds(channelGroupId, playlistId)) {
                isChanged = true
            }
        }

        if (isChanged) {
            this.playlistOrder = playlistOrder
            this.selectedItems = selectedItems
            persistState()
        }
    }

    /**
     * The changelog of the version, null when the one saved is another's: it's saved by the in-app updater only, so after an update
     * installed another way (e.g. a store app, adb) it's an older version's, and it was shown under the current one's name
     */
    fun getChangelog(versionName: String?): List<String>? = if (changelogVersion != null && changelogVersion == versionName) changelog else null

    /**
     * @param versionName the version the changelog is of, the one being installed
     */
    fun setChangelog(changelog: List<String>?, versionName: String?) {
        this.changelog = changelog
        changelogVersion = versionName
        persistState()
    }

    /**
     * Fixed ConcurrentModificationException after onProfileChanged()<br></br>
     * Happened inside cleanupPinnedItems()
     */
    @Synchronized
    private fun restoreState() {
        isRestoring = true
        try {
            val data = prefs.getProfileData(GENERAL_DATA)

            val split = Helpers.splitData(data)

            backupZipName = Helpers.parseStr(split, 0)
            // bootSectionId = Helpers.parseInt(split, 1, MediaGroup.TYPE_HOME);
            // isSettingsSectionEnabled = Helpers.parseBoolean(split, 2, true);
            appExitShortcut = Helpers.parseInt(split, 3, EXIT_SINGLE_BACK)
            isReturnToLauncherEnabled = Helpers.parseBoolean(split, 4, false)
            backgroundPlaybackShortcut = Helpers.parseInt(split, 5, BACKGROUND_PLAYBACK_SHORTCUT_HOME_BACK)
            oldPinnedItems = Helpers.parseList(split, 6) { value -> Video.fromString(value) }
            isHideShortsFromSubscriptionsEnabled = Helpers.parseBoolean(split, 7, false)
            fastForwardRewindAction = Helpers.parseInt(split, 8, ACTION_UNDEFINED)
            // screenDimmingTimeoutMs = Helpers.parseInt(split, 9, 1);
            isBridgeCheckEnabled = Helpers.parseBoolean(split, 11, true)
            isOkButtonLongPressDisabled = Helpers.parseBoolean(split, 12, false)
            lastPlaylistId = Helpers.parseStr(split, 13)
            // val selectedSections = Helpers.parseStr(split, 14)
            isHideUpcomingEnabled = Helpers.parseBoolean(split, 15, false)
            pageUpDownAction = Helpers.parseInt(split, 16, ACTION_UNDEFINED)
            // isRemapPageUpToLikeEnabled = Helpers.parseBoolean(split, 17, false);
            channelUpDownAction = Helpers.parseInt(split, 18, ACTION_UNDEFINED)
            // isRemapChannelUpToLikeEnabled = Helpers.parseBoolean(split, 19, false);
            // isRemapPageUpToSpeedEnabled = Helpers.parseBoolean(split, 20, false);
            // isRemapChannelUpToSpeedEnabled = Helpers.parseBoolean(split, 21, false);
            // isRemapFastForwardToSpeedEnabled = Helpers.parseBoolean(split, 22, false);
            // isRemapChannelUpToSearchEnabled = Helpers.parseBoolean(split, 23, false);
            isHideShortsFromHomeEnabled = Helpers.parseBoolean(split, 24, false)
            isHideShortsFromHistoryEnabled = Helpers.parseBoolean(split, 25, false)
            isVPNEnabled = Helpers.parseBoolean(split, 27, false)
            lastPlaylistTitle = Helpers.parseStr(split, 28)
            playlistOrder = LinkedHashMap(Helpers.parseMap(split, 29, { value -> Helpers.parseStr(value) }, { value -> Helpers.parseInt(value) }))
            isGlobalClockEnabled = Helpers.parseBoolean(split, 31, true)
            // timeFormat = Helpers.parseInt(split, 32, -1);
            isChildModeEnabled = Helpers.parseBoolean(split, 34, false)
            isHistoryEnabled = Helpers.parseBoolean(split, 35, true)
            // 36, 37: the screensaver's timeout and mode (removed, see FR-008)
            isAltAppIconEnabled = Helpers.parseBoolean(split, 38, false)
            versionCode = Helpers.parseInt(split, 39, -1)
            isSelectChannelSectionEnabled = Helpers.parseBoolean(split, 40, false)
            // StackOverflow on old devices?
            // isOldHomeLookEnabled = Helpers.parseBoolean(split, 42, Build.VERSION.SDK_INT <= 19);
            isOldUpdateNotificationsEnabled = Helpers.parseBoolean(split, 43, false)
            nextPreviousAction = Helpers.parseInt(split, 45, ACTION_UNDEFINED)
            isRemapPlayToOKEnabled = Helpers.parseBoolean(split, 46, false)
            historyState = Helpers.parseInt(split, 47, HISTORY_AUTO)
            isRememberSubscriptionsPositionEnabled = Helpers.parseBoolean(split, 48, true)
            // selectedSubscriptionsItem was here
            isRemapNumbersToSpeedEnabled = Helpers.parseBoolean(split, 50, false)
            dpadUpDownAction = Helpers.parseInt(split, 51, ACTION_UNDEFINED)
            // isRemapChannelUpToVolumeEnabled = Helpers.parseBoolean(split, 52, false);
            // isRemapDpadUpToVolumeEnabled = Helpers.parseBoolean(split, 53, false);
            isRemapDpadLeftToVolumeEnabled = Helpers.parseBoolean(split, 54, false)
            // isRemapNextToFastForwardEnabled = Helpers.parseBoolean(split, 55, false);
            isHideWatchedFromNotificationsEnabled = Helpers.parseBoolean(split, 56, false)
            changelog = Helpers.parseStrList(split, 57)
            playerExitShortcut = Helpers.parseInt(split, 58, EXIT_SINGLE_BACK)
            // StackOverflow on old devices?
            // isOldChannelLookEnabled = Helpers.parseBoolean(split, 59, Build.VERSION.SDK_INT <= 19);
            isFullscreenModeEnabled = Helpers.parseBoolean(split, 60, true)
            // isHideWatchedFromWatchLaterEnabled = Helpers.parseBoolean(split, 61, false);
            isRememberPinnedPositionEnabled = Helpers.parseBoolean(split, 62, true)
            selectedItems = Helpers.parseMap(split, 63, { value -> Helpers.parseInt(value) }, { value -> Video.fromString(value) })
            isFirstUseTooltipEnabled = Helpers.parseBoolean(split, 64, true)
            isDeviceSpecificBackupEnabled = Helpers.parseBoolean(split, 65, false)
            // isAutoBackupEnabled = Helpers.parseBoolean(split, 66, false);
            // isRemapPageDownToSpeedEnabled = Helpers.parseBoolean(split, 67, false);
            searchExitShortcut = Helpers.parseInt(split, 68, EXIT_SINGLE_BACK)
            // isRemapFastForwardToSpeedToggleEnabled = Helpers.parseBoolean(split, 71, false);
            isRemapSToSpeedToggleEnabled = Helpers.parseBoolean(split, 72, true)
            changelogVersion = Helpers.parseStr(split, 73)
        } finally {
            isRestoring = false
        }
    }

    fun persistNow() {
        pendingSave.post()
    }

    private fun persistUnlessRestoring() {
        if (!isRestoring) {
            persistState()
        }
    }

    private fun persistState() {
        pendingSave.post()
    }

    private fun persistStateInt() {
        // Zero index is skipped. Selected sections were there.
        prefs.setProfileData(
            GENERAL_DATA,
            Helpers.mergeData(
                backupZipName, null, null, appExitShortcut, isReturnToLauncherEnabled,
                backgroundPlaybackShortcut, oldPinnedItems, isHideShortsFromSubscriptionsEnabled,
                fastForwardRewindAction, null, null, isBridgeCheckEnabled, isOkButtonLongPressDisabled, lastPlaylistId,
                null, isHideUpcomingEnabled, pageUpDownAction, null, channelUpDownAction, null, null, null, null, null,
                isHideShortsFromHomeEnabled, isHideShortsFromHistoryEnabled, null, isVPNEnabled, lastPlaylistTitle,
                playlistOrder, null, isGlobalClockEnabled, null, null, isChildModeEnabled, isHistoryEnabled,
                null, null, isAltAppIconEnabled, versionCode, isSelectChannelSectionEnabled, null,
                null, isOldUpdateNotificationsEnabled, null, nextPreviousAction, isRemapPlayToOKEnabled,
                historyState, isRememberSubscriptionsPositionEnabled, null, isRemapNumbersToSpeedEnabled, dpadUpDownAction,
                null, null, isRemapDpadLeftToVolumeEnabled, null,
                isHideWatchedFromNotificationsEnabled, changelog, playerExitShortcut, null, isFullscreenModeEnabled, null,
                isRememberPinnedPositionEnabled, selectedItems, isFirstUseTooltipEnabled, isDeviceSpecificBackupEnabled, null,
                null, searchExitShortcut, null, null, null,
                isRemapSToSpeedToggleEnabled, changelogVersion
            )
        )
    }

    override fun onProfileChanged() {
        pendingSave.cancel()
        restoreState()
    }

    override fun persistPendingData() {
        pendingSave.flush()
    }

    override fun onProfileDataSynced(keys: Set<String>) {
        if (keys.contains(GENERAL_DATA)) {
            onProfileChanged()
        }
    }

    /**
     * The recent playlist and the stream reminders are the account's own, not settings: they stay
     */
    override fun onProfileDataCopied() {
        val currentLastPlaylistId = lastPlaylistId
        val currentLastPlaylistTitle = lastPlaylistTitle

        onProfileChanged()

        lastPlaylistId = currentLastPlaylistId
        lastPlaylistTitle = currentLastPlaylistTitle
        persistNow()
    }

    companion object {
        const val GENERAL_DATA = "general_data"
        const val EXIT_NONE = 0
        const val EXIT_DOUBLE_BACK = 1
        const val EXIT_SINGLE_BACK = 2
        const val BACKGROUND_PLAYBACK_SHORTCUT_HOME = 0
        const val BACKGROUND_PLAYBACK_SHORTCUT_HOME_BACK = 1
        const val BACKGROUND_PLAYBACK_SHORTCUT_BACK = 2

        /**
         * The account's history is left as it is. Each of the others changes it once, when picked (see MediaServiceManager.applyHistoryState)
         */
        const val HISTORY_AUTO = 0

        /**
         * Resumed on the account
         */
        const val HISTORY_ENABLED = 1

        /**
         * Disabled locally, for this account: the account's own history is untouched
         */
        const val HISTORY_DISABLED = 2

        /**
         * Disabled (paused) on the account globally, and locally too
         */
        const val HISTORY_PAUSED = 3
        const val ACTION_UNDEFINED = -1
        const val ACTION_VOLUME_UP_DOWN = 0
        const val ACTION_NEXT_PREVIOUS = 1
        const val ACTION_LIKE_DISLIKE = 2
        const val ACTION_SPEED_UP_DOWN = 3
        const val ACTION_SPEED_DOWN_UP = 4
        const val ACTION_SPEED_TOGGLE = 5
        const val ACTION_FAST_FORWARD_REWIND = 6
        const val ACTION_SEARCH = 7
    }
}
