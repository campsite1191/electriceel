package com.campsite1191.cove.model;

import android.content.Context;

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup;
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem;
import com.campsite1191.cove.di.ChannelGroupFilterDataEntryPoint;
import com.campsite1191.cove.di.VideoStateServiceEntryPoint;
import com.campsite1191.cove.util.prefs.GlobalPreferences;
import com.campsite1191.cove.playback.models.service.VideoStateService;
import com.campsite1191.cove.playback.models.service.VideoStateService.State;
import com.campsite1191.cove.config.prefs.ChannelGroupFilterData;
import com.campsite1191.cove.config.prefs.OpenedVideosData;
import com.campsite1191.cove.di.OpenedVideosDataEntryPoint;
import com.campsite1191.cove.util.Utils;
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * The watched quick toggle (see QuickTogglePresenter.TOGGLE_WATCHED): off, the watched options don't apply. Home and Subscriptions
 * go by MediaServiceData.isContentHidden, the subscription groups and the opened videos are the app's own.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class VideoGroupWatchedQuickToggleTest {
    private static final long DURATION_MS = 600_000;
    private MediaServiceData mMediaServiceData;
    private ChannelGroupFilterData mChannelGroupData;
    private OpenedVideosData mOpenedVideosData;
    private VideoStateService mStateService;
    private final List<String> mPlayedIds = new ArrayList<>();
    private int mVideoCount;

    @Before
    public void setUp() {
        Context context = RuntimeEnvironment.getApplication();
        // Robolectric makes a new application for each test, but the preferences keep the first one: the Hilt graph is
        // per application, so a stale context would resolve another instance than the one injected here.
        GlobalPreferences.sInstance = null;
        GlobalPreferences.instance(context);
        mMediaServiceData = MediaServiceData.instance();
        mChannelGroupData = ChannelGroupFilterDataEntryPoint.from(context);
        mOpenedVideosData = OpenedVideosDataEntryPoint.from(context);
        mStateService = VideoStateServiceEntryPoint.from(context);
    }

    @After
    public void tearDown() {
        // The defaults. As in the other tests: MediaServiceData doesn't read its saved values in them.
        mMediaServiceData.setHiddenContentInSettings(0);
        mMediaServiceData.setWatchedQuickToggleEnabled(false);
        mMediaServiceData.setWatchedQuickToggleHiding(false);
        mChannelGroupData.setWatchedHidden(false);
        mOpenedVideosData.setHidden(false);

        for (String videoId : mPlayedIds) {
            mStateService.removeByVideoId(videoId);
        }

        Utils.sHandler.removeCallbacksAndMessages(null);
    }

    /**
     * The toggle not enabled: its state, off by default, changes nothing
     */
    @Test
    public void watchedOptionsApplyWithoutTheQuickToggle() {
        hideWatchedEverywhere();

        assertAllHidden();
    }

    @Test
    public void quickToggleOnHidesAsTheOptionsAreSet() {
        hideWatchedEverywhere();
        mMediaServiceData.setWatchedQuickToggleEnabled(true);
        mMediaServiceData.setWatchedQuickToggleHiding(true);

        assertAllHidden();
    }

    @Test
    public void quickToggleOffShowsTheWatchedVideos() {
        hideWatchedEverywhere();
        mMediaServiceData.setWatchedQuickToggleEnabled(true);
        mMediaServiceData.setWatchedQuickToggleHiding(false);

        assertEquals(1, createSection(MediaGroup.TYPE_HOME, createWatchedInApp()).getSize());
        assertEquals(1, createSection(MediaGroup.TYPE_SUBSCRIPTIONS, createWatchedInApp()).getSize());
        assertEquals(1, createGroupGrid("Climbing", createVideo(100)).getSize());
        assertEquals(1, createSection(MediaGroup.TYPE_NOTIFICATIONS, createVideo(50)).getSize());
    }

    /**
     * Back on, the options apply again, as they're set
     */
    @Test
    public void quickToggleBackOnHidesAgain() {
        hideWatchedEverywhere();
        mMediaServiceData.setWatchedQuickToggleEnabled(true);
        mMediaServiceData.setWatchedQuickToggleHiding(false);
        mMediaServiceData.setWatchedQuickToggleHiding(true);

        assertAllHidden();
    }

    private void hideWatchedEverywhere() {
        mMediaServiceData.setContentHidden(MediaServiceData.CONTENT_WATCHED_ALL, true);
        mChannelGroupData.setWatchedHidden(true);
        mOpenedVideosData.setHidden(true);
    }

    private void assertAllHidden() {
        assertEquals(0, createSection(MediaGroup.TYPE_HOME, createWatchedInApp()).getSize());
        assertEquals(0, createSection(MediaGroup.TYPE_SUBSCRIPTIONS, createWatchedInApp()).getSize());
        assertEquals(0, createGroupGrid("Climbing", createVideo(100)).getSize());
        // Only the opened videos hide videos from Notifications in VideoGroup
        assertEquals(0, createSection(MediaGroup.TYPE_NOTIFICATIONS, createVideo(50)).getSize());
    }

    private static VideoGroup createSection(int sectionId, Video... videos) {
        VideoGroup group = VideoGroup.from(new BrowseSection(sectionId, "Section", BrowseSection.TYPE_GRID, 0));

        for (Video video : videos) {
            group.add(video);
        }

        return group;
    }

    private static VideoGroup createGroupGrid(String title, Video... videos) {
        Video pinned = new Video();
        pinned.channelGroupId = title;
        VideoGroup group = VideoGroup.from(new BrowseSection(title.hashCode(), title, BrowseSection.TYPE_GRID, 0, false, pinned));

        for (Video video : videos) {
            group.add(video);
        }

        return group;
    }

    /**
     * Played to 90% in the app, nothing on YouTube's card
     */
    private Video createWatchedInApp() {
        Video video = createVideo(-1);
        mStateService.save(new State(video, DURATION_MS * 9 / 10, DURATION_MS));
        mPlayedIds.add(video.videoId);
        return video;
    }

    private Video createVideo(float percentWatched) {
        mVideoCount++;
        Video video = new Video();
        video.itemType = MediaItem.TYPE_VIDEO;
        video.videoId = "toggleVideo" + mVideoCount;
        video.title = "Video " + mVideoCount;
        video.percentWatched = percentWatched;
        return video;
    }
}
