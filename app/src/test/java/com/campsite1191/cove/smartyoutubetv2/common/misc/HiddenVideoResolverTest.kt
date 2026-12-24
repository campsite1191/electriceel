package com.campsite1191.cove.manager

import android.content.Context
import android.os.Looper
import com.campsite1191.cove.browse.adapter.VideoGroupObjectAdapter
import com.campsite1191.cove.config.prefs.AiSListFilterData
import com.campsite1191.cove.config.prefs.AppPrefs
import com.campsite1191.cove.config.prefs.ChannelGroupFilterData
import com.campsite1191.cove.config.prefs.CollaborationsData
import com.campsite1191.cove.config.prefs.MembersData
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.config.prefs.WatchLaterData
import com.campsite1191.cove.coroutines.TestFlows
import com.campsite1191.cove.coroutines.TestSubject
import com.campsite1191.cove.di.AiSListEntryPoint
import com.campsite1191.cove.di.AiSListFilterDataEntryPoint
import com.campsite1191.cove.di.AppPrefsEntryPoint
import com.campsite1191.cove.di.BlockedChannelDataEntryPoint
import com.campsite1191.cove.di.BlockedChannelManagerEntryPoint
import com.campsite1191.cove.di.ChannelGroupFilterDataEntryPoint
import com.campsite1191.cove.di.CollaborationManagerEntryPoint
import com.campsite1191.cove.di.CollaborationsDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.MembersDataEntryPoint
import com.campsite1191.cove.di.ShortsDateManagerEntryPoint
import com.campsite1191.cove.di.ShownVideoFilterEntryPoint
import com.campsite1191.cove.di.StreamedManagerEntryPoint
import com.campsite1191.cove.di.SubscriptionsEntryPoint
import com.campsite1191.cove.di.WatchLaterDataEntryPoint
import com.campsite1191.cove.di.WatchLaterEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.model.BrowseSection
import com.campsite1191.cove.model.SimpleMediaItem
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.util.Utils
import kotlinx.coroutines.flow.Flow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
// The synchronous looper these tests were written against: posted tasks run at once, as on API 28
@LooperMode(LooperMode.Mode.LEGACY)
class HiddenVideoResolverTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private lateinit var hiddenVideoResolver: HiddenVideoResolver
    private lateinit var mMembershipManager: MembershipManager
    private lateinit var mCollaborationManager: CollaborationManager
    private val mSearches = ArrayList<String?>()
    private val mHandleLookups = ArrayList<String?>()
    private var mWatchLaterLoads = 0
    private lateinit var collaborationsData: CollaborationsData
    private lateinit var mWatchLaterData: WatchLaterData
    private lateinit var mAiSListData: AiSListFilterData
    private var mIsNetworkDown = false
    private var mMemberships: List<String> = listOf("UCmember")
    private var mPendingMemberships: TestSubject<List<String>>? = null // the next reads end when the test says
    private var mMembershipReads = 0
    private var mPendingSubscriptions: TestSubject<Map<String, String>>? = null // the next reads end when the test says
    private var mSubscriptionReads = 0

    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(context)
        mMembershipManager = MembershipManager(context) { MembersDataEntryPoint.from(context) }
        mCollaborationManager = CollaborationManagerEntryPoint.from(context)
        hiddenVideoResolver = HiddenVideoResolver(
            context,
            StreamedManagerEntryPoint.from(context),
            ShortsDateManagerEntryPoint.from(context),
            mMembershipManager,
            mCollaborationManager,
            dagger.Lazy { MembersDataEntryPoint.from(context) },
            { ChannelGroupFilterDataEntryPoint.from(context) }
        )
        collaborationsData = CollaborationsDataEntryPoint.from(context)
        setMode(collaborationsData, SectionFilterData.MODE_SHOW)
        mCollaborationManager.resetForTesting { query -> search(query) }

        mWatchLaterData = WatchLaterDataEntryPoint.from(context)
        setMode(mWatchLaterData, SectionFilterData.MODE_SHOW)
        WatchLaterEntryPoint.from(context).resetForTesting({ loadWatchLater() }, { "one@example.com" })

        mAiSListData = AiSListFilterDataEntryPoint.from(context)
        disableAiSList()
        // Toggling the mark mode also clears the channels collected for Blocked AI Channels
        mAiSListData.setMarkMode(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.MARK_MODE_ALL)
        mAiSListData.setMarkMode(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.MARK_MODE_OFF)
        val aiSListManager = AiSListEntryPoint.from(context)
        aiSListManager.setListsForTesting(hashSetOf(AI_HANDLE.lowercase()), emptySet())
        aiSListManager.setHandleLookupForTesting { videoId -> lookupHandle(videoId) }
        BlockedChannelDataEntryPoint.from(context).clear()
        BlockedChannelManagerEntryPoint.from(context).resetForTesting { videoId -> lookupHandle(videoId) }
        clearSavedMembersData()
        mMembershipManager.resetForTesting({ readMemberships() }, { "one@example.com" })
        SubscriptionsEntryPoint.from(context).resetForTesting({ readSubscriptions() }, { "one@example.com" })
    }

    @After
    fun tearDown() {
        collaborationsData.applyMode(SectionFilterData.MODE_SHOW)
        mWatchLaterData.applyMode(SectionFilterData.MODE_SHOW)
        disableAiSList()
        BlockedChannelDataEntryPoint.from(context).clear()
        clearSavedMembersData()
        val channelGroups = ChannelGroupFilterDataEntryPoint.from(context)

        for (area in 0..ChannelGroupFilterData.AREA_HOME_SUBSCRIPTIONS_ROW) {
            channelGroups.setHidden(area, false)
            channelGroups.setSubscribedHidden(area, false)
        }

        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    /**
     * A card with the name alone is told by the subscriptions: they're read first
     */
    @Test
    fun subscribedChannelNeverAppears() {
        ChannelGroupFilterDataEntryPoint.from(context).setSubscribedHidden(MediaGroup.TYPE_HOME, true)
        val subscriptions = TestSubject<Map<String, String>>()
        mPendingSubscriptions = subscriptions
        val home = createSection(MediaGroup.TYPE_HOME)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(createRow(createVideo("fexl", "Fexl"), createVideo("human", HUMAN_CHANNEL))),
                home
            )
        ) { shown.add(it) }

        assertTrue(shown.isEmpty())

        subscriptions.onNext(mapOf("UCfexl" to "Fexl"))
        subscriptions.onComplete()

        assertEquals(1, shown.size)
        val group = VideoGroup.from(shown[0], home)
        assertEquals(1, group.size)
        assertEquals("human", group.get(0)!!.videoId)
    }

    /**
     * A channel of a group may be there under another name (see ChannelGroupServiceWrapper.containsChannel): the subscriptions tell it.
     * The Subscriptions row added to Home is in Home.
     */
    @Test
    fun groupChannelsWaitForTheSubscriptions() {
        ChannelGroupFilterDataEntryPoint.from(context).setHidden(ChannelGroupFilterData.AREA_HOME_SUBSCRIPTIONS_ROW, true)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(createRow(createVideo("human", HUMAN_CHANNEL))),
                createSection(MediaGroup.TYPE_HOME)
            )
        ) { shown.add(it) }

        assertEquals(1, shown.size)
        assertEquals(1, mSubscriptionReads)
    }

    @Test
    fun nothingWaitsForTheSubscriptionsWhereNoChannelIsHidden() {
        mPendingSubscriptions = TestSubject()
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(createRow(createVideo("human", HUMAN_CHANNEL))),
                createSection(MediaGroup.TYPE_HOME)
            )
        ) { shown.add(it) }
        ChannelGroupFilterDataEntryPoint.from(context).setSubscribedHidden(MediaGroup.TYPE_HOME, true)
        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(createRow(createVideo("human", HUMAN_CHANNEL))),
                createSection(MediaGroup.TYPE_GAMING)
            )
        ) { shown.add(it) }
        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("human", HUMAN_CHANNEL))), null)
        ) { shown.add(it) }

        assertEquals(3, shown.size)
        assertEquals(0, mSubscriptionReads)
    }

    /**
     * The account is a member of a channel: the members' video of the first group with one appears, once that's known
     */
    @Test
    fun membersVideoWaitsForTheMemberships() {
        val memberships = TestSubject<List<String>>()
        mPendingMemberships = memberships
        val home = createSection(MediaGroup.TYPE_HOME)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(createRow(createMembersVideo("members1"), createVideo("human", HUMAN_CHANNEL))),
                home
            )
        ) { shown.add(it) }

        assertTrue(shown.isEmpty())

        memberships.onNext(mMemberships)
        memberships.onComplete()

        assertEquals(1, shown.size)
        val group = VideoGroup.from(shown[0], home)
        assertEquals(2, group.size)
        assertEquals("members1", group.get(0)!!.videoId)
    }

    @Test
    fun membersVideoStaysHiddenForNotAMember() {
        mMemberships = emptyList()
        val home = createSection(MediaGroup.TYPE_HOME)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(createRow(createMembersVideo("members1"), createVideo("human", HUMAN_CHANNEL))),
                home
            )
        ) { shown.add(it) }

        assertEquals(1, mMembershipReads)
        val group = VideoGroup.from(shown[0], home)
        assertEquals(1, group.size)
        assertEquals("human", group.get(0)!!.videoId)
    }

    /**
     * Nothing to wait for without a members' video
     */
    @Test
    fun otherVideosDontWaitForTheMemberships() {
        mPendingMemberships = TestSubject()
        val home = createSection(MediaGroup.TYPE_HOME)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("human", HUMAN_CHANNEL))), home)
        ) { shown.add(it) }

        assertEquals(1, shown.size)
        assertEquals(0, mMembershipReads)
    }

    /**
     * Also when the other lookups are needed (here the collaborations)
     */
    @Test
    fun membersVideoWaitsAlongTheOtherLookups() {
        setMode(collaborationsData, SectionFilterData.MODE_HIDE)
        val memberships = TestSubject<List<String>>()
        mPendingMemberships = memberships
        val home = createSection(MediaGroup.TYPE_HOME)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(createRow(createMembersVideo("members1"), createVideo("collab", COLLABORATION))),
                home
            )
        ) { shown.add(it) }

        // The names were searched: held for the memberships alone
        assertTrue(mSearches.contains(COLLABORATION))
        assertTrue(shown.isEmpty())

        memberships.onNext(mMemberships)
        memberships.onComplete()

        val group = VideoGroup.from(shown[0], home)
        assertEquals(1, group.size)
        assertEquals("members1", group.get(0)!!.videoId)
    }

    @Test
    fun collaborationNeverAppears() {
        val firstSearch = TestSubject<List<String>>() // ends when the test says
        mCollaborationManager.resetForTesting { query -> if (COLLABORATION == query) firstSearch else search(query) }
        setMode(collaborationsData, SectionFilterData.MODE_HIDE)
        val home = createSection(MediaGroup.TYPE_HOME)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(createRow(createVideo("collab", COLLABORATION), createVideo("solo", "Sidemen"))),
                home
            )
        ) { shown.add(it) }

        // Held while the names are searched
        assertTrue(shown.isEmpty())

        firstSearch.onNext(SEARCH_RESULTS.getValue(COLLABORATION))
        firstSearch.onComplete()

        assertEquals(1, shown.size)
        val group = VideoGroup.from(shown[0], home)
        assertEquals(1, group.size)
        assertEquals("solo", group.get(0)!!.videoId)
    }

    @Test
    fun collaborationIsMarkedWhenShown() {
        setMode(collaborationsData, SectionFilterData.MODE_MARK)
        val home = createSection(MediaGroup.TYPE_HOME)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(createRow(createVideo("collab", COLLABORATION), createVideo("duo", DUO))),
                home
            )
        ) { shown.add(it) }

        val group = VideoGroup.from(shown[0], home)
        assertEquals(2, group.size)
        assertTrue(group.get(0)!!.isCollaboration)
        assertFalse(group.get(1)!!.isCollaboration)
    }

    @Test
    fun watchLaterVideoNeverAppears() {
        val load = TestSubject<List<String>>() // ends when the test says
        WatchLaterEntryPoint.from(context).resetForTesting({ load }, { "one@example.com" })
        setMode(mWatchLaterData, SectionFilterData.MODE_HIDE)
        val home = createSection(MediaGroup.TYPE_HOME)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(createRow(createVideo("later", HUMAN_CHANNEL), createVideo("fresh", HUMAN_CHANNEL))),
                home
            )
        ) { shown.add(it) }

        // Held while Watch later is read
        assertTrue(shown.isEmpty())

        load.onNext(listOf("later"))
        load.onComplete()

        assertEquals(1, shown.size)
        val group = VideoGroup.from(shown[0], home)
        assertEquals(1, group.size)
        assertEquals("fresh", group.get(0)!!.videoId)
    }

    @Test
    fun watchLaterVideoIsMarkedWhenShown() {
        setMode(mWatchLaterData, SectionFilterData.MODE_MARK)
        val home = createSection(MediaGroup.TYPE_HOME)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(createRow(createVideo("later", HUMAN_CHANNEL), createVideo("fresh", HUMAN_CHANNEL))),
                home
            )
        ) { shown.add(it) }

        val group = VideoGroup.from(shown[0], home)
        assertEquals(2, group.size)
        assertTrue(group.get(0)!!.isInWatchLater)
        assertFalse(group.get(1)!!.isInWatchLater)
    }

    @Test
    fun listedChannelNeverAppears() {
        val aiLookup = TestSubject<Map<String, String>>()
        AiSListEntryPoint.from(context).setHandleLookupForTesting { videoId -> if ("ai" == videoId) aiLookup else lookupHandle(videoId) }
        mAiSListData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)
        val home = createSection(MediaGroup.TYPE_HOME)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(createRow(createVideo("ai", AI_CHANNEL), createVideo("human", HUMAN_CHANNEL))),
                home
            )
        ) { shown.add(it) }

        // Held while the handles are looked up
        assertTrue(shown.isEmpty())

        aiLookup.onNext(HANDLES.getValue("ai"))
        aiLookup.onComplete()

        assertEquals(1, shown.size)
        val group = VideoGroup.from(shown[0], home)
        assertEquals(1, group.size)
        assertEquals("human", group.get(0)!!.videoId)
    }

    @Test
    fun markedChannelDoesNotHoldGroupAndIsMarkedAfterLookup() {
        val aiLookup = TestSubject<Map<String, String>>()
        val aiSListManager = AiSListEntryPoint.from(context)
        aiSListManager.setHandleLookupForTesting { videoId -> if ("ai" == videoId) aiLookup else lookupHandle(videoId) }
        mAiSListData.setMarkMode(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.MARK_MODE_ALL)
        mAiSListData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)
        aiSListManager.setListsForTesting(hashSetOf(AI_HANDLE.lowercase()), emptySet())
        ShownVideoFilterEntryPoint.from(context).setApplier(VideoGroupObjectAdapter::refilterAll)

        val home = createSection(MediaGroup.TYPE_HOME)
        val shown = ArrayList<MediaGroup>()
        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("ai", AI_CHANNEL))), home)
        ) { shown.add(it) }

        assertEquals(1, shown.size)
        val group = VideoGroup.from(shown.single(), home)
        val adapter = VideoGroupObjectAdapter(group)
        assertEquals(1, adapter.size())
        assertEquals(-1, group.get(0)!!.aiMarkList)
        assertTrue(aiLookup.hasObservers())

        aiLookup.onNext(HANDLES.getValue("ai"))
        aiLookup.onComplete()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertEquals(AiSListFilterData.LIST_BLOCKLIST, group.get(0)!!.aiMarkList)
    }

    @Test
    fun listedChannelNeverAppearsInSuggestions() {
        val aiLookup = TestSubject<Map<String, String>>()
        AiSListEntryPoint.from(context).setHandleLookupForTesting { videoId -> if ("ai" == videoId) aiLookup else lookupHandle(videoId) }
        mAiSListData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_SUGGESTIONS, true)
        val suggestions = TestMediaGroup(
            MediaGroup.TYPE_SUGGESTIONS,
            createVideo("ai", AI_CHANNEL),
            createVideo("human", HUMAN_CHANNEL)
        )
        val shown = ArrayList<List<MediaGroup>>()

        // The player's rows have no sidebar section (see SuggestionsController)
        TestFlows.subscribe(hiddenVideoResolver.resolveGroups(TestFlows.just(listOf(suggestions)), null)) { shown.add(it) }

        assertTrue(shown.isEmpty())

        aiLookup.onNext(HANDLES.getValue("ai"))
        aiLookup.onComplete()

        val group = VideoGroup.from(shown[0][0])
        assertEquals(1, group.size)
        assertEquals("human", group.get(0)!!.videoId)
    }

    @Test
    fun eachChannelIsLookedUpOnce() {
        mAiSListData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)
        setMode(collaborationsData, SectionFilterData.MODE_HIDE)
        val home = createSection(MediaGroup.TYPE_HOME)
        val row = createRow(createVideo("ai", AI_CHANNEL), createVideo("ai2", AI_CHANNEL), createVideo("human", HUMAN_CHANNEL))

        TestFlows.subscribe(hiddenVideoResolver.resolveGroup(TestFlows.just(row), home))
        TestFlows.subscribe(hiddenVideoResolver.resolveGroup(TestFlows.just(row), home))

        // One lookup per channel name, not per card, and none the second time
        assertEquals(listOf("ai", "human"), mHandleLookups)
        // Channels without "and" are never searched
        assertTrue(mSearches.isEmpty())
    }

    @Test
    fun failedLookupsShowTheGroup() {
        mIsNetworkDown = true
        mAiSListData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)
        setMode(collaborationsData, SectionFilterData.MODE_HIDE)
        setMode(mWatchLaterData, SectionFilterData.MODE_HIDE)
        val home = createSection(MediaGroup.TYPE_HOME)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(
                    createRow(
                        createVideo("ai", AI_CHANNEL),
                        createVideo("collab", COLLABORATION),
                        createVideo("later", HUMAN_CHANNEL)
                    )
                ),
                home
            )
        ) { shown.add(it) }

        assertEquals(1, shown.size)
        assertEquals(3, VideoGroup.from(shown[0], home).size)
    }

    @Test
    fun groupIsNotHeldWhereNothingApplies() {
        val row = createRow(createVideo("ai", AI_CHANNEL), createVideo("collab", COLLABORATION))
        val shown = ArrayList<MediaGroup>()

        // Both are off
        TestFlows.subscribe(hiddenVideoResolver.resolveGroup(TestFlows.just(row), createSection(MediaGroup.TYPE_HOME))) { shown.add(it) }

        // Not picked there: collaborations and Watch later only in Home, AiSList only in Search
        setMode(collaborationsData, SectionFilterData.MODE_HIDE)
        setMode(mWatchLaterData, SectionFilterData.MODE_HIDE)
        mAiSListData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_SEARCH, true)
        TestFlows.subscribe(hiddenVideoResolver.resolveGroup(TestFlows.just(row), createSection(MediaGroup.TYPE_GAMING))) { shown.add(it) }

        // No sidebar section, and neither search nor a channel page
        TestFlows.subscribe(hiddenVideoResolver.resolveGroup(TestFlows.just(row), null)) { shown.add(it) }

        assertEquals(3, shown.size)
        assertTrue(mSearches.isEmpty())
        assertTrue(mHandleLookups.isEmpty())
        assertEquals(0, mWatchLaterLoads)
    }

    @Test
    fun rowsKeepTheirOrder() {
        val firstSearch = TestSubject<List<String>>()
        mCollaborationManager.resetForTesting { query -> if (COLLABORATION == query) firstSearch else search(query) }
        setMode(collaborationsData, SectionFilterData.MODE_HIDE)
        val first = listOf<MediaGroup>(createRow(createVideo("collab", COLLABORATION)))
        val second = listOf<MediaGroup>(createRow(createVideo("solo", "Sidemen")))
        val shown = ArrayList<List<MediaGroup>>()

        TestFlows.subscribe(hiddenVideoResolver.resolveGroups(TestFlows.just(first, second), createSection(MediaGroup.TYPE_HOME))) { shown.add(it) }

        // The second needs nothing but waits for the first
        assertTrue(shown.isEmpty())

        firstSearch.onNext(SEARCH_RESULTS.getValue(COLLABORATION))
        firstSearch.onComplete()

        assertEquals(listOf(first, second), shown)
    }

    @Test
    fun nextRowsAreLookedUpWhileTheOnesBeforeAreHeld() {
        val aiLookup = TestSubject<Map<String, String>>() // ends when the test says
        AiSListEntryPoint.from(context).setHandleLookupForTesting { videoId -> if ("ai" == videoId) aiLookup else lookupHandle(videoId) }
        mAiSListData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)
        val first = listOf<MediaGroup>(createRow(createVideo("ai", AI_CHANNEL)))
        val second = listOf<MediaGroup>(createRow(createVideo("human", HUMAN_CHANNEL)))
        val third = listOf<MediaGroup>(createRow(createVideo("solo", "Sidemen")))
        val shown = ArrayList<List<MediaGroup>>()

        TestFlows.subscribe(hiddenVideoResolver.resolveGroups(TestFlows.just(first, second, third), createSection(MediaGroup.TYPE_HOME))) { shown.add(it) }

        // The second is looked up meanwhile, the third waits for a place
        assertTrue(shown.isEmpty())
        assertTrue(mHandleLookups.contains("human"))
        assertFalse(mHandleLookups.contains("solo"))

        aiLookup.onNext(HANDLES.getValue("ai"))
        aiLookup.onComplete()

        // In their order, without the listed channel
        assertEquals(3, shown.size)
        assertEquals(0, VideoGroup.from(shown[0][0], createSection(MediaGroup.TYPE_HOME)).size)
        assertEquals(listOf(second, third), shown.subList(1, 3))
    }

    /**
     * Search and channel pages have no sidebar section: they're picked in the setting as their own sections
     */
    @Test
    fun collaborationIsMarkedInSearchAndOnChannelPages() {
        setMode(collaborationsData, SectionFilterData.MODE_MARK)
        val shown = ArrayList<List<MediaGroup>>()
        val search = createGroup(MediaGroup.TYPE_SEARCH, null, createVideo("collab", COLLABORATION), createVideo("duo", DUO))
        val channel = createGroup(MediaGroup.TYPE_CHANNEL, "UCsidemen", createVideo("collab", COLLABORATION))

        TestFlows.subscribe(hiddenVideoResolver.resolveGroups(TestFlows.just(listOf(search, channel)), null)) { shown.add(it) }

        val searchGroup = VideoGroup.from(shown[0][0])
        assertEquals(2, searchGroup.size)
        assertTrue(searchGroup.get(0)!!.isCollaboration)
        assertFalse(searchGroup.get(1)!!.isCollaboration)
        assertTrue(VideoGroup.from(shown[0][1]).get(0)!!.isCollaboration)
    }

    @Test
    fun collaborationNeverAppearsOnChannelPage() {
        setMode(collaborationsData, SectionFilterData.MODE_HIDE)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(
                    createGroup(
                        MediaGroup.TYPE_CHANNEL_UPLOADS,
                        "UCsidemen",
                        createVideo("collab", COLLABORATION),
                        createVideo("solo", "Sidemen")
                    )
                ),
                null
            )
        ) { shown.add(it) }

        val group = VideoGroup.from(shown[0])
        assertEquals(1, group.size)
        assertEquals("solo", group.get(0)!!.videoId)
    }

    @Test
    fun searchAndChannelPagesFollowTheirSwitches() {
        setMode(collaborationsData, SectionFilterData.MODE_MARK)
        collaborationsData.setMode(MediaGroup.TYPE_SEARCH, SectionFilterData.MODE_SHOW)
        collaborationsData.setMode(MediaGroup.TYPE_CHANNEL, SectionFilterData.MODE_SHOW)
        val shown = ArrayList<MediaGroup>()

        try {
            TestFlows.subscribe(
                hiddenVideoResolver.resolveGroup(
                    TestFlows.just(createGroup(MediaGroup.TYPE_SEARCH, null, createVideo("collab", COLLABORATION))),
                    null
                )
            ) { shown.add(it) }
            TestFlows.subscribe(
                hiddenVideoResolver.resolveGroup(
                    TestFlows.just(createGroup(MediaGroup.TYPE_CHANNEL, "UCsidemen", createVideo("collab", COLLABORATION))),
                    null
                )
            ) { shown.add(it) }

            assertTrue(mSearches.isEmpty())
            assertFalse(VideoGroup.from(shown[0]).get(0)!!.isCollaboration)
            assertFalse(VideoGroup.from(shown[1]).get(0)!!.isCollaboration)
        } finally {
            collaborationsData.setMode(MediaGroup.TYPE_SEARCH, SectionFilterData.MODE_MARK)
            collaborationsData.setMode(MediaGroup.TYPE_CHANNEL, SectionFilterData.MODE_MARK)
        }
    }

    /**
     * A playlist page opens like a channel page: it's not a section of the setting
     */
    @Test
    fun playlistPagesAreNotChannelPages() {
        setMode(collaborationsData, SectionFilterData.MODE_HIDE)
        setMode(mWatchLaterData, SectionFilterData.MODE_HIDE)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(
                    createGroup(
                        MediaGroup.TYPE_CHANNEL_UPLOADS,
                        "VLPLxxxx",
                        createVideo("collab", COLLABORATION),
                        createVideo("later", HUMAN_CHANNEL)
                    )
                ),
                null
            )
        ) { shown.add(it) }

        assertTrue(mSearches.isEmpty())
        assertEquals(0, mWatchLaterLoads)
        assertEquals(2, VideoGroup.from(shown[0]).size)
    }

    /**
     * The player's suggestions are a section of the settings of their own: looked up and hidden there. Not the videos of the playlist
     * playing (e.g. its playlist, its mix), left alone as on a playlist page.
     */
    @Test
    fun suggestionsAreLookedUpAndHidden() {
        setMode(collaborationsData, SectionFilterData.MODE_HIDE)
        setMode(mWatchLaterData, SectionFilterData.MODE_HIDE)
        val collabInPlaylist = createVideo("collab2", COLLABORATION)
        collabInPlaylist.playlistId = "PLplaying"
        val laterInPlaylist = createVideo("later", HUMAN_CHANNEL)
        laterInPlaylist.playlistId = "PLplaying"
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(
                    createGroup(
                        MediaGroup.TYPE_SUGGESTIONS,
                        null,
                        createVideo("collab", COLLABORATION),
                        createVideo("later", HUMAN_CHANNEL),
                        createVideo("fresh", HUMAN_CHANNEL)
                    )
                ),
                null
            )
        ) { shown.add(it) }
        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(createGroup(MediaGroup.TYPE_SUGGESTIONS, null, collabInPlaylist, laterInPlaylist)),
                null
            )
        ) { shown.add(it) }

        assertTrue(mSearches.contains(COLLABORATION))
        assertEquals(1, mWatchLaterLoads)
        val suggestions = VideoGroup.from(shown[0])
        assertEquals(1, suggestions.size)
        assertEquals("fresh", suggestions.get(0)!!.videoId)
        val playlist = VideoGroup.from(shown[1])
        assertEquals(2, playlist.size)
        assertFalse(playlist.get(0)!!.isCollaboration)
        assertFalse(playlist.get(1)!!.isInWatchLater)
    }

    /**
     * Watch later edited while the player's suggestions are shown: their cards follow it when the filters are applied again
     * (see VideoGroup.refilter), not the videos of the playlist playing
     */
    @Test
    fun suggestionsFollowWatchLaterEdits() {
        setMode(mWatchLaterData, SectionFilterData.MODE_MARK)
        val inPlaylist = createVideo("fresh2", HUMAN_CHANNEL)
        inPlaylist.playlistId = "PLplaying"
        val suggestions = VideoGroup.from(
            createGroup(MediaGroup.TYPE_SUGGESTIONS, null, createVideo("fresh", HUMAN_CHANNEL), inPlaylist)
        )
        val fresh = suggestions.get(0)!!
        val playing = suggestions.get(1)!!

        // The list is read, then both are added to it in the app
        TestFlows.subscribe(WatchLaterEntryPoint.from(context).resolve())
        WatchLaterEntryPoint.from(context).onPlaylistEdited(WatchLaterManager.WATCH_LATER_PLAYLIST_ID, fresh, true)
        WatchLaterEntryPoint.from(context).onPlaylistEdited(WatchLaterManager.WATCH_LATER_PLAYLIST_ID, playing, true)

        val changed = suggestions.refilter(null)!!

        assertTrue(changed.contains(fresh))
        assertTrue(fresh.isInWatchLater)
        assertFalse(changed.contains(playing))
        assertFalse(playing.isInWatchLater)

        setMode(mWatchLaterData, SectionFilterData.MODE_HIDE)
        suggestions.refilter(null)

        assertEquals(listOf(playing), suggestions.videos)
    }

    /**
     * Issue #123: a video in Watch later has its label in the player's suggestions too, unless they're left out of the setting
     */
    @Test
    fun watchLaterVideoIsMarkedInSuggestions() {
        setMode(mWatchLaterData, SectionFilterData.MODE_MARK)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(
                    createGroup(
                        MediaGroup.TYPE_SUGGESTIONS,
                        null,
                        createVideo("later", HUMAN_CHANNEL),
                        createVideo("fresh", HUMAN_CHANNEL)
                    )
                ),
                null
            )
        ) { shown.add(it) }

        val group = VideoGroup.from(shown[0])
        assertTrue(group.get(0)!!.isInWatchLater)
        assertFalse(group.get(1)!!.isInWatchLater)

        mWatchLaterData.setMode(MediaGroup.TYPE_SUGGESTIONS, SectionFilterData.MODE_SHOW)

        try {
            val leftOut = VideoGroup.from(shown[0])
            assertEquals(2, leftOut.size)
            assertFalse(leftOut.get(0)!!.isInWatchLater)
        } finally {
            mWatchLaterData.setMode(MediaGroup.TYPE_SUGGESTIONS, SectionFilterData.MODE_MARK)
        }
    }

    @Test
    fun watchLaterVideoIsMarkedInSearch() {
        setMode(mWatchLaterData, SectionFilterData.MODE_MARK)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(
                    createGroup(
                        MediaGroup.TYPE_SEARCH,
                        null,
                        createVideo("later", HUMAN_CHANNEL),
                        createVideo("fresh", HUMAN_CHANNEL)
                    )
                ),
                null
            )
        ) { shown.add(it) }

        val group = VideoGroup.from(shown[0])
        assertTrue(group.get(0)!!.isInWatchLater)
        assertFalse(group.get(1)!!.isInWatchLater)
    }

    /**
     * A collaboration's owner links to no channel: each of its channels counts, the guest too
     */
    @Test
    fun collaborationWithListedGuestNeverAppears() {
        mAiSListData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)
        val home = createSection(MediaGroup.TYPE_HOME)
        val collaboration = createVideo("aicollab", AI_COLLABORATION)
        collaboration.channelId = "UChuman" // the card has the uploader's
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(createRow(collaboration, createVideo("human", HUMAN_CHANNEL))),
                home
            )
        ) { shown.add(it) }

        val group = VideoGroup.from(shown[0], home)
        assertEquals(1, group.size)
        assertEquals("human", group.get(0)!!.videoId)

        // Blocked AI Channels opens the guest, not the uploader of the card
        val blocked = AiSListEntryPoint.from(context).getBlockedChannels()[0]
        assertEquals(AI_HANDLE, blocked.channelHandle)
        assertEquals("UCai", blocked.channelId)
        assertEquals(AI_HANDLE, blocked.title)
    }

    @Test
    fun collaborationWithListedGuestIsMarkedInSearch() {
        mAiSListData.setHideEnabled(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.SECTION_SEARCH, true)
        mAiSListData.setMarkMode(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.MARK_MODE_ALL)
        AiSListEntryPoint.from(context).setListsForTesting(emptySet(), hashSetOf(AI_HANDLE.lowercase()))
        val shown = ArrayList<MediaGroup>()

        try {
            TestFlows.subscribe(
                hiddenVideoResolver.resolveGroup(
                    TestFlows.just(
                        createGroup(
                            MediaGroup.TYPE_SEARCH,
                            null,
                            createVideo("aicollab", AI_COLLABORATION),
                            createVideo("human", HUMAN_CHANNEL)
                        )
                    ),
                    null
                )
            ) { shown.add(it) }

            val group = VideoGroup.from(shown[0])
            assertEquals(2, group.size)
            assertEquals(AiSListFilterData.LIST_WARNLIST, group.get(0)!!.aiMarkList)
            assertEquals(AI_HANDLE, group.get(0)!!.channelHandle)
            assertEquals(-1, group.get(1)!!.aiMarkList)
        } finally {
            mAiSListData.setMarkMode(AiSListFilterData.LIST_WARNLIST, AiSListFilterData.MARK_MODE_OFF)
        }
    }

    /**
     * A channel card has no video to look its handle up by, but its name was seen on a video
     */
    @Test
    fun channelCardIsMarkedByTheHandleOfItsName() {
        mAiSListData.setHideEnabled(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.SECTION_HOME, true)
        val home = createSection(MediaGroup.TYPE_HOME)
        val channel = Video()
        channel.channelId = "UCai"
        channel.title = AI_CHANNEL
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("ai", AI_CHANNEL), channel)), home)
        ) { shown.add(it) }

        // The video is hidden, the channel only marked, though the list hides there
        mAiSListData.setMarkMode(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.MARK_MODE_MARK_ONLY_SECTIONS)

        try {
            val group = VideoGroup.from(shown[0], home)
            assertEquals(1, group.size)
            assertEquals("UCai", group.get(0)!!.channelId)
            assertEquals(AiSListFilterData.LIST_BLOCKLIST, group.get(0)!!.aiMarkList)
            assertEquals(listOf("ai"), mHandleLookups)
        } finally {
            mAiSListData.setMarkMode(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.MARK_MODE_OFF)
        }
    }

    /**
     * A Home card has the channel name alone: its id is found as AiSList finds the handle, the lists left off
     */
    @Test
    fun renamedBlockedChannelNeverAppears() {
        BlockedChannelDataEntryPoint.from(context).addChannel(NEWS_ID, NEWS)
        val home = createSection(MediaGroup.TYPE_HOME)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(
                    createRow(createVideo("renamed", "News Daily"), createVideo("human", HUMAN_CHANNEL))
                ),
                home
            )
        ) { shown.add(it) }

        val group = VideoGroup.from(shown[0], home)
        assertEquals(1, group.size)
        assertEquals("human", group.get(0)!!.videoId)
    }

    /**
     * Each card of the blocked name is told by its video
     */
    @Test
    fun otherChannelOfBlockedNameAppears() {
        BlockedChannelDataEntryPoint.from(context).addChannel(NEWS_ID, NEWS)
        val home = createSection(MediaGroup.TYPE_HOME)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(createRow(createVideo("fake", NEWS), createVideo("news", NEWS))),
                home
            )
        ) { shown.add(it) }

        val group = VideoGroup.from(shown[0], home)
        assertEquals(1, group.size)
        assertEquals("fake", group.get(0)!!.videoId)
    }

    @Test
    fun cardOfBlockedNameIsHeldWhileItsVideoIsLookedUp() {
        val fakeLookup = TestSubject<Map<String, String>>()
        BlockedChannelManagerEntryPoint.from(context).resetForTesting { videoId -> if ("fake" == videoId) fakeLookup else lookupHandle(videoId) }
        BlockedChannelDataEntryPoint.from(context).addChannel(NEWS_ID, NEWS)
        val home = createSection(MediaGroup.TYPE_HOME)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(TestFlows.just(createRow(createVideo("fake", NEWS))), home)
        ) { shown.add(it) }

        assertTrue(shown.isEmpty())

        fakeLookup.onNext(HANDLES.getValue("fake"))
        fakeLookup.onComplete()

        assertEquals(1, shown.size)
        assertEquals(1, VideoGroup.from(shown[0], home).size)
    }

    /**
     * As before the ids
     */
    @Test
    fun blockedNameIsHiddenWhenTheLookupFails() {
        BlockedChannelDataEntryPoint.from(context).addChannel(NEWS_ID, NEWS)
        mIsNetworkDown = true
        val home = createSection(MediaGroup.TYPE_HOME)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(createRow(createVideo("fake", NEWS), createVideo("human", HUMAN_CHANNEL))),
                home
            )
        ) { shown.add(it) }

        val group = VideoGroup.from(shown[0], home)
        assertEquals(1, group.size)
        assertEquals("human", group.get(0)!!.videoId)
    }

    /**
     * The names are looked up for a blocked channel: AiSList, being off, neither marks nor hides the listed channel
     */
    @Test
    fun aiSListOffNeitherMarksNorHides() {
        BlockedChannelDataEntryPoint.from(context).addChannel(NEWS_ID, NEWS)
        val home = createSection(MediaGroup.TYPE_HOME)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(createRow(createVideo("ai", AI_CHANNEL), createVideo("human", HUMAN_CHANNEL))),
                home
            )
        ) { shown.add(it) }

        assertEquals(listOf("ai", "human"), mHandleLookups)
        val group = VideoGroup.from(shown[0], home)
        assertEquals(2, group.size)
        assertEquals(-1, group.get(0)!!.aiMarkList)
    }

    /**
     * Matched by the name whatever the id
     */
    @Test
    fun nothingIsLookedUpForChannelsBlockedByName() {
        BlockedChannelDataEntryPoint.from(context).addChannel(null, NEWS)
        val home = createSection(MediaGroup.TYPE_HOME)
        val shown = ArrayList<MediaGroup>()

        TestFlows.subscribe(
            hiddenVideoResolver.resolveGroup(
                TestFlows.just(createRow(createVideo("fake", NEWS), createVideo("human", HUMAN_CHANNEL))),
                home
            )
        ) { shown.add(it) }

        assertTrue(mHandleLookups.isEmpty())
        val group = VideoGroup.from(shown[0], home)
        assertEquals(1, group.size)
        assertEquals("human", group.get(0)!!.videoId)
    }

    private fun search(query: String?): Flow<List<String>> {
        mSearches.add(query)

        if (mIsNetworkDown) {
            return TestFlows.error(IllegalStateException("No network"))
        }

        val names = query?.let { SEARCH_RESULTS[it] }

        return TestFlows.just(names ?: emptyList())
    }

    private fun readSubscriptions(): Flow<Map<String, String?>> {
        mSubscriptionReads++

        return mPendingSubscriptions ?: TestFlows.just(mapOf("UCfexl" to "Fexl"))
    }

    private fun readMemberships(): Flow<List<String>> {
        mMembershipReads++

        return mPendingMemberships ?: TestFlows.just(mMemberships)
    }

    private fun loadWatchLater(): Flow<List<String>> {
        mWatchLaterLoads++

        if (mIsNetworkDown) {
            return TestFlows.error(IllegalStateException("No network"))
        }

        return TestFlows.just(listOf("later"))
    }

    private fun lookupHandle(videoId: String?): Flow<Map<String, String>> {
        mHandleLookups.add(videoId)

        if (mIsNetworkDown || videoId == null || !HANDLES.containsKey(videoId)) {
            return TestFlows.error(IllegalStateException("No handle"))
        }

        return TestFlows.just(HANDLES.getValue(videoId))
    }

    /**
     * AppPrefs outlives the test, so do the saved values
     */
    private fun clearSavedMembersData() {
        val prefs: AppPrefs = AppPrefsEntryPoint.from(context)
        val key = MembersData::class.simpleName!!
        prefs.setData(key, "")
        prefs.setData("anonymous_$key", "")
    }

    private fun disableAiSList() {
        for (list in intArrayOf(AiSListFilterData.LIST_BLOCKLIST, AiSListFilterData.LIST_WARNLIST)) {
            mAiSListData.setEverythingEnabled(list, false)

            for (section in 0 until AiSListFilterData.SECTION_COUNT) {
                mAiSListData.setHideEnabled(list, section, false)
            }
        }
    }

    private fun createSection(type: Int): BrowseSection = BrowseSection(type, "Section", BrowseSection.TYPE_GRID, 0)

    private fun createRow(vararg videos: Video): MediaGroup = TestMediaGroup(MediaGroup.TYPE_HOME, *videos)

    /**
     * A name-only card, as TV Home has: no handle
     */
    private fun createVideo(videoId: String, author: String): Video {
        val video = Video()
        video.videoId = videoId
        video.title = "Video $videoId"
        video.author = author
        video.secondTitle = "$author • 5K views • 3 weeks ago"
        return video
    }

    private fun createMembersVideo(videoId: String): Video {
        val video = createVideo(videoId, "Members Channel")
        video.membersLabel = "Members only"
        return video
    }

    private class TestMediaGroup : MediaGroup {
        private val groupType: Int
        private val mChannelId: String?
        private val items = ArrayList<MediaItem>()

        constructor(type: Int, vararg videos: Video) : this(type, null, *videos)

        constructor(type: Int, channelId: String?, vararg videos: Video) {
            groupType = type
            mChannelId = channelId

            for (video in videos) {
                items.add(SimpleMediaItem.from(video))
            }
        }

        override val type: Int
            get() = groupType

        override val mediaItems: List<MediaItem?>?
            get() = items

        override val title: String
            get() = "Row"

        override val channelId: String?
            get() = mChannelId

        override val params: String?
            get() = null

        override val reloadPageKey: String?
            get() = null

        override val nextPageKey: String?
            get() = null

        override val channelUrl: String?
            get() = null

        override fun isEmpty(): Boolean = items.isEmpty()

        override val topic: Int
            get() = MediaGroup.TOPIC_NONE

        override val isChannelRow: Boolean
            get() = false

        override val isSearchTopicRow: Boolean
            get() = false

        override val rowKind: Int
            get() = MediaGroup.ROW_KIND_NONE

        override val filteredVideoCount: Int
            get() = 0
    }

    /**
     * Every section has the mode, but Gaming: left out of the setting (Show)
     */
    private fun setMode(data: SectionFilterData, mode: Int) {
        data.applyMode(mode)
        data.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_SHOW)
    }

    companion object {
        /**
         * A search row or a channel page: no sidebar section
         */
        fun createGroup(type: Int, channelId: String?, vararg videos: Video): MediaGroup = TestMediaGroup(type, channelId, *videos)

        private const val COLLABORATION = "Sidemen and Jesser"
        private const val DUO = "Dan and Phil" // one channel
        private const val AI_CHANNEL = "Slop Studio"
        private const val AI_HANDLE = "@SlopStudio"
        private const val HUMAN_CHANNEL = "Real Person"
        private const val HUMAN_HANDLE = "@RealPerson"
        private const val AI_COLLABORATION = HUMAN_CHANNEL + " and " + AI_CHANNEL // the AI channel is the guest
        private const val NEWS = "News"
        private const val NEWS_ID = "UCnews"

        private val SEARCH_RESULTS: Map<String, List<String>> = mapOf(
            COLLABORATION to listOf("Sidemen", "Jesser"),
            "Sidemen" to listOf("Sidemen", "MoreSidemen"),
            "Jesser" to listOf("Jesser", "Team Jesser"),
            DUO to listOf(DUO)
        )

        // video id -> its owners' handles -> their channel ids
        private val HANDLES: Map<String, Map<String, String>> = mapOf(
            "ai" to mapOf(AI_HANDLE to "UCai"),
            "ai2" to mapOf(AI_HANDLE to "UCai"),
            "human" to mapOf(HUMAN_HANDLE to "UChuman"),
            // the uploader first
            "aicollab" to linkedMapOf(HUMAN_HANDLE to "UChuman", AI_HANDLE to "UCai"),
            "news" to mapOf("@News" to NEWS_ID),
            "renamed" to mapOf("@News" to NEWS_ID), // the channel is now "News Daily"
            "fake" to mapOf("@FakeNews" to "UCfake") // another channel named "News"
        )
    }
}
