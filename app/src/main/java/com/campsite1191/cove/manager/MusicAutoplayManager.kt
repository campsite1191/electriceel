package com.campsite1191.cove.manager

import android.content.Context
import com.campsite1191.cove.di.VideoCategoryEntryPoint
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.config.prefs.MusicAutoplayData
import com.campsite1191.cove.config.prefs.PlayerData
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Music autoplay: with it on, music videos have their own playback mode (see MusicAutoplayData) and the other videos keep
 * the one of PlayerData. The player button shows and changes the mode of the video playing.<br></br>
 * With it off (the default) or without the user's own Data API key, every video has the playback mode of PlayerData.<br></br>
 * A video is music once its category is known (see VideoCategoryManager.isMusic). Until then it has the mode of the other videos.
 */
@Singleton
class MusicAutoplayManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val playerData: PlayerData,
) {
    fun isEnabled(): Boolean {
        return MusicAutoplayData.instance(context).isEnabled && VideoCategoryManager.isAvailable()
    }

    /**
     * The video has the playback mode of the music videos
     */
    fun isMusicVideo(video: Video?): Boolean {
        return video != null && isEnabled() && VideoCategoryEntryPoint.from(context).isMusic(video.videoId)
    }

    /**
     * @return one of PlayerConstants.PLAYBACK_MODE_*, the one of the other videos when the video is null
     */
    fun getPlaybackMode(video: Video?): Int {
        return if (isMusicVideo(video)) MusicAutoplayData.instance(context).musicPlaybackMode
        else playerData.playbackMode
    }

    /**
     * Sets the mode of the music videos when the video is one, the one of the other videos otherwise
     */
    fun setPlaybackMode(video: Video?, mode: Int) {
        if (isMusicVideo(video)) {
            MusicAutoplayData.instance(context).musicPlaybackMode = mode
        } else {
            playerData.setPlaybackMode(mode)
        }
    }
}
