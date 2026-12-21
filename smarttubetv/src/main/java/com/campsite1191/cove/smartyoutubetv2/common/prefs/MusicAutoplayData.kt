package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.manager.PlayerConstants
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataSaverBase

/**
 * Music autoplay: music videos have their own playback mode, the other videos keep the one of PlayerData (see MusicAutoplayManager).<br></br>
 * Only with the user's own Data API key (see VideoCategoryManager.isAvailable). The values are kept without one.<br></br>
 * Each account has its own values.
 */
class MusicAutoplayData private constructor(context: Context) :
    // Saved right away: a save still pending when the account changes is dropped
    DataSaverBase(context, true, true) {
    var isEnabled: Boolean
        get() = getBoolean(ENABLED_INDEX)
        set(enable) = setBoolean(ENABLED_INDEX, enable)

    /**
     * One of PlayerConstants.PLAYBACK_MODE_*. Plays the videos continuously until one is picked.
     */
    var musicPlaybackMode: Int
        get() {
            val mode = getInt(MUSIC_PLAYBACK_MODE_INDEX, DEFAULT_MUSIC_PLAYBACK_MODE)

            return if (mode in PlayerConstants.PLAYBACK_MODE_PAUSE..PlayerConstants.PLAYBACK_MODE_REVERSE_LIST) {
                mode
            } else {
                DEFAULT_MUSIC_PLAYBACK_MODE
            }
        }
        set(mode) = setInt(MUSIC_PLAYBACK_MODE_INDEX, mode)

    companion object {
        // Music plays on, as the option says, until the player button of a music video picks another mode
        private val DEFAULT_MUSIC_PLAYBACK_MODE = PlayerConstants.PLAYBACK_MODE_ALL

        // Storage layout. Don't change: the values are saved by index.
        private const val ENABLED_INDEX = 0
        private const val MUSIC_PLAYBACK_MODE_INDEX = 1 // one of PlayerConstants.PLAYBACK_MODE_*

        private var instance: MusicAutoplayData? = null

        @JvmStatic
        fun instance(context: Context?): MusicAutoplayData =
            instance ?: MusicAutoplayData(checkNotNull(context)).also { instance = it }

        /**
         * The next instance reads the saved values again
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            instance = null
        }
    }
}
