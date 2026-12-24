package com.campsite1191.cove.config.prefs

import android.content.Context
import android.os.Build.VERSION
import android.text.TextUtils
import com.campsite1191.cove.config.prefs.AppPrefs.ProfileChangeListener
import com.campsite1191.cove.config.prefs.common.PendingSave
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlayerTweaksData @Inject constructor(
    @ApplicationContext context: Context,
    private val prefs: AppPrefs
) : ProfileChangeListener {
    var isAmlogicFixEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isAmazonFrameDropFixEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isSnappingToVsyncDisabled: Boolean = false
        set(disable) {
            field = disable
            persistUnlessRestoring()
        }
    var isProfileLevelCheckSkipped: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isSWDecoderForced: Boolean = false
        set(force) {
            field = force
            persistUnlessRestoring()
        }
    var isTextureViewEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isSetOutputSurfaceWorkaroundEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isAudioSyncFixEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isKeepFinishedActivityEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isHlsStreamsForced: Boolean = false
        private set
    var isDashUrlStreamsForced: Boolean = false
        private set
    var isPlaybackNotificationsDisabled: Boolean = false
        set(disable) {
            field = disable
            persistUnlessRestoring()
        }
    var isTunneledPlaybackEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    private var playerButtons = 0

    /**
     * The second field of the buttons (see [.PLAYER_BUTTONS2_DATA]), shifted down by 32
     */
    private var playerButtons2 = 0

    /**
     * The buttons of each player in order, all of them (see [PlayerButtons.getButtons]). Empty for a player whose order was
     * never changed: it has its default one.
     */
    private val playerButtonsOrder: MutableList<MutableList<Long>> = ArrayList()
    var isAltPresetsEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isRememberPositionOfShortVideosEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isRememberPositionOfLiveVideosEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isSuggestionsDisabled: Boolean = false
        set(disable) {
            field = disable
            persistUnlessRestoring()
        }
    var isAvcOverVp9Preferred: Boolean = false
        set(prefer) {
            field = prefer
            persistUnlessRestoring()
        }
    var isChatPlacedLeft: Boolean = false
        set(left) {
            field = left
            persistUnlessRestoring()
        }
    var isCommentsPlacedLeft: Boolean = false
        set(left) {
            field = left
            persistUnlessRestoring()
        }
    var isRealChannelIconEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var pixelRatio: Float = 0f
        set(pixelRatio) {
            field = pixelRatio
            persistUnlessRestoring()
        }
    var isQualityInfoBitrateEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isAudioTimeStretchingEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isSpeedButtonOldBehaviorEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isButtonLongClickEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isLongSpeedListEnabled: Boolean = false
        private set
    var isExtraLongSpeedListEnabled: Boolean = false
        private set
    var playerDataSource: Int = 0
        set(dataSource) {
            field = dataSource
            persistUnlessRestoring()
        }
    var isAllFormatsUnlocked: Boolean = false
        set(unlock) {
            field = unlock
            persistUnlessRestoring()
        }
    var isBufferOnStreamsDisabled: Boolean = false
        set(disable) {
            field = disable
            persistUnlessRestoring()
        }
    var isSectionPlaylistEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isUIAnimationsEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isLikesCounterEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isChapterNotificationEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isPlayerUiOnNextEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isPlayerAutoVolumeEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isSyncRowButtonIndexEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isUnsafeAudioFormatsEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isLoopShortsEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isQuickSkipShortsEnabled: Boolean = false
        private set
    var isQuickSkipShortsAltEnabled: Boolean = false
        private set
    var isQuickSkipVideosEnabled: Boolean = false
        private set
    var isQuickSkipVideosAltEnabled: Boolean = false
        private set
    var isQuickSkipChaptersEnabled: Boolean = false
        private set
    var isOculusQuestFixEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isAudioFocusEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isNetworkErrorFixingDisabled: Boolean = false
        set(disabled) {
            field = disabled
            persistUnlessRestoring()
        }
    var isDontResizeVideoToFitDialogEnabled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isSuggestionsHorizontallyScrolled: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    var isQueueRespectsPlaybackMode: Boolean = false
        set(enable) {
            field = enable
            persistUnlessRestoring()
        }
    private val pendingSave = PendingSave { persistDataInt() }
    private var isRestoring = false

    init {
        prefs.addListener(this)
        restoreData()
    }

    fun applyHlsStreamsForced(enable: Boolean) {
        isHlsStreamsForced = enable
        isDashUrlStreamsForced = false
        persistData()
    }

    fun applyDashUrlStreamsForced(enable: Boolean) {
        isDashUrlStreamsForced = enable
        isHlsStreamsForced = false
        persistData()
    }

    fun isPlayerButtonEnabled(menuItems: Long): Boolean = (playerButtonsValue() and menuItems) == menuItems

    fun enablePlayerButtons(playerButtons: Long) {
        storePlayerButtons(playerButtonsValue() or playerButtons)
        persistData()
    }

    fun disablePlayerButtons(playerButtons: Long) {
        storePlayerButtons(playerButtonsValue() and playerButtons.inv())
        persistData()
    }

    /**
     * Both fields of the buttons, the second from 1L << 32
     */
    private fun playerButtonsValue(): Long = toLong(playerButtons, playerButtons2)

    private fun storePlayerButtons(allPlayerButtons: Long) {
        playerButtons = allPlayerButtons.toInt()
        playerButtons2 = allPlayerButtons.ushr(32).toInt()
    }

    /**
     * All the buttons of the player in their order, the ones off too. Each row of the player shows its buttons in this order (see
     * [PlayerButtons.getRows]).
     *
     * @param player [PlayerButtons.PLAYER_CLASSIC] or [PlayerButtons.PLAYER_MODERN]
     */
    fun getPlayerButtonsOrder(player: Int): List<Long> {
        val order = playerButtonsOrder[player]
        return if (order.isEmpty()) PlayerButtons.getButtons(player) else order.toList()
    }

    /**
     * @param row e.g. [PlayerButtons.CLASSIC_TOP_ROW]
     * @return false while the buttons of the row are in their default order
     */
    fun isPlayerButtonsRowReordered(player: Int, row: Int): Boolean {
        val rowButtons = PlayerButtons.getRows(player)[row].buttons
        val ordered = ArrayList<Long>()

        for (button in getPlayerButtonsOrder(player)) {
            if (rowButtons.contains(button)) {
                ordered.add(button)
            }
        }

        return ordered != rowButtons
    }

    /**
     * Buttons of the player in a new order, e.g. the ones on of a row: they take the places they had between them, the others stay
     * where they are. Left as they are when one isn't a button of the player or one is there twice.
     */
    fun setPlayerButtonsOrder(player: Int, buttons: List<Long>?) {
        val order = getPlayerButtonsOrder(player)

        if (buttons == null || !order.containsAll(buttons) || HashSet(buttons).size != buttons.size) {
            return
        }

        val result = ArrayList(order)
        var next = 0

        for (i in result.indices) {
            if (buttons.contains(result[i])) {
                result[i] = buttons[next++]
            }
        }

        // Unchanged: a player never put in order keeps following the default one
        if (result == order) {
            return
        }

        playerButtonsOrder[player] = result
        persistData()
    }

    private fun restorePlayerButtonsOrder() {
        val split = Helpers.splitData(prefs.getProfileData(PLAYER_BUTTONS_ORDER_DATA))

        playerButtonsOrder.clear()

        for (player in 0 until PlayerButtons.PLAYER_COUNT) {
            playerButtonsOrder.add(withNewButtons(Helpers.parseLongList(split, player), PlayerButtons.getButtons(player)))
        }
    }

    /**
     * The saved order of a player's buttons with the ones that came after it was saved, each after the one it follows by default
     * (first when it's the first). Empty when there's none saved.
     */
    private fun withNewButtons(saved: List<Long>, defaultOrder: List<Long>): MutableList<Long> {
        val result = ArrayList<Long>()

        for (button in saved) {
            if (defaultOrder.contains(button) && !result.contains(button)) {
                result.add(button)
            }
        }

        if (result.isEmpty()) {
            return result
        }

        for (i in defaultOrder.indices) {
            val button = defaultOrder[i]

            // The one before it by default is there already: saved, or added just before
            if (!result.contains(button)) {
                result.add(if (i > 0) result.indexOf(defaultOrder[i - 1]) + 1 else 0, button)
            }
        }

        return result
    }

    /**
     * Each player's order, at its index. An empty one is saved as a space (see Helpers.merge), so the next stays at its index.
     */
    private fun mergePlayerButtonsOrder(): String {
        val orders = arrayOfNulls<Any?>(PlayerButtons.PLAYER_COUNT)

        for (player in 0 until PlayerButtons.PLAYER_COUNT) {
            orders[player] = Helpers.mergeList(playerButtonsOrder[player])
        }

        return Helpers.mergeData(*orders)
    }

    fun applyLongSpeedListEnabled(enable: Boolean) {
        isExtraLongSpeedListEnabled = false
        isLongSpeedListEnabled = enable
        persistData()
    }

    fun applyExtraLongSpeedListEnabled(enable: Boolean) {
        isLongSpeedListEnabled = false
        isExtraLongSpeedListEnabled = enable
        persistData()
    }

    fun applyQuickSkipShortsEnabled(enable: Boolean) {
        resetSkipShortsSettings()
        isQuickSkipShortsEnabled = enable
        persistData()
    }

    fun applyQuickSkipShortsAltEnabled(enable: Boolean) {
        resetSkipShortsSettings()
        isQuickSkipShortsAltEnabled = enable
        persistData()
    }

    private fun resetSkipShortsSettings() {
        isQuickSkipShortsEnabled = false
        isQuickSkipShortsAltEnabled = false
    }

    fun applyQuickSkipVideosEnabled(enable: Boolean) {
        resetQuickSkipVideosSettings()
        isQuickSkipVideosEnabled = enable
        persistData()
    }

    fun applyQuickSkipVideosAltEnabled(enable: Boolean) {
        resetQuickSkipVideosSettings()
        if (enable) {
            isQuickSkipChaptersEnabled = false // up skips to the next chapter with it
        }
        isQuickSkipVideosAltEnabled = enable
        persistData()
    }

    /**
     * Only turning it on turns off the other one: the settings list still shows that one checked, unchecking it (or this one)
     * doesn't turn off the one turned on instead
     */
    fun applyQuickSkipChaptersEnabled(enable: Boolean) {
        if (enable) {
            isQuickSkipVideosAltEnabled = false // up skips to the previous video with it
        }
        isQuickSkipChaptersEnabled = enable
        persistData()
    }

    private fun resetQuickSkipVideosSettings() {
        isQuickSkipVideosEnabled = false
        isQuickSkipVideosAltEnabled = false
    }

    fun resetDpadLeftRightSettings() {
        isQuickSkipShortsEnabled = false
        isQuickSkipVideosEnabled = false
        persistData()
    }

    fun resetDpadUpDownSettings() {
        isQuickSkipShortsAltEnabled = false
        isQuickSkipVideosAltEnabled = false
        isQuickSkipChaptersEnabled = false
        persistData()
    }

    /**
     * Always enabled: no opt-in setting (see restoreData, which keeps the upstream flag on)
     */
    fun isHighBitrateFormatsEnabled(): Boolean = true

    private fun restoreData() {
        isRestoring = true
        try {
            val data = prefs.getProfileData(VIDEO_PLAYER_TWEAKS_DATA)

            val split = Helpers.splitData(data)

            isAmlogicFixEnabled = Helpers.parseBoolean(split, 0, false)
            isAmazonFrameDropFixEnabled = Helpers.parseBoolean(split, 1, false)
            isSnappingToVsyncDisabled = Helpers.parseBoolean(split, 2, false)
            isProfileLevelCheckSkipped = Helpers.parseBoolean(split, 3, false)
            isSWDecoderForced = Helpers.parseBoolean(split, 4, false)
            // TextureView could fix ExoPlayer crashes on older Android
            isTextureViewEnabled = Helpers.parseBoolean(split, 5, false)
            // Need to be enabled (?) on older version of ExoPlayer (e.g. 2.10.6).
            // It's because there's no tweaks for modern devices.
            isSetOutputSurfaceWorkaroundEnabled = Helpers.parseBoolean(split, 7, true)
            isAudioSyncFixEnabled = Helpers.parseBoolean(split, 8, false)
            isKeepFinishedActivityEnabled = Helpers.parseBoolean(split, 9, false)
            isHlsStreamsForced = Helpers.parseBoolean(split, 10, false)
            isPlaybackNotificationsDisabled = Helpers.parseBoolean(split, 11, false)
            isTunneledPlaybackEnabled = Helpers.parseBoolean(split, 12, false)
            playerButtons = Helpers.parseInt(split, 13, PLAYER_BUTTON_DEFAULT.toInt())
            // Buffering fix was there.
            isAltPresetsEnabled = Helpers.parseBoolean(split, 15, false)
            isRememberPositionOfShortVideosEnabled = Helpers.parseBoolean(split, 16, false)
            isSuggestionsDisabled = Helpers.parseBoolean(split, 17, false)
            isAvcOverVp9Preferred = Helpers.parseBoolean(split, 18, false)
            isChatPlacedLeft = Helpers.parseBoolean(split, 19, false)
            isRealChannelIconEnabled = Helpers.parseBoolean(split, 20, true)
            pixelRatio = Helpers.parseFloat(split, 21, 1.0f)
            isQualityInfoBitrateEnabled = Helpers.parseBoolean(split, 22, false)
            isSpeedButtonOldBehaviorEnabled = Helpers.parseBoolean(split, 23, false)
            isButtonLongClickEnabled = Helpers.parseBoolean(split, 24, true)
            isLongSpeedListEnabled = Helpers.parseBoolean(split, 25, true)
            playerDataSource = Helpers.parseInt(split, 26, Utils.fasterDataSource)
            // playerDataSource = Helpers.parseInt(split, 26, PLAYER_DATA_SOURCE_DEFAULT);
            isAllFormatsUnlocked = Helpers.parseBoolean(split, 27, false)
            isDashUrlStreamsForced = Helpers.parseBoolean(split, 28, false)
            // Frame drop fix #1 was there.
            isBufferOnStreamsDisabled = Helpers.parseBoolean(split, 30, false)
            // Cause severe garbage collector stuttering
            isSectionPlaylistEnabled = Helpers.parseBoolean(split, 31, Utils.isEnoughRam())
            // 32, 33: the player screen-off timeout (removed, see FR-008)
            isUIAnimationsEnabled = Helpers.parseBoolean(split, 34, true)
            isLikesCounterEnabled = Helpers.parseBoolean(split, 35, true)
            isChapterNotificationEnabled = Helpers.parseBoolean(split, 36, true)
            // 37, 38: the player screen-off dimming (removed, see FR-008)
            isPlayerUiOnNextEnabled = Helpers.parseBoolean(split, 39, true)
            isPlayerAutoVolumeEnabled = Helpers.parseBoolean(split, 40, true)
            isSyncRowButtonIndexEnabled = Helpers.parseBoolean(split, 41, true)
            isUnsafeAudioFormatsEnabled = Helpers.parseBoolean(split, 42, true)
            // isHighBitrateFormatsEnabled = Helpers.parseBoolean(split, 43, false);
            isLoopShortsEnabled = Helpers.parseBoolean(split, 44, true)
            isQuickSkipShortsEnabled = Helpers.parseBoolean(split, 45, true)
            isRememberPositionOfLiveVideosEnabled = Helpers.parseBoolean(split, 46, true)
            isOculusQuestFixEnabled = Helpers.parseBoolean(split, 47, Utils.isOculusQuest())
            // playerDataSource was here
            // Cronet is buffering too, unfortunately, so leave the default as a safest method (e.g. for "strtarmenia")
            // playerDataSource = Helpers.parseInt(split, 48, PLAYER_DATA_SOURCE_DEFAULT);
            isExtraLongSpeedListEnabled = Helpers.parseBoolean(split, 49, false)
            isQuickSkipVideosEnabled = Helpers.parseBoolean(split, 50, false)
            isNetworkErrorFixingDisabled = Helpers.parseBoolean(split, 51, true)
            isCommentsPlacedLeft = Helpers.parseBoolean(split, 52, false)
            // isPersistentAntiBotFixEnabled = Helpers.parseBoolean(split, 53, false);
            isAudioFocusEnabled = Helpers.parseBoolean(split, 54, false)
            isDontResizeVideoToFitDialogEnabled = Helpers.parseBoolean(split, 55, false)
            isSuggestionsHorizontallyScrolled = Helpers.parseBoolean(split, 56, false)
            isQuickSkipShortsAltEnabled = Helpers.parseBoolean(split, 57, false)
            isQuickSkipVideosAltEnabled = Helpers.parseBoolean(split, 58, false)
            isAudioTimeStretchingEnabled = Helpers.parseBoolean(split, 59, true)
            isQueueRespectsPlaybackMode = Helpers.parseBoolean(split, 60, false)
            // 61 and 62 are SmartTube's (SABR live, Keep up with live): this one is where it keeps it too
            isQuickSkipChaptersEnabled = Helpers.parseBoolean(split, 63, false)

            // Video links was on by default before the second field was stored: settings that never saved it keep it on. A profile with
            // no settings yet gets the default of the player buttons.
            playerButtons2 = Helpers.parseInt(
                Helpers.splitData(prefs.getProfileData(PLAYER_BUTTONS2_DATA)),
                0,
                (if (TextUtils.isEmpty(data)) PLAYER_BUTTON_DEFAULT else PLAYER_BUTTON_VIDEO_LINKS).ushr(32).toInt()
            )
            // Before anything is saved (addNewDefaultButtons): saving saves it too
            restorePlayerButtonsOrder()

            updateDefaultValues()
            addNewDefaultButtons()

            // High-bitrate formats have no opt-in setting anymore: always unlocked (the legacy
            // iOS HLS fetch in MediaServiceCore keys off this flag)
            val mediaServiceData = MediaServiceData.instance()
            if (!mediaServiceData.isFormatEnabled(MediaServiceData.FORMATS_EXTENDED_HLS)) {
                mediaServiceData.setFormatEnabled(MediaServiceData.FORMATS_EXTENDED_HLS, true)
            }
        } finally {
            isRestoring = false
        }
    }

    fun persistNow() {
        pendingSave.post()
    }

    private fun persistUnlessRestoring() {
        if (!isRestoring) {
            persistData()
        }
    }

    private fun persistData() {
        pendingSave.post()
    }

    private fun persistDataInt() {
        prefs.setProfileData(
            VIDEO_PLAYER_TWEAKS_DATA,
            Helpers.mergeData(
                isAmlogicFixEnabled, isAmazonFrameDropFixEnabled, isSnappingToVsyncDisabled,
                isProfileLevelCheckSkipped, isSWDecoderForced, isTextureViewEnabled,
                null, isSetOutputSurfaceWorkaroundEnabled, isAudioSyncFixEnabled, isKeepFinishedActivityEnabled, isHlsStreamsForced,
                isPlaybackNotificationsDisabled, isTunneledPlaybackEnabled, playerButtons,
                null, isAltPresetsEnabled, isRememberPositionOfShortVideosEnabled, isSuggestionsDisabled,
                isAvcOverVp9Preferred, isChatPlacedLeft, isRealChannelIconEnabled, pixelRatio, isQualityInfoBitrateEnabled,
                isSpeedButtonOldBehaviorEnabled, isButtonLongClickEnabled, isLongSpeedListEnabled, playerDataSource, isAllFormatsUnlocked,
                isDashUrlStreamsForced, null, isBufferOnStreamsDisabled, isSectionPlaylistEnabled,
                null, null, isUIAnimationsEnabled, isLikesCounterEnabled, isChapterNotificationEnabled,
                null, null, isPlayerUiOnNextEnabled, isPlayerAutoVolumeEnabled, isSyncRowButtonIndexEnabled,
                isUnsafeAudioFormatsEnabled, null, isLoopShortsEnabled, isQuickSkipShortsEnabled, isRememberPositionOfLiveVideosEnabled,
                isOculusQuestFixEnabled, null, isExtraLongSpeedListEnabled, isQuickSkipVideosEnabled, isNetworkErrorFixingDisabled, isCommentsPlacedLeft,
                null, isAudioFocusEnabled, isDontResizeVideoToFitDialogEnabled, isSuggestionsHorizontallyScrolled,
                isQuickSkipShortsAltEnabled, isQuickSkipVideosAltEnabled, isAudioTimeStretchingEnabled, isQueueRespectsPlaybackMode, null,
                null, isQuickSkipChaptersEnabled
            )
        )
        prefs.setProfileData(PLAYER_BUTTONS2_DATA, Helpers.mergeData(playerButtons2))
        prefs.setProfileData(PLAYER_BUTTONS_ORDER_DATA, mergePlayerButtonsOrder())
    }

    private fun updateDefaultValues() {
        // Enable only certain buttons (not all, like it was)
        if (playerButtons ushr 30 == 1) { // check leftmost bit (old format)
            val bits = 32 - 24
            playerButtons = playerButtons shl bits ushr bits // remove auto enabled bits
        }
    }

    /**
     * A button on by default that came after the account's buttons were saved is turned on, once: turned off afterwards, it stays
     * off. The buttons not saved yet are the defaults, which have it already.
     */
    private fun addNewDefaultButtons() {
        var added = toLong(
            Helpers.parseInt(prefs.getProfileData(PLAYER_BUTTONS_ADDED_DATA), 0),
            Helpers.parseInt(prefs.getProfileData(PLAYER_BUTTONS2_ADDED_DATA), 0)
        )
        val newButtons = PLAYER_BUTTONS_NEW_DEFAULT and added.inv()

        if (newButtons == 0L) {
            return
        }

        val buttons = playerButtonsValue() or newButtons

        // Saved before it's marked as added: cut short in between, it's turned on again next time
        if (buttons != playerButtonsValue()) {
            storePlayerButtons(buttons)
            persistDataInt()
        }

        added = added or newButtons

        if (newButtons.toInt() != 0) {
            prefs.setProfileData(PLAYER_BUTTONS_ADDED_DATA, added.toInt().toString())
        }

        if (newButtons.ushr(32).toInt() != 0) {
            prefs.setProfileData(PLAYER_BUTTONS2_ADDED_DATA, added.ushr(32).toInt().toString())
        }
    }

    override fun onProfileChanged() {
        pendingSave.cancel()
        restoreData()
    }

    override fun persistPendingData() {
        pendingSave.flush()
    }

    override fun onProfileDataSynced(keys: Set<String>) {
        if (keys.contains(VIDEO_PLAYER_TWEAKS_DATA) || keys.contains(PLAYER_BUTTONS2_DATA) || keys.contains(PLAYER_BUTTONS_ORDER_DATA)) {
            onProfileChanged()
        }
    }

    companion object {
        const val VIDEO_PLAYER_TWEAKS_DATA = "video_player_tweaks_data"
        const val PLAYER_DATA_SOURCE_DEFAULT = 0
        const val PLAYER_DATA_SOURCE_OKHTTP = 1
        const val PLAYER_DATA_SOURCE_CRONET = 2

        val PLAYER_BUTTON_SEARCH = 1 shl 1

        // public static final int PLAYER_BUTTON_SCREEN_OFF = 1 << 3;
        val PLAYER_BUTTON_PLAYBACK_QUEUE = 1 shl 4

        val PLAYER_BUTTON_VIDEO_SPEED = 1 shl 5

        val PLAYER_BUTTON_OPEN_CHANNEL = 1 shl 7

        val PLAYER_BUTTON_SUBTITLES = 1 shl 8

        val PLAYER_BUTTON_SUBSCRIBE = 1 shl 9

        val PLAYER_BUTTON_LIKE = 1 shl 10

        val PLAYER_BUTTON_DISLIKE = 1 shl 11

        val PLAYER_BUTTON_ADD_TO_PLAYLIST = 1 shl 12

        val PLAYER_BUTTON_PLAY_PAUSE = 1 shl 13

        val PLAYER_BUTTON_REPEAT_MODE = 1 shl 14

        val PLAYER_BUTTON_NEXT = 1 shl 15

        val PLAYER_BUTTON_PREVIOUS = 1 shl 16

        val PLAYER_BUTTON_HIGH_QUALITY = 1 shl 17

        val PLAYER_BUTTON_VIDEO_INFO = 1 shl 18

        val PLAYER_BUTTON_SEEK_INTERVAL = 1 shl 20

        val PLAYER_BUTTON_CHAT = 1 shl 22

        val PLAYER_BUTTON_SOUND_OFF = 1 shl 25

        val PLAYER_BUTTON_AFR = 1 shl 26

        val PLAYER_BUTTON_NEXT_FRAME = 1 shl 28

        val PLAYER_BUTTON_TIMESTAMPS = 1 shl 29

        // NOTE: 1 << 30 marks the old format (see updateDefaultValues). 1 << 3 may still be on in the old values. 1 << 31 is the sign. So
        // the buttons after 1 << 29 are in the second field, from 1L << 32 (see PLAYER_BUTTONS2_DATA).
        val PLAYER_BUTTON_VIDEO_LINKS = 1L shl 32

        /**
         * Turns the auto-hide of the top right corner clocks on or off for the video playing (see PlayerUIController). Turned on and
         * off in Time options too, not on by default. Shown only while one of the corner clocks is.
         */
        val PLAYER_BUTTON_CLOCKS = 1L shl 33

        /**
         * Turns the video track off and on (see PlayerUIController#applyAudioOnly): its formats aren't downloaded while it's off. Not on by
         * default.
         */
        val PLAYER_BUTTON_AUDIO_ONLY = 1L shl 34

        val PLAYER_BUTTON_DEFAULT: Long = (
            PLAYER_BUTTON_SEARCH or PLAYER_BUTTON_VIDEO_SPEED
                or PLAYER_BUTTON_OPEN_CHANNEL or PLAYER_BUTTON_SUBTITLES or PLAYER_BUTTON_PLAY_PAUSE or PLAYER_BUTTON_HIGH_QUALITY
                or PLAYER_BUTTON_VIDEO_INFO or PLAYER_BUTTON_CHAT or PLAYER_BUTTON_TIMESTAMPS
            ).toLong()

        /**
         * The buttons on by default that came after the buttons were first saved: the saved ones don't have them (see addNewDefaultButtons).
         * Not Video links: the second field came with it, so a saved one has it already (turned off, if it's off). Its mark isn't synced,
         * so with it here an account's off from another device would be turned on again where the account wasn't loaded yet.
         */
        private val PLAYER_BUTTONS_NEW_DEFAULT: Long = PLAYER_BUTTON_TIMESTAMPS.toLong()

        /**
         * Which of the first field's [.PLAYER_BUTTONS_NEW_DEFAULT] were turned on already. Kept apart from
         * [.VIDEO_PLAYER_TWEAKS_DATA]: SmartTube adds its values at the end of that one.
         */
        const val PLAYER_BUTTONS_ADDED_DATA = "player_buttons_added_data"

        /**
         * The second field of the buttons, from 1L << 32: the first is an int of [.VIDEO_PLAYER_TWEAKS_DATA], which SmartTube shares
         */
        const val PLAYER_BUTTONS2_DATA = "player_buttons2_data"

        /**
         * Which of the second field's [.PLAYER_BUTTONS_NEW_DEFAULT] were turned on already. Not with the first field's: a version
         * before the second field reads that one as an int.
         */
        const val PLAYER_BUTTONS2_ADDED_DATA = "player_buttons2_added_data"

        /**
         * The order of the buttons of each player, at its index (see [PlayerButtons.PLAYER_CLASSIC]): empty while it was never
         * changed
         */
        const val PLAYER_BUTTONS_ORDER_DATA = "player_buttons_order_data"

        private fun toLong(first: Int, second: Int): Long = (first.toLong() and 0xFFFFFFFFL) or (second.toLong() shl 32)
    }
}
