package com.campsite1191.cove.manager;

import com.campsite1191.cove.di.PlayerDataEntryPoint;

import android.content.Context;

import com.campsite1191.cove.di.MusicAutoplayDataEntryPoint;
import com.campsite1191.cove.di.MusicAutoplayManagerEntryPoint;
import com.campsite1191.cove.di.VideoCategoryEntryPoint;
import com.campsite1191.cove.util.prefs.GlobalPreferences;
import com.campsite1191.cove.model.Video;
import com.campsite1191.cove.playback.models.manager.PlayerConstants;
import com.campsite1191.cove.config.prefs.MusicAutoplayData;
import com.campsite1191.cove.config.prefs.PlayerData;
import com.campsite1191.cove.util.Utils;
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class MusicAutoplayManagerTest {
    private static final String MUSIC_ID = "autoplayMusic";
    private static final String MUSIC_MIX_ID = "autoplayMusicMix"; // People & Blogs, YouTube's topics say music
    private static final String VLOG_ID = "autoplayVlog";
    private static final String UNKNOWN_ID = "autoplayUnknown";
    private int mPlaybackMode;
    private boolean mIsEnabled;
    private int mMusicPlaybackMode;

    @Before
    public void setUp() {
        Context context = getContext();
        // Robolectric makes a new application for each test, but the preferences keep the first one: the Hilt graph is
        // per application, so a stale context would resolve another manager than the one injected here.
        GlobalPreferences.sInstance = null;
        GlobalPreferences.instance(context);
        // AppPrefs outlives the test, so do the saved values
        mPlaybackMode = PlayerDataEntryPoint.from(context).getPlaybackMode();
        mIsEnabled = getData().isEnabled();
        mMusicPlaybackMode = getData().getMusicPlaybackMode();

        MediaServiceData.instance().setDataApiKey("key");
        PlayerDataEntryPoint.from(context).setPlaybackMode(PlayerConstants.PLAYBACK_MODE_PAUSE);
        getData().setEnabled(true);
        getData().setMusicPlaybackMode(PlayerConstants.PLAYBACK_MODE_ALL);

        VideoCategoryManager manager = VideoCategoryEntryPoint.from(context);
        manager.setCategoryForTesting(MUSIC_ID, "Music");
        manager.setCategoryForTesting(MUSIC_MIX_ID, "People & Blogs", Arrays.asList("Electronic_music", "Music"));
        manager.setCategoryForTesting(VLOG_ID, "People & Blogs", Arrays.asList("Lifestyle_(sociology)"));
    }

    @After
    public void tearDown() {
        PlayerDataEntryPoint.from(getContext()).setPlaybackMode(mPlaybackMode);
        getData().setEnabled(mIsEnabled);
        getData().setMusicPlaybackMode(mMusicPlaybackMode);
        MediaServiceData.instance().setDataApiKey(null);
        Utils.sHandler.removeCallbacksAndMessages(null);
    }

    @Test
    public void musicVideosHaveTheirOwnMode() {
        assertEquals(PlayerConstants.PLAYBACK_MODE_ALL, getMode(MUSIC_ID));
        assertEquals(PlayerConstants.PLAYBACK_MODE_ALL, getMode(MUSIC_MIX_ID));
        assertEquals(PlayerConstants.PLAYBACK_MODE_PAUSE, getMode(VLOG_ID));
        // Until its category is known
        assertEquals(PlayerConstants.PLAYBACK_MODE_PAUSE, getMode(UNKNOWN_ID));
        // E.g. the Playback mode card of the settings
        assertEquals(PlayerConstants.PLAYBACK_MODE_PAUSE, getManager().getPlaybackMode(null));
    }

    @Test
    public void oneModeForEveryVideoWhileOff() {
        getData().setEnabled(false);

        assertFalse(getManager().isMusicVideo(createVideo(MUSIC_ID)));
        assertEquals(PlayerConstants.PLAYBACK_MODE_PAUSE, getMode(MUSIC_ID));

        setMode(MUSIC_ID, PlayerConstants.PLAYBACK_MODE_ONE);

        assertEquals(PlayerConstants.PLAYBACK_MODE_ONE, getMode(VLOG_ID));
        assertEquals(PlayerConstants.PLAYBACK_MODE_ALL, getData().getMusicPlaybackMode());
    }

    @Test
    public void oneModeForEveryVideoWithoutKey() {
        MediaServiceData.instance().setDataApiKey(null);

        assertEquals(PlayerConstants.PLAYBACK_MODE_PAUSE, getMode(MUSIC_ID));

        // The values are kept: entering a key brings them back
        MediaServiceData.instance().setDataApiKey("key");

        assertEquals(PlayerConstants.PLAYBACK_MODE_ALL, getMode(MUSIC_ID));
    }

    @Test
    public void buttonChangesTheModeOfItsVideoType() {
        setMode(MUSIC_ID, PlayerConstants.PLAYBACK_MODE_ONE);

        assertEquals(PlayerConstants.PLAYBACK_MODE_ONE, getMode(MUSIC_MIX_ID));
        assertEquals(PlayerConstants.PLAYBACK_MODE_PAUSE, getMode(VLOG_ID));

        setMode(VLOG_ID, PlayerConstants.PLAYBACK_MODE_CLOSE);

        assertEquals(PlayerConstants.PLAYBACK_MODE_ONE, getMode(MUSIC_ID));
        assertEquals(PlayerConstants.PLAYBACK_MODE_CLOSE, getMode(VLOG_ID));
        assertTrue(getManager().isMusicVideo(createVideo(MUSIC_ID)));
    }

    private static int getMode(String videoId) {
        return getManager().getPlaybackMode(createVideo(videoId));
    }

    private static void setMode(String videoId, int mode) {
        getManager().setPlaybackMode(createVideo(videoId), mode);
    }

    private static MusicAutoplayManager getManager() {
        return MusicAutoplayManagerEntryPoint.from(getContext());
    }

    private static Video createVideo(String videoId) {
        Video video = new Video();
        video.videoId = videoId;
        return video;
    }

    private static MusicAutoplayData getData() {
        return MusicAutoplayDataEntryPoint.from(getContext());
    }

    private static Context getContext() {
        return RuntimeEnvironment.getApplication();
    }
}
