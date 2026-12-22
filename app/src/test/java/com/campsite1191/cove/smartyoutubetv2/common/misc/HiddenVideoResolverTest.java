package com.campsite1191.cove.manager;

import android.content.Context;

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup;
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem;
import com.campsite1191.cove.util.prefs.GlobalPreferences;
import com.campsite1191.cove.model.BrowseSection;
import com.campsite1191.cove.model.SimpleMediaItem;
import com.campsite1191.cove.model.Video;
import com.campsite1191.cove.model.VideoGroup;
import com.campsite1191.cove.config.prefs.AiSListFilterData;
import com.campsite1191.cove.config.prefs.AppPrefs;
import com.campsite1191.cove.config.prefs.ChannelGroupFilterData;
import com.campsite1191.cove.config.prefs.CollaborationsData;
import com.campsite1191.cove.config.prefs.MembersData;
import com.campsite1191.cove.config.prefs.WatchLaterData;
import com.campsite1191.cove.config.prefs.SectionFilterData;
import com.campsite1191.cove.di.AiSListEntryPoint;
import com.campsite1191.cove.di.AiSListFilterDataEntryPoint;
import com.campsite1191.cove.di.BlockedChannelDataEntryPoint;
import com.campsite1191.cove.di.BlockedChannelManagerEntryPoint;
import com.campsite1191.cove.di.ChannelGroupFilterDataEntryPoint;
import com.campsite1191.cove.di.CollaborationManagerEntryPoint;
import com.campsite1191.cove.di.ShortsDateManagerEntryPoint;
import com.campsite1191.cove.di.CollaborationsDataEntryPoint;
import com.campsite1191.cove.di.MembersDataEntryPoint;
import com.campsite1191.cove.di.SubscriptionsEntryPoint;
import com.campsite1191.cove.di.StreamedManagerEntryPoint;
import com.campsite1191.cove.di.WatchLaterEntryPoint;
import com.campsite1191.cove.di.WatchLaterDataEntryPoint;
import com.campsite1191.cove.util.Utils;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;


import com.campsite1191.cove.coroutines.TestFlows;
import com.campsite1191.cove.coroutines.TestSubject;
import kotlinx.coroutines.flow.Flow;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
// The synchronous looper these tests were written against: posted tasks run at once, as on API 28
@LooperMode(LooperMode.Mode.LEGACY)
public class HiddenVideoResolverTest {
    private static final String COLLABORATION = "Sidemen and Jesser";
    private static final String DUO = "Dan and Phil"; // one channel
    private static final String AI_CHANNEL = "Slop Studio";
    private static final String AI_HANDLE = "@SlopStudio";
    private static final String HUMAN_CHANNEL = "Real Person";
    private static final String HUMAN_HANDLE = "@RealPerson";
    private static final String AI_COLLABORATION = HUMAN_CHANNEL + " and " + AI_CHANNEL; // the AI channel is the guest
    private static final String NEWS = "News";
    private static final String NEWS_ID = "UCnews";
    private static final Map<String, List<String>> SEARCH_RESULTS = new HashMap<>();
    private static final Map<String, Map<String, String>> HANDLES = new HashMap<>(); // video id -> its owners' handles -> their channel ids

    static {
        SEARCH_RESULTS.put(COLLABORATION, Arrays.asList("Sidemen", "Jesser"));
        SEARCH_RESULTS.put("Sidemen", Arrays.asList("Sidemen", "MoreSidemen"));
        SEARCH_RESULTS.put("Jesser", Arrays.asList("Jesser", "Team Jesser"));
        SEARCH_RESULTS.put(DUO, Collections.singletonList(DUO));
        HANDLES.put("ai", Collections.singletonMap(AI_HANDLE, "UCai"));
        HANDLES.put("ai2", Collections.singletonMap(AI_HANDLE, "UCai"));
        HANDLES.put("human", Collections.singletonMap(HUMAN_HANDLE, "UChuman"));
        Map<String, String> collaborators = new LinkedHashMap<>(); // the uploader first
        collaborators.put(HUMAN_HANDLE, "UChuman");
        collaborators.put(AI_HANDLE, "UCai");
        HANDLES.put("aicollab", collaborators);
        HANDLES.put("news", Collections.singletonMap("@News", NEWS_ID));
        HANDLES.put("renamed", Collections.singletonMap("@News", NEWS_ID)); // the channel is now "News Daily"
        HANDLES.put("fake", Collections.singletonMap("@FakeNews", "UCfake")); // another channel named "News"
    }

    private final Context mContext = RuntimeEnvironment.getApplication();
    private HiddenVideoResolver mHiddenVideoResolver;
    private MembershipManager mMembershipManager;
    private CollaborationManager mCollaborationManager;
    private final List<String> mSearches = new ArrayList<>();
    private final List<String> mHandleLookups = new ArrayList<>();
    private int mWatchLaterLoads;
    private CollaborationsData mCollaborationsData;
    private WatchLaterData mWatchLaterData;
    private AiSListFilterData mAiSListData;
    private boolean mIsNetworkDown;
    private List<String> mMemberships = Collections.singletonList("UCmember");
    private TestSubject<List<String>> mPendingMemberships; // the next reads end when the test says
    private int mMembershipReads;
    private TestSubject<Map<String, String>> mPendingSubscriptions; // the next reads end when the test says
    private int mSubscriptionReads;

    @Before
    public void setUp() {
        // Robolectric makes a new application for each test, but the preferences keep the first one: the Hilt graph is
        // per application, so a stale context would resolve another manager than the one injected here.
        GlobalPreferences.sInstance = null;
        GlobalPreferences.instance(mContext);
        mMembershipManager = new MembershipManager(mContext, () -> MembersDataEntryPoint.from(mContext));
        mCollaborationManager = CollaborationManagerEntryPoint.from(mContext);
        mHiddenVideoResolver = new HiddenVideoResolver(mContext, StreamedManagerEntryPoint.from(mContext), ShortsDateManagerEntryPoint.from(mContext), mMembershipManager, mCollaborationManager, () -> MembersDataEntryPoint.from(mContext), () -> ChannelGroupFilterDataEntryPoint.from(mContext));
        mCollaborationsData = CollaborationsDataEntryPoint.from(mContext);
        setMode(mCollaborationsData, CollaborationsData.MODE_SHOW);
        mCollaborationManager.resetForTesting(this::search);

        mWatchLaterData = WatchLaterDataEntryPoint.from(mContext);
        setMode(mWatchLaterData, WatchLaterData.MODE_SHOW);
        WatchLaterEntryPoint.from(mContext).resetForTesting(this::loadWatchLater, () -> "one@example.com");

        mAiSListData = AiSListFilterDataEntryPoint.from(mContext);
        disableAiSList();
        // Toggling the mark mode also clears the channels collected for Blocked AI Channels
        mAiSListData.setMarkMode(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.MARK_MODE_ALL);
        mAiSListData.setMarkMode(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.MARK_MODE_OFF);
        AiSListManager aiSListManager = AiSListEntryPoint.from(mContext);
        aiSListManager.setListsForTesting(new HashSet<>(Collections.singletonList(AI_HANDLE.toLowerCase())), Collections.emptySet());
        aiSListManager.setHandleLookupForTesting(this::lookupHandle);
        BlockedChannelDataEntryPoint.from(mContext).clear();
        BlockedChannelManagerEntryPoint.from(mContext).resetForTesting(this::lookupHandle);
        clearSavedMembersData();
        mMembershipManager.resetForTesting(this::readMemberships, () -> "one@example.com");
        SubscriptionsEntryPoint.from(mContext).resetForTesting(this::readSubscriptions, () -> "one@example.com");
    }

    @After
    public void tearDown() {
        mCollaborationsData.setMode(CollaborationsData.MODE_SHOW);
        mWatchLaterData.setMode(WatchLaterData.MODE_SHOW);
        disableAiSList();
        BlockedChannelDataEntryPoint.from(mContext).clear();
        clearSavedMembersData();
        ChannelGroupFilterData channelGroups = ChannelGroupFilterDataEntryPoint.from(mContext);

        for (int area = 0; area <= ChannelGroupFilterData.AREA_HOME_SUBSCRIPTIONS_ROW; area++) {
            channelGroups.setHidden(area, false);
            channelGroups.setSubscribedHidden(area, false);
        }

        Utils.sHandler.removeCallbacksAndMessages(null);
    }

    /**
     * A card with the name alone is told by the subscriptions: they're read first
     */
    @Test
    public void subscribedChannelNeverAppears() {
        ChannelGroupFilterDataEntryPoint.from(mContext).setSubscribedHidden(MediaGroup.TYPE_HOME, true);
        TestSubject<Map<String, String>> subscriptions = new TestSubject<>();
        mPendingSubscriptions = subscriptions;
        BrowseSection home = createSection(MediaGroup.TYPE_HOME);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("fexl", "Fexl"), createVideo("human", HUMAN_CHANNEL))),
                home), shown::add);

        assertTrue(shown.isEmpty());

        subscriptions.onNext(Collections.singletonMap("UCfexl", "Fexl"));
        subscriptions.onComplete();

        assertEquals(1, shown.size());
        VideoGroup group = VideoGroup.from(shown.get(0), home);
        assertEquals(1, group.getSize());
        assertEquals("human", group.get(0).videoId);
    }

    /**
     * A channel of a group may be there under another name (see ChannelGroupServiceWrapper.containsChannel): the subscriptions tell it.
     * The Subscriptions row added to Home is in Home.
     */
    @Test
    public void groupChannelsWaitForTheSubscriptions() {
        ChannelGroupFilterDataEntryPoint.from(mContext).setHidden(ChannelGroupFilterData.AREA_HOME_SUBSCRIPTIONS_ROW, true);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("human", HUMAN_CHANNEL))),
                createSection(MediaGroup.TYPE_HOME)), shown::add);

        assertEquals(1, shown.size());
        assertEquals(1, mSubscriptionReads);
    }

    @Test
    public void nothingWaitsForTheSubscriptionsWhereNoChannelIsHidden() {
        mPendingSubscriptions = new TestSubject<>();
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("human", HUMAN_CHANNEL))),
                createSection(MediaGroup.TYPE_HOME)), shown::add);
        ChannelGroupFilterDataEntryPoint.from(mContext).setSubscribedHidden(MediaGroup.TYPE_HOME, true);
        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("human", HUMAN_CHANNEL))),
                createSection(MediaGroup.TYPE_GAMING)), shown::add);
        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("human", HUMAN_CHANNEL))), null), shown::add);

        assertEquals(3, shown.size());
        assertEquals(0, mSubscriptionReads);
    }

    /**
     * The account is a member of a channel: the members' video of the first group with one appears, once that's known
     */
    @Test
    public void membersVideoWaitsForTheMemberships() {
        TestSubject<List<String>> memberships = new TestSubject<>();
        mPendingMemberships = memberships;
        BrowseSection home = createSection(MediaGroup.TYPE_HOME);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createMembersVideo("members1"), createVideo("human", HUMAN_CHANNEL))),
                home), shown::add);

        assertTrue(shown.isEmpty());

        memberships.onNext(mMemberships);
        memberships.onComplete();

        assertEquals(1, shown.size());
        VideoGroup group = VideoGroup.from(shown.get(0), home);
        assertEquals(2, group.getSize());
        assertEquals("members1", group.get(0).videoId);
    }

    @Test
    public void membersVideoStaysHiddenForNotAMember() {
        mMemberships = Collections.emptyList();
        BrowseSection home = createSection(MediaGroup.TYPE_HOME);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createMembersVideo("members1"), createVideo("human", HUMAN_CHANNEL))),
                home), shown::add);

        assertEquals(1, mMembershipReads);
        VideoGroup group = VideoGroup.from(shown.get(0), home);
        assertEquals(1, group.getSize());
        assertEquals("human", group.get(0).videoId);
    }

    /**
     * Nothing to wait for without a members' video
     */
    @Test
    public void otherVideosDontWaitForTheMemberships() {
        mPendingMemberships = new TestSubject<>();
        BrowseSection home = createSection(MediaGroup.TYPE_HOME);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("human", HUMAN_CHANNEL))), home), shown::add);

        assertEquals(1, shown.size());
        assertEquals(0, mMembershipReads);
    }

    /**
     * Also when the other lookups are needed (here the collaborations)
     */
    @Test
    public void membersVideoWaitsAlongTheOtherLookups() {
        setMode(mCollaborationsData, CollaborationsData.MODE_HIDE);
        TestSubject<List<String>> memberships = new TestSubject<>();
        mPendingMemberships = memberships;
        BrowseSection home = createSection(MediaGroup.TYPE_HOME);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createMembersVideo("members1"), createVideo("collab", COLLABORATION))),
                home), shown::add);

        // The names were searched: held for the memberships alone
        assertTrue(mSearches.contains(COLLABORATION));
        assertTrue(shown.isEmpty());

        memberships.onNext(mMemberships);
        memberships.onComplete();

        VideoGroup group = VideoGroup.from(shown.get(0), home);
        assertEquals(1, group.getSize());
        assertEquals("members1", group.get(0).videoId);
    }

    @Test
    public void collaborationNeverAppears() {
        TestSubject<List<String>> firstSearch = new TestSubject<>(); // ends when the test says
        mCollaborationManager.resetForTesting(query -> COLLABORATION.equals(query) ? firstSearch : search(query));
        setMode(mCollaborationsData, CollaborationsData.MODE_HIDE);
        BrowseSection home = createSection(MediaGroup.TYPE_HOME);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("collab", COLLABORATION), createVideo("solo", "Sidemen"))), home), shown::add);

        // Held while the names are searched
        assertTrue(shown.isEmpty());

        firstSearch.onNext(SEARCH_RESULTS.get(COLLABORATION));
        firstSearch.onComplete();

        assertEquals(1, shown.size());
        VideoGroup group = VideoGroup.from(shown.get(0), home);
        assertEquals(1, group.getSize());
        assertEquals("solo", group.get(0).videoId);
    }

    @Test
    public void collaborationIsMarkedWhenShown() {
        setMode(mCollaborationsData, CollaborationsData.MODE_MARK);
        BrowseSection home = createSection(MediaGroup.TYPE_HOME);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("collab", COLLABORATION), createVideo("duo", DUO))), home), shown::add);

        VideoGroup group = VideoGroup.from(shown.get(0), home);
        assertEquals(2, group.getSize());
        assertTrue(group.get(0).isCollaboration);
        assertFalse(group.get(1).isCollaboration);
    }

    @Test
    public void watchLaterVideoNeverAppears() {
        TestSubject<List<String>> load = new TestSubject<>(); // ends when the test says
        WatchLaterEntryPoint.from(mContext).resetForTesting(() -> load, () -> "one@example.com");
        setMode(mWatchLaterData, WatchLaterData.MODE_HIDE);
        BrowseSection home = createSection(MediaGroup.TYPE_HOME);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("later", HUMAN_CHANNEL), createVideo("fresh", HUMAN_CHANNEL))), home), shown::add);

        // Held while Watch later is read
        assertTrue(shown.isEmpty());

        load.onNext(Collections.singletonList("later"));
        load.onComplete();

        assertEquals(1, shown.size());
        VideoGroup group = VideoGroup.from(shown.get(0), home);
        assertEquals(1, group.getSize());
        assertEquals("fresh", group.get(0).videoId);
    }

    @Test
    public void watchLaterVideoIsMarkedWhenShown() {
        setMode(mWatchLaterData, WatchLaterData.MODE_MARK);
        BrowseSection home = createSection(MediaGroup.TYPE_HOME);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("later", HUMAN_CHANNEL), createVideo("fresh", HUMAN_CHANNEL))), home), shown::add);

        VideoGroup group = VideoGroup.from(shown.get(0), home);
        assertEquals(2, group.getSize());
        assertTrue(group.get(0).isInWatchLater);
        assertFalse(group.get(1).isInWatchLater);
    }

    @Test
    public void listedChannelNeverAppears() {
        TestSubject<Map<String, String>> aiLookup = new TestSubject<>();
        AiSListEntryPoint.from(mContext).setHandleLookupForTesting(videoId -> "ai".equals(videoId) ? aiLookup : lookupHandle(videoId));
        mAiSListData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true);
        BrowseSection home = createSection(MediaGroup.TYPE_HOME);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("ai", AI_CHANNEL), createVideo("human", HUMAN_CHANNEL))), home), shown::add);

        // Held while the handles are looked up
        assertTrue(shown.isEmpty());

        aiLookup.onNext(HANDLES.get("ai"));
        aiLookup.onComplete();

        assertEquals(1, shown.size());
        VideoGroup group = VideoGroup.from(shown.get(0), home);
        assertEquals(1, group.getSize());
        assertEquals("human", group.get(0).videoId);
    }

    @Test
    public void listedChannelNeverAppearsInSuggestions() {
        TestSubject<Map<String, String>> aiLookup = new TestSubject<>();
        AiSListEntryPoint.from(mContext).setHandleLookupForTesting(videoId -> "ai".equals(videoId) ? aiLookup : lookupHandle(videoId));
        mAiSListData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_SUGGESTIONS, true);
        MediaGroup suggestions = new TestMediaGroup(MediaGroup.TYPE_SUGGESTIONS, createVideo("ai", AI_CHANNEL), createVideo("human", HUMAN_CHANNEL));
        List<List<MediaGroup>> shown = new ArrayList<>();

        TestFlows.subscribe(// The player's rows have no sidebar section (see SuggestionsController)
        mHiddenVideoResolver.resolveGroups(TestFlows.just(Collections.singletonList(suggestions)), null), shown::add);

        assertTrue(shown.isEmpty());

        aiLookup.onNext(HANDLES.get("ai"));
        aiLookup.onComplete();

        VideoGroup group = VideoGroup.from(shown.get(0).get(0));
        assertEquals(1, group.getSize());
        assertEquals("human", group.get(0).videoId);
    }

    @Test
    public void eachChannelIsLookedUpOnce() {
        mAiSListData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true);
        setMode(mCollaborationsData, CollaborationsData.MODE_HIDE);
        BrowseSection home = createSection(MediaGroup.TYPE_HOME);
        MediaGroup row = createRow(createVideo("ai", AI_CHANNEL), createVideo("ai2", AI_CHANNEL), createVideo("human", HUMAN_CHANNEL));

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(row), home));
        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(row), home));

        // One lookup per channel name, not per card, and none the second time
        assertEquals(Arrays.asList("ai", "human"), mHandleLookups);
        // Channels without "and" are never searched
        assertTrue(mSearches.isEmpty());
    }

    @Test
    public void failedLookupsShowTheGroup() {
        mIsNetworkDown = true;
        mAiSListData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true);
        setMode(mCollaborationsData, CollaborationsData.MODE_HIDE);
        setMode(mWatchLaterData, WatchLaterData.MODE_HIDE);
        BrowseSection home = createSection(MediaGroup.TYPE_HOME);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("ai", AI_CHANNEL), createVideo("collab", COLLABORATION),
                createVideo("later", HUMAN_CHANNEL))), home), shown::add);

        assertEquals(1, shown.size());
        assertEquals(3, VideoGroup.from(shown.get(0), home).getSize());
    }

    @Test
    public void groupIsNotHeldWhereNothingApplies() {
        MediaGroup row = createRow(createVideo("ai", AI_CHANNEL), createVideo("collab", COLLABORATION));
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(// Both are off
        mHiddenVideoResolver.resolveGroup(TestFlows.just(row), createSection(MediaGroup.TYPE_HOME)), shown::add);

        // Not picked there: collaborations and Watch later only in Home, AiSList only in Search
        setMode(mCollaborationsData, CollaborationsData.MODE_HIDE);
        setMode(mWatchLaterData, WatchLaterData.MODE_HIDE);
        mAiSListData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_SEARCH, true);
        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(row), createSection(MediaGroup.TYPE_GAMING)), shown::add);

        TestFlows.subscribe(// No sidebar section, and neither search nor a channel page
        mHiddenVideoResolver.resolveGroup(TestFlows.just(row), null), shown::add);

        assertEquals(3, shown.size());
        assertTrue(mSearches.isEmpty());
        assertTrue(mHandleLookups.isEmpty());
        assertEquals(0, mWatchLaterLoads);
    }

    @Test
    public void rowsKeepTheirOrder() {
        TestSubject<List<String>> firstSearch = new TestSubject<>();
        mCollaborationManager.resetForTesting(query -> COLLABORATION.equals(query) ? firstSearch : search(query));
        setMode(mCollaborationsData, CollaborationsData.MODE_HIDE);
        List<MediaGroup> first = Collections.singletonList(createRow(createVideo("collab", COLLABORATION)));
        List<MediaGroup> second = Collections.singletonList(createRow(createVideo("solo", "Sidemen")));
        List<List<MediaGroup>> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroups(TestFlows.just(first, second), createSection(MediaGroup.TYPE_HOME)), shown::add);

        // The second needs nothing but waits for the first
        assertTrue(shown.isEmpty());

        firstSearch.onNext(SEARCH_RESULTS.get(COLLABORATION));
        firstSearch.onComplete();

        assertEquals(Arrays.asList(first, second), shown);
    }

    @Test
    public void nextRowsAreLookedUpWhileTheOnesBeforeAreHeld() {
        TestSubject<Map<String, String>> aiLookup = new TestSubject<>(); // ends when the test says
        AiSListEntryPoint.from(mContext).setHandleLookupForTesting(videoId -> "ai".equals(videoId) ? aiLookup : lookupHandle(videoId));
        mAiSListData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true);
        List<MediaGroup> first = Collections.singletonList(createRow(createVideo("ai", AI_CHANNEL)));
        List<MediaGroup> second = Collections.singletonList(createRow(createVideo("human", HUMAN_CHANNEL)));
        List<MediaGroup> third = Collections.singletonList(createRow(createVideo("solo", "Sidemen")));
        List<List<MediaGroup>> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroups(TestFlows.just(first, second, third), createSection(MediaGroup.TYPE_HOME)), shown::add);

        // The second is looked up meanwhile, the third waits for a place
        assertTrue(shown.isEmpty());
        assertTrue(mHandleLookups.contains("human"));
        assertFalse(mHandleLookups.contains("solo"));

        aiLookup.onNext(HANDLES.get("ai"));
        aiLookup.onComplete();

        // In their order, without the listed channel
        assertEquals(3, shown.size());
        assertEquals(0, VideoGroup.from(shown.get(0).get(0), createSection(MediaGroup.TYPE_HOME)).getSize());
        assertEquals(Arrays.asList(second, third), shown.subList(1, 3));
    }

    /**
     * Search and channel pages have no sidebar section: they're picked in the setting as their own sections
     */
    @Test
    public void collaborationIsMarkedInSearchAndOnChannelPages() {
        setMode(mCollaborationsData, CollaborationsData.MODE_MARK);
        List<List<MediaGroup>> shown = new ArrayList<>();
        MediaGroup search = createGroup(MediaGroup.TYPE_SEARCH, null, createVideo("collab", COLLABORATION), createVideo("duo", DUO));
        MediaGroup channel = createGroup(MediaGroup.TYPE_CHANNEL, "UCsidemen", createVideo("collab", COLLABORATION));

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroups(TestFlows.just(Arrays.asList(search, channel)), null), shown::add);

        VideoGroup searchGroup = VideoGroup.from(shown.get(0).get(0));
        assertEquals(2, searchGroup.getSize());
        assertTrue(searchGroup.get(0).isCollaboration);
        assertFalse(searchGroup.get(1).isCollaboration);
        assertTrue(VideoGroup.from(shown.get(0).get(1)).get(0).isCollaboration);
    }

    @Test
    public void collaborationNeverAppearsOnChannelPage() {
        setMode(mCollaborationsData, CollaborationsData.MODE_HIDE);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createGroup(MediaGroup.TYPE_CHANNEL_UPLOADS, "UCsidemen",
                createVideo("collab", COLLABORATION), createVideo("solo", "Sidemen"))), null), shown::add);

        VideoGroup group = VideoGroup.from(shown.get(0));
        assertEquals(1, group.getSize());
        assertEquals("solo", group.get(0).videoId);
    }

    @Test
    public void searchAndChannelPagesFollowTheirSwitches() {
        setMode(mCollaborationsData, CollaborationsData.MODE_MARK);
        mCollaborationsData.setMode(MediaGroup.TYPE_SEARCH, CollaborationsData.MODE_SHOW);
        mCollaborationsData.setMode(MediaGroup.TYPE_CHANNEL, CollaborationsData.MODE_SHOW);
        List<MediaGroup> shown = new ArrayList<>();

        try {
            TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createGroup(MediaGroup.TYPE_SEARCH, null, createVideo("collab", COLLABORATION))), null), shown::add);
            TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createGroup(MediaGroup.TYPE_CHANNEL, "UCsidemen", createVideo("collab", COLLABORATION))), null), shown::add);

            assertTrue(mSearches.isEmpty());
            assertFalse(VideoGroup.from(shown.get(0)).get(0).isCollaboration);
            assertFalse(VideoGroup.from(shown.get(1)).get(0).isCollaboration);
        } finally {
            mCollaborationsData.setMode(MediaGroup.TYPE_SEARCH, CollaborationsData.MODE_MARK);
            mCollaborationsData.setMode(MediaGroup.TYPE_CHANNEL, CollaborationsData.MODE_MARK);
        }
    }

    /**
     * A playlist page opens like a channel page: it's not a section of the setting
     */
    @Test
    public void playlistPagesAreNotChannelPages() {
        setMode(mCollaborationsData, CollaborationsData.MODE_HIDE);
        setMode(mWatchLaterData, WatchLaterData.MODE_HIDE);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createGroup(MediaGroup.TYPE_CHANNEL_UPLOADS, "VLPLxxxx",
                createVideo("collab", COLLABORATION), createVideo("later", HUMAN_CHANNEL))), null), shown::add);

        assertTrue(mSearches.isEmpty());
        assertEquals(0, mWatchLaterLoads);
        assertEquals(2, VideoGroup.from(shown.get(0)).getSize());
    }

    /**
     * The player's suggestions are a section of the settings of their own: looked up and hidden there. Not the videos of the playlist
     * playing (e.g. its playlist, its mix), left alone as on a playlist page.
     */
    @Test
    public void suggestionsAreLookedUpAndHidden() {
        setMode(mCollaborationsData, CollaborationsData.MODE_HIDE);
        setMode(mWatchLaterData, WatchLaterData.MODE_HIDE);
        Video collabInPlaylist = createVideo("collab2", COLLABORATION);
        collabInPlaylist.playlistId = "PLplaying";
        Video laterInPlaylist = createVideo("later", HUMAN_CHANNEL);
        laterInPlaylist.playlistId = "PLplaying";
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createGroup(MediaGroup.TYPE_SUGGESTIONS, null,
                createVideo("collab", COLLABORATION), createVideo("later", HUMAN_CHANNEL), createVideo("fresh", HUMAN_CHANNEL))), null), shown::add);
        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createGroup(MediaGroup.TYPE_SUGGESTIONS, null,
                collabInPlaylist, laterInPlaylist)), null), shown::add);

        assertTrue(mSearches.contains(COLLABORATION));
        assertEquals(1, mWatchLaterLoads);
        VideoGroup suggestions = VideoGroup.from(shown.get(0));
        assertEquals(1, suggestions.getSize());
        assertEquals("fresh", suggestions.get(0).videoId);
        VideoGroup playlist = VideoGroup.from(shown.get(1));
        assertEquals(2, playlist.getSize());
        assertFalse(playlist.get(0).isCollaboration);
        assertFalse(playlist.get(1).isInWatchLater);
    }

    /**
     * Watch later edited while the player's suggestions are shown: their cards follow it when the filters are applied again
     * (see VideoGroup.refilter), not the videos of the playlist playing
     */
    @Test
    public void suggestionsFollowWatchLaterEdits() {
        setMode(mWatchLaterData, WatchLaterData.MODE_MARK);
        Video inPlaylist = createVideo("fresh2", HUMAN_CHANNEL);
        inPlaylist.playlistId = "PLplaying";
        VideoGroup suggestions = VideoGroup.from(createGroup(MediaGroup.TYPE_SUGGESTIONS, null, createVideo("fresh", HUMAN_CHANNEL),
                inPlaylist));
        Video fresh = suggestions.get(0);
        Video playing = suggestions.get(1);

        TestFlows.subscribe(// The list is read, then both are added to it in the app
        WatchLaterEntryPoint.from(mContext).resolve());
        WatchLaterEntryPoint.from(mContext).onPlaylistEdited(WatchLaterManager.WATCH_LATER_PLAYLIST_ID, fresh, true);
        WatchLaterEntryPoint.from(mContext).onPlaylistEdited(WatchLaterManager.WATCH_LATER_PLAYLIST_ID, playing, true);

        Set<Video> changed = suggestions.refilter(null);

        assertTrue(changed.contains(fresh));
        assertTrue(fresh.isInWatchLater);
        assertFalse(changed.contains(playing));
        assertFalse(playing.isInWatchLater);

        setMode(mWatchLaterData, WatchLaterData.MODE_HIDE);
        suggestions.refilter(null);

        assertEquals(Collections.singletonList(playing), suggestions.getVideos());
    }

    /**
     * Issue #123: a video in Watch later has its label in the player's suggestions too, unless they're left out of the setting
     */
    @Test
    public void watchLaterVideoIsMarkedInSuggestions() {
        setMode(mWatchLaterData, WatchLaterData.MODE_MARK);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createGroup(MediaGroup.TYPE_SUGGESTIONS, null,
                createVideo("later", HUMAN_CHANNEL), createVideo("fresh", HUMAN_CHANNEL))), null), shown::add);

        VideoGroup group = VideoGroup.from(shown.get(0));
        assertTrue(group.get(0).isInWatchLater);
        assertFalse(group.get(1).isInWatchLater);

        mWatchLaterData.setMode(MediaGroup.TYPE_SUGGESTIONS, WatchLaterData.MODE_SHOW);

        try {
            VideoGroup leftOut = VideoGroup.from(shown.get(0));
            assertEquals(2, leftOut.getSize());
            assertFalse(leftOut.get(0).isInWatchLater);
        } finally {
            mWatchLaterData.setMode(MediaGroup.TYPE_SUGGESTIONS, WatchLaterData.MODE_MARK);
        }
    }

    @Test
    public void watchLaterVideoIsMarkedInSearch() {
        setMode(mWatchLaterData, WatchLaterData.MODE_MARK);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createGroup(MediaGroup.TYPE_SEARCH, null,
                createVideo("later", HUMAN_CHANNEL), createVideo("fresh", HUMAN_CHANNEL))), null), shown::add);

        VideoGroup group = VideoGroup.from(shown.get(0));
        assertTrue(group.get(0).isInWatchLater);
        assertFalse(group.get(1).isInWatchLater);
    }

    /**
     * A collaboration's owner links to no channel: each of its channels counts, the guest too
     */
    @Test
    public void collaborationWithListedGuestNeverAppears() {
        mAiSListData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true);
        BrowseSection home = createSection(MediaGroup.TYPE_HOME);
        Video collaboration = createVideo("aicollab", AI_COLLABORATION);
        collaboration.channelId = "UChuman"; // the card has the uploader's
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(collaboration, createVideo("human", HUMAN_CHANNEL))), home), shown::add);

        VideoGroup group = VideoGroup.from(shown.get(0), home);
        assertEquals(1, group.getSize());
        assertEquals("human", group.get(0).videoId);

        // Blocked AI Channels opens the guest, not the uploader of the card
        Video blocked = AiSListEntryPoint.from(mContext).getBlockedChannels().get(0);
        assertEquals(AI_HANDLE, blocked.channelHandle);
        assertEquals("UCai", blocked.channelId);
        assertEquals(AI_HANDLE, blocked.title);
    }

    @Test
    public void collaborationWithListedGuestIsMarkedInSearch() {
        mAiSListData.setHideEnabled(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.SECTION_SEARCH, true);
        mAiSListData.setMarkMode(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.MARK_MODE_ALL);
        AiSListEntryPoint.from(mContext).setListsForTesting(Collections.emptySet(), new HashSet<>(Collections.singletonList(AI_HANDLE.toLowerCase())));
        List<MediaGroup> shown = new ArrayList<>();

        try {
            TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createGroup(MediaGroup.TYPE_SEARCH, null,
                    createVideo("aicollab", AI_COLLABORATION), createVideo("human", HUMAN_CHANNEL))), null), shown::add);

            VideoGroup group = VideoGroup.from(shown.get(0));
            assertEquals(2, group.getSize());
            assertEquals(AiSListFilterData.LIST_WARNLIST, group.get(0).aiMarkList);
            assertEquals(AI_HANDLE, group.get(0).channelHandle);
            assertEquals(-1, group.get(1).aiMarkList);
        } finally {
            mAiSListData.setMarkMode(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.MARK_MODE_OFF);
        }
    }

    /**
     * A channel card has no video to look its handle up by, but its name was seen on a video
     */
    @Test
    public void channelCardIsMarkedByTheHandleOfItsName() {
        mAiSListData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true);
        BrowseSection home = createSection(MediaGroup.TYPE_HOME);
        Video channel = new Video();
        channel.channelId = "UCai";
        channel.title = AI_CHANNEL;
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("ai", AI_CHANNEL), channel)), home), shown::add);

        // The video is hidden, the channel only marked, though the list hides there
        mAiSListData.setMarkMode(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.MARK_MODE_MARK_ONLY_SECTIONS);

        try {
            VideoGroup group = VideoGroup.from(shown.get(0), home);
            assertEquals(1, group.getSize());
            assertEquals("UCai", group.get(0).channelId);
            assertEquals(AiSListFilterData.LIST_BLOCKLIST, group.get(0).aiMarkList);
            assertEquals(Collections.singletonList("ai"), mHandleLookups);
        } finally {
            mAiSListData.setMarkMode(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.MARK_MODE_OFF);
        }
    }

    /**
     * A Home card has the channel name alone: its id is found as AiSList finds the handle, the lists left off
     */
    @Test
    public void renamedBlockedChannelNeverAppears() {
        BlockedChannelDataEntryPoint.from(mContext).addChannel(NEWS_ID, NEWS);
        BrowseSection home = createSection(MediaGroup.TYPE_HOME);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("renamed", "News Daily"),
                createVideo("human", HUMAN_CHANNEL))), home), shown::add);

        VideoGroup group = VideoGroup.from(shown.get(0), home);
        assertEquals(1, group.getSize());
        assertEquals("human", group.get(0).videoId);
    }

    /**
     * Each card of the blocked name is told by its video
     */
    @Test
    public void otherChannelOfBlockedNameAppears() {
        BlockedChannelDataEntryPoint.from(mContext).addChannel(NEWS_ID, NEWS);
        BrowseSection home = createSection(MediaGroup.TYPE_HOME);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("fake", NEWS), createVideo("news", NEWS))), home), shown::add);

        VideoGroup group = VideoGroup.from(shown.get(0), home);
        assertEquals(1, group.getSize());
        assertEquals("fake", group.get(0).videoId);
    }

    @Test
    public void cardOfBlockedNameIsHeldWhileItsVideoIsLookedUp() {
        TestSubject<Map<String, String>> fakeLookup = new TestSubject<>();
        BlockedChannelManagerEntryPoint.from(mContext).resetForTesting(videoId -> "fake".equals(videoId) ? fakeLookup : lookupHandle(videoId));
        BlockedChannelDataEntryPoint.from(mContext).addChannel(NEWS_ID, NEWS);
        BrowseSection home = createSection(MediaGroup.TYPE_HOME);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("fake", NEWS))), home), shown::add);

        assertTrue(shown.isEmpty());

        fakeLookup.onNext(HANDLES.get("fake"));
        fakeLookup.onComplete();

        assertEquals(1, shown.size());
        assertEquals(1, VideoGroup.from(shown.get(0), home).getSize());
    }

    /**
     * As before the ids
     */
    @Test
    public void blockedNameIsHiddenWhenTheLookupFails() {
        BlockedChannelDataEntryPoint.from(mContext).addChannel(NEWS_ID, NEWS);
        mIsNetworkDown = true;
        BrowseSection home = createSection(MediaGroup.TYPE_HOME);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("fake", NEWS), createVideo("human", HUMAN_CHANNEL))), home), shown::add);

        VideoGroup group = VideoGroup.from(shown.get(0), home);
        assertEquals(1, group.getSize());
        assertEquals("human", group.get(0).videoId);
    }

    /**
     * The names are looked up for a blocked channel: AiSList, being off, neither marks nor hides the listed channel
     */
    @Test
    public void aiSListOffNeitherMarksNorHides() {
        BlockedChannelDataEntryPoint.from(mContext).addChannel(NEWS_ID, NEWS);
        BrowseSection home = createSection(MediaGroup.TYPE_HOME);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("ai", AI_CHANNEL), createVideo("human", HUMAN_CHANNEL))), home), shown::add);

        assertEquals(Arrays.asList("ai", "human"), mHandleLookups);
        VideoGroup group = VideoGroup.from(shown.get(0), home);
        assertEquals(2, group.getSize());
        assertEquals(-1, group.get(0).aiMarkList);
    }

    /**
     * Matched by the name whatever the id
     */
    @Test
    public void nothingIsLookedUpForChannelsBlockedByName() {
        BlockedChannelDataEntryPoint.from(mContext).addChannel(null, NEWS);
        BrowseSection home = createSection(MediaGroup.TYPE_HOME);
        List<MediaGroup> shown = new ArrayList<>();

        TestFlows.subscribe(mHiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("fake", NEWS), createVideo("human", HUMAN_CHANNEL))), home), shown::add);

        assertTrue(mHandleLookups.isEmpty());
        VideoGroup group = VideoGroup.from(shown.get(0), home);
        assertEquals(1, group.getSize());
        assertEquals("human", group.get(0).videoId);
    }

    private Flow<List<String>> search(String query) {
        mSearches.add(query);

        if (mIsNetworkDown) {
            return TestFlows.error(new IllegalStateException("No network"));
        }

        List<String> names = SEARCH_RESULTS.get(query);

        return TestFlows.just(names != null ? names : Collections.emptyList());
    }

    private Flow<Map<String, String>> readSubscriptions() {
        mSubscriptionReads++;

        return mPendingSubscriptions != null ? mPendingSubscriptions : TestFlows.just(Collections.singletonMap("UCfexl", "Fexl"));
    }

    private Flow<List<String>> readMemberships() {
        mMembershipReads++;

        return mPendingMemberships != null ? mPendingMemberships : TestFlows.just(mMemberships);
    }

    private Flow<List<String>> loadWatchLater() {
        mWatchLaterLoads++;

        if (mIsNetworkDown) {
            return TestFlows.error(new IllegalStateException("No network"));
        }

        return TestFlows.just(Collections.singletonList("later"));
    }

    private Flow<Map<String, String>> lookupHandle(String videoId) {
        mHandleLookups.add(videoId);

        if (mIsNetworkDown || !HANDLES.containsKey(videoId)) {
            return TestFlows.error(new IllegalStateException("No handle"));
        }

        return TestFlows.just(HANDLES.get(videoId));
    }

    /**
     * AppPrefs outlives the test, so do the saved values
     */
    private void clearSavedMembersData() {
        AppPrefs prefs = AppPrefs.instance(mContext);
        String key = MembersData.class.getSimpleName();
        prefs.setData(key, "");
        prefs.setData("anonymous_" + key, "");
    }

    private void disableAiSList() {
        for (int list : new int[] {AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.LIST_WARNLIST}) {
            mAiSListData.setEverythingEnabled(list, false);

            for (int section = 0; section < AiSListFilterData.SECTION_COUNT; section++) {
                mAiSListData.setHideEnabled(list, section, false);
            }
        }
    }

    private static BrowseSection createSection(int type) {
        return new BrowseSection(type, "Section", BrowseSection.TYPE_GRID, 0);
    }

    private static MediaGroup createRow(Video... videos) {
        return new TestMediaGroup(MediaGroup.TYPE_HOME, videos);
    }

    /**
     * A search row or a channel page: no sidebar section
     */
    static MediaGroup createGroup(int type, String channelId, Video... videos) {
        return new TestMediaGroup(type, channelId, videos);
    }

    /**
     * A name-only card, as TV Home has: no handle
     */
    private static Video createVideo(String videoId, String author) {
        Video video = new Video();
        video.videoId = videoId;
        video.title = "Video " + videoId;
        video.author = author;
        video.secondTitle = author + " • 5K views • 3 weeks ago";
        return video;
    }

    private static Video createMembersVideo(String videoId) {
        Video video = createVideo(videoId, "Members Channel");
        video.membersLabel = "Members only";
        return video;
    }

    private static final class TestMediaGroup implements MediaGroup {
        private final int mType;
        private final String mChannelId;
        private final List<MediaItem> mItems = new ArrayList<>();

        TestMediaGroup(int type, Video... videos) {
            this(type, null, videos);
        }

        TestMediaGroup(int type, String channelId, Video... videos) {
            mType = type;
            mChannelId = channelId;

            for (Video video : videos) {
                mItems.add(SimpleMediaItem.from(video));
            }
        }

        @Override
        public int getType() {
            return mType;
        }

        @Override
        public List<MediaItem> getMediaItems() {
            return mItems;
        }

        @Override
        public String getTitle() {
            return "Row";
        }

        @Override
        public String getChannelId() {
            return mChannelId;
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

    /**
     * Every section has the mode, but Gaming: left out of the setting (Show)
     */
    private static void setMode(SectionFilterData data, int mode) {
        data.setMode(mode);
        data.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_SHOW);
    }
}
