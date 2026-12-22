package com.campsite1191.cove.playback.models.controllers;

import android.os.Looper;

import com.campsite1191.cove.media.googlecommon.common.helpers.NoAnswerException;
import com.campsite1191.cove.media.mediaserviceinterfaces.ContentService;
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService;
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup;
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem;
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata;
import com.campsite1191.cove.util.prefs.GlobalPreferences;
import com.campsite1191.cove.model.BrowseSection;
import com.campsite1191.cove.model.Playlist;
import com.campsite1191.cove.model.SimpleMediaItem;
import com.campsite1191.cove.model.Video;
import com.campsite1191.cove.model.VideoGroup;
import com.campsite1191.cove.view.PlaybackView;
import com.campsite1191.cove.di.MembersDataEntryPoint;
import com.campsite1191.cove.di.AiSListFilterDataEntryPoint;
import com.campsite1191.cove.di.ChannelGroupFilterDataEntryPoint;
import com.campsite1191.cove.di.CollaborationManagerEntryPoint;
import com.campsite1191.cove.di.ShortsDateManagerEntryPoint;
import com.campsite1191.cove.di.StreamedManagerEntryPoint;
import com.campsite1191.cove.di.BrowseProcessorManagerEntryPoint;
import com.campsite1191.cove.manager.HiddenVideoResolver;
import com.campsite1191.cove.manager.MembershipManager;
import com.campsite1191.cove.manager.PlaylistSearch;
import com.campsite1191.cove.config.prefs.AiSListFilterData;
import com.campsite1191.cove.config.prefs.WatchLaterData;
import com.campsite1191.cove.di.WatchLaterDataEntryPoint;
import com.campsite1191.cove.util.Utils;
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaGroup;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;
import org.robolectric.shadows.ShadowToast;


import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import com.campsite1191.cove.coroutines.TestFlows;
import com.campsite1191.cove.coroutines.TestSubject;
import kotlinx.coroutines.flow.Flow;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
// The synchronous looper these tests were written against: posted tasks run at once, as on API 28
@LooperMode(LooperMode.Mode.LEGACY)
public class SuggestionsControllerTest {
    private int mShortsWatchLaterMode;
    private boolean[] mAiSListEverything;
    private boolean[][] mAiSListSections;

    @Before
    public void setUp() {
        Playlist.instance().clear();
        // Robolectric makes a new application for each test, but the preferences keep the first one: the Hilt graph is
        // per application, so a stale context would resolve another instance than the one injected here.
        GlobalPreferences.sInstance = null;
        GlobalPreferences.instance(RuntimeEnvironment.getApplication()); // the context of VideoGroup's filters
        ShadowToast.reset();
        // On by default: a page of the Shorts section would wait for the account's Watch later, loaded for real (see HiddenVideoResolver)
        WatchLaterData watchLater = WatchLaterDataEntryPoint.from(RuntimeEnvironment.getApplication());
        mShortsWatchLaterMode = watchLater.getMode(MediaGroup.TYPE_SHORTS);
        watchLater.setMode(MediaGroup.TYPE_SHORTS, WatchLaterData.MODE_SHOW);
        // On in every section by default too: the page would wait for AiSList's first load, which never ends here (see HiddenVideoResolver)
        AiSListFilterData aiSList = AiSListFilterDataEntryPoint.from(RuntimeEnvironment.getApplication());
        mAiSListEverything = new boolean[2];
        mAiSListSections = new boolean[2][AiSListFilterData.SECTION_COUNT];

        for (int list = 0; list < 2; list++) {
            mAiSListEverything[list] = aiSList.isEverythingEnabled(list);
            aiSList.setEverythingEnabled(list, false);

            for (int section = 0; section < AiSListFilterData.SECTION_COUNT; section++) {
                mAiSListSections[list][section] = aiSList.isSectionChecked(list, section);
                aiSList.setHideEnabled(list, section, false);
            }
        }
    }

    @After
    public void tearDown() {
        AiSListFilterData aiSList = AiSListFilterDataEntryPoint.from(RuntimeEnvironment.getApplication());

        for (int list = 0; list < 2; list++) {
            aiSList.setEverythingEnabled(list, mAiSListEverything[list]);

            for (int section = 0; section < AiSListFilterData.SECTION_COUNT; section++) {
                aiSList.setHideEnabled(list, section, mAiSListSections[list][section]);
            }
        }

        Playlist.instance().clear();
        WatchLaterDataEntryPoint.from(RuntimeEnvironment.getApplication()).setMode(MediaGroup.TYPE_SHORTS, mShortsWatchLaterMode);
        // A load of the metadata asked again (see SuggestionsController#METADATA_RETRY_MS)
        Utils.sHandler.removeCallbacksAndMessages(null);
    }

    @Test
    public void mixAutoplayPrefersInMixItemOverSection() throws Exception {
        Video current = video("current", "RDxxxx");
        Video mixNext = video("mixNext", "RDxxxx");
        current.nextMediaItem = SimpleMediaItem.from(mixNext);

        TestController controller = new TestController(current);
        controller.onNewVideo(current);

        Field field = SuggestionsController.class.getDeclaredField("mNextSectionVideo");
        field.setAccessible(true);
        field.set(controller, video("section", null));

        assertEquals("mixNext", controller.getNext().videoId);
    }

    /**
     * A result of a search inside a playlist (#156) goes on with the playlist's next video, not with the next result: its group is
     * the whole playlist (see PlaylistSearch.Videos)
     */
    @Test
    public void aSearchResultGoesOnWithThePlaylist() throws Exception {
        List<MediaItem> items = new ArrayList<>();

        for (String[] card : new String[][] {{"v1", "Minecraft survival"}, {"v2", "Cooking pasta"}, {"v3", "Minecraft cooking"}}) {
            Video video = video(card[0], "PLtest");
            video.title = card[1];
            items.add(SimpleMediaItem.from(video));
        }

        YouTubeMediaGroup group = new YouTubeMediaGroup(MediaGroup.TYPE_CHANNEL_UPLOADS);
        group.setMediaItems(items);
        List<Video> found = new PlaylistSearch.Videos(group, "Test playlist").find(PlaylistSearch.getQueryWords("minecraft"));
        Video current = found.get(0);
        TestController controller = new TestController(current);

        Method findNext = SuggestionsController.class.getDeclaredMethod("findNextSectionVideo", Video.class);
        findNext.setAccessible(true);
        findNext.invoke(controller, current);

        Field field = SuggestionsController.class.getDeclaredField("mNextSectionVideo");
        field.setAccessible(true);
        assertEquals("v2", ((Video) field.get(controller)).videoId);
    }

    /**
     * YouTube's next video is the one playing when a playlist (or a mix) has it twice in a row: it isn't played again, Repeat off
     */
    @Test
    public void theVideoPlayingIsntItsOwnNext() {
        for (String playlistId : new String[] {"PLxxxx", "RDxxxx"}) {
            Video current = video("current", playlistId);
            current.nextMediaItem = SimpleMediaItem.from(video("current", playlistId));
            TestController controller = new TestController(current);

            assertNull(playlistId, controller.getNext());

            current.nextMediaItem = SimpleMediaItem.from(video("other", playlistId));
            assertEquals(playlistId, "other", controller.getNext().videoId);
        }
    }

    /**
     * A Short of the Shorts section or of the Shorts row of Home goes on with its group: not with YouTube's next video, a regular one
     * (SmartTube #6490)
     */
    @Test
    public void aShortOfAShortsGroupGoesOnWithItsGroupNotYouTubesNext() {
        for (int type : new int[]{MediaGroup.TYPE_SHORTS, MediaGroup.TYPE_HOME}) {
            VideoGroup group = shortsGroup(type, "page2", "s1", "s2", "s3");
            Video current = group.get(0);
            current.nextMediaItem = SimpleMediaItem.from(video("regular", null));
            ShortsController controller = new ShortsController(current);

            assertTrue("type " + type, controller.isShortsGroupPlaying());
            assertEquals("type " + type, "s2", controller.getNext().videoId);
        }
    }

    /**
     * The last of its group's cards: none till the group's next page has it, not YouTube's next video
     */
    @Test
    public void theLastShortOfItsGroupHasNoNextTillTheNextPage() {
        VideoGroup group = shortsGroup(MediaGroup.TYPE_SHORTS, "page2", "s1", "s2");
        Video current = group.get(1);
        current.nextMediaItem = SimpleMediaItem.from(video("regular", null));
        ShortsController controller = new ShortsController(current);

        assertTrue(controller.isShortsGroupPlaying());
        assertNull(controller.getNext());
    }

    /**
     * A Short of another section, as Subscriptions, goes on as a video does: with YouTube's next one
     */
    @Test
    public void aShortOfAnotherSectionGoesOnWithYouTubesNext() {
        VideoGroup group = shortsGroup(MediaGroup.TYPE_SUBSCRIPTIONS, "page2", "s1", "s2");
        Video current = group.get(1);
        current.nextMediaItem = SimpleMediaItem.from(video("regular", null));
        ShortsController controller = new ShortsController(current);

        assertFalse(controller.isShortsGroupPlaying());
        assertEquals("regular", controller.getNext().videoId);
    }

    /**
     * Down on the last card: the group's next page is loaded, the Short says it waits, and the next Short opens once the page has it
     */
    @Test
    public void theNextShortOpensOnceTheGroupsNextPageHasIt() throws Exception {
        VideoGroup group = shortsGroup(MediaGroup.TYPE_SHORTS, "page2", "s1", "s2");
        ShortsController controller = new ShortsController(group.get(1));
        TestSubject<MediaGroup> page = new TestSubject<>();
        controller.mPage = page;
        int[] runs = {0};

        controller.loadNextShort(() -> runs[0]++);

        assertEquals(1, controller.mLoads);
        assertEquals("page2", controller.mLoaded.getNextPageKey());
        assertEquals("Please wait while data is loading…", ShadowToast.getTextOfLatestToast());
        assertEquals(0, runs[0]);

        page.onNext(page("page3", "s3", "s4"));
        page.onComplete();
        pumpUntil(() -> runs[0] == 1);

        assertEquals(1, runs[0]);
        assertEquals(4, group.getSize());
        assertEquals("s3", controller.getNext().videoId);
        assertEquals(1, ShadowToast.shownToastCount());
    }

    /**
     * The page didn't load: the Short stays, and says so. Asked again, the page is loaded again.
     */
    @Test
    public void aFailedLoadKeepsTheShortAndSaysSo() {
        VideoGroup group = shortsGroup(MediaGroup.TYPE_SHORTS, "page2", "s1", "s2");
        ShortsController controller = new ShortsController(group.get(1));
        controller.mPage = TestFlows.error(new IllegalStateException("offline"));
        int[] runs = {0};

        controller.loadNextShort(() -> runs[0]++);

        assertEquals("Couldn't load more Shorts", ShadowToast.getTextOfLatestToast());

        controller.loadNextShort(() -> runs[0]++);

        assertEquals(2, controller.mLoads);
        assertEquals(0, runs[0]);
        assertEquals(2, group.getSize());
        assertEquals("Couldn't load more Shorts", ShadowToast.getTextOfLatestToast());
    }

    /**
     * A page without a Short to play: the Short stays, and says the page had none to load
     */
    @Test
    public void aPageWithoutANextShortKeepsTheShort() throws Exception {
        VideoGroup group = shortsGroup(MediaGroup.TYPE_SHORTS, "page2", "s1", "s2");
        ShortsController controller = new ShortsController(group.get(1));
        controller.mPage = TestFlows.just(page("page3"));
        int[] runs = {0};

        controller.loadNextShort(() -> runs[0]++);
        pumpUntil(() -> "Couldn't load more Shorts".equals(ShadowToast.getTextOfLatestToast()));

        assertEquals(0, runs[0]);
        assertEquals("Couldn't load more Shorts", ShadowToast.getTextOfLatestToast());
    }

    /**
     * The end of the feed (no next page): the Short stays, and says there are no more. The service has none to give (see
     * YouTubeContentService.continueGroup: null, Coroutines's error).
     */
    @Test
    public void theEndOfTheFeedSaysThereAreNoMoreShorts() {
        VideoGroup group = shortsGroup(MediaGroup.TYPE_SHORTS, null, "s1", "s2");
        ShortsController controller = new ShortsController(group.get(1));
        controller.mPage = TestFlows.error(new NoSuchElementException("fromNullable result is null"));
        int[] runs = {0};

        controller.loadNextShort(() -> runs[0]++);

        assertEquals(0, runs[0]);
        assertEquals("No more Shorts", ShadowToast.getTextOfLatestToast());
    }

    /**
     * Another video opened meanwhile: the page is added to the group, the callback doesn't run
     */
    @Test
    public void thePageOfAShortThatNoLongerPlaysDoesntOpenItsNext() throws Exception {
        VideoGroup group = shortsGroup(MediaGroup.TYPE_SHORTS, "page2", "s1", "s2");
        ShortsController controller = new ShortsController(group.get(1));
        TestSubject<MediaGroup> page = new TestSubject<>();
        controller.mPage = page;
        int[] runs = {0};

        controller.loadNextShort(() -> runs[0]++);
        controller.mVideo = video("another", null);
        page.onNext(page("page3", "s3"));
        page.onComplete();
        pumpUntil(() -> group.getSize() == 3);

        assertEquals(0, runs[0]);
        assertEquals(3, group.getSize());
    }

    /**
     * Asked again while the page loads: one load, and the last callback runs only
     */
    @Test
    public void askedAgainWhileThePageLoadsTheLastCallbackRuns() throws Exception {
        VideoGroup group = shortsGroup(MediaGroup.TYPE_SHORTS, "page2", "s1", "s2");
        ShortsController controller = new ShortsController(group.get(1));
        TestSubject<MediaGroup> page = new TestSubject<>();
        controller.mPage = page;
        List<String> runs = new ArrayList<>();

        controller.loadNextShort(() -> runs.add("first"));
        controller.loadNextShort(() -> runs.add("second"));
        page.onNext(page("page3", "s3"));
        page.onComplete();
        pumpUntil(() -> runs.size() == 1);

        assertEquals(1, controller.mLoads);
        assertEquals(1, runs.size());
        assertEquals("second", runs.get(0));
    }

    /**
     * The group's next page is loaded ahead, from the Short 5 cards before the end of the group, once
     */
    @Test
    public void theNextPageIsLoadedAheadFiveCardsBeforeTheEnd() throws Exception {
        VideoGroup group = shortsGroup(MediaGroup.TYPE_SHORTS, "page2", "s1", "s2", "s3", "s4", "s5", "s6", "s7", "s8");
        ShortsController controller = new ShortsController(group.get(1));
        controller.mPage = TestFlows.never();

        continueShortsGroupIfNeeded(controller, group.get(1)); // 6 cards after it
        assertEquals(0, controller.mLoads);

        continueShortsGroupIfNeeded(controller, group.get(2)); // 5
        assertEquals(1, controller.mLoads);

        continueShortsGroupIfNeeded(controller, group.get(3)); // the load runs
        assertEquals(1, controller.mLoads);
    }

    /**
     * No next page (the end of the feed), or not a Shorts group: nothing to load ahead
     */
    @Test
    public void nothingIsLoadedAheadWithoutANextPageOrOutsideAShortsGroup() throws Exception {
        VideoGroup end = shortsGroup(MediaGroup.TYPE_SHORTS, null, "s1", "s2");
        VideoGroup subscriptions = shortsGroup(MediaGroup.TYPE_SUBSCRIPTIONS, "page2", "s3", "s4");
        ShortsController controller = new ShortsController(end.get(0));
        controller.mPage = TestFlows.never();

        continueShortsGroupIfNeeded(controller, end.get(0));
        continueShortsGroupIfNeeded(controller, subscriptions.get(0));

        assertEquals(0, controller.mLoads);
    }

    private static void continueShortsGroupIfNeeded(SuggestionsController controller, Video video) throws Exception {
        Method method = SuggestionsController.class.getDeclaredMethod("continueShortsGroupIfNeeded", Video.class);
        method.setAccessible(true);
        method.invoke(controller, video);
    }

    private static Video video(String videoId, String playlistId) {
        Video video = new Video();
        video.videoId = videoId;
        video.playlistId = playlistId;
        return video;
    }

    /**
     * A group of Shorts of a section (see MediaGroup.TYPE_SHORTS), as the browse fragment has it: its cards and its next page
     */
    private static VideoGroup shortsGroup(int type, String nextPageKey, String... videoIds) {
        MediaGroup mediaGroup = mediaGroup(type, nextPageKey, videoIds);
        return VideoGroup.from(mediaGroup, new BrowseSection(type, "Shorts", BrowseSection.TYPE_GRID, 0));
    }

    /**
     * The group's next page, of the Shorts section
     */
    private static MediaGroup page(String nextPageKey, String... videoIds) {
        return mediaGroup(MediaGroup.TYPE_SHORTS, nextPageKey, videoIds);
    }

    private static MediaGroup mediaGroup(int type, String nextPageKey, String... videoIds) {
        List<MediaItem> items = new ArrayList<>();

        for (String videoId : videoIds) {
            Map<String, Object> values = new HashMap<>();
            values.put("getVideoId", videoId);
            values.put("getTitle", "Short " + videoId);
            values.put("getType", MediaItem.TYPE_VIDEO);
            values.put("isShorts", true);
            items.add(stub(MediaItem.class, values));
        }

        Map<String, Object> values = new HashMap<>();
        values.put("getType", type);
        values.put("getTitle", "Shorts");
        values.put("getMediaItems", items);
        values.put("getNextPageKey", nextPageKey);

        return stub(MediaGroup.class, values);
    }

    /**
     * By method name; the defaults (false, 0, null) for the others, and an object's own identity
     */
    private static <T> T stub(Class<T> type, Map<String, Object> values) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
            switch (method.getName()) {
                case "hashCode":
                    return System.identityHashCode(proxy);
                case "equals":
                    return proxy == args[0];
                case "toString":
                    return type.getSimpleName() + values;
            }

            if (values.containsKey(method.getName())) {
                return values.get(method.getName());
            }

            Class<?> returned = method.getReturnType();

            if (returned == boolean.class) {
                return false;
            } else if (returned == int.class) {
                return 0;
            } else if (returned == long.class) {
                return 0L;
            } else if (returned == float.class) {
                return 0f;
            }

            return null;
        }));
    }

    /**
     * YFYMBQ6A (electriceel#157): the one load of the video's metadata, which says what plays next, failed behind a proxy and was never
     * asked again. A failed load is asked again after 2, 5 and 15 s, saying why it failed and the host of the server it failed with, with
     * no toast for the network's failures; the next video waited for asks a round of its own.
     */
    @Test
    public void aFailedLoadOfTheMetadataIsAskedAgainAfterABackoff() {
        MetadataController controller = new MetadataController(video("current", null));

        controller.onVideoLoaded(controller.getVideo());
        assertEquals(1, controller.mLoads.size());
        assertTrue(controller.isMetadataPending());
        assertNull(controller.getMetadataError());

        controller.mLoads.get(0).onError(new NoAnswerException("HTTP 429 (www.youtube.com)"));
        assertEquals("HTTP 429 (www.youtube.com)", controller.getMetadataError());
        assertTrue("due again", controller.isMetadataPending());

        long[] delays = SuggestionsController.METADATA_RETRY_MS;

        for (int i = 0; i < delays.length; i++) {
            idle(delays[i] - 1);
            assertEquals(i + 1, controller.mLoads.size());
            idle(1);
            assertEquals(i + 2, controller.mLoads.size());
            // As RetrofitHelper throws it: the network's error, and the request's URL
            controller.mLoads.get(i + 1).onError(new IllegalStateException(
                    "java.net.SocketTimeoutException: timeout, request to https://www.youtube.com/youtubei/v1/next",
                    new SocketTimeoutException("timeout")));
        }

        assertEquals("timed out (www.youtube.com)", controller.getMetadataError());
        assertFalse("none due", controller.isMetadataPending());
        idle(60_000);
        assertEquals(4, controller.mLoads.size());
        assertEquals("said when the next video waits for it", 0, ShadowToast.shownToastCount());

        // The end of the video waits for it: a round of its own
        controller.requestMetadata(controller.getVideo(), SuggestionsController.METADATA_END);
        assertEquals(5, controller.mLoads.size());
        controller.mLoads.get(4).onError(new NoAnswerException("refused (www.youtube.com)"));
        idle(delays[0]);
        assertEquals(6, controller.mLoads.size());
    }

    /**
     * A load going on is waited for: not asked again on top of it. One due later is asked at once.
     */
    @Test
    public void theNextVideoWaitsOnALoadGoingOnAndAsksOneDueAtOnce() {
        MetadataController controller = new MetadataController(video("current", null));
        controller.onVideoLoaded(controller.getVideo());

        controller.requestMetadata(controller.getVideo(), SuggestionsController.METADATA_NEXT);
        assertEquals(1, controller.mLoads.size());

        controller.mLoads.get(0).onError(new NoAnswerException("empty answer (www.youtube.com)"));
        controller.requestMetadata(controller.getVideo(), SuggestionsController.METADATA_NEXT);
        assertEquals(2, controller.mLoads.size());
        // The one that was due isn't asked as well
        idle(SuggestionsController.METADATA_RETRY_MS[0]);
        assertEquals(2, controller.mLoads.size());
    }

    private static void idle(long ms) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    /**
     * The page lands through HiddenVideoResolver's lookups, whose restores post to the main thread: run what's posted to it,
     * giving the loaders' threads time to post, until the page is in (or the wait runs out and the assert says so)
     */
    private static void pumpUntil(java.util.function.BooleanSupplier done) throws InterruptedException {
        for (int i = 0; i < 100 && !done.getAsBoolean(); i++) {
            shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(10);
        }

        shadowOf(Looper.getMainLooper()).idle();
    }

    /**
     * Plays a video, with the app's context (see MessageHelpers): each load of its metadata is a subject of its own, in order
     */
    private static class MetadataController extends SuggestionsController {
        private final PlaybackView mPlayer = stub(PlaybackView.class, new HashMap<>());
        private final Video mVideo;
        private final List<TestSubject<MediaItemMetadata>> mLoads = new ArrayList<>();

        private MetadataController(Video video) {
            super(new HiddenVideoResolver(RuntimeEnvironment.getApplication(), StreamedManagerEntryPoint.from(RuntimeEnvironment.getApplication()), ShortsDateManagerEntryPoint.from(RuntimeEnvironment.getApplication()), new MembershipManager(RuntimeEnvironment.getApplication(), () -> MembersDataEntryPoint.from(RuntimeEnvironment.getApplication())), CollaborationManagerEntryPoint.from(RuntimeEnvironment.getApplication()), () -> MembersDataEntryPoint.from(RuntimeEnvironment.getApplication()), () -> ChannelGroupFilterDataEntryPoint.from(RuntimeEnvironment.getApplication())));
            mVideo = video;
            setAltContext(RuntimeEnvironment.getApplication());
            MediaItemService defaults = stub(MediaItemService.class, new HashMap<>());
            MediaItemService service = (MediaItemService) Proxy.newProxyInstance(MediaItemService.class.getClassLoader(),
                    new Class<?>[]{MediaItemService.class}, (proxy, method, args) -> {
                        if ("getMetadataObserve".equals(method.getName())) {
                            TestSubject<MediaItemMetadata> load = new TestSubject<>();
                            mLoads.add(load);
                            return load;
                        }

                        return method.invoke(defaults, args);
                    });

            try {
                Field field = SuggestionsController.class.getDeclaredField("mMediaItemService");
                field.setAccessible(true);
                field.set(this, service);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        public PlaybackView getPlayer() {
            return mPlayer;
        }

        @Override
        public Video getVideo() {
            return mVideo;
        }
    }

    private static class TestController extends SuggestionsController {
        private final PlaybackView mPlayer;
        private final Video mVideo;

        private TestController(Video video) {
            super(new HiddenVideoResolver(RuntimeEnvironment.getApplication(), StreamedManagerEntryPoint.from(RuntimeEnvironment.getApplication()), ShortsDateManagerEntryPoint.from(RuntimeEnvironment.getApplication()), new MembershipManager(RuntimeEnvironment.getApplication(), () -> MembersDataEntryPoint.from(RuntimeEnvironment.getApplication())), CollaborationManagerEntryPoint.from(RuntimeEnvironment.getApplication()), () -> MembersDataEntryPoint.from(RuntimeEnvironment.getApplication()), () -> ChannelGroupFilterDataEntryPoint.from(RuntimeEnvironment.getApplication())));
            mPlayer = (PlaybackView) Proxy.newProxyInstance(
                    PlaybackView.class.getClassLoader(),
                    new Class<?>[]{PlaybackView.class},
                    (proxy, method, args) -> null);
            mVideo = video;
        }

        @Override
        public PlaybackView getPlayer() {
            return mPlayer;
        }

        @Override
        public Video getVideo() {
            return mVideo;
        }
    }

    /**
     * Plays a Short, with the app's context (see MessageHelpers): its group's next pages are the one given, and counted
     */
    private static class ShortsController extends SuggestionsController {
        private final PlaybackView mPlayer = stub(PlaybackView.class, new HashMap<>());
        private Video mVideo;
        private Flow<MediaGroup> mPage;
        private MediaGroup mLoaded;
        private int mLoads;

        private ShortsController(Video video) {
            super(new HiddenVideoResolver(RuntimeEnvironment.getApplication(), StreamedManagerEntryPoint.from(RuntimeEnvironment.getApplication()), ShortsDateManagerEntryPoint.from(RuntimeEnvironment.getApplication()), new MembershipManager(RuntimeEnvironment.getApplication(), () -> MembersDataEntryPoint.from(RuntimeEnvironment.getApplication())), CollaborationManagerEntryPoint.from(RuntimeEnvironment.getApplication()), () -> MembersDataEntryPoint.from(RuntimeEnvironment.getApplication()), () -> ChannelGroupFilterDataEntryPoint.from(RuntimeEnvironment.getApplication())));
            mVideo = video;
            setAltContext(RuntimeEnvironment.getApplication());
            ContentService defaults = stub(ContentService.class, new HashMap<>());
            ContentService service = (ContentService) Proxy.newProxyInstance(ContentService.class.getClassLoader(),
                    new Class<?>[]{ContentService.class}, (proxy, method, args) -> {
                        if ("continueGroupObserve".equals(method.getName())) {
                            mLoads++;
                            mLoaded = (MediaGroup) args[0];
                            return mPage;
                        }

                        return method.invoke(defaults, args);
                    });

            try {
                setField("mContentService", service);
                setField("mBrowseProcessor", BrowseProcessorManagerEntryPoint.from(RuntimeEnvironment.getApplication()).create(item -> {}));
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }

        private void setField(String name, Object value) throws Exception {
            Field field = SuggestionsController.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(this, value);
        }

        @Override
        public PlaybackView getPlayer() {
            return mPlayer;
        }

        @Override
        public Video getVideo() {
            return mVideo;
        }
    }
}
