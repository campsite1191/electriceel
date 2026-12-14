package com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.track;

import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.TrackSelectorUtil;

public class AudioTrack extends MediaTrack {
    public AudioTrack(int rendererIndex) {
        super(rendererIndex);
    }

    /**
     * The audio selection policy within one language: positive when {@code track1} ranks above {@code track2}.
     * Channel tier (Atmos/JOC over 8 over 6 over stereo), then strict highest bitrate, then codec tie-break.
     */
    public static int compareByPolicy(final MediaTrack track1, final MediaTrack track2) {
        final var format1 = track1 != null ? track1.format : null;
        final var format2 = track2 != null ? track2.format : null;

        if (format1 == null || format2 == null) {
            return format1 == format2 ? 0 : (format1 == null ? -1 : 1);
        }

        int result = Integer.compare(TrackSelectorUtil.getAudioChannelTier(format1),
                TrackSelectorUtil.getAudioChannelTier(format2));

        if (result != 0) {
            return result;
        }

        result = Integer.compare(Math.max(0, format1.bitrate), Math.max(0, format2.bitrate));

        if (result != 0) {
            return result;
        }

        return Integer.compare(TrackSelectorUtil.getAudioCodecTieRank(format1),
                TrackSelectorUtil.getAudioCodecTieRank(format2));
    }

    //@Override
    //public int inBounds(MediaTrack track2) {
    //    int result = compare(track2);
    //
    //    // Select at least something.
    //    if (result == -1 && track2 != null && track2.format != null) {
    //        result = 1;
    //    }
    //
    //    return result;
    //}

    @Override
    public int inBounds(MediaTrack track2) {
        if (format == null) {
            return -1;
        }

        if (track2 == null || track2.format == null) {
            return 1;
        }

        // Voice boost is opt-in. Don't select it unless the user chose it.
        if (TrackSelectorUtil.isUnwantedVb(format, track2.format)) {
            return -1;
        }

        int result = -1;

        int bitrate1 = format.bitrate;
        int bitrate2 = track2.format.bitrate;

        // Compare by language isn't robust since language set may not contain target language
        String language1 = format.language;
        String language2 = track2.format.language;
        boolean sameLanguage = sameLanguage(language1, language2);

        // Copies of the same itag (original, DRC, voice boost) share the id.
        // Another copy is in bounds too, whatever its bitrate: the video may not have the copy chosen.
        if (TrackSelectorUtil.isSameITag(format, track2.format)) {
            result = TrackSelectorUtil.isSameVariant(format, track2.format) ? 0 : 1;
        } else if (bitrate1 != -1 && bitrateLessOrEquals(bitrate2, bitrate1)) {
            result = 1;
        } else if (bitrate1 == -1 && (TrackSelectorUtil.is51Audio(format) || !TrackSelectorUtil.is51Audio(track2.format))) {
            result = 1;
        }

        return result;
    }

    @Override
    public int compare(MediaTrack track2) {
        if (format == null) {
            return -1;
        }

        if (track2 == null || track2.format == null) {
            return 1;
        }

        int result = -1;

        if (format.id == null && format.language == null && format.bitrate == -1 && codecEquals(this, track2)) {
            result = 0;
        } else if (Helpers.equals(format.id, track2.format.id) && TrackSelectorUtil.isSameVariant(format, track2.format)) {
            result = 1;
        } else if (!codecEquals(this, track2) || !TrackSelectorUtil.isSameVariant(format, track2.format) || bitrateLessOrEquals(track2.format.bitrate, format.bitrate)) {
            result = 0;
        }

        return result;
    }

    private boolean sameLanguage(String language1, String language2) {
        return Helpers.equals(language1, language2) || (language1 == null || language2 == null);
    }
}
