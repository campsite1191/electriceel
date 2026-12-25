package com.campsite1191.cove.playback.models.controllers

import android.os.Looper
import com.campsite1191.cove.config.prefs.PlayerTweaksData
import com.campsite1191.cove.coroutines.TestFlows
import com.campsite1191.cove.di.ChannelGroupFilterDataEntryPoint
import com.campsite1191.cove.di.CollaborationManagerEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.MembersDataEntryPoint
import com.campsite1191.cove.di.PlayerTweaksDataEntryPoint
import com.campsite1191.cove.di.ShortsDateManagerEntryPoint
import com.campsite1191.cove.di.StreamedManagerEntryPoint
import com.campsite1191.cove.di.VideoStateServiceEntryPoint
import com.campsite1191.cove.manager.HiddenVideoResolver
import com.campsite1191.cove.manager.MembershipManager
import com.campsite1191.cove.manager.VideoClientPicks
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.media.youtubeapi.videoinfo.VideoInfoService
import com.campsite1191.cove.model.SimpleMediaItem
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.listener.PlayerEventListener
import com.campsite1191.cove.playback.models.manager.PlayerConstants
import com.campsite1191.cove.playback.models.service.VideoStateService
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.view.PlaybackView
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Method
import java.lang.reflect.Proxy
import java.time.Duration
import javax.inject.Provider
import kotlinx.coroutines.flow.Flow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

/**
 * A live stream a client answered OK for with nothing to play it from (e.g. TV's for some music channels, SmartTube #6393)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class VideoLoaderControllerTest {
    @get:Rule
    val mFolder = TemporaryFolder()

    private var mSavedEngine = 0

    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(RuntimeEnvironment.getApplication())
        // Cronet can't load under Robolectric
        mSavedEngine = PlayerTweaksDataEntryPoint.from(RuntimeEnvironment.getApplication()).playerDataSource
        PlayerTweaksDataEntryPoint.from(RuntimeEnvironment.getApplication()).playerDataSource = PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP
    }

    @After
    fun tearDown() {
        PlayerTweaksDataEntryPoint.from(RuntimeEnvironment.getApplication()).playerDataSource = mSavedEngine
        YouTubeServiceManager.instance.clearPickedClient()
        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    /**
     * N888ND4C #9-#15: TV_SAMSUNG's streams answered 403, each video was moved to VISIONOS, which asked for a sign-in every time, and
     * TV_DOWNGRADED played. The one at the bot check is passed; all of them at it: the next one.
     */
    @Test
    fun theNextClientForAVideoIsPastTheOnesAtTheBotCheck() {
        val order = listOf("TV", "TV_SAMSUNG", "VISIONOS", "TV_DOWNGRADED")

        assertEquals("VISIONOS", VideoLoaderController.getNextClient(order, 1, VideoLoaderController.BotCheck { false }))
        assertEquals("TV_DOWNGRADED", VideoLoaderController.getNextClient(order, 1, VideoLoaderController.BotCheck { it == "VISIONOS" }))
        // Round the order
        assertEquals("TV", VideoLoaderController.getNextClient(order, 2, VideoLoaderController.BotCheck { it == "TV_DOWNGRADED" }))
        assertEquals("VISIONOS", VideoLoaderController.getNextClient(order, 1, VideoLoaderController.BotCheck { true }))
    }

    /**
     * Picked in the player (#46): the video's formats are fetched again, asked of it first. Not the other videos'.
     */
    @Test
    fun aClientPickedForTheVideoIsAskedFirstForItOnly() {
        val controller = PlayingController(video("bNAlycU0Xzg"))

        controller.pickClient("WEB")

        assertEquals(1, controller.mReloads)
        assertEquals("WEB", controller.pickedClient)
        assertEquals(AppClient.WEB, VideoInfoService.instance.getPickedClient("bNAlycU0Xzg"))
        assertNull(VideoInfoService.instance.getPickedClient("another"))
    }

    /**
     * Reloaded, it stays. Another video plays on the order of the settings.
     */
    @Test
    fun anotherVideoDropsThePickedClient() {
        val controller = PlayingController(video("bNAlycU0Xzg"))
        controller.pickClient("WEB")

        resetPickedClient(controller, video("bNAlycU0Xzg"))
        assertEquals(AppClient.WEB, VideoInfoService.instance.getPickedClient("bNAlycU0Xzg"))

        resetPickedClient(controller, video("another"))
        assertNull(getField(controller, "pickedClientVideoId"))
        assertNull(VideoInfoService.instance.getPickedClient("bNAlycU0Xzg"))
    }

    /**
     * The formats came from another client (the picked one can't play the video): said once. Not when that one can't either: the
     * player's title says why.
     */
    @Test
    fun formatsFromAnotherClientThanThePickedOneAreSaidOnce() {
        val controller = PickingController(video("bNAlycU0Xzg"))
        val playable = formatInfo(hashMapOf())
        controller.pickClient("WEB")

        setField(controller, "formatClientValue", "WEB")
        showPickedClientFallback(controller, playable)
        setField(controller, "formatClientValue", "WEB_SAFARI")
        showPickedClientFallback(controller, formatInfo(mapOf("isUnplayable" to true)))
        assertEquals(0, ShadowToast.shownToastCount())

        showPickedClientFallback(controller, playable)
        showPickedClientFallback(controller, playable)

        assertEquals(1, ShadowToast.shownToastCount())
        assertEquals("WEB can't play this video. Playing it with WEB_SAFARI", ShadowToast.getTextOfLatestToast())
    }

    /**
     * Moved to MWEB, it played there only to stop at the attestation wall: not asked first when it's opened again, and the pick waiting
     * to be confirmed isn't once it plays there. Another video's, or another client's, stays.
     */
    @Test
    fun aClientPickThatStoppedAtTheAttestationWallIsForgotten() {
        val controller = PickingController(video("Gp_c7blMwZE"))
        setField(controller, "formatVideoId", "Gp_c7blMwZE")
        setField(controller, "formatClientValue", "MWEB")
        setField(controller, "pendingPick", "MWEB")
        setField(controller, "pendingPickVideoId", "Gp_c7blMwZE")
        VideoClientPicks.remember(RuntimeEnvironment.getApplication(), "Gp_c7blMwZE", "MWEB")
        VideoClientPicks.remember(RuntimeEnvironment.getApplication(), "8aJEcMj1AOg", "MWEB")

        controller.forgetWallClientPick()
        controller.onPlay()

        assertNull(VideoClientPicks.get(RuntimeEnvironment.getApplication(), "Gp_c7blMwZE"))
        assertEquals("MWEB", VideoClientPicks.get(RuntimeEnvironment.getApplication(), "8aJEcMj1AOg"))

        // Moved on to WEB since: its own pick stays
        setField(controller, "formatClientValue", "WEB")
        VideoClientPicks.remember(RuntimeEnvironment.getApplication(), "Gp_c7blMwZE", "IOS")
        controller.forgetWallClientPick()

        assertEquals("IOS", VideoClientPicks.get(RuntimeEnvironment.getApplication(), "Gp_c7blMwZE"))
    }

    /**
     * The clients after it are tried, a few: then it's only reloaded, as before
     */
    @Test
    fun aLiveStreamWithNothingToPlaySwitchesTheClientAFewTimes() {
        val controller = TestController(video("WsDyRAPFBC8"))
        val live = formatInfo(true, "OK")

        assertTrue(isLiveClientToSwitch(controller, live))
        assertTrue(isLiveClientToSwitch(controller, live))
        assertTrue(isLiveClientToSwitch(controller, live))
        assertFalse(isLiveClientToSwitch(controller, live))

        // Another live stream: its own tries
        assertTrue(isLiveClientToSwitch(TestController(video("d8Oc90QevaI")), live))
    }

    /**
     * Opened again, or another live stream of the channel: straight to the client that came after the first
     */
    @Test
    fun aLiveStreamTheFirstClientHadNothingForStartsOnTheNextOne() {
        val values = hashMapOf<String, Any?>()
        values["isLive"] = true
        values["getPlayabilityStatus"] = "OK"
        values["getChannelId"] = "channel"
        val controller = TestController(video("WsDyRAPFBC8"))
        assertTrue(isLiveClientToSwitch(controller, formatInfo(values)))

        // Left for another video: the switch is undone, and only that
        val other = video("regular")
        resetLiveClientSwitch(controller, other)
        assertNull(getField(controller, "liveSwitchVideoId"))

        // The same stream, not known as live yet (e.g. a link)
        resetLiveClientSwitch(controller, video("WsDyRAPFBC8"))
        assertEquals("WsDyRAPFBC8", getField(controller, "liveSwitchVideoId"))
        assertEquals(1, getField(controller, "liveClientSwitches"))

        resetLiveClientSwitch(controller, other)

        // The channel's: only when live, a regular video of it plays on the first client
        val channelVideo = video("channelVideo")
        channelVideo.channelId = "channel"
        resetLiveClientSwitch(controller, channelVideo)
        assertNull(getField(controller, "liveSwitchVideoId"))

        val channelLive = video("channelLive")
        channelLive.channelId = "channel"
        channelLive.isLive = true
        resetLiveClientSwitch(controller, channelLive)
        assertEquals("channelLive", getField(controller, "liveSwitchVideoId"))
    }

    /**
     * None of them had it: nothing's known to work for the next time
     */
    @Test
    fun aLiveStreamNoClientHadIsNotRemembered() {
        val controller = TestController(video("WsDyRAPFBC8"))
        val live = formatInfo(true, "OK")

        for (i in 0 until 4) {
            isLiveClientToSwitch(controller, live)
        }

        assertTrue((getField(controller, "liveSwitches") as Map<*, *>).isEmpty())
    }

    /**
     * Not live (e.g. a premiere yet to start), or not playable as the client says: no other client has it either
     */
    @Test
    fun onlyALiveStreamThatPlaysSwitchesTheClient() {
        val controller = TestController(video("upcoming"))

        assertFalse(isLiveClientToSwitch(controller, formatInfo(false, "OK")))
        assertFalse(isLiveClientToSwitch(controller, formatInfo(true, "LIVE_STREAM_OFFLINE")))
    }

    /**
     * Played again after its streams expired (e.g. a night's pause, K3F6GAY6 #15): fetched again first, once for those formats
     */
    @Test
    fun playedAgainWithItsStreamsExpiringItsFetchedAgain() {
        val controller = PlayingController(video("bNAlycU0Xzg"))
        setFormats(controller, "bNAlycU0Xzg", System.currentTimeMillis() + MediaItemFormatInfo.STREAMS_EXPIRE_MARGIN_MS - 1_000)

        controller.onPlay()
        controller.onPlay()

        assertEquals(1, controller.mReloads)
    }

    @Test
    fun playedAgainWithTimeLeftItPlaysOn() {
        val controller = PlayingController(video("bNAlycU0Xzg"))
        setFormats(controller, "bNAlycU0Xzg", System.currentTimeMillis() + 2 * VideoLoaderController.RESUME_REFRESH_BEFORE_EXPIRY_MS)
        controller.onPlay()

        // Unknown, or of another video
        setFormats(controller, "bNAlycU0Xzg", 0)
        controller.onPlay()
        setFormats(controller, "another", System.currentTimeMillis() - 1_000)
        controller.onPlay()

        // A live stream's manifest is fetched again by the player
        val live = PlayingController(video("WsDyRAPFBC8"))
        live.videoProp.isLive = true
        setFormats(live, "WsDyRAPFBC8", System.currentTimeMillis() - 1_000)
        live.onPlay()

        assertEquals(0, controller.mReloads)
        assertEquals(0, live.mReloads)
    }

    /**
     * Resumed 7.6 min before its streams expired, a video played 8 min and the server stopped it for a reload (FARAJV5R #100): a SABR
     * video's are fetched again while it plays on, once for those formats
     */
    @Test
    fun resumedNearItsStreamsExpiryASabrVideoPlaysOnWithThemFetchedAgain() {
        val expireTimeMs = System.currentTimeMillis() + 6 * 60 * 60_000L
        val controller = StreamsController(video("Y_K5gB18npY"), true, true)
        setSabrFormats(controller, "Y_K5gB18npY", System.currentTimeMillis() + 8 * 60_000)
        controller.mFetched = streams("TV", expireTimeMs)

        controller.onPlay()
        controller.onPlay()

        assertEquals(1, controller.mFetches)
        assertEquals(1, controller.mRefreshed.size)
        assertSame(controller.mFetched, controller.mRefreshed[0])
        assertEquals(0, controller.mReloads)
        assertEquals(expireTimeMs, getField(controller, "streamsExpireTimeMsValue"))
    }

    /**
     * Of another client, not taken by the player (e.g. other formats), or not fetched: reloaded, as before
     */
    @Test
    fun resumedWithStreamsThatCantBePlayedOnWithItsReloaded() {
        val otherClient = StreamsController(video("Y_K5gB18npY"), true, true)
        setSabrFormats(otherClient, "Y_K5gB18npY", System.currentTimeMillis() + 8 * 60_000)
        otherClient.mFetched = streams("WEB", System.currentTimeMillis() + 6 * 60 * 60_000L)
        otherClient.onPlay()

        val notTaken = StreamsController(video("Y_K5gB18npY"), true, false)
        setSabrFormats(notTaken, "Y_K5gB18npY", System.currentTimeMillis() + 8 * 60_000)
        notTaken.mFetched = streams("TV", System.currentTimeMillis() + 6 * 60 * 60_000L)
        notTaken.onPlay()

        val notFetched = StreamsController(video("Y_K5gB18npY"), true, true)
        setSabrFormats(notFetched, "Y_K5gB18npY", System.currentTimeMillis() + 8 * 60_000)
        notFetched.onPlay()

        assertEquals(1, otherClient.mReloads)
        assertTrue(otherClient.mRefreshed.isEmpty())
        assertEquals(1, notTaken.mReloads)
        assertEquals(1, notFetched.mFetches)
        assertEquals(1, notFetched.mReloads)
    }

    /**
     * Less than a minute left, the streams fetched again might come after the ones in use expired: reloaded at once
     */
    @Test
    fun resumedWithinAMinuteOfItsStreamsExpiryASabrVideoIsReloaded() {
        val controller = StreamsController(video("Y_K5gB18npY"), true, true)
        setSabrFormats(controller, "Y_K5gB18npY", System.currentTimeMillis() + 30_000)
        controller.mFetched = streams("TV", System.currentTimeMillis() + 6 * 60 * 60_000L)

        controller.onPlay()

        assertEquals(0, controller.mFetches)
        assertEquals(1, controller.mReloads)
    }

    /**
     * Played through the time its streams expire (6 h after they were fetched, SmartTube #6478): fetched again 5 min before and played
     * on with. Then again before those expire.
     */
    @Test
    fun aPlayingSabrVideosStreamsAreFetchedAgainBeforeTheyExpire() {
        val expireTimeMs = System.currentTimeMillis() + VideoLoaderController.STREAMS_REFRESH_BEFORE_EXPIRY_MS + 10_000
        val controller = StreamsController(video("Y_K5gB18npY"), true, true)
        setSabrFormats(controller, "Y_K5gB18npY", expireTimeMs)
        controller.mFetched = streams("TV", expireTimeMs + 6 * 60 * 60_000L)

        scheduleStreamsRefresh(controller)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(9))
        assertEquals(0, controller.mFetches)

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        assertEquals(1, controller.mFetches)
        assertEquals(1, controller.mRefreshed.size)
        assertEquals(0, controller.mReloads)
        assertEquals(expireTimeMs + 6 * 60 * 60_000L, getField(controller, "streamsExpireTimeMsValue"))

        // The next time is the new streams'
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(11))
        assertEquals(1, controller.mFetches)
    }

    /**
     * A stopped video is left a second before its end. At its length, whole seconds past its media (9lKpEOEbr0U: 1972 s of
     * 1971.719 s), the player never got ready over DASH, and the stall check reloaded it from 0:00
     */
    @Test
    fun aStoppedVideoIsLeftASecondBeforeItsEnd() {
        assertEquals(1_971_000L, stopPlayback(video("9lKpEOEbr0U"), 1_972_000))
    }

    @Test
    fun aStoppedLiveStreamIsLeftAtItsEnd() {
        val live = video("WsDyRAPFBC8")
        live.isLive = true

        assertEquals(7_200_000L, stopPlayback(live, 7_200_000))
    }

    /**
     * Not known yet (unset), or too short to go back from: where it was left before
     */
    @Test
    fun aStoppedVideoWithoutALengthToGoBackFromIsLeftAtItsEnd() {
        assertEquals(-1L, stopPlayback(video("unknown"), -1))
        assertEquals(800L, stopPlayback(video("short"), 800))
    }

    /**
     * A live stream that ended (see ErrorFixerController#checkLiveEnd) was left prepared at its end, its loader asking for the segments
     * past it, whose 404s and SABR backoffs were recorded as failures after the end (RFH1606Q #10-#12, #81, #110): its player is
     * stopped, once the other controllers have had the end (e.g. its position saved). Not when it plays again meanwhile.
     */
    @Test
    fun aLiveStreamThatEndedIsStoppedAfterItsEnd() {
        val controller = LiveEndController(endedLive("WsDyRAPFBC8"))

        stopPlayback(controller)

        assertFalse(controller.mPlayWhenReady)
        assertEquals(0, controller.mResets)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, controller.mResets)
        // Not sent to its end: nothing's left to load there
        assertTrue(controller.mSeeks.isEmpty())

        val playedAgain = LiveEndController(endedLive("WsDyRAPFBC8"))
        stopPlayback(playedAgain)
        playedAgain.mPlayWhenReady = true
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(0, playedAgain.mResets)
    }

    /**
     * Stopped, its player has no media to play: a play loads it again, once, as what the server has of it now. Only that stream's, and
     * only while its player has nothing to play.
     */
    @Test
    fun aPlayLoadsTheStoppedLiveStreamAgain() {
        val live = endedLive("WsDyRAPFBC8")
        val controller = LiveEndController(live)
        stopPlayback(controller)
        shadowOf(Looper.getMainLooper()).idle()

        // Another video's play, or one with media: the player's own
        controller.mVideo = video("another")
        controller.onPlayClicked()
        controller.mVideo = live
        controller.mContainsMedia = true
        controller.onPlayClicked()
        assertEquals(0, controller.mReloads)

        controller.mContainsMedia = false
        controller.onPlayClicked()
        controller.onPlayClicked()
        assertEquals(1, controller.mReloads)

        // Not stopped (e.g. an error ended it, see ErrorFixerController): the player's own
        val notStopped = LiveEndController(endedLive("WsDyRAPFBC8"))
        notStopped.mContainsMedia = false
        notStopped.onPlayClicked()
        assertEquals(0, notStopped.mReloads)
    }

    /**
     * A reload marks the video it opens again: it stays where it was (see VideoStateController)
     */
    @Test
    fun aReloadMarksTheVideoItOpensAgain() {
        val videoItem = video("9lKpEOEbr0U")
        val opened = arrayOfNulls<Video>(1)
        val player = stub(PlaybackView::class.java, mapOf("isEngineInitialized" to true))
        val controller = object : TestController(videoItem) {
            override val playerProp: PlaybackView get() = player

            override val mainController: PlayerEventListener get() = Proxy.newProxyInstance(
                PlayerEventListener::class.java.classLoader,
                arrayOf<Class<*>>(PlayerEventListener::class.java),
                InvocationHandler { _, method, args ->
                    if ("onNewVideo" == method.name) {
                        opened[0] = args!![0] as Video
                    }

                    defaultReturn(method)
                }
            ) as PlayerEventListener
        }

        controller.reloadVideo(0)
        shadowOf(Looper.getMainLooper()).idle()

        assertTrue(opened[0] == videoItem && videoItem.fromReload)
    }

    /**
     * E3RZYG50: "Premieres in 88 minutes" was reloaded every 30 s. Reloaded after half the time left, 10 min at most: the reload after
     * it starts comes 30 s after at most.
     */
    @Test
    fun aPremiereIsReloadedAfterHalfTheTimeLeft() {
        val nowMs = 1_793_975_507_000L // 2026-11-06T14:31:47Z
        val inAnHour = premiere("2026-11-06T15:31:47+00:00")
        val in6Minutes = premiere("2026-11-06T14:37:47+00:00")
        val inAMinute = premiere("2026-11-06T14:32:47+00:00")

        assertEquals(10 * 60_000, VideoLoaderController.getEmptyFormatsReloadMs(inAnHour, nowMs))
        assertEquals(3 * 60_000, VideoLoaderController.getEmptyFormatsReloadMs(in6Minutes, nowMs))
        assertEquals(30_000, VideoLoaderController.getEmptyFormatsReloadMs(inAMinute, nowMs))
    }

    /**
     * Past its time (it's late), or with none, it's reloaded every 30 s, as one with no formats is
     */
    @Test
    fun aPremiereWithoutTimeLeftIsReloadedEvery30Seconds() {
        val nowMs = 1_793_975_507_000L // 2026-11-06T14:31:47Z

        assertEquals(30_000, VideoLoaderController.getEmptyFormatsReloadMs(premiere("2026-11-06T14:00:00+00:00"), nowMs))
        assertEquals(30_000, VideoLoaderController.getEmptyFormatsReloadMs(premiere(null), nowMs))
        assertEquals(30_000, VideoLoaderController.getEmptyFormatsReloadMs(premiere("not a time"), nowMs))
    }

    /**
     * The start time of a video that isn't waiting to start doesn't make it wait longer
     */
    @Test
    fun aVideoWithNoFormatsIsReloadedEvery30Seconds() {
        val values = hashMapOf<String, Any?>()
        values["getPlayabilityStatus"] = "OK"
        values["getStartTimestamp"] = "2026-11-06T15:31:47+00:00"

        assertEquals(30_000, VideoLoaderController.getEmptyFormatsReloadMs(formatInfo(values), 1_793_975_507_000L))
        assertFalse(VideoLoaderController.isUpcoming(formatInfo(values)))
        assertTrue(VideoLoaderController.isUpcoming(premiere(null)))
    }

    /**
     * Repeat one after an error ended the video (see ErrorFixerController#runEngineErrorAction): the player is idle, where a seek
     * doesn't play. Reloaded from its start.
     */
    @Test
    fun repeatOneOfAVideoAnErrorEndedReloadsItFromItsStart() {
        val controller = RepeatController(video("9TJXo63g6JA"), false)

        applyPlaybackMode(controller, PlayerConstants.PLAYBACK_MODE_ONE)

        assertEquals(1, controller.mReloads)
        assertTrue(controller.mSeeks.isEmpty())
        assertEquals(0L, VideoStateServiceEntryPoint.from(RuntimeEnvironment.getApplication()).getByVideoId("9TJXo63g6JA")!!.positionMs)
    }

    /**
     * Ended as usual: back to its start in the same player
     */
    @Test
    fun repeatOneOfAVideoThatEndedSeeksToItsStart() {
        val controller = RepeatController(video("b1Cchyj6bZw"), true)

        applyPlaybackMode(controller, PlayerConstants.PLAYBACK_MODE_ONE)

        assertEquals(0, controller.mReloads)
        assertEquals(listOf(0L), controller.mSeeks)
    }

    /**
     * Down on the last of its Shorts group's cards: it waits for the group's next page, never opens YouTube's next video (SmartTube
     * #6490), and opens the next Short once the page has it
     */
    @Test
    fun theLastShortOfItsGroupOpensTheNextOnceTheGroupsNextPageHasIt() {
        val current = video("lastShort")
        current.nextMediaItem = SimpleMediaItem.from(video("regular"))
        val controller = NextController(current, true)

        controller.loadNext()

        assertTrue(controller.mOpened.isEmpty())
        assertEquals(1, controller.mSuggestions.mNextShortCallbacks.size)

        controller.mSuggestions.mNext = video("nextShort")
        controller.mSuggestions.mNextShortCallbacks[0].run()

        assertEquals(1, controller.mOpened.size)
        assertEquals("nextShort", controller.mOpened[0].videoId)
    }

    /**
     * Another video without a next one yet waits for YouTube's, as before: no Shorts page is loaded
     */
    @Test
    fun anotherVideoWithoutANextLoadsNoShortsPage() {
        val controller = NextController(video("regular"), false)

        controller.loadNext()

        assertTrue(controller.mSuggestions.mNextShortCallbacks.isEmpty())
        assertTrue(controller.mOpened.isEmpty())
    }

    /**
     * YFYMBQ6A (electriceel#157): the one load of the video's metadata, which says what plays next, failed behind a proxy, and the end
     * of the video waited for it for good, "Please wait while data is loading…" over the last frame. It's asked again, said why, and
     * the next video opens once it's known.
     */
    @Test
    fun theEndOfAVideoWhoseMetadataFailedAsksAgainAndOpensTheNextOnceKnown() {
        val controller = NextController(video("current"), false)
        controller.mSuggestions.errorValue = "HTTP 429 (www.youtube.com)"
        controller.mSuggestions.mIsPending = true

        applyPlaybackMode(controller, PlayerConstants.PLAYBACK_MODE_ALL)

        assertEquals(listOf(SuggestionsController.METADATA_END), controller.mSuggestions.mRequests)
        assertEquals("Can't load the next video: HTTP 429 (www.youtube.com). Trying again…", ShadowToast.getTextOfLatestToast())

        // Still loading: it waits
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3))
        assertTrue(controller.mOpened.isEmpty())

        controller.mSuggestions.mIsPending = false
        controller.mSuggestions.mNext = video("next")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))

        assertEquals(1, controller.mOpened.size)
        assertEquals("next", controller.mOpened[0].videoId)
    }

    /**
     * Asked again, it still failed: the user is told why, and it no longer waits. Next asks again, and its wait opens the next video
     * too.
     */
    @Test
    fun theWaitForTheNextVideoGivesUpWithWhyAndNextAsksAgain() {
        val controller = NextController(video("current"), false)

        applyPlaybackMode(controller, PlayerConstants.PLAYBACK_MODE_ALL)

        assertEquals("Please wait while data is loading…", ShadowToast.getTextOfLatestToast())

        controller.mSuggestions.errorValue = "refused (www.youtube.com)"
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))

        assertEquals(
            "Can't load the next video: refused (www.youtube.com). Press Next to try again",
            ShadowToast.getTextOfLatestToast()
        )
        val toasts = ShadowToast.shownToastCount()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(30))
        assertEquals("no more waiting", toasts, ShadowToast.shownToastCount())

        controller.mSuggestions.mIsPending = true
        controller.loadNext()

        assertEquals(listOf(SuggestionsController.METADATA_END, SuggestionsController.METADATA_NEXT), controller.mSuggestions.mRequests)
        controller.mSuggestions.mIsPending = false
        controller.mSuggestions.mNext = video("next")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))

        assertEquals("next", controller.mOpened[0].videoId)
    }

    private open class TestController(private val mVideo: Video) : VideoLoaderController() {
        override val videoProp: Video get() = mVideo
    }

    /**
     * At the end of a 3:21.8 video: its seeks and reloads are counted, not done
     *
     * @param containsMedia false for a player an error left idle
     */
    private class RepeatController(video: Video, containsMedia: Boolean) : TestController(video) {
        val mSeeks = ArrayList<Long>()
        private val mPlayer: PlaybackView
        var mReloads = 0

        init {
            updateAltContext(RuntimeEnvironment.getApplication())
            val values = hashMapOf<String, Any?>(
                "containsMedia" to containsMedia,
                "getDurationMsValue" to 201_800L,
                "getPositionMsValue" to 201_300L,
                "getSpeedValue" to 1.0f
            )
            val stub = stub(PlaybackView::class.java, values)
            mPlayer = Proxy.newProxyInstance(
                PlaybackView::class.java.classLoader,
                arrayOf<Class<*>>(PlaybackView::class.java),
                InvocationHandler { _, method, args ->
                    if ("updatePositionMs" == method.name) {
                        mSeeks.add(args!![0] as Long)
                    }

                    invoke(method, stub, args)
                }
            ) as PlaybackView
        }

        override val playerProp: PlaybackView get() = mPlayer

        override fun reloadVideo(delayMs: Int) {
            mReloads++
        }
    }

    /**
     * With a player: its engine restarts are counted, not done
     */
    private class RestartController(video: Video) : TestController(video) {
        private val mPlayer: PlaybackView
        var mRestarts = 0

        init {
            val stub = stub(PlaybackView::class.java, hashMapOf())
            mPlayer = Proxy.newProxyInstance(
                PlaybackView::class.java.classLoader,
                arrayOf<Class<*>>(PlaybackView::class.java),
                InvocationHandler { _, method, args ->
                    if ("restartEngine" == method.name) {
                        mRestarts++
                    }

                    invoke(method, stub, args)
                }
            ) as PlaybackView
        }

        override val playerProp: PlaybackView get() = mPlayer
    }

    /**
     * A 2 h live stream at its end, playing: what its player is told is recorded, and its reloads are counted, not done
     */
    private class LiveEndController(video: Video) : VideoLoaderController() {
        val mSeeks = ArrayList<Long>()
        private val mPlayer: PlaybackView
        var mVideo: Video? = video
        var mPlayWhenReady = true
        var mContainsMedia = true
        var mResets = 0
        var mReloads = 0

        init {
            val stub = stub(PlaybackView::class.java, mapOf("getDurationMsValue" to 7_200_000L))
            mPlayer = Proxy.newProxyInstance(
                PlaybackView::class.java.classLoader,
                arrayOf<Class<*>>(PlaybackView::class.java),
                InvocationHandler { _, method, args ->
                    when (method.name) {
                        "updatePlayWhenReady" -> {
                            mPlayWhenReady = args!![0] as Boolean
                            null
                        }

                        "getPlayWhenReady" -> mPlayWhenReady

                        "containsMedia" -> mContainsMedia

                        "resetPlayerState" -> {
                            mResets++
                            mContainsMedia = false
                            null
                        }

                        "updatePositionMs" -> {
                            mSeeks.add(args!![0] as Long)
                            null
                        }

                        else -> invoke(method, stub, args)
                    }
                }
            ) as PlaybackView
        }

        override val videoProp: Video? get() = mVideo

        override val playerProp: PlaybackView get() = mPlayer

        override fun reloadVideo(delayMs: Int) {
            mReloads++
        }
    }

    /**
     * With a player: its reloads are counted, not done
     */
    private open class PlayingController(video: Video) : TestController(video) {
        private val mPlayer = stub(PlaybackView::class.java, hashMapOf())
        var mReloads = 0

        override val playerProp: PlaybackView get() = mPlayer

        override fun reloadVideo(delayMs: Int) {
            mReloads++
        }
    }

    /**
     * Playing (or paused) a SABR video: the streams it fetches again are the ones given (none: the fetch fails), and the player plays on
     * with them or not
     */
    private class StreamsController(video: Video, isPlaying: Boolean, isTaken: Boolean) : PlayingController(video) {
        val mRefreshed = ArrayList<MediaItemFormatInfo>()
        private val mSabrPlayer: PlaybackView
        var mFetched: MediaItemFormatInfo? = null
        var mFetches = 0

        init {
            val stub = stub(PlaybackView::class.java, mapOf("isPlaying" to isPlaying))
            mSabrPlayer = Proxy.newProxyInstance(
                PlaybackView::class.java.classLoader,
                arrayOf<Class<*>>(PlaybackView::class.java),
                InvocationHandler { _, method, args ->
                    if ("refreshSabr" == method.name) {
                        mRefreshed.add(args!![0] as MediaItemFormatInfo)
                        isTaken
                    } else {
                        invoke(method, stub, args)
                    }
                }
            ) as PlaybackView
        }

        override val playerProp: PlaybackView get() = mSabrPlayer

        override fun fetchStreams(videoId: String?): Flow<MediaItemFormatInfo> {
            mFetches++
            return if (mFetched != null) TestFlows.just(mFetched!!) else TestFlows.error(IllegalStateException("offline"))
        }
    }

    /**
     * Asked for the next video: the suggestions give the one set (none: null), and its Shorts group's next page waits (see
     * SuggestionsController.loadNextShort); the videos it opens are recorded, not opened
     */
    private class NextController(video: Video, isShortsGroupPlaying: Boolean) : PlayingController(video) {
        val mOpened = ArrayList<Video>()
        val mSuggestions: NextSuggestions
        private val mMain: PlayerEventListener = Proxy.newProxyInstance(
            PlayerEventListener::class.java.classLoader,
            arrayOf<Class<*>>(PlayerEventListener::class.java),
            InvocationHandler { _, method, args ->
                if ("onNewVideo" == method.name) {
                    mOpened.add(args!![0] as Video)
                }

                null
            }
        ) as PlayerEventListener

        init {
            updateAltContext(RuntimeEnvironment.getApplication())
            mSuggestions = NextSuggestions(isShortsGroupPlaying)
            setField(this, "suggestionsController", mSuggestions)
        }

        override val mainController: PlayerEventListener get() = mMain
    }

    private class NextSuggestions(isShortsGroupPlaying: Boolean) :
        SuggestionsController(
            HiddenVideoResolver(
                RuntimeEnvironment.getApplication(),
                StreamedManagerEntryPoint.from(RuntimeEnvironment.getApplication()),
                ShortsDateManagerEntryPoint.from(RuntimeEnvironment.getApplication()),
                MembershipManager(
                    RuntimeEnvironment.getApplication(),
                    dagger.Lazy { MembersDataEntryPoint.from(RuntimeEnvironment.getApplication()) }
                ),
                CollaborationManagerEntryPoint.from(RuntimeEnvironment.getApplication()),
                dagger.Lazy { MembersDataEntryPoint.from(RuntimeEnvironment.getApplication()) },
                Provider { ChannelGroupFilterDataEntryPoint.from(RuntimeEnvironment.getApplication()) }
            )
        ) {
        val mNextShortCallbacks = ArrayList<Runnable>()
        private val mIsShortsGroupPlaying = isShortsGroupPlaying
        var mNext: Video? = null

        /**
         * What asked for the metadata again (see requestMetadata), in order
         */
        val mRequests = ArrayList<String>()
        var mIsPending = false
        var errorValue: String? = null

        override fun requestMetadata(video: Video?, trigger: String) {
            mRequests.add(trigger)
        }

        override fun isMetadataPending(): Boolean = mIsPending

        override val metadataError: String? get() = errorValue

        override val nextValue: Video? get() = mNext

        override fun isShortsGroupPlaying(): Boolean = mIsShortsGroupPlaying

        override fun loadNextShort(onNextShort: Runnable) {
            mNextShortCallbacks.add(onNextShort)
        }
    }

    /**
     * With the app's context, for what it says (see MessageHelpers)
     */
    private class PickingController(video: Video) : PlayingController(video) {
        init {
            updateAltContext(RuntimeEnvironment.getApplication())
        }
    }

    companion object {
        private fun applyPlaybackMode(controller: TestController, playbackMode: Int) {
            val method = VideoLoaderController::class.java.getDeclaredMethod(
                "applyPlaybackModeInt",
                Video::class.java,
                Int::class.javaPrimitiveType!!
            )
            method.isAccessible = true
            method.invoke(controller, controller.videoProp, playbackMode)
        }

        private fun premiere(startTimestamp: String?): MediaItemFormatInfo {
            val values = hashMapOf<String, Any?>()
            values["getPlayabilityStatus"] = "LIVE_STREAM_OFFLINE"
            values["getPlayabilityReason"] = "Premieres in 88 minutes"
            values["getStartTimestamp"] = startTimestamp

            return formatInfo(values)
        }

        /**
         * @return where the player was sent
         */
        private fun stopPlayback(video: Video, durationMs: Long): Long {
            val positionMs = longArrayOf(Long.MIN_VALUE)
            val player = Proxy.newProxyInstance(
                PlaybackView::class.java.classLoader,
                arrayOf<Class<*>>(PlaybackView::class.java),
                InvocationHandler { _, method, args ->
                    if ("getDurationMsValue" == method.name) {
                        durationMs
                    } else {
                        if ("updatePositionMs" == method.name) {
                            positionMs[0] = args!![0] as Long
                        }

                        defaultReturn(method)
                    }
                }
            ) as PlaybackView
            val controller = object : TestController(video) {
                override val playerProp: PlaybackView get() = player
            }

            stopPlayback(controller)

            return positionMs[0]
        }

        private fun stopPlayback(controller: VideoLoaderController) {
            val method = VideoLoaderController::class.java.getDeclaredMethod("stopPlayback")
            method.isAccessible = true
            method.invoke(controller)
        }

        /**
         * A live stream whose end came (see Video#isLiveEnd)
         */
        private fun endedLive(videoId: String): Video {
            val video = video(videoId)
            video.isLive = true
            video.isLiveEnd = true
            return video
        }

        /**
         * Streams given for 6 h, as YouTube's are
         */
        private fun setFormats(controller: VideoLoaderController, videoId: String, streamsExpireTimeMs: Long) {
            setField(controller, "formatVideoId", videoId)
            setField(controller, "streamsExpireTimeMsValue", streamsExpireTimeMs)
            setField(controller, "streamsLifetimeMs", 6 * 60 * 60_000L)
        }

        private fun setSabrFormats(controller: VideoLoaderController, videoId: String, streamsExpireTimeMs: Long) {
            setFormats(controller, videoId, streamsExpireTimeMs)
            setField(controller, "formatProtocolValue", VideoLoaderController.PROTOCOL_SABR)
            setField(controller, "formatClientValue", "TV")
        }

        private fun scheduleStreamsRefresh(controller: VideoLoaderController) {
            val method = VideoLoaderController::class.java.getDeclaredMethod("scheduleStreamsRefresh")
            method.isAccessible = true
            method.invoke(controller)
        }

        /**
         * Fetched again, of the client: expiring at the time given
         */
        private fun streams(client: String, streamsExpireTimeMs: Long): MediaItemFormatInfo {
            val values = hashMapOf<String, Any?>()
            values["getClientInfo"] = stub(MediaItemFormatInfo.ClientInfo::class.java, mapOf("getClientName" to client))
            values["getStreamsExpireTimeMs"] = streamsExpireTimeMs

            return formatInfo(values)
        }

        private fun setField(controller: VideoLoaderController, name: String, value: Any?) {
            val field = VideoLoaderController::class.java.getDeclaredField(name)
            field.isAccessible = true
            field.set(controller, value)
        }

        private fun isLiveClientToSwitch(controller: VideoLoaderController, formatInfo: MediaItemFormatInfo): Boolean {
            val method = VideoLoaderController::class.java.getDeclaredMethod("isLiveClientToSwitch", MediaItemFormatInfo::class.java)
            method.isAccessible = true

            return method.invoke(controller, formatInfo) as Boolean
        }

        private fun resetPickedClient(controller: VideoLoaderController, video: Video) {
            val method = VideoLoaderController::class.java.getDeclaredMethod("resetPickedClient", Video::class.java)
            method.isAccessible = true
            method.invoke(controller, video)
        }

        private fun showPickedClientFallback(controller: VideoLoaderController, formatInfo: MediaItemFormatInfo) {
            val method = VideoLoaderController::class.java.getDeclaredMethod("showPickedClientFallback", MediaItemFormatInfo::class.java)
            method.isAccessible = true
            method.invoke(controller, formatInfo)
        }

        private fun resetLiveClientSwitch(controller: VideoLoaderController, video: Video) {
            val method = VideoLoaderController::class.java.getDeclaredMethod("resetLiveClientSwitch", Video::class.java)
            method.isAccessible = true
            method.invoke(controller, video)
        }

        private fun getField(controller: VideoLoaderController, name: String): Any? {
            val field = VideoLoaderController::class.java.getDeclaredField(name)
            field.isAccessible = true

            return field.get(controller)
        }

        private fun formatInfo(isLive: Boolean, status: String): MediaItemFormatInfo {
            val values = hashMapOf<String, Any?>()
            values["isLive"] = isLive
            values["getPlayabilityStatus"] = status

            return formatInfo(values)
        }

        /**
         * By method name; the defaults (false, 0, null) for the others
         */
        private fun formatInfo(values: Map<String, Any?>): MediaItemFormatInfo = stub(MediaItemFormatInfo::class.java, values)

        /**
         * By method name; the defaults (false, 0, null) for the others
         */
        private fun <T> stub(type: Class<T>, values: Map<String, Any?>): T = type.cast(
            Proxy.newProxyInstance(
                type.classLoader,
                arrayOf<Class<*>>(type),
                InvocationHandler { _, method, _ ->
                    if (values.containsKey(method.name)) {
                        values[method.name]
                    } else {
                        when (method.returnType) {
                            Boolean::class.javaPrimitiveType -> false
                            Int::class.javaPrimitiveType -> 0
                            Long::class.javaPrimitiveType -> 0L
                            Float::class.javaPrimitiveType -> 0f
                            else -> null
                        }
                    }
                }
            )
        )

        private fun invoke(method: Method, target: Any, args: Array<Any?>?): Any? = if (args == null) method.invoke(target) else method.invoke(target, *args)

        private fun defaultReturn(method: Method): Any? = if (method.returnType == Boolean::class.javaPrimitiveType) false else null

        private fun video(videoId: String): Video {
            val video = Video()
            video.videoId = videoId
            return video
        }
    }
}
