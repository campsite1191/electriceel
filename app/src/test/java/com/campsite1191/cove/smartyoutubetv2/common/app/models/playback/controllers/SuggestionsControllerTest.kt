package com.campsite1191.cove.playback.models.controllers

import android.os.Looper
import com.campsite1191.cove.config.prefs.AiSListFilterData
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.coroutines.TestFlows
import com.campsite1191.cove.coroutines.TestSubject
import com.campsite1191.cove.di.AiSListFilterDataEntryPoint
import com.campsite1191.cove.di.BrowseProcessorManagerEntryPoint
import com.campsite1191.cove.di.ChannelGroupFilterDataEntryPoint
import com.campsite1191.cove.di.CollaborationManagerEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.MembersDataEntryPoint
import com.campsite1191.cove.di.ShortsDateManagerEntryPoint
import com.campsite1191.cove.di.StreamedManagerEntryPoint
import com.campsite1191.cove.di.WatchLaterDataEntryPoint
import com.campsite1191.cove.manager.HiddenVideoResolver
import com.campsite1191.cove.manager.MembershipManager
import com.campsite1191.cove.manager.PlaylistSearch
import com.campsite1191.cove.media.googlecommon.common.helpers.NoAnswerException
import com.campsite1191.cove.media.mediaserviceinterfaces.ContentService
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.media.mediaserviceinterfaces.data.PlaylistInfo
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaGroup
import com.campsite1191.cove.model.BrowseSection
import com.campsite1191.cove.model.Playlist
import com.campsite1191.cove.model.SimpleMediaItem
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.view.PlaybackView
import java.lang.reflect.Proxy
import java.net.SocketTimeoutException
import java.time.Duration
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
// The synchronous looper these tests were written against: posted tasks run at once, as on API 28
@LooperMode(LooperMode.Mode.LEGACY)
class SuggestionsControllerTest {
    private var shortsWatchLaterMode = 0
    private lateinit var aiSListEverything: BooleanArray
    private lateinit var aiSListSections: Array<BooleanArray>

    @Before
    fun setUp() {
        Playlist.instance().clear()
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication()) // the context of VideoGroup's filters
        ShadowToast.reset()
        // On by default: a page of the Shorts section would wait for the account's Watch later, loaded for real (see HiddenVideoResolver)
        val watchLater = WatchLaterDataEntryPoint.from(RuntimeEnvironment.getApplication())
        shortsWatchLaterMode = watchLater.getMode(MediaGroup.TYPE_SHORTS)
        watchLater.setMode(MediaGroup.TYPE_SHORTS, SectionFilterData.MODE_SHOW)
        // On in every section by default too: the page would wait for AiSList's first load, which never ends here (see HiddenVideoResolver)
        val aiSList = AiSListFilterDataEntryPoint.from(RuntimeEnvironment.getApplication())
        aiSListEverything = BooleanArray(2)
        aiSListSections = Array(2) { BooleanArray(AiSListFilterData.SECTION_COUNT) }

        for (list in 0 until 2) {
            aiSListEverything[list] = aiSList.isEverythingEnabled(list)
            aiSList.setEverythingEnabled(list, false)

            for (section in 0 until AiSListFilterData.SECTION_COUNT) {
                aiSListSections[list][section] = aiSList.isSectionChecked(list, section)
                aiSList.setHideEnabled(list, section, false)
            }
        }
    }

    @After
    fun tearDown() {
        val aiSList = AiSListFilterDataEntryPoint.from(RuntimeEnvironment.getApplication())

        for (list in 0 until 2) {
            aiSList.setEverythingEnabled(list, aiSListEverything[list])

            for (section in 0 until AiSListFilterData.SECTION_COUNT) {
                aiSList.setHideEnabled(list, section, aiSListSections[list][section])
            }
        }

        Playlist.instance().clear()
        WatchLaterDataEntryPoint.from(RuntimeEnvironment.getApplication()).setMode(MediaGroup.TYPE_SHORTS, shortsWatchLaterMode)
        // A load of the metadata asked again (see SuggestionsController#METADATA_RETRY_MS)
        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun mixAutoplayPrefersInMixItemOverSection() {
        val current = video("current", "RDxxxx")
        val mixNext = video("mixNext", "RDxxxx")
        current.nextMediaItem = SimpleMediaItem.from(mixNext)

        val controller = TestController(current)
        controller.onNewVideo(current)
        setEpisodeOrder(controller, current, video("episodeNext", null))
        setField(controller, "mNextSectionVideo", video("section", null))

        assertEquals("mixNext", controller.getNext()!!.videoId)
    }

    @Test
    fun inferredEpisodeOrderPrecedesSectionAndYoutubeSuggestions() {
        val current = video("current", null)
        current.nextMediaItem = SimpleMediaItem.from(video("youtubeNext", null))
        val controller = TestController(current)
        val episodeNext = video("episodeNext", null)

        setEpisodeOrder(controller, current, episodeNext)
        setField(controller, "mNextSectionVideo", video("sectionNext", null))

        assertEquals("episodeNext", controller.getNext()!!.videoId)
    }

    @Test
    fun playbackQueuePrecedesInferredEpisodeOrder() {
        val current = video("current", null)
        val queued = video("queued", null)
        Playlist.instance().current = current
        Playlist.instance().add(queued)
        val controller = TestController(current)

        setEpisodeOrder(controller, current, video("episodeNext", null))

        assertEquals("queued", controller.getNext()!!.videoId)
    }

    @Test
    fun shuffledPlaybackKeepsYoutubeNextInsteadOfInferredEpisodeOrder() {
        val current = video("current", null).apply { isShuffled = true }
        current.nextMediaItem = SimpleMediaItem.from(video("youtubeNext", null))
        val controller = TestController(current)

        setEpisodeOrder(controller, current, video("episodeNext", null))

        assertEquals("youtubeNext", controller.getNext()!!.videoId)
    }

    @Test
    fun aJumbledMembershipPlaylistSuppliesTheNextEpisode() {
        val current = video("current", null).apply { title = "The Show S01E02" }
        current.nextMediaItem = SimpleMediaItem.from(video("youtubeNext", null))
        val controller = TestController(current)
        val playlists = listOf(playlistInfo("The Show", "PLshow"))
        val group = playlistGroup(
            video("episode3", null).apply { title = "The Show S01E03" },
            current,
            video("episode1", null).apply { title = "The Show S01E01" }
        )
        setEpisodeServices(controller, playlists, mapOf("PLshow" to group))

        resolveEpisodeOrder(controller, current)
        pumpUntil { episodeOrderResolved(controller) }

        assertEquals("episode3", controller.getNext()!!.videoId)
    }

    @Test
    fun conflictingMembershipPlaylistsKeepTheExistingNextVideo() {
        val current = video("current", null).apply { title = "The Show S01E02" }
        current.nextMediaItem = SimpleMediaItem.from(video("youtubeNext", null))
        val controller = TestController(current)
        val playlists = listOf(playlistInfo("The Show", "PLone"), playlistInfo("The Show", "PLtwo"))
        val first = playlistGroup(
            video("episode1", null).apply { title = "The Show S01E01" },
            current,
            video("episode3", null).apply { title = "The Show S01E03" }
        )
        val second = playlistGroup(
            video("episode1", null).apply { title = "The Show S01E01" },
            current,
            video("episode4", null).apply { title = "The Show S01E04" }
        )
        setEpisodeServices(controller, playlists, mapOf("PLone" to first, "PLtwo" to second))

        resolveEpisodeOrder(controller, current)
        pumpUntil { episodeOrderResolved(controller) }

        assertEquals("youtubeNext", controller.getNext()!!.videoId)
    }

    /**
     * A result of a search inside a playlist (#156) goes on with the playlist's next video, not with the next result: its group is
     * the whole playlist (see PlaylistSearch.Videos)
     */
    @Test
    fun aSearchResultGoesOnWithThePlaylist() {
        val items = ArrayList<MediaItem>()

        for (card in arrayOf(
            arrayOf("v1", "Minecraft survival"),
            arrayOf("v2", "Cooking pasta"),
            arrayOf("v3", "Minecraft cooking")
        )) {
            val cardVideo = video(card[0], "PLtest")
            cardVideo.title = card[1]
            items.add(SimpleMediaItem.from(cardVideo))
        }

        val group = YouTubeMediaGroup(MediaGroup.TYPE_CHANNEL_UPLOADS)
        group.setMediaItems(items)
        val found = PlaylistSearch.Videos(group, "Test playlist").find(PlaylistSearch.getQueryWords("minecraft"))
        val current = found[0]
        val controller = TestController(current)

        val findNext = SuggestionsController::class.java.getDeclaredMethod("findNextSectionVideo", Video::class.java)
        findNext.isAccessible = true
        findNext.invoke(controller, current)

        val field = SuggestionsController::class.java.getDeclaredField("mNextSectionVideo")
        field.isAccessible = true
        assertEquals("v2", (field.get(controller) as Video).videoId)
    }

    /**
     * YouTube's next video is the one playing when a playlist (or a mix) has it twice in a row: it isn't played again, Repeat off
     */
    @Test
    fun theVideoPlayingIsntItsOwnNext() {
        for (playlistId in arrayOf("PLxxxx", "RDxxxx")) {
            val current = video("current", playlistId)
            current.nextMediaItem = SimpleMediaItem.from(video("current", playlistId))
            val controller = TestController(current)

            assertNull(playlistId, controller.getNext())

            current.nextMediaItem = SimpleMediaItem.from(video("other", playlistId))
            assertEquals(playlistId, "other", controller.getNext()!!.videoId)
        }
    }

    /**
     * A Short of the Shorts section or of the Shorts row of Home goes on with its group: not with YouTube's next video, a regular one
     * (SmartTube #6490)
     */
    @Test
    fun aShortOfAShortsGroupGoesOnWithItsGroupNotYouTubesNext() {
        for (type in intArrayOf(MediaGroup.TYPE_SHORTS, MediaGroup.TYPE_HOME)) {
            val group = shortsGroup(type, "page2", "s1", "s2", "s3")
            val current = group.get(0)!!
            current.nextMediaItem = SimpleMediaItem.from(video("regular", null))
            val controller = ShortsController(current)
            setEpisodeOrder(controller, current, video("episodeNext", null))

            assertTrue("type $type", controller.isShortsGroupPlaying())
            assertEquals("type $type", "s2", controller.getNext()!!.videoId)
        }
    }

    /**
     * The last of its group's cards: none till the group's next page has it, not YouTube's next video
     */
    @Test
    fun theLastShortOfItsGroupHasNoNextTillTheNextPage() {
        val group = shortsGroup(MediaGroup.TYPE_SHORTS, "page2", "s1", "s2")
        val current = group.get(1)!!
        current.nextMediaItem = SimpleMediaItem.from(video("regular", null))
        val controller = ShortsController(current)

        assertTrue(controller.isShortsGroupPlaying())
        assertNull(controller.getNext())
    }

    /**
     * A Short of another section, as Subscriptions, goes on as a video does: with YouTube's next one
     */
    @Test
    fun aShortOfAnotherSectionGoesOnWithYouTubesNext() {
        val group = shortsGroup(MediaGroup.TYPE_SUBSCRIPTIONS, "page2", "s1", "s2")
        val current = group.get(1)!!
        current.nextMediaItem = SimpleMediaItem.from(video("regular", null))
        val controller = ShortsController(current)

        assertFalse(controller.isShortsGroupPlaying())
        assertEquals("regular", controller.getNext()!!.videoId)
    }

    /**
     * Down on the last card: the group's next page is loaded, the Short says it waits, and the next Short opens once the page has it
     */
    @Test
    fun theNextShortOpensOnceTheGroupsNextPageHasIt() {
        val group = shortsGroup(MediaGroup.TYPE_SHORTS, "page2", "s1", "s2")
        val controller = ShortsController(group.get(1)!!)
        val pageSubject = TestSubject<MediaGroup>()
        controller.pageFlow = pageSubject
        val runs = intArrayOf(0)

        controller.loadNextShort { runs[0]++ }

        assertEquals(1, controller.loads)
        assertEquals("page2", controller.loaded!!.nextPageKey)
        assertEquals("Please wait while data is loading…", ShadowToast.getTextOfLatestToast())
        assertEquals(0, runs[0])

        pageSubject.onNext(page("page3", "s3", "s4"))
        pageSubject.onComplete()
        pumpUntil { runs[0] == 1 }

        assertEquals(1, runs[0])
        assertEquals(4, group.size)
        assertEquals("s3", controller.getNext()!!.videoId)
        assertEquals(1, ShadowToast.shownToastCount())
    }

    /**
     * The page didn't load: the Short stays, and says so. Asked again, the page is loaded again.
     */
    @Test
    fun aFailedLoadKeepsTheShortAndSaysSo() {
        val group = shortsGroup(MediaGroup.TYPE_SHORTS, "page2", "s1", "s2")
        val controller = ShortsController(group.get(1)!!)
        controller.pageFlow = TestFlows.error(IllegalStateException("offline"))
        val runs = intArrayOf(0)

        controller.loadNextShort { runs[0]++ }

        assertEquals("Couldn't load more Shorts", ShadowToast.getTextOfLatestToast())

        controller.loadNextShort { runs[0]++ }

        assertEquals(2, controller.loads)
        assertEquals(0, runs[0])
        assertEquals(2, group.size)
        assertEquals("Couldn't load more Shorts", ShadowToast.getTextOfLatestToast())
    }

    /**
     * A page without a Short to play: the Short stays, and says the page had none to load
     */
    @Test
    fun aPageWithoutANextShortKeepsTheShort() {
        val group = shortsGroup(MediaGroup.TYPE_SHORTS, "page2", "s1", "s2")
        val controller = ShortsController(group.get(1)!!)
        controller.pageFlow = TestFlows.just(page("page3"))
        val runs = intArrayOf(0)

        controller.loadNextShort { runs[0]++ }
        pumpUntil { "Couldn't load more Shorts" == ShadowToast.getTextOfLatestToast() }

        assertEquals(0, runs[0])
        assertEquals("Couldn't load more Shorts", ShadowToast.getTextOfLatestToast())
    }

    /**
     * The end of the feed (no next page): the Short stays, and says there are no more. The service has none to give (see
     * YouTubeContentService.continueGroup: null, Coroutines's error).
     */
    @Test
    fun theEndOfTheFeedSaysThereAreNoMoreShorts() {
        val group = shortsGroup(MediaGroup.TYPE_SHORTS, null, "s1", "s2")
        val controller = ShortsController(group.get(1)!!)
        controller.pageFlow = TestFlows.error(NoSuchElementException("fromNullable result is null"))
        val runs = intArrayOf(0)

        controller.loadNextShort { runs[0]++ }

        assertEquals(0, runs[0])
        assertEquals("No more Shorts", ShadowToast.getTextOfLatestToast())
    }

    /**
     * Another video opened meanwhile: the page is added to the group, the callback doesn't run
     */
    @Test
    fun thePageOfAShortThatNoLongerPlaysDoesntOpenItsNext() {
        val group = shortsGroup(MediaGroup.TYPE_SHORTS, "page2", "s1", "s2")
        val controller = ShortsController(group.get(1)!!)
        val pageSubject = TestSubject<MediaGroup>()
        controller.pageFlow = pageSubject
        val runs = intArrayOf(0)

        controller.loadNextShort { runs[0]++ }
        controller.playingVideo = video("another", null)
        pageSubject.onNext(page("page3", "s3"))
        pageSubject.onComplete()
        pumpUntil { group.size == 3 }

        assertEquals(0, runs[0])
        assertEquals(3, group.size)
    }

    /**
     * Asked again while the page loads: one load, and the last callback runs only
     */
    @Test
    fun askedAgainWhileThePageLoadsTheLastCallbackRuns() {
        val group = shortsGroup(MediaGroup.TYPE_SHORTS, "page2", "s1", "s2")
        val controller = ShortsController(group.get(1)!!)
        val pageSubject = TestSubject<MediaGroup>()
        controller.pageFlow = pageSubject
        val runs = ArrayList<String>()

        controller.loadNextShort { runs.add("first") }
        controller.loadNextShort { runs.add("second") }
        pageSubject.onNext(page("page3", "s3"))
        pageSubject.onComplete()
        pumpUntil { runs.size == 1 }

        assertEquals(1, controller.loads)
        assertEquals(1, runs.size)
        assertEquals("second", runs[0])
    }

    /**
     * The group's next page is loaded ahead, from the Short 5 cards before the end of the group, once
     */
    @Test
    fun theNextPageIsLoadedAheadFiveCardsBeforeTheEnd() {
        val group = shortsGroup(MediaGroup.TYPE_SHORTS, "page2", "s1", "s2", "s3", "s4", "s5", "s6", "s7", "s8")
        val controller = ShortsController(group.get(1)!!)
        controller.pageFlow = TestFlows.never()

        continueShortsGroupIfNeeded(controller, group.get(1)!!) // 6 cards after it
        assertEquals(0, controller.loads)

        continueShortsGroupIfNeeded(controller, group.get(2)!!) // 5
        assertEquals(1, controller.loads)

        continueShortsGroupIfNeeded(controller, group.get(3)!!) // the load runs
        assertEquals(1, controller.loads)
    }

    /**
     * No next page (the end of the feed), or not a Shorts group: nothing to load ahead
     */
    @Test
    fun nothingIsLoadedAheadWithoutANextPageOrOutsideAShortsGroup() {
        val end = shortsGroup(MediaGroup.TYPE_SHORTS, null, "s1", "s2")
        val subscriptions = shortsGroup(MediaGroup.TYPE_SUBSCRIPTIONS, "page2", "s3", "s4")
        val controller = ShortsController(end.get(0)!!)
        controller.pageFlow = TestFlows.never()

        continueShortsGroupIfNeeded(controller, end.get(0)!!)
        continueShortsGroupIfNeeded(controller, subscriptions.get(0)!!)

        assertEquals(0, controller.loads)
    }

    /**
     * YFYMBQ6A (electriceel#157): the one load of the video's metadata, which says what plays next, failed behind a proxy and was never
     * asked again. A failed load is asked again after 2, 5 and 15 s, saying why it failed and the host of the server it failed with, with
     * no toast for the network's failures; the next video waited for asks a round of its own.
     */
    @Test
    fun aFailedLoadOfTheMetadataIsAskedAgainAfterABackoff() {
        val controller = MetadataController(video("current", null))

        controller.onVideoLoaded(controller.getVideo())
        assertEquals(1, controller.loads.size)
        assertTrue(controller.isMetadataPending())
        assertNull(controller.getMetadataError())

        controller.loads[0].onError(NoAnswerException("HTTP 429 (www.youtube.com)"))
        assertEquals("HTTP 429 (www.youtube.com)", controller.getMetadataError())
        assertTrue("due again", controller.isMetadataPending())

        val delays = SuggestionsController.METADATA_RETRY_MS

        for (i in delays.indices) {
            idle(delays[i] - 1)
            assertEquals(i + 1, controller.loads.size)
            idle(1)
            assertEquals(i + 2, controller.loads.size)
            // As RetrofitHelper throws it: the network's error, and the request's URL
            controller.loads[i + 1].onError(
                IllegalStateException(
                    "java.net.SocketTimeoutException: timeout, request to https://www.youtube.com/youtubei/v1/next",
                    SocketTimeoutException("timeout")
                )
            )
        }

        assertEquals("timed out (www.youtube.com)", controller.getMetadataError())
        assertFalse("none due", controller.isMetadataPending())
        idle(60_000)
        assertEquals(4, controller.loads.size)
        assertEquals("said when the next video waits for it", 0, ShadowToast.shownToastCount())

        // The end of the video waits for it: a round of its own
        controller.requestMetadata(controller.getVideo(), SuggestionsController.METADATA_END)
        assertEquals(5, controller.loads.size)
        controller.loads[4].onError(NoAnswerException("refused (www.youtube.com)"))
        idle(delays[0])
        assertEquals(6, controller.loads.size)
    }

    /**
     * A load going on is waited for: not asked again on top of it. One due later is asked at once.
     */
    @Test
    fun theNextVideoWaitsOnALoadGoingOnAndAsksOneDueAtOnce() {
        val controller = MetadataController(video("current", null))
        controller.onVideoLoaded(controller.getVideo())

        controller.requestMetadata(controller.getVideo(), SuggestionsController.METADATA_NEXT)
        assertEquals(1, controller.loads.size)

        controller.loads[0].onError(NoAnswerException("empty answer (www.youtube.com)"))
        controller.requestMetadata(controller.getVideo(), SuggestionsController.METADATA_NEXT)
        assertEquals(2, controller.loads.size)
        // The one that was due isn't asked as well
        idle(SuggestionsController.METADATA_RETRY_MS[0])
        assertEquals(2, controller.loads.size)
    }

    private fun continueShortsGroupIfNeeded(controller: SuggestionsController, video: Video) {
        val method = SuggestionsController::class.java.getDeclaredMethod("continueShortsGroupIfNeeded", Video::class.java)
        method.isAccessible = true
        method.invoke(controller, video)
    }

    private fun setEpisodeOrder(controller: SuggestionsController, current: Video, vararg episodes: Video) {
        setField(controller, "mEpisodeOrderVideoId", current.videoId)
        setField(controller, "mEpisodeOrder", listOf(current, *episodes))
    }

    private fun setField(controller: SuggestionsController, name: String, value: Any?) {
        val field = SuggestionsController::class.java.getDeclaredField(name)
        field.isAccessible = true
        field.set(controller, value)
    }

    private fun episodeOrderResolved(controller: SuggestionsController): Boolean {
        val field = SuggestionsController::class.java.getDeclaredField("mEpisodeOrderAction")
        field.isAccessible = true
        return (field.get(controller) as? Job)?.isCompleted == true
    }

    private fun resolveEpisodeOrder(controller: SuggestionsController, video: Video) {
        val method = SuggestionsController::class.java.getDeclaredMethod("resolveEpisodeOrder", Video::class.java)
        method.isAccessible = true
        method.invoke(controller, video)
    }

    private fun setEpisodeServices(controller: SuggestionsController, playlists: List<PlaylistInfo>, groups: Map<String, MediaGroup>) {
        val defaultMediaItemService = stub(MediaItemService::class.java, emptyMap())
        val mediaItemService = Proxy.newProxyInstance(
            MediaItemService::class.java.classLoader,
            arrayOf(MediaItemService::class.java)
        ) { _, method, args ->
            if (method.name == "getPlaylistsInfoObserve") {
                return@newProxyInstance TestFlows.just(playlists)
            }

            method.invoke(defaultMediaItemService, *(args ?: emptyArray<Any?>()))
        } as MediaItemService
        val defaultContentService = stub(ContentService::class.java, emptyMap())
        val contentService = Proxy.newProxyInstance(
            ContentService::class.java.classLoader,
            arrayOf(ContentService::class.java)
        ) { _, method, args ->
            if (method.name == "getPlaylistVideosObserve") {
                return@newProxyInstance TestFlows.just(groups[args?.get(0)]!!)
            }

            method.invoke(defaultContentService, *(args ?: emptyArray<Any?>()))
        } as ContentService

        setField(controller, "mMediaItemService", mediaItemService)
        setField(controller, "contentService", contentService)
    }

    private fun playlistInfo(title: String, playlistId: String): PlaylistInfo = stub(
        PlaylistInfo::class.java,
        mapOf("getTitle" to title, "getPlaylistId" to playlistId, "isSelected" to true)
    )

    private fun playlistGroup(vararg videos: Video): MediaGroup = stub(
        MediaGroup::class.java,
        mapOf(
            "getTitle" to "The Show",
            "getType" to MediaGroup.TYPE_CHANNEL_UPLOADS,
            "getMediaItems" to videos.map { SimpleMediaItem.from(it) },
            "isEmpty" to videos.isEmpty()
        )
    )

    private fun video(videoId: String?, playlistId: String?): Video = Video().apply {
        this.videoId = videoId
        this.playlistId = playlistId
    }

    /**
     * A group of Shorts of a section (see MediaGroup.TYPE_SHORTS), as the browse fragment has it: its cards and its next page
     */
    private fun shortsGroup(type: Int, nextPageKey: String?, vararg videoIds: String): VideoGroup = VideoGroup.from(mediaGroup(type, nextPageKey, *videoIds), BrowseSection(type, "Shorts", BrowseSection.TYPE_GRID, 0))

    /**
     * The group's next page, of the Shorts section
     */
    private fun page(nextPageKey: String?, vararg videoIds: String): MediaGroup = mediaGroup(MediaGroup.TYPE_SHORTS, nextPageKey, *videoIds)

    private fun mediaGroup(type: Int, nextPageKey: String?, vararg videoIds: String): MediaGroup {
        val items = ArrayList<MediaItem>()

        for (videoId in videoIds) {
            val values = hashMapOf<String, Any?>(
                "getVideoId" to videoId,
                "getTitle" to "Short $videoId",
                "getType" to MediaItem.TYPE_VIDEO,
                "isShorts" to true
            )
            items.add(stub(MediaItem::class.java, values))
        }

        val values = hashMapOf<String, Any?>(
            "getType" to type,
            "getTitle" to "Shorts",
            "getMediaItems" to items,
            "getNextPageKey" to nextPageKey
        )

        return stub(MediaGroup::class.java, values)
    }

    private fun idle(ms: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    }

    /**
     * The page lands through HiddenVideoResolver's lookups, whose restores post to the main thread: run what's posted to it,
     * giving the loaders' threads time to post, until the page is in (or the wait runs out and the assert says so)
     */
    private fun pumpUntil(done: () -> Boolean) {
        var i = 0

        while (i < 100 && !done()) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
            i++
        }

        shadowOf(Looper.getMainLooper()).idle()
    }

    /**
     * Plays a video, with the app's context (see MessageHelpers): each load of its metadata is a subject of its own, in order
     */
    private class MetadataController(private val playingVideo: Video) : SuggestionsController(hiddenVideoResolver()) {
        private val player: PlaybackView = stub(PlaybackView::class.java, hashMapOf())
        val loads: MutableList<TestSubject<MediaItemMetadata>> = ArrayList()

        init {
            setAltContext(RuntimeEnvironment.getApplication())
            val defaults: MediaItemService = stub(MediaItemService::class.java, hashMapOf())
            val service = Proxy.newProxyInstance(
                MediaItemService::class.java.classLoader,
                arrayOf(MediaItemService::class.java)
            ) { _, method, args ->
                if ("getMetadataObserve" == method.name) {
                    val load = TestSubject<MediaItemMetadata>()
                    loads.add(load)
                    return@newProxyInstance load
                }

                method.invoke(defaults, *(args ?: emptyArray<Any?>()))
            } as MediaItemService

            try {
                val field = SuggestionsController::class.java.getDeclaredField("mMediaItemService")
                field.isAccessible = true
                field.set(this, service)
            } catch (e: Exception) {
                throw IllegalStateException(e)
            }
        }

        override fun getPlayer(): PlaybackView? = player

        override fun getVideo(): Video? = playingVideo
    }

    private class TestController(private val playingVideo: Video) : SuggestionsController(hiddenVideoResolver()) {
        private val player: PlaybackView = Proxy.newProxyInstance(
            PlaybackView::class.java.classLoader,
            arrayOf(PlaybackView::class.java)
        ) { _, method, _ -> if (method.name == "isEmbed") false else null } as PlaybackView

        init {
            setAltContext(RuntimeEnvironment.getApplication())
        }

        override fun getPlayer(): PlaybackView? = player

        override fun getVideo(): Video? = playingVideo
    }

    /**
     * Plays a Short, with the app's context (see MessageHelpers): its group's next pages are the one given, and counted
     */
    private class ShortsController(playing: Video) : SuggestionsController(hiddenVideoResolver()) {
        private val player: PlaybackView = stub(PlaybackView::class.java, hashMapOf())
        var playingVideo: Video? = playing
        var pageFlow: Flow<MediaGroup> = TestFlows.never()
        var loaded: MediaGroup? = null
        var loads = 0

        init {
            setAltContext(RuntimeEnvironment.getApplication())
            val defaults: ContentService = stub(ContentService::class.java, hashMapOf())
            val service = Proxy.newProxyInstance(
                ContentService::class.java.classLoader,
                arrayOf(ContentService::class.java)
            ) { _, method, args ->
                if ("continueGroupObserve" == method.name) {
                    loads++
                    loaded = args?.get(0) as MediaGroup
                    return@newProxyInstance pageFlow
                }

                method.invoke(defaults, *(args ?: emptyArray<Any?>()))
            } as ContentService

            try {
                setField("contentService", service)
                setField("mBrowseProcessor", BrowseProcessorManagerEntryPoint.from(RuntimeEnvironment.getApplication()).create { })
            } catch (e: Exception) {
                throw IllegalStateException(e)
            }
        }

        private fun setField(name: String, value: Any?) {
            val field = SuggestionsController::class.java.getDeclaredField(name)
            field.isAccessible = true
            field.set(this, value)
        }

        override fun getPlayer(): PlaybackView? = player

        override fun getVideo(): Video? = playingVideo
    }
}

/**
 * The resolver the controllers under test get, with this test application's services.
 */
private fun hiddenVideoResolver(): HiddenVideoResolver = HiddenVideoResolver(
    RuntimeEnvironment.getApplication(),
    StreamedManagerEntryPoint.from(RuntimeEnvironment.getApplication()),
    ShortsDateManagerEntryPoint.from(RuntimeEnvironment.getApplication()),
    MembershipManager(
        RuntimeEnvironment.getApplication(),
        { MembersDataEntryPoint.from(RuntimeEnvironment.getApplication()) }
    ),
    CollaborationManagerEntryPoint.from(RuntimeEnvironment.getApplication()),
    { MembersDataEntryPoint.from(RuntimeEnvironment.getApplication()) },
    { ChannelGroupFilterDataEntryPoint.from(RuntimeEnvironment.getApplication()) }
)

/**
 * By method name; the defaults (false, 0, null) for the others, and an object's own identity
 */
private fun <T> stub(type: Class<T>, values: Map<String, Any?>): T = type.cast(
    Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { proxy, method, args ->
        when (method.name) {
            "hashCode" -> return@newProxyInstance System.identityHashCode(proxy)
            "equals" -> return@newProxyInstance proxy === args?.get(0)
            "toString" -> return@newProxyInstance type.simpleName + values
        }

        if (values.containsKey(method.name)) {
            return@newProxyInstance values[method.name]
        }

        when (method.returnType) {
            Boolean::class.javaPrimitiveType -> false
            Int::class.javaPrimitiveType -> 0
            Long::class.javaPrimitiveType -> 0L
            Float::class.javaPrimitiveType -> 0f
            else -> null
        }
    }
)
