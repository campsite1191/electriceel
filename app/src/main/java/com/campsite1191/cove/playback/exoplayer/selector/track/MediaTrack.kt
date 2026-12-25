package com.campsite1191.cove.playback.exoplayer.selector.track

import androidx.media3.common.Format
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import com.campsite1191.cove.playback.exoplayer.selector.TrackSelectorManager
import com.campsite1191.cove.playback.exoplayer.selector.TrackSelectorUtil
import com.campsite1191.cove.util.helpers.Helpers

/**
 * A candidate track of a renderer: its format and where it sits in the renderer's track groups.
 * The fields are public for the Java side (see ), which sets and reads them.
 */
abstract class MediaTrack(var rendererIndex: Int) {
    var format: Format? = null

    var groupIndex: Int = -1

    var trackIndex: Int = -1

    var isSelected: Boolean = false

    var isSaved: Boolean = false

    var isPreset: Boolean = false

    abstract fun compare(track2: MediaTrack?): Int
    abstract fun inBounds(track2: MediaTrack?): Int

    fun isEmpty(): Boolean = groupIndex == -1 && trackIndex == -1

    val widthProp: Int get() = format?.width ?: -1

    val heightProp: Int get() = format?.height ?: -1

    fun isVP9Codec(): Boolean = format != null && isVP9Codec(requireNotNull(format).codecs)

    fun isAV1Codec(): Boolean = format != null && isAV1Codec(requireNotNull(format).codecs)

    fun isMP4ACodec(): Boolean = format != null && isMP4ACodec(requireNotNull(format).codecs)

    companion object {
        private const val BITRATE_DIFF_PERCENTS = 7
        private const val VP9_WEIGHT = 31
        private const val AVC_WEIGHT = 28
        private const val AV1_WEIGHT = 14

        fun from(rendererIndex: Int, groups: TrackGroupArray?, definition: ExoTrackSelection.Definition?): MediaTrack? {
            val mediaTrack = forRendererIndex(rendererIndex) ?: return null
            val tracks = definition?.tracks ?: return null

            if (groups == null || tracks.isEmpty()) {
                return null
            }

            mediaTrack.groupIndex = groups.indexOf(definition.group)
            mediaTrack.trackIndex = tracks[0]

            return mediaTrack
        }

        fun forRendererIndex(rendererIndex: Int): MediaTrack? = when (rendererIndex) {
            TrackSelectorManager.RENDERER_INDEX_VIDEO -> VideoTrack(rendererIndex)
            TrackSelectorManager.RENDERER_INDEX_AUDIO -> AudioTrack(rendererIndex)
            TrackSelectorManager.RENDERER_INDEX_SUBTITLE -> SubtitleTrack(rendererIndex)
            else -> null
        }

        internal fun bitrateLessOrEquals(bitrate1: Int, bitrate2: Int): Boolean {
            if (bitrate1 == -1 || bitrate2 == -1) {
                return true
            }

            return bitrate1 <= bitrate2 || bitrateAlmostEquals(bitrate1, bitrate2)
        }

        private fun bitrateAlmostEquals(bitrate1: Int, bitrate2: Int): Boolean = bitrate1 == bitrate2 || Math.abs(bitrate2 - bitrate1) < (bitrate2 / 100 * BITRATE_DIFF_PERCENTS)

        private fun codecEquals(codecs1: String?, codecs2: String?): Boolean {
            if (codecs1 == null || codecs2 == null) {
                return false
            }

            return Helpers.equals(TrackSelectorUtil.codecNameShort(codecs1), TrackSelectorUtil.codecNameShort(codecs2))
        }

        private fun codecEquals(format1: Format?, format2: Format?): Boolean {
            if (format1 == null || format2 == null) {
                return false
            }

            return codecEquals(format1.codecs, format2.codecs)
        }

        private fun bitrateEquals(format1: Format?, format2: Format?): Boolean {
            if (format1 == null || format2 == null) {
                return false
            }

            return format1.bitrate == format2.bitrate
        }

        private fun preferByBitrate(format1: Format?, format2: Format?): Boolean {
            if (format1 == null) {
                return false
            }

            if (format2 == null) {
                return true
            }

            if (!codecEquals(format1, format2)) {
                return true
            }

            return format1.bitrate > format2.bitrate
        }

        fun codecEquals(track1: MediaTrack?, track2: MediaTrack?): Boolean {
            if (track1 == null || track2 == null) {
                return false
            }

            return codecEquals(track1.format, track2.format)
        }

        fun bitrateEquals(track1: MediaTrack?, track2: MediaTrack?): Boolean {
            if (track1 == null || track2 == null) {
                return false
            }

            return bitrateEquals(track1.format, track2.format)
        }

        fun preferByBitrate(track1: MediaTrack?, track2: MediaTrack?): Boolean {
            if (track1 == null || track2 == null) {
                return false
            }

            return preferByBitrate(track1.format, track2.format)
        }

        fun getCodecWeight(track: MediaTrack?): Int {
            if (track == null || track.format == null) {
                return 0
            }

            return getCodecWeight(requireNotNull(track.format).codecs)
        }

        fun getCodecWeight(codec: String?): Int = if (isVP9Codec(codec)) {
            VP9_WEIGHT
        } else if (isAVCCodec(codec)) {
            AVC_WEIGHT
        } else if (isAV1Codec(codec)) {
            AV1_WEIGHT
        } else {
            0
        }

        fun preferByCodec(prevTrack: MediaTrack, nextTrack: MediaTrack): Boolean = getCodecWeight(prevTrack) - getCodecWeight(nextTrack) > 0

        /**
         * Audio variants: original, DRC, voice boost
         */
        fun preferByVariant(origin: MediaTrack, prevTrack: MediaTrack, nextTrack: MediaTrack): Boolean {
            if (origin !is AudioTrack) {
                return true
            }

            val preferByDrc = preferByFlag(
                TrackSelectorUtil.isDrc(origin.format),
                TrackSelectorUtil.isDrc(prevTrack.format),
                TrackSelectorUtil.isDrc(nextTrack.format)
            )
            val preferByVb = preferByFlag(
                TrackSelectorUtil.isVb(origin.format),
                TrackSelectorUtil.isVb(prevTrack.format),
                TrackSelectorUtil.isVb(nextTrack.format)
            )

            return preferByDrc && preferByVb
        }

        private fun preferByFlag(isOrigin: Boolean, isPrev: Boolean, isNext: Boolean): Boolean = (isOrigin == isNext) || (isPrev == isNext)

        private fun isVP9Codec(codec: String?): Boolean {
            if (codec == null) {
                return false
            }

            return Helpers.containsAny(codec.lowercase(), "vp9", "vp09")
        }

        private fun isAVCCodec(codec: String?): Boolean = codec?.lowercase()?.contains("avc") == true

        private fun isAV1Codec(codec: String?): Boolean = codec?.lowercase()?.contains("av01") == true

        private fun isMP4ACodec(codec: String?): Boolean = codec?.lowercase()?.contains("mp4a") == true
    }
}
