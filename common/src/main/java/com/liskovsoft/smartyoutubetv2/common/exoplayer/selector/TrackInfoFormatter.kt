package com.liskovsoft.smartyoutubetv2.common.exoplayer.selector

import androidx.media3.common.Format
import com.liskovsoft.sharedutils.helpers.Helpers

/**
 * The quality line of the modern player: the speed, the video quality and the audio quality.
 */
class TrackInfoFormatter {
    private var mResolutionStr: String? = null
    private var mFpsStr: String? = null
    private var mBitrateStr: String? = null
    private var mHdrStr: String? = null
    private var mSpeedStr: String? = null
    private var mChannelsStr: String? = null
    private var mHighBitrateStr: String? = null
    private var mSrStr: String? = null
    private var mAudioCodecStr: String? = null
    private var mAudioBitrateStr: String? = null
    private var mEnableBitrate = false
    private var mDrcStr: String? = null
    private var mVbStr: String? = null

    fun setFormat(format: Format?) {
        if (TrackSelectorUtil.isVideo(format)) {
            setVideoFormat(format)
        } else if (TrackSelectorUtil.isAudio(format)) {
            setAudioFormat(format)
        }
    }

    fun setVideoFormat(format: Format?) {
        if (format == null) {
            return
        }

        mResolutionStr = TrackSelectorUtil.getShortResolutionLabel(format)

        val fpsNum = extractFps(format)
        mFpsStr = if (fpsNum == 0) "" else fpsNum.toString()

        if (mEnableBitrate) {
            val bitrate = TrackSelectorUtil.extractBitrate(format, 0)
            mBitrateStr = if (bitrate.isEmpty()) "" else bitrate.uppercase() + "Mb"
        } else {
            mBitrateStr = ""
        }

        mHdrStr = TrackSelectorUtil.buildHDRString(format)

        mHighBitrateStr = TrackSelectorUtil.buildHighBitrateMark(format)
        mSrStr = TrackSelectorUtil.buildSrMark(format)
    }

    fun setAudioFormat(format: Format?) {
        if (format == null) {
            return
        }

        mAudioCodecStr = buildAudioCodec(format)
        mAudioBitrateStr = buildAudioBitrate(format)
        mChannelsStr = TrackSelectorUtil.buildChannels(format)

        mDrcStr = TrackSelectorUtil.buildDrcMark(format)
        mVbStr = TrackSelectorUtil.buildVbMark(format)
    }

    fun setSpeed(speed: Float) {
        mSpeedStr = if (speed != 1.0f) Helpers.formatFloat(speed.toDouble()) + "x" else ""
    }

    /**
     * A new video's tracks: no label of the previous one, e.g. its audio when this one has none
     */
    fun resetFormats() {
        mResolutionStr = null
        mFpsStr = null
        mBitrateStr = null
        mHdrStr = null
        mHighBitrateStr = null
        mSrStr = null
        mAudioCodecStr = null
        mAudioBitrateStr = null
        mChannelsStr = null
        mDrcStr = null
        mVbStr = null
    }

    /**
     * Speed, video quality and audio quality, e.g. `1.25x · 1080p60 HDR · Opus 128kbps`.
     */
    fun getQualityLabel(): String = join(" · ", mSpeedStr, buildVideoLabel(), buildAudioLabel())

    private fun buildVideoLabel(): String {
        val resolution = mResolutionStr ?: ""
        val fps = mFpsStr ?: ""
        // A height label (1080) takes its "p" before the fps, a prefix one (4K) doesn't: 1080p24, 4K60
        val isHeight = resolution.isNotEmpty() && resolution.all(Char::isDigit)
        val video = if (isHeight) resolution + "p" + fps else resolution + fps

        return join(" ", video, mHdrStr, mBitrateStr, mHighBitrateStr, mSrStr)
    }

    private fun buildAudioLabel(): String = join(" ", mAudioCodecStr, mAudioBitrateStr, mChannelsStr, mDrcStr, mVbStr)

    fun enableBitrate(enable: Boolean) {
        mEnableBitrate = enable
    }

    companion object {
        private fun buildAudioCodec(format: Format): String {
            val codec = TrackSelectorUtil.extractCodec(format)

            if (codec.isNullOrEmpty()) {
                return ""
            }

            return when (codec.lowercase()) {
                "mp4a" -> "AAC"
                "opus" -> "Opus"
                "ec-3", "eac3" -> "E-AC3"
                "ac-3" -> "AC3"
                "vorbis" -> "Vorbis"
                else -> codec.uppercase()
            }
        }

        private fun buildAudioBitrate(format: Format): String {
            if (format.bitrate == Format.NO_VALUE || format.bitrate <= 0) {
                return ""
            }

            return Math.round(format.bitrate / 1000f).toString() + "kbps"
        }

        private fun join(separator: String, vararg items: String?): String {
            val result = StringBuilder()

            for (item in items) {
                if (item.isNullOrEmpty()) {
                    continue
                }

                if (result.isNotEmpty()) {
                    result.append(separator)
                }

                result.append(item)
            }

            return result.toString()
        }

        private fun extractFps(format: Format): Int =
            if (format.frameRate == Format.NO_VALUE.toFloat()) 0 else Math.round(format.frameRate)
    }
}
