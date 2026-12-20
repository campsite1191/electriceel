package com.campsite1191.cove.smartyoutubetv2.common.misc

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.prefs.MusicAutoplayData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerData

/**
 * Music autoplay: with it on, music videos have their own playback mode (see MusicAutoplayData) and the other videos keep
 * the one of PlayerData. The player button shows and changes the mode of the video playing.<br></br>
 * With it off (the default) or without the user's own Data API key, every video has the playback mode of PlayerData.<br></br>
 * A video is music once its category is known (see VideoCategoryManager.isMusic). Until then it has the mode of the other videos.
 */
class MusicAutoplayManager private constructor() {
    companion object {
        @JvmStatic
        fun isEnabled(context: Context?): Boolean {
            return MusicAutoplayData.instance(context).isEnabled && VideoCategoryManager.isAvailable()
        }

        /**
         * The video has the playback mode of the music videos
         */
        @JvmStatic
        fun isMusicVideo(context: Context?, video: Video?): Boolean {
            return video != null && isEnabled(context) && VideoCategoryManager.instance(context).isMusic(video.videoId)
        }

        /**
         * @return one of PlayerConstants.PLAYBACK_MODE_*, the one of the other videos when the video is null
         */
        @JvmStatic
        fun getPlaybackMode(context: Context?, video: Video?): Int {
            return if (isMusicVideo(context, video)) MusicAutoplayData.instance(context).musicPlaybackMode
            else PlayerData.instance(context).getPlaybackMode()
        }

        /**
         * Sets the mode of the music videos when the video is one, the one of the other videos otherwise
         */
        @JvmStatic
        fun setPlaybackMode(context: Context?, video: Video?, mode: Int) {
            if (isMusicVideo(context, video)) {
                MusicAutoplayData.instance(context).musicPlaybackMode = mode
            } else {
                PlayerData.instance(context).setPlaybackMode(mode)
            }
        }
    }
}
