package com.campsite1191.cove.config.prefs;

import com.campsite1191.cove.util.prefs.GlobalPreferences;
import com.campsite1191.cove.di.PlayerTweaksDataEntryPoint;
import android.content.Context;
import android.content.SharedPreferences;

import com.campsite1191.cove.util.helpers.Helpers;
import com.campsite1191.cove.playback.exoplayer.selector.ExoFormatItem;
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem;
import com.campsite1191.cove.playback.exoplayer.selector.TrackSelectorManager;
import com.campsite1191.cove.manager.MediaServiceManager;
import com.campsite1191.cove.di.MediaServiceEntryPoint;
import com.campsite1191.cove.util.Utils;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * A format stored by an older version is ignored on restore: nothing persists across videos, the policy ranking
 * applies instead (see VideoTrack#compareByPolicy). The subtitles the error fixer turned off for a video stay off for
 * it (see PlayerData#setSubtitlesOffFor).
 *
 * Each test has a PlayerData and settings of its own, on its own application, and the shared ones are put back after it.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class PlayerDataDefaultFormatTest {
    /**
     * A track picked in the player: VP9's ("vp9"), with its itag
     */
    private static final FormatItem VP9_2160P60 = videoTrack("315", 3840, 2160);
    /**
     * See PlayerData#SUBTITLES_OFF_PREFS
     */
    private static final String SUBTITLES_OFF_PREFS = "subtitles_off_videos";
    private AppPrefs mSharedPrefs;
    /**
     * The one of this test: made on its own settings, not the app graph's, which it puts back after it
     */
    private static PlayerData sData;

    @Before
    public void setUp() throws Exception {
        // Robolectric makes a new application for each test, but the preferences keep the first one: the Hilt graph is
        // per application, so a stale context would resolve another instance than the one injected here.
        GlobalPreferences.sInstance = null;
        GlobalPreferences.instance(getContext());
        // Made with the shared settings, as it would be without this test
        PlayerTweaksDataEntryPoint.from(getContext());
        mSharedPrefs = (AppPrefs) swapInstance(AppPrefs.class, null);
        sData = new PlayerData(getContext());
    }

    @After
    public void tearDown() throws Exception {
        PlayerData data = sData;
        sData = null;
        AppPrefs prefs = (AppPrefs) swapInstance(AppPrefs.class, mSharedPrefs);

        if (prefs != null) {
            if (data != null) {
                prefs.removeListener(data);
            }

            MediaServiceEntryPoint.from(RuntimeEnvironment.getApplication()).removeAccountListener(prefs);
        }

        Utils.sHandler.removeCallbacksAndMessages(null);
    }

    /**
     * Nothing persists across videos: a stored video format (a preset or a track picked in the player) is ignored on
     * restore, the policy ranking applies instead (see VideoTrack#compareByPolicy)
     */
    @Test
    public void storedVideoFormatIsIgnored() {
        saveVideoFormat(FormatItem.VIDEO_4K_VP9_60);

        getData().onProfileChanged();

        assertTrue(getData().getFormat(FormatItem.TYPE_VIDEO).isDefault());
        assertFalse(getData().isVideoOff());
    }

    @Test
    public void storedPickedTrackIsIgnoredToo() {
        saveVideoFormat(VP9_2160P60);

        getData().onProfileChanged();

        assertTrue(getData().getFormat(FormatItem.TYPE_VIDEO).isDefault());
        assertFalse(getData().isVideoOff());
    }

    @Test
    public void storedAudioFormatIsIgnored() {
        saveAudioFormat(FormatItem.AUDIO_51_EC3);

        getData().onProfileChanged();

        assertTrue(getData().getFormat(FormatItem.TYPE_AUDIO).isDefault());
        assertFalse(getData().isSoundOff());
    }

    /**
     * 5BNBH1NN after EQ82C19S: a new process played eXUgFSMAd5U with the subtitles the error fixer had turned off for it (their
     * server's 429), and 108 more requests failed. The off of a video is saved, for SUBTITLES_OFF_KEEP_MS: a new process has it.
     */
    @Test
    public void subtitlesOffForAVideoOutliveTheProcess() throws Exception {
        long beforeMs = System.currentTimeMillis();
        getData().setSubtitlesOffFor("eXUgFSMAd5U");
        long afterMs = System.currentTimeMillis();

        newProcess();

        assertTrue(getData().isSubtitlesOffFor("eXUgFSMAd5U"));
        assertFalse(getData().isSubtitlesOffFor("other"));
        long untilMs = getSubtitlesOffPrefs().getLong("eXUgFSMAd5U", 0);
        assertTrue(String.valueOf(untilMs), untilMs >= beforeMs + PlayerData.SUBTITLES_OFF_KEEP_MS
                && untilMs <= afterMs + PlayerData.SUBTITLES_OFF_KEEP_MS);
    }

    /**
     * Each video its own: another video's off, or a restore that asked for none (a card's preview among them), doesn't turn it back on
     */
    @Test
    public void subtitlesOffIsEachVideosOwn() {
        getData().setSubtitlesOffFor("first");
        getData().setSubtitlesOffFor(null);
        getData().setSubtitlesOffFor("second");

        assertTrue(getData().isSubtitlesOffFor("first"));
        assertTrue(getData().isSubtitlesOffFor("second"));
        assertFalse(getData().isSubtitlesOffFor("third"));
        assertFalse(getData().isSubtitlesOffFor(null));
    }

    /**
     * The user picked the video's subtitles in the player (on or off): the error fixer's off for it is over, in the next process too.
     * The other videos' stay.
     */
    @Test
    public void theUsersPickEndsTheVideosSubtitlesOff() throws Exception {
        getData().setSubtitlesOffFor("first");
        getData().setSubtitlesOffFor("second");

        getData().clearSubtitlesOffFor("first");

        assertFalse(getData().isSubtitlesOffFor("first"));
        assertTrue(getData().isSubtitlesOffFor("second"));

        newProcess();

        assertFalse(getData().isSubtitlesOffFor("first"));
        assertTrue(getData().isSubtitlesOffFor("second"));
    }

    /**
     * Saved by a process before: one still on is kept; one past its time is on again, dropped from the file when it's read
     */
    @Test
    public void subtitlesOffSavedBeforeIsReadWithItsTime() {
        long nowMs = System.currentTimeMillis();
        getSubtitlesOffPrefs().edit()
                .putLong("ended", nowMs - 60_000)
                .putLong("going", nowMs + 3_600_000)
                .commit();

        assertTrue(getData().isSubtitlesOffFor("going"));
        assertFalse(getSubtitlesOffPrefs().contains("ended"));
        assertFalse(getData().isSubtitlesOffFor("ended"));
    }

    /**
     * Its time over while the process runs: on again, and dropped from the file
     */
    @Test
    public void subtitlesOffEndsWithItsTime() throws Exception {
        getData().setSubtitlesOffFor("eXUgFSMAd5U");
        // Its time is up: no clock to move, the time it ends is set back
        subtitlesOffUntil().put("eXUgFSMAd5U", System.currentTimeMillis() - 1);

        assertFalse(getData().isSubtitlesOffFor("eXUgFSMAd5U"));
        assertFalse(getSubtitlesOffPrefs().contains("eXUgFSMAd5U"));
    }

    /**
     * MAX_SUBTITLES_OFF_VIDEOS kept: the one that ends first goes
     */
    @Test
    public void theSubtitlesOffThatEndsFirstGoesPastTheMost() {
        getSubtitlesOffPrefs().edit().putLong("ends first", System.currentTimeMillis() + 3_600_000).commit();

        for (int i = 0; i < PlayerData.MAX_SUBTITLES_OFF_VIDEOS; i++) {
            getData().setSubtitlesOffFor("video" + i);
        }

        assertFalse(getData().isSubtitlesOffFor("ends first"));
        assertFalse(getSubtitlesOffPrefs().contains("ends first"));

        for (int i = 0; i < PlayerData.MAX_SUBTITLES_OFF_VIDEOS; i++) {
            assertTrue("video" + i, getData().isSubtitlesOffFor("video" + i));
        }
    }

    private static FormatItem videoTrack(String itag, int width, int height) {
        return ExoFormatItem.from(FormatItem.TYPE_VIDEO, TrackSelectorManager.RENDERER_INDEX_VIDEO, itag, "vp9", width, height, 60, null,
                false, -1, false, false);
    }

    /**
     * The video format, saved with the other values as an older version did
     */
    private static void saveVideoFormat(FormatItem format) {
        String[] data = new String[10];
        data[9] = format.toString();
        AppPrefs.instance(getContext()).setProfileData(PlayerData.VIDEO_PLAYER_DATA, Helpers.mergeData((Object[]) data));
    }

    private static void saveAudioFormat(FormatItem format) {
        String[] data = new String[11];
        data[10] = format.toString();
        AppPrefs.instance(getContext()).setProfileData(PlayerData.VIDEO_PLAYER_DATA, Helpers.mergeData((Object[]) data));
    }

    /**
     * A new process: the PlayerData before is gone, what it saved stays
     */
    private static void newProcess() throws Exception {
        PlayerData old = sData;

        if (old != null) {
            AppPrefs.instance(getContext()).removeListener(old);
        }

        sData = new PlayerData(getContext());
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Long> subtitlesOffUntil() throws Exception {
        Field field = PlayerData.class.getDeclaredField("mSubtitlesOffUntil");
        field.setAccessible(true);

        return (Map<String, Long>) field.get(getData());
    }

    /**
     * @return the one before
     */
    private static Object swapInstance(Class<?> clazz, Object instance) throws Exception {
        Field field = getInstanceField(clazz);
        field.setAccessible(true);
        Object old = field.get(null);
        field.set(null, instance);

        return old;
    }

    /**
     * The instance of a Kotlin class is kept in the field of its companion object
     */
    private static Field getInstanceField(Class<?> clazz) throws Exception {
        try {
            return clazz.getDeclaredField("sInstance");
        } catch (NoSuchFieldException e) {
            return clazz.getDeclaredField("instance");
        }
    }

    private static SharedPreferences getSubtitlesOffPrefs() {
        return getContext().getSharedPreferences(SUBTITLES_OFF_PREFS, Context.MODE_PRIVATE);
    }

    private static PlayerData getData() {
        return sData;
    }

    private static Context getContext() {
        return RuntimeEnvironment.getApplication();
    }
}
