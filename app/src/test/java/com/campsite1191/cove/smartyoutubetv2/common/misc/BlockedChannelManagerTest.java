package com.campsite1191.cove.manager;

import android.content.Context;
import android.util.Pair;

import com.campsite1191.cove.di.AiSListEntryPoint;
import com.campsite1191.cove.di.BlockedChannelDataEntryPoint;
import com.campsite1191.cove.di.BlockedChannelManagerEntryPoint;
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem;
import com.campsite1191.cove.util.prefs.GlobalPreferences;
import com.campsite1191.cove.model.Video;
import com.campsite1191.cove.config.prefs.BlockedChannelData;
import com.campsite1191.cove.util.Utils;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;


import com.campsite1191.cove.coroutines.TestFlows;
import kotlinx.coroutines.flow.Flow;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * The cards of Home have the channel name alone: the channel is found by the name, then by the video (see BlockedChannelManager)
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class BlockedChannelManagerTest {
    private static final String NEWS_ID = "UCaaaaaaaaaaaaaaaaaaaaaa";
    private static final String FAKE_NEWS_ID = "UCbbbbbbbbbbbbbbbbbbbbbb"; // another channel named "News"
    private static final String FEXL_ID = "UCcccccccccccccccccccccc";
    private static final String FREQUENSI_ID = "UCdddddddddddddddddddddd";
    private static final String COLLABORATION = "Fexl and Frequensi"; // uploaded by Fexl
    private static final Map<String, Map<String, String>> HANDLES = new HashMap<>(); // video id -> its owners' handles -> their channel ids

    static {
        HANDLES.put("news", Collections.singletonMap("@News", NEWS_ID));
        HANDLES.put("renamed", Collections.singletonMap("@News", NEWS_ID)); // the channel is now "News Daily"
        HANDLES.put("fake", Collections.singletonMap("@FakeNews", FAKE_NEWS_ID));
        Map<String, String> collaboration = new LinkedHashMap<>(); // the uploader first
        collaboration.put("@fexl", FEXL_ID);
        collaboration.put("@Frequensyt", FREQUENSI_ID);
        HANDLES.put("collab", collaboration);
        HANDLES.put("fexl", Collections.singletonMap("@fexl", FEXL_ID));
    }

    private final Context mContext = RuntimeEnvironment.getApplication();

    @Before
    public void setUp() {
        // Robolectric makes a new application for each test, but the preferences keep the first one: the Hilt graph is
        // per application, so a stale context would resolve another manager than the one injected here.
        GlobalPreferences.sInstance = null;
        GlobalPreferences.instance(mContext);
        getData().clear();
        AiSListManager aiSListManager = AiSListEntryPoint.from(mContext);
        aiSListManager.setListsForTesting(Collections.emptySet(), Collections.emptySet());
        aiSListManager.setHandleLookupForTesting(this::lookUp);
        BlockedChannelManagerEntryPoint.from(mContext).resetForTesting(this::lookUp);
    }

    @After
    public void tearDown() {
        getData().clear();
        Utils.sHandler.removeCallbacksAndMessages(null);
    }

    @Test
    public void homeCardIsBlockedWithItsChannelId() {
        getManager().block(createVideo("news", "News"));

        assertEquals(Collections.singletonList(new Pair<>(NEWS_ID, "News")), getData().getChannelIdsWithNames());
        assertFalse(getManager().isBlocked(createVideo("fake", "News", FAKE_NEWS_ID)));
    }

    @Test
    public void otherChannelOfTheSameNameIsNotBlocked() {
        getData().addChannel(NEWS_ID, "News");
        Video fake = createVideo("fake", "News");
        Video news = createVideo("news", "News");

        resolve(fake, news);

        assertFalse(getManager().isBlocked(fake));
        assertTrue(getManager().isBlocked(news));
    }

    @Test
    public void otherChannelOfTheSameNameCanBeBlockedToo() {
        getData().addChannel(NEWS_ID, "News");
        Video fake = createVideo("fake", "News");

        resolve(fake);
        getManager().block(fake);

        assertEquals(2, getData().getChannelCount());
        assertTrue(getData().containsChannel(NEWS_ID, "News"));
        assertTrue(getData().containsChannel(FAKE_NEWS_ID, "News"));
    }

    @Test
    public void renamedChannelIsBlocked() {
        getData().addChannel(NEWS_ID, "News");
        Video renamed = createVideo("renamed", "News Daily");

        resolve(renamed);

        assertTrue(getManager().isBlocked(renamed));
    }

    /**
     * The id its name was found to have tells
     */
    @Test
    public void renamedChannelIsBlockedWhenItsVideoIsNotFound() {
        getData().addChannel(NEWS_ID, "News");
        TestFlows.subscribe(AiSListEntryPoint.from(mContext).resolveHandles(Collections.singletonMap("News Daily", "renamed")));
        Video unknown = createVideo("unknown", "News Daily");

        TestFlows.subscribe(getManager().resolve(Collections.singletonList(unknown)));

        assertTrue(getManager().isBlocked(unknown));
    }

    /**
     * As before the ids
     */
    @Test
    public void channelIsBlockedByNameWhenItsVideoIsNotFound() {
        getData().addChannel(NEWS_ID, "News");
        Video unknown = createVideo("unknown", "News");

        resolve(unknown);

        assertTrue(getManager().isBlocked(unknown));
    }

    @Test
    public void renamedChannelIsUnblockedFromItsCard() {
        getData().addChannel(NEWS_ID, "News");
        Video renamed = createVideo("renamed", "News Daily");

        resolve(renamed);
        getManager().unblock(renamed);

        assertTrue(getData().isEmpty());
    }

    /**
     * A playlist's video id is its first video's, maybe of another channel
     */
    @Test
    public void playlistIsMatchedByName() {
        getData().addChannel(NEWS_ID, "News");
        Video playlist = createVideo("fake", "News");
        playlist.itemType = MediaItem.TYPE_PLAYLIST;

        resolve(playlist);

        assertTrue(getManager().isBlocked(playlist));
    }

    /**
     * Blocked from the Collaborators panel: a collaboration goes by any of its channels, not only by the uploader
     */
    @Test
    public void collaborationIsBlockedByItsOtherChannel() {
        getData().addChannel(FREQUENSI_ID, "Frequensi");
        Video collaboration = createVideo("collab", COLLABORATION);

        resolve(collaboration);

        assertTrue(getManager().isBlocked(collaboration));
    }

    /**
     * A card of search has its uploader's id (from its menu's Go to channel): its other channel blocks it too
     */
    @Test
    public void collaborationWithItsUploadersIdIsBlockedByItsOtherChannel() {
        getData().addChannel(FREQUENSI_ID, "Frequensi");
        Video collaboration = createVideo("collab", COLLABORATION, FEXL_ID);

        resolve(collaboration);

        assertTrue(getManager().isBlocked(collaboration));
    }

    @Test
    public void collaborationIsBlockedByItsUploader() {
        getData().addChannel(FEXL_ID, "Fexl");
        Video collaboration = createVideo("collab", COLLABORATION);

        resolve(collaboration);

        assertTrue(getManager().isBlocked(collaboration));
    }

    /**
     * The ids its name was found to have tell
     */
    @Test
    public void collaborationIsBlockedWhenItsVideoIsNotFound() {
        getData().addChannel(FREQUENSI_ID, "Frequensi");
        TestFlows.subscribe(AiSListEntryPoint.from(mContext).resolveHandles(Collections.singletonMap(COLLABORATION, "collab")));
        Video unknown = createVideo("unknown", COLLABORATION);

        TestFlows.subscribe(getManager().resolve(Collections.singletonList(unknown)));

        assertTrue(getManager().isBlocked(unknown));
    }

    /**
     * The other channel of the collaboration is blocked, not the uploader
     */
    @Test
    public void uploaderStaysWhenItsCollaboratorIsBlocked() {
        getData().addChannel(FREQUENSI_ID, "Frequensi");
        Video fexl = createVideo("fexl", "Fexl");

        resolve(fexl);

        assertFalse(getManager().isBlocked(fexl));
    }

    @Test
    public void collaborationIsUnblockedFromItsCard() {
        getData().addChannel(FREQUENSI_ID, "Frequensi");
        Video collaboration = createVideo("collab", COLLABORATION);

        resolve(collaboration);
        getManager().unblock(collaboration);

        assertTrue(getData().isEmpty());
        assertFalse(getManager().isBlocked(collaboration));
    }

    /**
     * A channel of the Collaborators panel is blocked with its id and name
     */
    @Test
    public void collaboratorIsBlockedWithItsId() {
        Video channel = new Video();
        channel.channelId = FREQUENSI_ID;
        channel.author = "Frequensi";

        getManager().block(channel);

        assertEquals(Collections.singletonList(new Pair<>(FREQUENSI_ID, "Frequensi")), getData().getChannelIdsWithNames());
        assertTrue(getManager().isBlocked(channel));
    }

    /**
     * Each name once, then the cards that might be the blocked channel's by their video, as HiddenVideoResolver does
     */
    private void resolve(Video... videos) {
        Map<String, String> videoIdByKey = new HashMap<>();

        for (Video video : videos) {
            videoIdByKey.putIfAbsent(AiSListManager.getLookupKey(video), video.videoId);
        }

        TestFlows.subscribe(AiSListEntryPoint.from(mContext).resolveHandles(videoIdByKey));
        TestFlows.subscribe(getManager().resolve(Arrays.asList(videos)));
    }

    private Flow<Map<String, String>> lookUp(String videoId) {
        Map<String, String> handles = HANDLES.get(videoId);

        return handles != null ? TestFlows.just(handles) : TestFlows.error(new IllegalStateException("No handle"));
    }

    private BlockedChannelManager getManager() {
        return BlockedChannelManagerEntryPoint.from(mContext);
    }

    private BlockedChannelData getData() {
        return BlockedChannelDataEntryPoint.from(mContext);
    }

    /**
     * A card of Home: the channel name alone
     */
    private static Video createVideo(String videoId, String author) {
        return createVideo(videoId, author, null);
    }

    private static Video createVideo(String videoId, String author, String channelId) {
        Video video = new Video();
        video.videoId = videoId;
        video.title = "Video " + videoId;
        video.author = author;
        video.channelId = channelId;
        video.secondTitle = author + " • 5K views • 3 weeks ago";
        return video;
    }
}
