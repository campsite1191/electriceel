package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector;

import android.util.Pair;

import androidx.media3.common.Format;
import androidx.media3.common.TrackGroup;
import androidx.media3.exoplayer.source.TrackGroupArray;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector;
import androidx.media3.exoplayer.trackselection.ExoTrackSelection.Definition;
import androidx.media3.common.MimeTypes;
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.track.MediaTrack;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

/**
 * FARAJV5R #4: after a SABR reload, the video's selection was made with tracks of the source before (two groups, vp9 and avc) in the
 * new one's one group: ArrayIndexOutOfBoundsException, length=1, index=1. The tracks are the new groups'.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class StaleRendererSelectionTest {
    private TrackSelectorManager mManager;

    @Before
    public void setUp() {
        mManager = new TrackSelectorManager(RuntimeEnvironment.getApplication());
    }

    @Test
    public void otherGroupsAreSelectedFromTheirOwnTracks() {
        Format vp9 = video("247", MimeTypes.VIDEO_VP9, "vp9");
        Format avc = video("136", MimeTypes.VIDEO_H264, "avc1.4d401f");
        mManager.selectTrack(savedAvc());

        Pair<Definition, MediaTrack> before = mManager.onSelectVideoTrack(
                new TrackGroupArray(new TrackGroup(vp9), new TrackGroup(avc)), DefaultTrackSelector.Parameters.DEFAULT);

        assertNotNull(before);
        assertSame(avc, before.second.format);

        // The source after the reload: one group, avc again
        Format reloaded = video("136", MimeTypes.VIDEO_H264, "avc1.4d401f");
        Pair<Definition, MediaTrack> after = mManager.onSelectVideoTrack(new TrackGroupArray(new TrackGroup(reloaded)),
                DefaultTrackSelector.Parameters.DEFAULT);

        assertNotNull(after);
        assertSame(reloaded, after.second.format);
    }

    /**
     * The track selected before isn't in the new groups: none of its own, the player's default (FARAJV5R #4's shape: index 1 of 1)
     */
    @Test
    public void aTrackNotInTheNewGroupsIsNoSelection() {
        Format vp9 = video("247", MimeTypes.VIDEO_VP9, "vp9");
        Format avc = video("136", MimeTypes.VIDEO_H264, "avc1.4d401f");
        mManager.selectTrack(savedAvc());
        mManager.onSelectVideoTrack(new TrackGroupArray(new TrackGroup(vp9), new TrackGroup(avc)), DefaultTrackSelector.Parameters.DEFAULT);

        Pair<Definition, MediaTrack> after = mManager.onSelectVideoTrack(
                new TrackGroupArray(new TrackGroup(video("247", MimeTypes.VIDEO_VP9, "vp9"))), DefaultTrackSelector.Parameters.DEFAULT);

        assertNull(after);
    }

    /**
     * Fake format restored from the saved preferences
     */
    private static MediaTrack savedAvc() {
        MediaTrack track = ExoFormatItem.fromVideoSpec("1280,720,30,avc", false).getTrack();
        track.isSaved = true;
        return track;
    }

    private static Format video(String id, String mimeType, String codecs) {
        return new Format.Builder().setId(id).setSampleMimeType(mimeType).setCodecs(codecs).setAverageBitrate(2_000_000).setMaxInputSize(Format.NO_VALUE).setWidth(1280).setHeight(720).setFrameRate(30).build();
    }
}
