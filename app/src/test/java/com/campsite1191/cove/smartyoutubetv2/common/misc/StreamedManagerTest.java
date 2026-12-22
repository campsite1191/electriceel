package com.campsite1191.cove.manager;

import android.content.Context;

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup;
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem;
import com.campsite1191.cove.util.helpers.FileHelpers;
import com.campsite1191.cove.util.prefs.GlobalPreferences;
import com.campsite1191.cove.model.BrowseSection;
import com.campsite1191.cove.model.SimpleMediaItem;
import com.campsite1191.cove.model.Video;
import com.campsite1191.cove.model.VideoGroup;
import com.campsite1191.cove.config.prefs.AiSListFilterData;
import com.campsite1191.cove.config.prefs.CollaborationsData;
import com.campsite1191.cove.config.prefs.MainUIData;
import com.campsite1191.cove.config.prefs.StreamedData;
import com.campsite1191.cove.config.prefs.WatchLaterData;
import com.campsite1191.cove.di.CollaborationsDataEntryPoint;
import com.campsite1191.cove.di.AiSListFilterDataEntryPoint;
import com.campsite1191.cove.di.MembersDataEntryPoint;
import com.campsite1191.cove.di.WatchLaterDataEntryPoint;
import com.campsite1191.cove.di.ChannelGroupFilterDataEntryPoint;
import com.campsite1191.cove.di.CollaborationManagerEntryPoint;
import com.campsite1191.cove.di.ShortsDateManagerEntryPoint;
import com.campsite1191.cove.di.StreamedDataEntryPoint;
import com.campsite1191.cove.di.StreamedManagerEntryPoint;
import com.campsite1191.cove.util.Utils;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.campsite1191.cove.coroutines.TestFlows;
import com.campsite1191.cove.coroutines.TestSubject;
import kotlinx.coroutines.flow.Flow;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import com.campsite1191.cove.di.MainUIDataEntryPoint;

/**
 * The live streams that ended among the History cards, which come without the date (see StreamedManager)
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class StreamedManagerTest {
    private static final String HISTORY_INFO = "World Climbing • 161K views"; // TV History gives no date
    private final Context mContext = RuntimeEnvironment.getApplication();
    private final List<List<String>> mLookups = new ArrayList<>();
    private final Map<String, Boolean> mStreams = new HashMap<>();
    private StreamedData mData;
    private int mCollaborationsMode;
    private int mWatchLaterMode;
    private boolean mShortsDateEnabled;
    private StreamedManager mManager;

    @Before
    public void setUp() {
        // Robolectric makes a new application for each test, but the preferences keep the first one: the Hilt graph is
        // per application, so a stale context would resolve another manager than the one injected here.
        GlobalPreferences.sInstance = null;
        GlobalPreferences.instance(mContext);
        mData = StreamedDataEntryPoint.from(mContext);
        mData.setMode(StreamedData.MODE_MARK);
        disableOtherLookups();
        mManager = StreamedManagerEntryPoint.from(mContext);
        mManager.resetForTesting(this::lookup);
        deleteVideosFile();
        mStreams.put("stream", true);
        mStreams.put("video", false);
    }

    @After
    public void tearDown() {
        // The defaults
        mData.setMode(StreamedData.MODE_MARK);
        CollaborationsDataEntryPoint.from(mContext).setMode(mCollaborationsMode);
        WatchLaterDataEntryPoint.from(mContext).setMode(mWatchLaterMode);
        MainUIDataEntryPoint.from(mContext).setShortsDateEnabled(mShortsDateEnabled);
        deleteVideosFile();
        Utils.sHandler.removeCallbacksAndMessages(null);
    }

    @Test
    public void historyStreamNeverAppearsUnmarked() {
        TestSubject<Map<String, Boolean>> lookup = new TestSubject<>(); // ends when the test says
        mManager.resetForTesting(videoIds -> lookup);
        BrowseSection history = createSection(MediaGroup.TYPE_HISTORY);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(
                new HiddenVideoResolver(mContext, mManager, ShortsDateManagerEntryPoint.from(mContext), new MembershipManager(mContext, () -> MembersDataEntryPoint.from(mContext)), CollaborationManagerEntryPoint.from(mContext), () -> MembersDataEntryPoint.from(mContext), () -> ChannelGroupFilterDataEntryPoint.from(mContext)).resolveGroup(TestFlows.just(createGrid(createVideo("stream"), createVideo("video"))), history),
                shown::add);

        // Held while it's looked up
        assertTrue(shown.isEmpty());

        lookup.onNext(mStreams);
        lookup.onComplete();

        assertEquals(1, shown.size());
        VideoGroup group = VideoGroup.from(shown.get(0), history);
        assertEquals(2, group.getSize());
        assertTrue(group.get(0).isStreamedMarked);
        assertFalse(group.get(1).isStreamedMarked);
    }

    /**
     * Nothing is hidden from History: it's marked there instead
     */
    @Test
    public void historyStreamIsMarkedInHideMode() {
        mData.setMode(StreamedData.MODE_HIDE);
        MediaGroup grid = createGrid(createVideo("stream"));

        resolve(grid, MediaGroup.TYPE_HISTORY);
        VideoGroup group = VideoGroup.from(grid, createSection(MediaGroup.TYPE_HISTORY));

        assertEquals(1, group.getSize());
        assertTrue(group.get(0).isStreamedMarked);
    }

    /**
     * The other sections have the date on the cards
     */
    @Test
    public void onlyHistoryIsLookedUp() {
        resolve(createGrid(createVideo("stream")), MediaGroup.TYPE_SUBSCRIPTIONS);
        resolve(createGrid(createVideo("stream")), MediaGroup.TYPE_HOME);

        assertTrue(mLookups.isEmpty());
    }

    @Test
    public void nothingIsLookedUpWhileTheSettingIsOffInHistory() {
        mData.setMode(MediaGroup.TYPE_HISTORY, StreamedData.MODE_SHOW);
        MediaGroup grid = createGrid(createVideo("stream"));
        resolve(grid, MediaGroup.TYPE_HISTORY);

        mData.setMode(StreamedData.MODE_SHOW);
        resolve(grid, MediaGroup.TYPE_HISTORY);

        assertTrue(mLookups.isEmpty());
        assertFalse(VideoGroup.from(grid, createSection(MediaGroup.TYPE_HISTORY)).get(0).isStreamedMarked);
    }

    /**
     * A live or upcoming one isn't marked (see VideoGroup), a short is never one
     */
    @Test
    public void onlyVideosThatCanBeStreamsAreLookedUp() {
        Video live = createCard("live");
        live.isLive = true;
        Video upcoming = createCard("upcoming");
        upcoming.isUpcoming = true;

        resolve(createGrid(createVideo("stream"), SimpleMediaItem.from(live), SimpleMediaItem.from(upcoming), createShort("short")),
                MediaGroup.TYPE_HISTORY);

        assertEquals(Collections.singletonList(Collections.singletonList("stream")), mLookups);
    }

    @Test
    public void videoIsLookedUpOnce() {
        resolve(createGrid(createVideo("stream"), createVideo("video")), MediaGroup.TYPE_HISTORY);
        resolve(createGrid(createVideo("stream"), createVideo("video"), createVideo("new")), MediaGroup.TYPE_HISTORY);

        assertEquals(Arrays.asList(Arrays.asList("stream", "video"), Collections.singletonList("new")), mLookups);
    }

    /**
     * Not known while it's live or to come: it's tried again with the next cards
     */
    @Test
    public void videoLeftOutIsTriedAgain() {
        resolve(createGrid(createVideo("stream"), createVideo("unknown")), MediaGroup.TYPE_HISTORY);
        resolve(createGrid(createVideo("stream"), createVideo("unknown")), MediaGroup.TYPE_HISTORY);

        assertEquals(Arrays.asList(Arrays.asList("stream", "unknown"), Collections.singletonList("unknown")), mLookups);
    }

    @Test
    public void failedLookupShowsTheCardsAndIsTriedAgain() {
        mManager.resetForTesting(videoIds -> {
            mLookups.add(videoIds);
            return TestFlows.error(new IllegalStateException("No network"));
        });
        MediaGroup grid = createGrid(createVideo("stream"));

        List<MediaGroup> shown = resolve(grid, MediaGroup.TYPE_HISTORY);
        resolve(grid, MediaGroup.TYPE_HISTORY);

        assertEquals(1, shown.size());
        assertFalse(VideoGroup.from(grid, createSection(MediaGroup.TYPE_HISTORY)).get(0).isStreamedMarked);
        assertEquals(2, mLookups.size());
    }

    @Test
    public void videosAreKeptOnDisk() {
        resolve(createGrid(createVideo("stream"), createVideo("video")), MediaGroup.TYPE_HISTORY);

        mManager.saveVideosForTesting();
        mManager.restoreVideosForTesting();
        ShadowLooper.shadowMainLooper().idle();
        mLookups.clear();

        MediaGroup grid = createGrid(createVideo("stream"), createVideo("video"));
        resolve(grid, MediaGroup.TYPE_HISTORY);
        VideoGroup group = VideoGroup.from(grid, createSection(MediaGroup.TYPE_HISTORY));

        assertTrue(mLookups.isEmpty());
        assertTrue(group.get(0).isStreamedMarked);
        assertFalse(group.get(1).isStreamedMarked);
    }

    @Test
    public void brokenLinesOnDiskAreSkipped() {
        FileHelpers.stringToFile("stream\t1\nbroken\n\t1\nempty\t\nother\t2\n", mManager.getVideosFileForTesting());

        mManager.restoreVideosForTesting();
        ShadowLooper.shadowMainLooper().idle();
        resolve(createGrid(createVideo("stream"), createVideo("broken"), createVideo("empty"), createVideo("other")), MediaGroup.TYPE_HISTORY);

        assertEquals(Collections.singletonList(Arrays.asList("broken", "empty", "other")), mLookups);
    }

    private Flow<Map<String, Boolean>> lookup(List<String> videoIds) {
        mLookups.add(videoIds);
        Map<String, Boolean> result = new HashMap<>();

        for (String videoId : videoIds) {
            if (mStreams.containsKey(videoId)) {
                result.put(videoId, mStreams.get(videoId));
            }
        }

        return TestFlows.just(result);
    }

    private List<MediaGroup> resolve(MediaGroup grid, int sectionType) {
        List<MediaGroup> shown = new ArrayList<>();
        TestFlows.subscribe(new HiddenVideoResolver(mContext, mManager, ShortsDateManagerEntryPoint.from(mContext), new MembershipManager(mContext, () -> MembersDataEntryPoint.from(mContext)), CollaborationManagerEntryPoint.from(mContext), () -> MembersDataEntryPoint.from(mContext), () -> ChannelGroupFilterDataEntryPoint.from(mContext)).resolveGroup(TestFlows.just(grid), createSection(sectionType)), shown::add);
        return shown;
    }

    /**
     * Nothing else holds the cards (see HiddenVideoResolver)
     */
    private void disableOtherLookups() {
        CollaborationsData collaborationsData = CollaborationsDataEntryPoint.from(mContext);
        mCollaborationsMode = collaborationsData.getMode();
        collaborationsData.setMode(CollaborationsData.MODE_SHOW);
        WatchLaterData watchLaterData = WatchLaterDataEntryPoint.from(mContext);
        mWatchLaterMode = watchLaterData.getMode();
        watchLaterData.setMode(WatchLaterData.MODE_SHOW);
        MainUIData mainUIData = MainUIDataEntryPoint.from(mContext);
        mShortsDateEnabled = mainUIData.isShortsDateEnabled();
        mainUIData.setShortsDateEnabled(false);
        AiSListFilterData aiSListData = AiSListFilterDataEntryPoint.from(mContext);

        for (int list : new int[] {AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.LIST_WARNLIST}) {
            aiSListData.setEverythingEnabled(list, false);

            for (int section = 0; section < AiSListFilterData.SECTION_COUNT; section++) {
                aiSListData.setHideEnabled(list, section, false);
            }
        }
    }

    private void deleteVideosFile() {
        File file = mManager.getVideosFileForTesting();

        if (file.exists()) {
            file.delete();
        }
    }

    private static BrowseSection createSection(int type) {
        return new BrowseSection(type, "Section", BrowseSection.TYPE_GRID, 0);
    }

    private static MediaGroup createGrid(MediaItem... items) {
        return new TestMediaGroup(Arrays.asList(items));
    }

    private static MediaItem createVideo(String videoId) {
        return SimpleMediaItem.from(createCard(videoId));
    }

    /**
     * Only what the cards read, the rest is empty
     */
    private static MediaItem createShort(String videoId) {
        Map<String, Object> values = new HashMap<>();
        values.put("getVideoId", videoId);
        values.put("getTitle", "Short " + videoId);
        values.put("getSecondTitle", HISTORY_INFO);
        values.put("isShorts", true);

        return (MediaItem) Proxy.newProxyInstance(MediaItem.class.getClassLoader(), new Class<?>[] {MediaItem.class}, (proxy, method, args) -> {
            switch (method.getName()) {
                case "equals":
                    return proxy == args[0];
                case "hashCode":
                    return System.identityHashCode(proxy);
                case "toString":
                    return "Short " + videoId;
            }

            if (values.containsKey(method.getName())) {
                return values.get(method.getName());
            }

            Class<?> type = method.getReturnType();

            if (type == boolean.class) {
                return false;
            } else if (type == int.class) {
                return -1;
            } else if (type == long.class) {
                return -1L;
            } else if (type == double.class) {
                return 0.0;
            }

            return null;
        });
    }

    private static Video createCard(String videoId) {
        Video video = new Video();
        video.videoId = videoId;
        video.title = "Video " + videoId;
        video.secondTitle = HISTORY_INFO;
        return video;
    }

    private static final class TestMediaGroup implements MediaGroup {
        private final List<MediaItem> mItems;

        TestMediaGroup(List<MediaItem> items) {
            mItems = items;
        }

        @Override
        public int getType() {
            return MediaGroup.TYPE_HISTORY;
        }

        @Override
        public List<MediaItem> getMediaItems() {
            return mItems;
        }

        @Override
        public String getTitle() {
            return "History";
        }

        @Override
        public String getChannelId() {
            return null;
        }

        @Override
        public String getParams() {
            return null;
        }

        @Override
        public String getReloadPageKey() {
            return null;
        }

        @Override
        public String getNextPageKey() {
            return null;
        }

        @Override
        public String getChannelUrl() {
            return null;
        }

        @Override
        public boolean isEmpty() {
            return mItems.isEmpty();
        }

        @Override
        public int getTopic() {
            return MediaGroup.TOPIC_NONE;
        }

        @Override
        public boolean isChannelRow() {
            return false;
        }

        @Override
        public boolean isSearchTopicRow() {
            return false;
        }

        @Override
        public int getRowKind() {
            return ROW_KIND_NONE;
        }

        @Override
        public int getFilteredVideoCount() {
            return 0;
        }
    }
}
