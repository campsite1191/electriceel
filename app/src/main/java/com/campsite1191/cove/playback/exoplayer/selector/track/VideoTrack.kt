package com.campsite1191.cove.playback.exoplayer.selector.track

import androidx.media3.common.Format
import com.campsite1191.cove.playback.exoplayer.selector.TrackSelectorUtil
import com.campsite1191.cove.util.helpers.Helpers

class VideoTrack(rendererIndex: Int) : MediaTrack(rendererIndex) {
    override fun inBounds(track2: MediaTrack?): Int {
        val format = format ?: return -1

        // NOTE: MultiFpsFormat: 25/50, 30/60. Currently no more that 720p.
        val isMultiFpsFormat = sizeLessOrEquals(format.height, 720)

        // Detect preset by id presence
        val isPreset = format.id == null

        return if (isPreset) {
            // Overcome non-standard aspect ratio by getting resolution label
            compare(track2, COMPARE_TYPE_IN_BOUNDS_PRESET)
        } else {
            compare(track2, if (isMultiFpsFormat) COMPARE_TYPE_IN_BOUNDS else COMPARE_TYPE_IN_BOUNDS_NO_FPS)
        }
    }

    override fun compare(track2: MediaTrack?): Int = compare(track2, COMPARE_TYPE_NORMAL)

    private fun compare(track2: MediaTrack?, type: Int): Int {
        val format = format ?: return -1
        val format2 = track2?.format ?: return 1

        val size1 = TrackSelectorUtil.getRealHeight(format)
        val size2 = TrackSelectorUtil.getRealHeight(format2)

        val id1 = format.id
        val id2 = format2.id
        // Low fps (e.g. 8fps) on original track could break whole comparison
        val frameRate1 = if (format.frameRate < LOW_FPS_THRESHOLD) 30f else format.frameRate
        val frameRate2 = if (format2.frameRate < LOW_FPS_THRESHOLD) 30f else format2.frameRate
        val codecs1 = format.codecs
        val codecs2 = format2.codecs
        val bitrate1 = format.bitrate
        val bitrate2 = format2.bitrate

        return when (type) {
            COMPARE_TYPE_IN_BOUNDS ->
                inBounds(id1, id2, size1, size2, frameRate1, frameRate2, codecs1, codecs2, bitrate1, bitrate2)

            COMPARE_TYPE_IN_BOUNDS_NO_FPS ->
                inBounds(id1, id2, size1, size2, -1f, -1f, codecs1, codecs2, bitrate1, bitrate2)

            COMPARE_TYPE_IN_BOUNDS_PRESET ->
                inBoundsPreset(id1, id2, size1, size2, frameRate1, frameRate2, codecs1, codecs2)

            else ->
                compare(id1, id2, size1, size2, frameRate1, frameRate2, codecs1, codecs2, bitrate1, bitrate2)
        }
    }

    private fun inBounds(
        id1: String?,
        id2: String?,
        size1: Int,
        size2: Int,
        frameRate1: Float,
        frameRate2: Float,
        codecs1: String?,
        codecs2: String?,
        bitrate1: Int,
        bitrate2: Int
    ): Int {
        // Fix same id between normal videos and shorts
        if (Helpers.equals(id1, id2) && (size1 == size2)) {
            return 0
        }

        if (sizeLessOrEquals(size2, size1) && fpsLessOrEquals(frameRate2, frameRate1)) {
            return if (TrackSelectorUtil.isHdrFormat(id1, codecs1) == TrackSelectorUtil.isHdrFormat(id2, codecs2) ||
                TrackSelectorUtil.isHdrFormat(id1, codecs1)
            ) {
                1
            } else {
                -1
            }
        }

        return -1
    }

    private fun inBoundsPreset(
        id1: String?,
        id2: String?,
        size1: Int,
        size2: Int,
        frameRate1: Float,
        frameRate2: Float,
        codecs1: String?,
        codecs2: String?
    ): Int {
        // Fix same id between normal videos and shorts
        if (Helpers.equals(id1, id2) && (size1 == size2)) {
            return 0
        }

        if (!TrackSelectorUtil.isHdrFormat(id1, codecs1) && TrackSelectorUtil.isHdrFormat(id2, codecs2)) {
            return -1
        }

        if (fpsLess(frameRate1, frameRate2)) {
            return -1
        }

        if (sizeLess(size1, size2)) {
            return -1
        }

        return 1
    }

    private fun compare(
        id1: String?,
        id2: String?,
        size1: Int,
        size2: Int,
        frameRate1: Float,
        frameRate2: Float,
        codecs1: String?,
        codecs2: String?,
        bitrate1: Int,
        bitrate2: Int
    ): Int {
        if (Helpers.equals(id1, id2)) {
            return 0
        }

        var leftScore = 0
        var rightScore = 0

        if (TrackSelectorUtil.isHdrFormat(id1, codecs1) && !TrackSelectorUtil.isHdrFormat(id2, codecs2)) {
            leftScore += 3
        } else if (TrackSelectorUtil.isHdrFormat(id2, codecs2) && !TrackSelectorUtil.isHdrFormat(id1, codecs1)) {
            rightScore += 3
        }

        if (fpsLess(frameRate1, frameRate2)) {
            rightScore += 2
        } else if (fpsLess(frameRate2, frameRate1)) {
            leftScore += 2
        }

        if (sizeLess(size1, size2)) {
            rightScore += 1
        } else if (sizeLess(size2, size1)) {
            leftScore += 1
        }

        val result = leftScore - rightScore

        return if (result == 0 && TrackSelectorUtil.codecNameShort(codecs1) == TrackSelectorUtil.codecNameShort(codecs2)) {
            bitrate1 - bitrate2
        } else {
            result
        }
    }

    companion object {
        private const val LOW_FPS_THRESHOLD = 10f
        private const val SIZE_EQUITY_THRESHOLD_PERCENT = 5
        private const val COMPARE_TYPE_IN_BOUNDS = 0
        private const val COMPARE_TYPE_IN_BOUNDS_NO_FPS = 4
        private const val COMPARE_TYPE_IN_BOUNDS_PRESET = 1
        private const val COMPARE_TYPE_NORMAL = 2

        fun sizeEquals(size1: Int, size2: Int): Boolean = sizeEquals(size1, size2, SIZE_EQUITY_THRESHOLD_PERCENT)

        fun sizeEquals(size1: Int, size2: Int, diffPercents: Int): Boolean {
            if (size1 == -1 || size2 == -1) {
                return false
            }

            val threshold = size1 / 100 * diffPercents

            return Math.abs(size1 - size2) < threshold
        }

        private fun sizeLessOrEquals(size1: Int, size2: Int): Boolean {
            if (size1 == -1 || size2 == -1) {
                return false
            }

            return size1 <= size2 || sizeEquals(size1, size2)
        }

        private fun sizeLess(size1: Int, size2: Int): Boolean {
            if (size1 == -1 || size2 == -1) {
                return false
            }

            return !sizeEquals(size1, size2) && size1 < size2
        }

        private fun fpsEquals(fps1: Float, fps2: Float): Boolean {
            if (fps1 == -1f || fps2 == -1f) {
                return true // probably LIVE translation
            }

            return Math.abs(fps1 - fps2) < 10
        }

        private fun fpsLessOrEquals(fps1: Float, fps2: Float): Boolean {
            if (fps1 == -1f || fps2 == -1f) {
                return true // probably LIVE translation
            }

            return fps1 <= fps2 || fpsEquals(fps1, fps2)
        }

        private fun fpsLess(fps1: Float, fps2: Float): Boolean {
            if (fps1 == -1f && fps2 == -1f) {
                return false
            }

            return !fpsEquals(fps1, fps2) && fps1 < fps2
        }

        /**
         * The video selection policy, as a ranking: positive when [track1] ranks above [track2].
         * Lexicographic tiers, each consulted only on a tie above: real height, AI-upscale flag (a real track over an
         * upscaled one of the same height, see TrackSelectorUtil#isSr), frame rate, HDR format
         * (Dolby Vision over HDR over SDR, see TrackSelectorUtil#getHdrTier), Premium (enhanced bitrate) flag,
         * codec group ([AV1/VP9] over HEVC over AVC), bitrate (strictly highest - this also decides AV1 vs VP9),
         * codec efficiency (exact-bitrate ties only). Callers keep the first-seen track on a full tie.
         */
        fun compareByPolicy(track1: MediaTrack?, track2: MediaTrack?): Int {
            val format1 = track1?.format
            val format2 = track2?.format

            if (format1 == null || format2 == null) {
                return if (format1 == format2) {
                    0
                } else if (format1 == null) {
                    -1
                } else {
                    1
                }
            }

            var result = Integer.compare(
                Math.max(0, TrackSelectorUtil.getRealHeight(format1)),
                Math.max(0, TrackSelectorUtil.getRealHeight(format2))
            )
            if (result != 0) {
                return result
            }

            // Of the same height, the real track over the AI-upscaled one: the flag is a penalty, so it compares reversed
            result = java.lang.Boolean.compare(TrackSelectorUtil.isSr(format2), TrackSelectorUtil.isSr(format1))
            if (result != 0) {
                return result
            }

            result = java.lang.Float.compare(effectiveFrameRate(format1), effectiveFrameRate(format2))
            if (result != 0) {
                return result
            }

            result = Integer.compare(TrackSelectorUtil.getHdrTier(format1), TrackSelectorUtil.getHdrTier(format2))
            if (result != 0) {
                return result
            }

            result = java.lang.Boolean.compare(
                TrackSelectorUtil.isHighBitrateFormat(format1),
                TrackSelectorUtil.isHighBitrateFormat(format2)
            )
            if (result != 0) {
                return result
            }

            result = Integer.compare(
                TrackSelectorUtil.getVideoCodecGroupRank(format1),
                TrackSelectorUtil.getVideoCodecGroupRank(format2)
            )
            if (result != 0) {
                return result
            }

            result = Integer.compare(Math.max(0, format1.bitrate), Math.max(0, format2.bitrate))
            if (result != 0) {
                return result
            }

            return Integer.compare(
                TrackSelectorUtil.getVideoCodecEfficiencyRank(format1),
                TrackSelectorUtil.getVideoCodecEfficiencyRank(format2)
            )
        }

        // Unknown (live) and implausibly low frame rates count as 30, as in compare above
        private fun effectiveFrameRate(format: Format): Float = if (format.frameRate < LOW_FPS_THRESHOLD) 30f else format.frameRate
    }
}
