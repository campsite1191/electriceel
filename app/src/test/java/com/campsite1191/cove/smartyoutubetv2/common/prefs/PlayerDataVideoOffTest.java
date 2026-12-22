package com.campsite1191.cove.config.prefs;

import com.campsite1191.cove.di.AppPrefsEntryPoint;

import com.campsite1191.cove.di.PlayerDataEntryPoint;

import com.campsite1191.cove.util.helpers.Helpers;
import com.campsite1191.cove.playback.exoplayer.selector.ExoFormatItem;
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem;
import com.campsite1191.cove.util.Utils;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Audio only (the video off) is saved on its own: the video format chosen in the settings stays
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class PlayerDataVideoOffTest {
    private static final FormatItem AV1_FHD = ExoFormatItem.fromVideoSpec("1920,1080,60,av01", false);

    @Before
    public void setUp() {
        reset();
    }

    @After
    public void tearDown() {
        reset();
        Utils.sHandler.removeCallbacksAndMessages(null);
    }

    @Test
    public void videoOff_keepsTheSavedFormat() {
        PlayerData data = getData();
        data.setFormat(AV1_FHD);

        data.setVideoOff(true);

        assertTrue(data.getFormat(FormatItem.TYPE_VIDEO).isDefault());
        assertEquals(AV1_FHD, data.getSavedVideoFormat());

        data.setVideoOff(false);

        assertEquals(AV1_FHD, data.getFormat(FormatItem.TYPE_VIDEO));
    }

    @Test
    public void videoOff_isSaved() {
        PlayerData data = getData();
        data.setFormat(AV1_FHD);
        data.setVideoOff(true);

        ShadowLooper.shadowMainLooper().idle(); // saved
        data.onProfileChanged(); // restored

        assertTrue(data.isVideoOff());
        // The format itself isn't restored (nothing persists across videos): no format at all
        assertTrue(data.getSavedVideoFormat().isDefault());
    }

    /**
     * Disabled in the video formats of the player: audio only, the format chosen stays
     */
    @Test
    public void noVideoFormat_turnsTheVideoOff() {
        PlayerData data = getData();
        data.setFormat(AV1_FHD);
        data.setTempVideoFormat(FormatItem.VIDEO_SD_AVC_30);

        data.setFormat(FormatItem.NO_VIDEO);

        assertTrue(data.isVideoOff());
        assertEquals(AV1_FHD, data.getSavedVideoFormat());
        assertNull(data.getTempVideoFormat());
    }

    @Test
    public void aFormatPicked_turnsTheVideoOn() {
        PlayerData data = getData();
        data.setVideoOff(true);

        data.setFormat(AV1_FHD);

        assertFalse(data.isVideoOff());
        assertEquals(AV1_FHD, data.getFormat(FormatItem.TYPE_VIDEO));
    }

    /**
     * An older version saved Disabled of the video formats as the video format
     */
    @Test
    public void legacyVideoOff_isMigrated() {
        PlayerData data = getData();
        String[] legacy = new String[10];
        legacy[9] = FormatItem.NO_VIDEO.toString();
        AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication()).setProfileData(PlayerData.VIDEO_PLAYER_DATA, Helpers.mergeData((Object[]) legacy));

        data.onProfileChanged();

        assertTrue(data.isVideoOff());
        assertTrue(data.getFormat(FormatItem.TYPE_VIDEO).isDefault());
        // The stored format is ignored (nothing persists across videos): the saved one is no format at all
        assertTrue(data.getSavedVideoFormat().isDefault());
    }

    @Test
    public void legacyFormat_isIgnored() {
        PlayerData data = getData();
        String[] legacy = new String[10];
        legacy[9] = AV1_FHD.toString();
        AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication()).setProfileData(PlayerData.VIDEO_PLAYER_DATA, Helpers.mergeData((Object[]) legacy));

        data.onProfileChanged();

        // Stored or not, the format itself is ignored on restore (see PlayerData#restoreState)
        assertFalse(data.isVideoOff());
        assertTrue(data.getFormat(FormatItem.TYPE_VIDEO).isDefault());
    }

    private static void reset() {
        PlayerData data = getData();
        data.setVideoOff(false);
        data.setFormat(FormatItem.VIDEO_HD_AVC_30);
        data.setTempVideoFormat(null);
    }

    private static PlayerData getData() {
        return PlayerDataEntryPoint.from(RuntimeEnvironment.getApplication());
    }
}
