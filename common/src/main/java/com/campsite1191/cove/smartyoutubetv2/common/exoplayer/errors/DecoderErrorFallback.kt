package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.errors

import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.ExoFormatItem
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.FormatItem
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.TrackSelectorUtil
import java.util.Locale

/**
 * Formats to go on with when a decoder keeps failing (see MediaCodecRenderer.DecoderErrorException): the ones most devices decode,
 * AVC for the video and AAC (mp4a) for the audio.
 */
object DecoderErrorFallback {
    // Width, height. A size down each step, 1080p is the largest AVC on YouTube.
    private val AVC_SIZES = arrayOf(
        intArrayOf(1920, 1080),
        intArrayOf(1280, 720),
        intArrayOf(854, 480),
        intArrayOf(640, 360)
    )

    /**
     * AVC no larger than the failed format, or a size down when the failed format is AVC already.
     *
     * @return null when there's no smaller AVC to go on with
     */
    @JvmStatic
    fun getVideoFormat(failed: Format?): FormatItem? {
        if (failed == null) {
            return null
        }

        val isAvc = MimeTypes.VIDEO_H264 == failed.sampleMimeType
        val height = TrackSelectorUtil.getRealHeight(failed).takeIf { it != -1 }
            ?: if (isAvc) AVC_SIZES[0][1] else Int.MAX_VALUE

        for (size in AVC_SIZES) {
            if (if (isAvc) size[1] < height else size[1] <= height) {
                // The fps is a limit, so 30 fps videos match too
                return ExoFormatItem.fromVideoSpec(String.format(Locale.US, "%d,%d,60,avc", size[0], size[1]), false)
            }
        }

        return null
    }

    /**
     * AAC in the given language, unless the failed format is AAC already.
     *
     * @param language language of the audio format in use, null for the default one
     * @return null when there's nothing else to go on with
     */
    @JvmStatic
    fun getAudioFormat(failed: Format?, language: String?): FormatItem? {
        if (failed == null || MimeTypes.AUDIO_AAC == failed.sampleMimeType) {
            return null
        }

        return ExoFormatItem.fromAudioSpecs(String.format("mp4a,%s", language))
    }
}
