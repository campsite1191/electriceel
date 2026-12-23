package com.campsite1191.cove.playback.exoplayer.selector.track

import com.campsite1191.cove.playback.exoplayer.selector.TrackSelectorUtil
import com.campsite1191.cove.util.helpers.Helpers

class AudioTrack(rendererIndex: Int) : MediaTrack(rendererIndex) {
    override fun inBounds(track2: MediaTrack?): Int {
        val format = format ?: return -1
        val format2 = track2?.format ?: return 1

        // Voice boost is opt-in. Don't select it unless the user chose it.
        if (TrackSelectorUtil.isUnwantedVb(format, format2)) {
            return -1
        }

        val bitrate1 = format.bitrate
        val bitrate2 = format2.bitrate

        // Copies of the same itag (original, DRC, voice boost) share the id.
        // Another copy is in bounds too, whatever its bitrate: the video may not have the copy chosen.
        return if (TrackSelectorUtil.isSameITag(format, format2)) {
            if (TrackSelectorUtil.isSameVariant(format, format2)) 0 else 1
        } else if (bitrate1 != -1 && bitrateLessOrEquals(bitrate2, bitrate1)) {
            1
        } else if (bitrate1 == -1 && (TrackSelectorUtil.is51Audio(format) || !TrackSelectorUtil.is51Audio(format2))) {
            1
        } else {
            -1
        }
    }

    override fun compare(track2: MediaTrack?): Int {
        val format = format ?: return -1
        val format2 = track2?.format ?: return 1

        return if (format.id == null && format.language == null && format.bitrate == -1 && codecEquals(this, track2)) {
            0
        } else if (Helpers.equals(format.id, format2.id) && TrackSelectorUtil.isSameVariant(format, format2)) {
            1
        } else if (!codecEquals(this, track2) || !TrackSelectorUtil.isSameVariant(format, format2) ||
            bitrateLessOrEquals(format2.bitrate, format.bitrate)
        ) {
            0
        } else {
            -1
        }
    }

    companion object {
        /**
         * The audio selection policy within one language: positive when [track1] ranks above [track2].
         * Channel tier (Atmos/JOC over 8 over 6 over stereo), then strict highest bitrate, then codec tie-break.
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
                TrackSelectorUtil.getAudioChannelTier(format1),
                TrackSelectorUtil.getAudioChannelTier(format2)
            )

            if (result != 0) {
                return result
            }

            result = Integer.compare(Math.max(0, format1.bitrate), Math.max(0, format2.bitrate))

            if (result != 0) {
                return result
            }

            return Integer.compare(
                TrackSelectorUtil.getAudioCodecTieRank(format1),
                TrackSelectorUtil.getAudioCodecTieRank(format2)
            )
        }
    }
}
