package com.campsite1191.cove.smartyoutubetv2.common.exoplayer

import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil.DecoderQueryException

object ExoUtils {
    private var videoDecoder: String? = null

    @JvmStatic
    fun isPlaying(player: ExoPlayer?): Boolean = player?.isPlaying ?: false

    @JvmStatic
    fun isLoading(player: ExoPlayer?): Boolean = player?.isLoading() ?: false

    @JvmStatic
    fun isBuffering(player: ExoPlayer?): Boolean = player?.playbackState == Player.STATE_BUFFERING

    @JvmStatic
    fun getCapsDecoderInfo(mimeType: String?): MediaCodecInfo? {
        if (mimeType == null) {
            return null
        }

        return try {
            MediaCodecUtil.getDecoderInfo(mimeType, false, false)
        } catch (e: DecoderQueryException) {
            e.printStackTrace()
            null
        }
    }

    @JvmStatic
    fun updateVideoDecoderInfo(codecInfo: MediaCodecInfo?) {
        if (codecInfo == null) {
            return
        }

        videoDecoder = codecInfo.name
    }

    @JvmStatic
    fun getVideoDecoderName(): String? = videoDecoder
}
