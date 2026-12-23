package com.campsite1191.cove.playback.exoplayer

import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil.DecoderQueryException

object ExoUtils {
    private var videoDecoder: String? = null

        fun isPlaying(player: ExoPlayer?): Boolean = player?.isPlaying ?: false

        fun isLoading(player: ExoPlayer?): Boolean = player?.isLoading() ?: false

        fun isBuffering(player: ExoPlayer?): Boolean = player?.playbackState == Player.STATE_BUFFERING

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

        fun updateVideoDecoderInfo(codecInfo: MediaCodecInfo?) {
        if (codecInfo == null) {
            return
        }

        videoDecoder = codecInfo.name
    }

        fun getVideoDecoderName(): String? = videoDecoder
}
