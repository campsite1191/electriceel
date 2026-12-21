package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.track

import androidx.media3.common.Format
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.TrackSelectorManager
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.TrackSelectorUtil

/**
 * A candidate track of a renderer: its format and where it sits in the renderer's track groups.
 * The fields are public for the Java side (see @JvmField), which sets and reads them.
 */
abstract class MediaTrack(@JvmField var rendererIndex: Int) {
    @JvmField var format: Format? = null
    @JvmField var groupIndex: Int = -1
    @JvmField var trackIndex: Int = -1
    @JvmField var isSelected: Boolean = false
    @JvmField var isSaved: Boolean = false
    @JvmField var isPreset: Boolean = false

    abstract fun compare(track2: MediaTrack?): Int
    abstract fun inBounds(track2: MediaTrack?): Int

    fun isEmpty(): Boolean = groupIndex == -1 && trackIndex == -1

    fun getWidth(): Int = format?.width ?: -1

    fun getHeight(): Int = format?.height ?: -1

    fun isVP9Codec(): Boolean = format != null && isVP9Codec(format!!.codecs)

    fun isAV1Codec(): Boolean = format != null && isAV1Codec(format!!.codecs)

    fun isMP4ACodec(): Boolean = format != null && isMP4ACodec(format!!.codecs)

    companion object {
        private const val BITRATE_DIFF_PERCENTS = 7
        private const val VP9_WEIGHT = 31
        private const val AVC_WEIGHT = 28
        private const val AV1_WEIGHT = 14

        @JvmStatic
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

        @JvmStatic
        fun forRendererIndex(rendererIndex: Int): MediaTrack? = when (rendererIndex) {
            TrackSelectorManager.RENDERER_INDEX_VIDEO -> VideoTrack(rendererIndex)
            TrackSelectorManager.RENDERER_INDEX_AUDIO -> AudioTrack(rendererIndex)
            TrackSelectorManager.RENDERER_INDEX_SUBTITLE -> SubtitleTrack(rendererIndex)
            else -> null
        }

        @JvmStatic
        protected fun bitrateLessOrEquals(bitrate1: Int, bitrate2: Int): Boolean {
            if (bitrate1 == -1 || bitrate2 == -1) {
                return true
            }

            return bitrate1 <= bitrate2 || bitrateAlmostEquals(bitrate1, bitrate2)
        }

        private fun bitrateAlmostEquals(bitrate1: Int, bitrate2: Int): Boolean =
            bitrate1 == bitrate2 || Math.abs(bitrate2 - bitrate1) < (bitrate2 / 100 * BITRATE_DIFF_PERCENTS)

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

        @JvmStatic
        fun codecEquals(track1: MediaTrack?, track2: MediaTrack?): Boolean {
            if (track1 == null || track2 == null) {
                return false
            }

            return codecEquals(track1.format, track2.format)
        }

        @JvmStatic
        fun bitrateEquals(track1: MediaTrack?, track2: MediaTrack?): Boolean {
            if (track1 == null || track2 == null) {
                return false
            }

            return bitrateEquals(track1.format, track2.format)
        }

        @JvmStatic
        fun preferByBitrate(track1: MediaTrack?, track2: MediaTrack?): Boolean {
            if (track1 == null || track2 == null) {
                return false
            }

            return preferByBitrate(track1.format, track2.format)
        }

        @JvmStatic
        fun getCodecWeight(track: MediaTrack?): Int {
            if (track == null || track.format == null) {
                return 0
            }

            return getCodecWeight(track.format!!.codecs)
        }

        @JvmStatic
        fun getCodecWeight(codec: String?): Int =
            if (isVP9Codec(codec)) VP9_WEIGHT else if (isAVCCodec(codec)) AVC_WEIGHT else if (isAV1Codec(codec)) AV1_WEIGHT else 0

        @JvmStatic
        fun preferByCodec(prevTrack: MediaTrack, nextTrack: MediaTrack): Boolean =
            getCodecWeight(prevTrack) - getCodecWeight(nextTrack) > 0

        /**
         * Audio variants: original, DRC, voice boost
         */
        @JvmStatic
        fun preferByVariant(origin: MediaTrack, prevTrack: MediaTrack, nextTrack: MediaTrack): Boolean {
            if (origin !is AudioTrack) {
                return true
            }

            val preferByDrc = preferByFlag(TrackSelectorUtil.isDrc(origin.format),
                TrackSelectorUtil.isDrc(prevTrack.format), TrackSelectorUtil.isDrc(nextTrack.format))
            val preferByVb = preferByFlag(TrackSelectorUtil.isVb(origin.format),
                TrackSelectorUtil.isVb(prevTrack.format), TrackSelectorUtil.isVb(nextTrack.format))

            return preferByDrc && preferByVb
        }

        private fun preferByFlag(isOrigin: Boolean, isPrev: Boolean, isNext: Boolean): Boolean =
            (isOrigin == isNext) || (isPrev == isNext)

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
