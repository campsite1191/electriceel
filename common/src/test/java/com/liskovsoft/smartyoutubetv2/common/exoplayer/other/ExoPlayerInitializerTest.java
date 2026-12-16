package com.liskovsoft.smartyoutubetv2.common.exoplayer.other;

import androidx.media3.common.C;
import androidx.media3.common.Timeline;
import androidx.media3.exoplayer.LoadControl;
import androidx.media3.exoplayer.analytics.PlayerId;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.source.TrackGroupArray;
import androidx.media3.exoplayer.trackselection.ExoTrackSelection;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * The buffer's limits by the user's buffer size (see ExoPlayerInitializer#createLoadControl)
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class ExoPlayerInitializerTest {
    private int mSavedBufferType;

    @Before
    public void setUp() {
        mSavedBufferType = getPlayerData().getVideoBufferType();
    }

    @After
    public void tearDown() {
        getPlayerData().setVideoBufferType(mSavedBufferType);
    }

    /**
     * HD8DF2S4 #2: High kept 50 s ahead and 50 s behind with no byte limit, and a 4K60 video at 44 Mbps ran a 384 MB heap out of
     * memory. Held to the heap's bytes, below the minimum duration too, with only the keyframe behind.
     */
    @Test
    public void highIsHeldToTheHeapsBytes() throws Exception {
        getPlayerData().setVideoBufferType(PlayerData.BUFFER_HIGH);
        ExoPlayerInitializer initializer = new ExoPlayerInitializer(RuntimeEnvironment.getApplication());

        DefaultLoadControl control = createLoadControl(initializer);

        assertEquals(getMaxBufferBytes(initializer), getField(control, "targetBufferBytesOverwrite"));
        assertFalse((Boolean) getField(control, "prioritizeTimeOverSizeThresholds"));
        assertEquals(0L, control.getBackBufferDurationUs(PlayerId.UNSET));
        assertTrue(control.retainBackBufferFromKeyframe(PlayerId.UNSET));
        assertEquals(50_000_000L, getField(control, "minBufferUs"));
    }

    /**
     * Highest's limit applied only past 50 s: now below it too, with only the keyframe behind
     */
    @Test
    public void highestIsHeldToTheHeapsBytesBelowItsMinimumToo() throws Exception {
        getPlayerData().setVideoBufferType(PlayerData.BUFFER_HIGHEST);
        ExoPlayerInitializer initializer = new ExoPlayerInitializer(RuntimeEnvironment.getApplication());

        DefaultLoadControl control = createLoadControl(initializer);

        assertEquals(getMaxBufferBytes(initializer), getField(control, "targetBufferBytesOverwrite"));
        assertFalse((Boolean) getField(control, "prioritizeTimeOverSizeThresholds"));
        assertEquals(0L, control.getBackBufferDurationUs(PlayerId.UNSET));
        assertEquals(100_000_000L, getField(control, "maxBufferUs"));
    }

    /**
     * Medium is as before: the time first, ExoPlayer's default bytes
     */
    @Test
    public void mediumIsAsBefore() throws Exception {
        getPlayerData().setVideoBufferType(PlayerData.BUFFER_MEDIUM);
        ExoPlayerInitializer initializer = new ExoPlayerInitializer(RuntimeEnvironment.getApplication());

        DefaultLoadControl control = createLoadControl(initializer);

        assertTrue((Boolean) getField(control, "prioritizeTimeOverSizeThresholds"));
        assertEquals(0L, control.getBackBufferDurationUs(PlayerId.UNSET));
        assertEquals(30_000_000L, getField(control, "maxBufferUs"));
    }

    private static PlayerData getPlayerData() {
        return PlayerData.instance(RuntimeEnvironment.getApplication());
    }

    /**
     * 20TP218P: with the highest buffer, a dash+hls source never loaded the HLS segment it needs to be prepared ("loading held,
     * buffered 0.0 s, 0 MB" for up to 59 s): DefaultLoadControl's byte target was 0 till the tracks are selected, and the high buffers
     * put the bytes first. It loads till they are, then the byte target holds as before.
     * Media3's DefaultLoadControl applies the byte target from the prepare (see resetPlayerLoadingState), so its own loading
     * already continues here; the timed wrapper's forcing (see TimedLoadControl) is now belt and braces, kept for its timing.
     */
    @Test
    public void aSourceStillPreparingLoadsWithTheHighBuffers() throws Exception {
        getPlayerData().setVideoBufferType(PlayerData.BUFFER_HIGHEST);
        ExoPlayerInitializer initializer = new ExoPlayerInitializer(RuntimeEnvironment.getApplication());
        DefaultLoadControl control = createLoadControl(initializer);
        TimedLoadControl timed = new TimedLoadControl(control);

        timed.onPrepared(PlayerId.UNSET);

        assertTrue(control.shouldContinueLoading(parameters(0)));
        assertTrue(timed.shouldContinueLoading(parameters(0)));

        timed.onTracksSelected(parameters(0), TrackGroupArray.EMPTY, new ExoTrackSelection[0]);

        assertTrue(timed.shouldContinueLoading(parameters(0)));
        // Past the longest duration: held, as before
        assertFalse(timed.shouldContinueLoading(parameters(101_000_000L)));

        timed.onStopped(PlayerId.UNSET);
        // A stopped player's loading state is gone in Media3's DefaultLoadControl: prepared again, it loads till tracks are selected again
        timed.onPrepared(PlayerId.UNSET);

        assertTrue(timed.shouldContinueLoading(parameters(0)));
    }

    private static final Object PERIOD_UID = new Object();

    private static LoadControl.Parameters parameters(long bufferedDurationUs) {
        return new LoadControl.Parameters(PlayerId.UNSET, timeline(),
                new androidx.media3.exoplayer.source.MediaSource.MediaPeriodId(PERIOD_UID), 0, bufferedDurationUs, 1f, false, false, 0, 0);
    }

    /**
     * A timeline of one period (the parameters' own): DefaultLoadControl looks the period up by its uid to tell a local
     * playback (see DefaultLoadControl#isLocalPlayback), which an empty timeline can't answer.
     */
    private static Timeline timeline() {
        return new Timeline() {
            @Override
            public int getWindowCount() {
                return 1;
            }

            @Override
            public Window getWindow(int windowIndex, Window window, long defaultPositionUs) {
                window.mediaItem = androidx.media3.common.MediaItem.fromUri("https://example.com/videoplayback");
                return window;
            }

            @Override
            public int getPeriodCount() {
                return 1;
            }

            @Override
            public Period getPeriod(int periodIndex, Period period, boolean useLazyPlaceholder) {
                period.uid = PERIOD_UID;
                return period;
            }

            @Override
            public int getIndexOfPeriod(Object periodUid) {
                return periodUid == PERIOD_UID ? 0 : C.INDEX_UNSET;
            }

            @Override
            public Object getUidOfPeriod(int periodIndex) {
                return PERIOD_UID;
            }
        };
    }

    private static DefaultLoadControl createLoadControl(ExoPlayerInitializer initializer) throws Exception {
        Method method = ExoPlayerInitializer.class.getDeclaredMethod("createLoadControl");
        method.setAccessible(true);

        return (DefaultLoadControl) method.invoke(initializer);
    }

    private static int getMaxBufferBytes(ExoPlayerInitializer initializer) throws Exception {
        return (Integer) getField(initializer, "mMaxBufferBytes");
    }

    private static Object getField(Object object, String name) throws Exception {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);

        return field.get(object);
    }
}
