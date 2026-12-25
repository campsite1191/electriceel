package com.campsite1191.cove.playback.exoplayer.selector

import androidx.media3.common.Format
import com.campsite1191.cove.util.helpers.Helpers

/**
 * The quality line of the modern player: the speed, the video quality and the audio quality.
 */
class TrackInfoFormatter {
    private var resolutionStr: String? = null
    private var fpsStr: String? = null
    private var bitrateStr: String? = null
    private var hdrStr: String? = null
    private var speedStr: String? = null
    private var channelsStr: String? = null
    private var highBitrateStr: String? = null
    private var srStr: String? = null
    private var videoCodecStr: String? = null
    private var audioCodecStr: String? = null
    private var audioBitrateStr: String? = null
    private var drcStr: String? = null
    private var vbStr: String? = null

    fun applyFormat(format: Format?) {
        format ?: return

        if (TrackSelectorUtil.isVideo(format)) {
            updateVideoFormat(format)
        } else if (TrackSelectorUtil.isAudio(format)) {
            updateAudioFormat(format)
        }
    }

    fun updateVideoFormat(format: Format?) {
        if (format == null) {
            return
        }

        resolutionStr = TrackSelectorUtil.getShortResolutionLabel(format)

        val fpsNum = extractFps(format)
        fpsStr = if (fpsNum == 0) "" else fpsNum.toString()

        videoCodecStr = TrackSelectorUtil.extractCodec(format)
        bitrateStr = TrackSelectorUtil.buildBitrateString(format)

        hdrStr = TrackSelectorUtil.buildHDRString(format)

        highBitrateStr = TrackSelectorUtil.buildHighBitrateMark(format)
        srStr = TrackSelectorUtil.buildSrMark(format)
    }

    fun updateAudioFormat(format: Format?) {
        if (format == null) {
            return
        }

        audioCodecStr = buildAudioCodec(format)
        audioBitrateStr = buildAudioBitrate(format)
        channelsStr = TrackSelectorUtil.buildChannels(format)

        drcStr = TrackSelectorUtil.buildDrcMark(format)
        vbStr = TrackSelectorUtil.buildVbMark(format)
    }

    fun updateSpeed(speed: Float) {
        speedStr = if (speed != 1.0f) Helpers.formatFloat(speed.toDouble()) + "x" else ""
    }

    /**
     * A new video's tracks: no label of the previous one, e.g. its audio when this one has none
     */
    fun resetFormats() {
        resolutionStr = null
        fpsStr = null
        videoCodecStr = null
        bitrateStr = null
        hdrStr = null
        highBitrateStr = null
        srStr = null
        audioCodecStr = null
        audioBitrateStr = null
        channelsStr = null
        drcStr = null
        vbStr = null
    }

    /**
     * Speed, video quality and audio quality, e.g. `1.25x · 1080p60 AVC 8.5Mbps · Opus 128kbps`.
     * Video and audio are told the same way: codec, then bitrate.
     */
    val qualityLabelValue: String get() = join(" • ", speedStr, buildVideoLabel(), buildAudioLabel())

    private fun buildVideoLabel(): String {
        val resolution = resolutionStr ?: ""
        val fps = fpsStr ?: ""
        // A height label (1080) takes its "p" before the fps, a prefix one (4K) doesn't: 1080p24, 4K60
        val isHeight = resolution.isNotEmpty() && resolution.all(Char::isDigit)
        val video = if (isHeight) resolution + "p" + fps else resolution + fps

        return join(" ", video, videoCodecStr?.uppercase(), bitrateStr, hdrStr, highBitrateStr, srStr)
    }

    private fun buildAudioLabel(): String = join(" ", audioCodecStr, audioBitrateStr, channelsStr, drcStr, vbStr)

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

        private fun extractFps(format: Format): Int = if (format.frameRate == Format.NO_VALUE.toFloat()) 0 else Math.round(format.frameRate)
    }
}
