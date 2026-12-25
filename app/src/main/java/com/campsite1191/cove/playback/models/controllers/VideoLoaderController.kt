package com.campsite1191.cove.playback.models.controllers

import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.di.VideoActionEntryPoint
import com.campsite1191.cove.di.VideoCategoryEntryPoint
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.manager.VideoClientPicks
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.media.mediaserviceinterfaces.data.PlaylistInfo
import com.campsite1191.cove.media.sabr.ValidatedNetwork
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.media.youtubeapi.videoinfo.ClientAttempts
import com.campsite1191.cove.model.Playlist
import com.campsite1191.cove.model.SimpleMediaItem
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.playback.exoplayer.selector.TrackSelectorUtil
import com.campsite1191.cove.playback.models.BasePlayerController
import com.campsite1191.cove.playback.models.manager.PlayerConstants
import com.campsite1191.cove.playback.models.service.VideoStateService.State
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.cacheIn
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe
import com.campsite1191.cove.util.helpers.DateHelper
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.helpers.MessageHelpers
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.yield

open class VideoLoaderController : BasePlayerController() {
    private val playlistValue: Playlist
    private var pendingVideo: Video? = null
    private var suggestionsController: SuggestionsController? = null
    private var errorFixerController: ErrorFixerController? = null
    private var censoredWordsController: CensoredWordsController? = null
    private var secondSubtitlesController: SecondSubtitlesController? = null
    private var endScreenController: EndScreenController? = null
    private var subtitlesLookupController: SubtitlesLookupController? = null
    private var playerUIController: PlayerUIController? = null
    private var videoStateController: VideoStateController? = null
    private var sponsorBlockController: SponsorBlockController? = null
    private var formatInfoAction: Job? = null

    /**
     * The streams of the SABR video playing, fetched again to play on with (see refreshStreams)
     */
    private var refreshStreamsAction: Job? = null

    /**
     * Fetched while the engine starts (see prefetchFormatInfo), for the video in mPrefetchVideoId
     */
    private var prefetchedFormatInfo: Flow<MediaItemFormatInfo>? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var prefetchVideoId: String? = null

    /**
     * When the prefetch asked for its formats, and when the load asked for the ones it plays (the prefetch's when it took them), on the
     * wall clock: formats made before were cached (see FormatAttempts#onFormatsMade)
     */
    private var prefetchAskedMs = 0L
    private var formatsAskedMs = 0L

    /**
     * The fetch of the formats of the video the end opens, ahead of it (see prefetchNext): one at a time, never disposed (that would
     * cancel its request, and its client would be thought to fail). Its video, once per load of the video playing.
     */
    private var nextPrefetchAction: Job? = null
    private var nextPrefetchVideoId: String? = null
    private var musicAutoplayAction: Job? = null

    /**
     * Shuffle (see applyShuffle), of the video in mShuffleVideo, from its metadata (see initShuffle): YouTube's next video, put back when
     * another mode is picked while it plays, and the videos of its playlist when the metadata has them all (see findWholePlaylist). Null
     * till its metadata is there.
     */
    private var shuffleVideo: Video? = null
    private var sequentialNext: MediaItem? = null

    @Nullable
    private var wholePlaylistValue: List<MediaItem>? = null

    /**
     * The random video of a playlist the metadata has part of only, fetched by its index (see shuffleNext). Not the shared action of
     * MediaServiceManager: switching to Shuffle would cancel another load.
     */
    private var shuffleAction: Job? = null

    /**
     * Where the formats in use are from and how they're played (see PlayerFailure#source), of the video in mFormatVideoId
     */
    private var formatVideoId: String? = null
    private var formatClientValue: String? = null
    private var formatProtocolValue: String? = null

    /**
     * When the streams of the formats in use expire (see MediaItemFormatInfo#getStreamsExpireTimeMs), of the video in mFormatVideoId:
     * 0 when unknown, or once they're being fetched again for it
     */
    private var streamsExpireTimeMsValue = 0L

    /**
     * How long the server gave them, from when they were made: 0 when unknown (see onPlay)
     */
    private var streamsLifetimeMs = 0L

    /**
     * The live stream the clients are switched for, and how many times (see MAX_LIVE_CLIENT_SWITCHES)
     */
    private var liveSwitchVideoId: String? = null
    private var liveClientSwitches = 0

    /**
     * By video and channel: the switches a live stream took in this run (see applyKnownLiveSwitches)
     */
    private val liveSwitches = HashMap<String, Int>()

    /**
     * The client picked in the player for the video in mPickedClientVideoId, its formats asked of it first (see pickClient)
     */
    private var pickedClientValue: String? = null
    private var pickedClientVideoId: String? = null

    /**
     * The video the client it was moved to before was picked for again (see applyKnownClientPick): once per opening, not on its reloads,
     * where the error fixer may have switched past it
     */
    private var knownPickVideoId: String? = null

    /**
     * The client remembered for the video in mKnownPickVideoId from a run or an opening before, asked first at this opening (see
     * applyKnownClientPick): null when it had none, or was moved since (see pickNextClientForVideo)
     */
    @Nullable
    private var knownPickClient: String? = null

    /**
     * The client the video was moved to (see pickNextClientForVideo), remembered for it once it plays there (see confirmClientPick)
     */
    private var pendingPick: String? = null
    private var pendingPickVideoId: String? = null

    /**
     * Of the video in mRefusedVideoId, the clients whose servers refused it and when, elapsed realtime (see onClientRefused)
     */
    private val refusedClients = HashMap<String, Long>()

    @Nullable
    private var refusedVideoId: String? = null

    /**
     * The formats came from another client than the one picked, said once (see showPickedClientFallback)
     */
    private var isPickedClientFallbackShown = false

    /**
     * The video openVideoInt started last and how (see VideoStart#TRIGGER_AUTOPLAY): a video only the channel's members watch is skipped
     * when it came next, not when the user opened it (see skipMembersVideo). Null once a video starts another way (see onNewVideo).
     */
    private var startVideoValue: Video? = null
    private var startTrigger: String? = null

    /**
     * The videos skipped in a row for only the channel's members watching them (see skipMembersVideo), till one plays
     */
    private var membersSkips = 0

    /**
     * Skipped before its metadata loaded, which says what's next: the next one plays once it has (see skipMembersVideo)
     */
    private var membersSkipVideoId: String? = null

    /**
     * When the reload and the engine restart asked for run (elapsed realtime), -1 for none asked for (see isFixPending)
     */
    private var reloadDueMs = -1L
    private var restartDueMs = -1L

    /**
     * The reload asked for ends a wait for the network or a stalled load (see reloadVideoAfterWait): not needed once the video plays
     */
    private var isReloadWait = false

    /**
     * The reload asked for next is a wait's (see reloadVideoAfterWait), taken by #reloadVideo(int)
     */
    private var isNextReloadWait = false

    /**
     * Why the reload and the engine restart asked for last are done, for their start (see VideoStart#reason): the kind of failure the
     * error fixer acted on, or a REASON_ constant. Null when not told.
     */
    @Nullable
    private var reloadReason: String? = null

    @Nullable
    private var restartReason: String? = null

    /**
     * The reason told for the reload or restart being asked for (see #reloadVideo(int, String)), taken by the one asked for: one
     * asked for without (see #reloadVideo(int)) has none
     */
    @Nullable
    private var nextReloadReason: String? = null

    @Nullable
    private var nextRestartReason: String? = null

    /**
     * An engine restart with a reason (the error fixer's, see #restartEngine(int, String)) that the user's keys put off (see
     * deferRestartForKeys): when it was due first (elapsed realtime), -1 for none, and how many times it was put off
     */
    private var restartFirstDueMs = -1L
    private var restartDeferrals = 0
    private val reloadVideoValue: Runnable = {
        reloadDueMs = -1
        isReloadWait = false
        val video = videoProp

        if (video != null) {
            video.fromReload = true
        }

        mainController?.onNewVideo(video)
    }
    private val loadNextValue: Runnable = { loadNext(TRIGGER_AUTOPLAY) }
    private val metadataSync: Runnable = {
        if (playerProp != null) {
            pollNextVideo()
        }
    }

    /**
     * Of the start of the next video, while the end of the video or the Next button waits for it (see waitMetadataSync)
     */
    private var nextWaitTrigger: String = TRIGGER_AUTOPLAY
    private val restartEngineValue: Runnable = {
        restartDueMs = -1
        // Put off by the user's keys (see deferRestartForKeys): its start says how long
        val deferredMs = if (restartFirstDueMs >= 0) Math.max(0, SystemClock.elapsedRealtime() - restartFirstDueMs) else 0
        val deferrals = restartDeferrals
        restartFirstDueMs = -1
        restartDeferrals = 0

        val player = playerProp
        if (player != null) {
            val video = videoProp

            if (video != null) {
            }

            if (deferrals > 0) {
                Log.d(TAG, String.format("Restarting the engine %s ms late: the user's keys put it off %s times", deferredMs, deferrals))
            }

            player.restartEngine() // properly save position of the current track
        }
    }

    /**
     * A live stream that ended, left at its end (see stopPlayback): its player is stopped once the controllers have had the end
     */
    private val stopEndedLiveValue: Runnable = { stopEndedLive() }

    /**
     * The live stream that ended whose player was stopped (see stopEndedLive): a play loads it again. Null for none.
     */
    @Nullable
    private var stoppedLiveVideoId: String? = null
    private val onApplyPlaybackMode: Runnable = {
        if (playerProp != null && requireNotNull(playerProp).positionMsValue >= requireNotNull(playerProp).durationMsValue) {
            applyPlaybackMode(playbackModeValue)
        }
    }
    private val showProgressBarValue: Runnable = {
        if (playerProp != null) {
            requireNotNull(playerProp).showProgressBar(true)
        }
    }
    private val prefetchNextValue: Runnable = { prefetchNextIfNeeded() }
    private val refreshStreamsValue: Runnable = { refreshStreamsWhilePlaying() }

    init {
        playlistValue = Playlist.instance
    }

    override fun onInit() {
        suggestionsController = getController(SuggestionsController::class.java)
        errorFixerController = getController(ErrorFixerController::class.java)
        censoredWordsController = getController(CensoredWordsController::class.java)
        secondSubtitlesController = getController(SecondSubtitlesController::class.java)
        endScreenController = getController(EndScreenController::class.java)
        videoStateController = getController(VideoStateController::class.java)
        subtitlesLookupController = getController(SubtitlesLookupController::class.java)
        sponsorBlockController = getController(SponsorBlockController::class.java)
        playerUIController = getController(PlayerUIController::class.java)
    }

    override fun onNewVideo(item: Video?) {
        if (item == null) {
            return
        }

        // Loaded (again): it has media to play (see stopEndedLive)
        stoppedLiveVideoId = null

        // Not started by openVideoInt (a card, a link, the queue): it didn't come next. A reload is of the same video.
        if (item !== startVideoValue) {
            startVideoValue = null
            startTrigger = null
        }

        // A reload of the same video too: its metadata, loaded again, picks again (see onMetadata)
        unshuffle(item)
        resetShuffle()

        if (!item.fromQueue && !item.belongsToPlaybackQueue()) {
            playlistValue.add(item)
        } else {
            item.fromQueue = false
        }

        // A card's preview isn't a play of it
        if (!isEmbedPlayer()) {
            unqueue(item)
        }

        val player = playerProp
        if (player != null && player.isEngineInitialized()) { // player is initialized
            // Fix improperly resized video after exit from PIP (Device Formuler Z8 Pro)
            loadVideo(item) // force play immediately even the same video
        } else {
            pendingVideo = item
            prefetchFormatInfo(item)
        }
    }

    override fun onEngineInitialized() {
        if (playerProp == null) {
            return
        }

        loadVideo(pendingVideo ?: videoProp)
        updateRepeatButton()
        pendingVideo = null
    }

    override fun onEngineReleased() {
        disposeActions()
        // The player closed (or restarts): the cards' fetches ahead go on
        heldNextPrefetchVideoId = null
    }

    override fun onVideoLoaded(video: Video?) {
        if (isStartInProgress) {
            isStartInProgress = false
            YouTubeServiceManager.instance.updateStartInProgress(false)
        }

        if (playerProp == null) {
            return
        }

        updateRepeatButton()
        resolveMusicCategory(video)
        // Can't set title at this point
        // checkSleepTimer();
    }

    override fun onPreviousClicked(): Boolean {
        loadPrevious()

        return true
    }

    override fun onNextClicked(): Boolean {
        if (generalData.isChildModeEnabled) {
            onPlayEnd()
        } else {
            loadNext()
        }

        return true
    }

    fun loadPrevious() {
        if (playerProp == null) {
            return
        }

        openVideoInt(suggestionsController?.previousValue, TRIGGER_PREVIOUS)

        if (playerTweaksData.isPlayerUiOnNextEnabled) {
            requireNotNull(playerProp).showOverlay(true)
        }
    }

    fun loadNext() {
        loadNext(TRIGGER_NEXT)
    }

    /**
     * @param trigger of the start of the next video, see VideoStart#TRIGGER_NEXT
     */
    private fun loadNext(trigger: String) {
        if (playerProp == null || videoProp == null) {
            return
        }

        val next = suggestionsController?.nextValue

        if (next != null) {
            openVideoInt(next, trigger)
        } else if (suggestionsController?.isShortsGroupPlaying() == true) {
            // The last of its group's cards: the group's next page has the next Short, never YouTube's next video (SmartTube #6490)
            suggestionsController?.loadNextShort { loadNext(trigger) }
        } else {
            waitMetadataSync(requireNotNull(videoProp), trigger)
        }

        if (playerTweaksData.isPlayerUiOnNextEnabled) {
            requireNotNull(playerProp).showOverlay(true)
        }
    }

    /**
     * Played again, e.g. after a long pause: when its streams expire before long, the server would refuse the next segment (SABR
     * asks for the player response again, a URL answers 403). Fetched again: a SABR video's while it plays on, when they haven't
     * expired yet; else first, reloaded from where it is.
     */
    override fun onPlay() {
        val video = videoProp
        confirmClientPick(video)

        // Streams given for no longer than that: the ones fetched again would be as close to expiring, fetched again at their start, and
        // so on. Only their last minutes then, as before.
        val marginMs = if (streamsLifetimeMs > RESUME_REFRESH_BEFORE_EXPIRY_MS) {
            RESUME_REFRESH_BEFORE_EXPIRY_MS
        } else {
            MediaItemFormatInfo.STREAMS_EXPIRE_MARGIN_MS
        }

        if (playerProp == null || video == null || video.isLive || !isFormatOfVideo() || streamsExpireTimeMsValue <= 0 ||
            System.currentTimeMillis() < streamsExpireTimeMsValue - marginMs
        ) {
            // Not with a reload: its fetch would wait for the prefetch
            prefetchNextIfNeeded()
            return
        }

        val leftMs = streamsExpireTimeMsValue - System.currentTimeMillis()
        // Once for these formats: the ones fetched have their own time
        streamsExpireTimeMsValue = 0

        if (PROTOCOL_SABR == formatProtocolValue && leftMs >= MIN_REFRESH_WHILE_PLAYING_MS) {
            Log.d(TAG, "The streams expire in " + leftMs / 1_000 + " s: fetching them again while it plays on")
            refreshStreams(video, true)
            return
        }

        Log.d(TAG, "The streams expire: fetching them again before playing on")
        YouTubeServiceManager.instance.reloadPlayerResponse(video.videoId, null)
        reloadVideo(0, REASON_STREAMS_EXPIRED)
    }

    /**
     * Its formats were fetched again as the SABR server asked, or for its requests crawling (see SabrSessionRefresher): the streams in
     * use now expire when theirs do. Played again after a pause, it isn't reloaded for the ones before, and they're fetched again before
     * they expire.
     */
    override fun onStreamsRefreshed(formatInfo: MediaItemFormatInfo?) {
        if (formatInfo != null && isFormatOfVideo() && Helpers.equals(formatInfo.videoId, formatVideoId)) {
            updateStreamsExpireTime(formatInfo)
            scheduleStreamsRefresh()
            // The fetch cleared the cache (see SabrSessionRefresher#fetchFormatInfo): the next video's formats fetched ahead too, as
            // refreshStreams sees to
            setNextPrefetchVideoId(null)
            prefetchNextIfNeeded()
        }
    }

    /**
     * Before the streams of the SABR video playing expire, they're fetched again and played on with: at their expiry the server
     * would stop it for a reload (6 h after they were fetched, FARAJV5R #100). Not while it's paused: played again, onPlay sees to them.
     */
    private fun refreshStreamsWhilePlaying() {
        val video = videoProp
        val player = playerProp

        if (player == null || video == null || !isStreamsToRefresh() || !player.isPlaying()) {
            return
        }

        Log.d(TAG, "The streams expire soon: fetching them again while it plays")
        refreshStreams(video, false)
    }

    /**
     * Of the formats that reached the player: a SABR video's streams are fetched again before they expire (see
     * refreshStreamsWhilePlaying)
     */
    private fun scheduleStreamsRefresh() {
        Utils.removeCallbacks(refreshStreamsValue)

        if (!isStreamsToRefresh()) {
            return
        }

        val delayMs = streamsExpireTimeMsValue - STREAMS_REFRESH_BEFORE_EXPIRY_MS - System.currentTimeMillis()

        // As close to expiring when they came (e.g. streams given for less than that): the ones fetched again would be too, fetched
        // again at once, and so on. Played again, onPlay sees to them.
        if (delayMs <= 0) {
            return
        }

        Utils.postDelayed(refreshStreamsValue, delayMs)
    }

    /**
     * A SABR video's whose streams expire at a known time: a live stream's are fetched again by the player
     */
    private fun isStreamsToRefresh(): Boolean {
        val video = videoProp

        return video != null && !video.isLive && isFormatOfVideo() && PROTOCOL_SABR == formatProtocolValue &&
            streamsExpireTimeMsValue > 0
    }

    /**
     * The video's streams are fetched again, the cached ones being those in use, and the player plays on with them (see
     * PlayerEngine#refreshSabr)
     *
     * @param reloadOnFailure when they can't be played on with: reloaded (e.g. on a resume, where the video waits anyway), or left to
     *                        the server's ask for a reload when they expire (see ErrorFixerController#applySabrReloadPlayerAction)
     */
    private fun refreshStreams(video: Video, reloadOnFailure: Boolean) {
        Utils.removeCallbacks(refreshStreamsValue)
        Coroutines.disposeActions(refreshStreamsAction)
        val videoId = video.videoId
        val client = formatClientValue
        YouTubeServiceManager.instance.reloadPlayerResponse(videoId, null)
        // The cache is cleared: the next video's formats fetched ahead too
        setNextPrefetchVideoId(null)

        refreshStreamsAction = fetchStreams(videoId)
            .subscribe(
                { formatInfo -> onStreamsRefreshed(videoId, client, formatInfo, reloadOnFailure) },
                { error ->
                    Log.e(TAG, "The streams weren't fetched again: " + error.message)
                    onStreamsRefreshed(videoId, client, null, reloadOnFailure)
                }
            )
    }

    private fun updateStreamsExpireTime(formatInfo: MediaItemFormatInfo) {
        streamsExpireTimeMsValue = formatInfo.streamsExpireTimeMs
        streamsLifetimeMs = if (streamsExpireTimeMsValue > 0 && formatInfo.createdTimeMs > 0) {
            streamsExpireTimeMsValue - formatInfo.createdTimeMs
        } else {
            0
        }
    }

    @VisibleForTesting
    open fun fetchStreams(videoId: String?): Flow<MediaItemFormatInfo> = getFormatInfoObserve(videoId)

    /**
     * @param formatInfo null when they weren't fetched
     */
    private fun onStreamsRefreshed(
        videoId: String?,
        @Nullable client: String?,
        @Nullable formatInfo: MediaItemFormatInfo?,
        reloadOnFailure: Boolean
    ) {
        val player = playerProp

        // Another video, or the formats again (e.g. a reload), came meanwhile
        if (player == null || !isFormatOfVideo() || videoId != formatVideoId || PROTOCOL_SABR != formatProtocolValue ||
            !Helpers.equals(client, formatClientValue)
        ) {
            return
        }

        val newClient = if (formatInfo != null) getClientName(formatInfo) else null

        if (formatInfo != null && Helpers.equals(client, newClient) && player.refreshSabr(formatInfo)) {
            Log.d(TAG, "Playing on with the streams fetched again")
            updateStreamsExpireTime(formatInfo)
            scheduleStreamsRefresh()
            return
        }

        if (formatInfo != null) {
            Log.w(TAG, "The streams fetched again don't fit the ones in use: " + client + " → " + newClient)
        }

        if (reloadOnFailure) {
            reloadVideo(0, REASON_STREAMS_REFRESH_FAILED)
        }
    }

    override fun onSeekEnd() {
        prefetchNextIfNeeded()
    }

    override fun onSpeedChanged(speed: Float) {
        prefetchNextIfNeeded()
    }

    override fun onPlayEnd() {
        if (playerProp == null) {
            return
        }

        // Stop the playback if the user is browsing options or reading comments
        val playbackMode = playbackModeValue
        if (appDialogPresenter.isDialogShown() && !appDialogPresenter.isOverlay() && playbackMode != PlayerConstants.PLAYBACK_MODE_ONE) {
            appDialogPresenter.updateOnFinish(onApplyPlaybackMode)
        } else {
            applyPlaybackMode(playbackMode)
        }
    }

    override fun onSuggestionItemClicked(item: Video?) {
        if (item == null) {
            return
        }

        openVideoInt(item, TRIGGER_SUGGESTION)

        playerProp?.showControls(false)
    }

    override fun onKeyDown(keyCode: Int): Boolean {
        deferRestartForKeys()

        return false
    }

    /**
     * The user presses keys while an engine restart waits: one without a reason is cancelled, as upstream does for the user's navigation.
     * The error fixer's (it has one) is put off till the keys stop (RESTART_AFTER_KEYS_MS): cancelled, the fixes that end in
     * restart_engine never ran while the user pressed keys (TZGYENAR #2, D5ZZKPFW #1 and #3, EQ82C19S #1; GJ60PAC4 #2 played on the
     * dropping format 17 min after). Its start says how long it was put off (see VideoStarts#onReload(String, String, long)).
     */
    private fun deferRestartForKeys() {
        if (restartDueMs < 0) {
            return
        }

        if (restartReason == null) {
            Utils.removeCallbacks(restartEngineValue)
            restartDueMs = -1
            restartFirstDueMs = -1
            restartDeferrals = 0
            return
        }

        val nowMs = SystemClock.elapsedRealtime()
        val delayMs = Math.max(restartDueMs - nowMs, RESTART_AFTER_KEYS_MS)

        if (restartFirstDueMs < 0) {
            restartFirstDueMs = restartDueMs
        }

        restartDeferrals++
        Utils.postDelayed(restartEngineValue, delayMs.toLong())
        restartDueMs = nowMs + delayMs
    }

    /**
     * Force load and play!
     */
    private fun loadVideo(item: Video?) {
        if (playerProp != null && item != null) {
            playlistValue.current = item
            requireNotNull(playerProp).updateVideo(item)
            requireNotNull(playerProp).resetPlayerState()
            loadFormatInfo(item)
        }
    }

    /**
     * Force load suggestions.
     */
    private fun loadSuggestions(item: Video?) {
        if (playerProp == null) {
            return
        }

        if (item != null) {
            playlistValue.current = item
            requireNotNull(playerProp).updateVideo(item)
            suggestionsController?.loadSuggestions(item)
        }
    }

    /**
     * What plays next isn't known yet: the video's metadata says it. Its load is waited for, asked now when none goes on: its one load
     * failing on a proxy (an HTTP error, a refused connection) left the last frame up for good, with "Please wait while data is
     * loading…" and Next doing nothing (YFYMBQ6A, electriceel#157). The user is told why once asking again didn't help (see
     * pollNextVideo).
     *
     * @param trigger of the start of the next video: the Next button's (VideoStart#TRIGGER_NEXT), else the end of the video's
     */
    private fun waitMetadataSync(current: Video?, trigger: String) {
        if (current == null) {
            return
        }

        // As getNext gives it: past a video only the channel's members watch, which the Members setting hides (see MembersVideos). None
        // when YouTube's next one is the video playing (see SuggestionsController#isSameVideo): as when none is known.
        val next = if (current.nextMediaItem != null) suggestionsController?.nextValue else null

        if (next != null) {
            openVideoInt(next, trigger)
        } else if (!current.isSynced) { // Maybe there's nothing left. E.g. when casting from phone
            val isNextButton = TRIGGER_NEXT == trigger
            val by = if (isNextButton) SuggestionsController.METADATA_NEXT else SuggestionsController.METADATA_END
            // Of the load before this one, if it failed
            val error = suggestionsController?.metadataError

            suggestionsController?.requestMetadata(current, by)
            val context = contextValue

            if (context != null) {
                MessageHelpers.showMessage(
                    context,
                    if (error != null) {
                        context.getString(R.string.msg_next_video_retry, error)
                    } else {
                        context.getString(R.string.wait_data_loading)
                    }
                )
            }

            // Short videos next fix (suggestions aren't loaded yet). The Next button's opens it too, once known.
            Utils.removeCallbacks(metadataSync)

            if (isNextButton || isAtEnd()) {
                nextWaitTrigger = trigger
                Utils.postDelayed(metadataSync, 1_000)
            }
        }
    }

    /**
     * Waiting for the next video (see waitMetadataSync): opened once its metadata says what it is, waited for while a load of it goes on
     * or is due, the user told why when none is (asked again till it gave up, see SuggestionsController#METADATA_RETRY_MS)
     */
    private fun pollNextVideo() {
        val current = videoProp ?: return

        val next = suggestionsController?.nextValue

        if (next != null) {
            openVideoInt(next, nextWaitTrigger)
        } else if (current.isSynced) {
            // Nothing plays next (e.g. its suggestions are hidden): it stays, as with its metadata loaded before the end
        } else if (suggestionsController?.isMetadataPending() == true) {
            Utils.postDelayed(metadataSync, 1_000)
        } else {
            val error = suggestionsController?.metadataError
            val ofRow = getNextOfRow(current)

            if (ofRow != null) {
                // What YouTube plays next never came: the card after the video in the row it was opened from plays instead of nothing.
                // YA5NJ51X: every /next refused for two days (Google's "automated queries" page), no autoplay, and Next did nothing.
                openVideoInt(ofRow, nextWaitTrigger)
                return
            }

            val context = contextValue

            if (context != null) {
                MessageHelpers.showLongMessage(
                    context,
                    context.getString(
                        R.string.msg_next_video_failed,
                        error ?: context.getString(R.string.msg_next_video_unknown_error)
                    )
                )
            }
        }
    }

    /**
     * The card after the video in the row it was opened from (see Video#getGroup), a video and not one to come: null for none (e.g. a
     * video opened by a link)
     */
    @Nullable
    private fun getNextOfRow(current: Video): Video? {
        val group = current.group ?: return null

        if (group.isEmpty()) {
            return null
        }

        var isFound = false

        for (video in group.videos) {
            if (isFound && video.hasVideo() && !video.isUpcoming && !Helpers.equals(video.videoId, current.videoId)) {
                return video
            }

            if (video == current) {
                isFound = true
            }
        }

        return null
    }

    /**
     * At the end of the video, or about: the end of a short video can come before its metadata does
     */
    private fun isAtEnd(): Boolean {
        val player = playerProp ?: return false
        return isEnded() || Math.abs(player.durationMsValue - player.positionMsValue) < 100
    }

    private fun loadFormatInfo(video: Video) {
        if (playerProp == null) {
            return
        }

        resetPickedClient(video)
        resetLiveClientSwitch(video)
        applyKnownClientPick(video)
        // Fix no progress on next video (the engine may still buffering a bit)
        // getPlayer().showProgressBar(true);
        Utils.post(showProgressBarValue)
        disposeActions()
        // Its own next video, or the same one fetched again (e.g. a reload dropped it, see FormatInfoWrapper#invalidateCache)
        setNextPrefetchVideoId(null)

        if (prefetchedFormatInfo == null || !Helpers.equals(video.videoId, prefetchVideoId)) {
            formatsAskedMs = System.currentTimeMillis()
        } else {
            formatsAskedMs = prefetchAskedMs
        }

        formatInfoAction = takeFormatInfoObserve(video)
            .subscribe(
                { processFormatInfo(it) },
                { error ->
                    playerProp?.showProgressBar(false)
                    showPoTokenNetworkFailure()
                    errorFixerController?.runFormatErrorAction(error)
                }
            )
    }

    /**
     * The formats are fetched while the engine starts, rather than after: the load of the video gets them (see takeFormatInfoObserve)
     */
    private fun prefetchFormatInfo(video: Video) {
        val videoId = video.videoId ?: return

        resetPickedClient(video)
        resetLiveClientSwitch(video)
        applyKnownClientPick(video)

        // Its WebView runs on the main thread mostly: the player screen comes up first, the load of the video fetches them
        if (YouTubeServiceManager.instance.isPoTokenToMake()) {
            return
        }

        prefetchAskedMs = System.currentTimeMillis()
        // Cached: its fetch isn't disposed with the load, which waits for it rather than fetching again
        val prefetched = getFormatInfoObserve(videoId).cacheIn(scope)
        prefetchedFormatInfo = prefetched
        prefetchVideoId = videoId
        Coroutines.execute(prefetched, { }) // the load handles the error
    }

    /**
     * The formats fetched while the engine started, once. A reload of the video fetches them again.
     */
    private fun takeFormatInfoObserve(video: Video): Flow<MediaItemFormatInfo> {
        val prefetched = if (Helpers.equals(video.videoId, prefetchVideoId)) prefetchedFormatInfo else null

        prefetchedFormatInfo = null
        prefetchVideoId = null

        // Delivered after the load returns, like a fetch: a prefetch that's done (e.g. its formats were cached) would otherwise reach
        // the player inside onEngineInitialized, before the other controllers have had theirs
        return if (prefetched != null) prefetched.onStart { yield() } else getFormatInfoObserve(video.videoId)
    }

    /**
     * The player waits for them: not queued behind the pool's other tasks (see MediaServiceManager#getFormatInfoObserveNow)
     */
    private fun getFormatInfoObserve(videoId: String?): Flow<MediaItemFormatInfo> = MediaServiceManager.getFormatInfoObserveNow(videoId)

    private fun processFormatInfo(formatInfo: MediaItemFormatInfo) {
        val player = playerProp ?: return
        val video = videoProp ?: return

        var bgImageUrl: String? = null

        // Before the video takes its formats' live state (see Video#sync): whether it was listed live
        video.sync(formatInfo)

        // Of the formats before, the same video's (e.g. a reload's) or another's
        val previousClient = formatClient
        formatVideoId = video.videoId
        formatClientValue = getClientName(formatInfo)
        forgetFailedClientPick(video, previousClient, formatClientValue)
        formatProtocolValue = null
        updateStreamsExpireTime(formatInfo)
        showPickedClientFallback(formatInfo)
        showPoTokenNetworkFailure()
        // Fetched again from another client: the start goes on (see VideoStarts#onFetch)
        var isRefetched = false

        // Before the others read the subtitles: the ones another client was asked for when the client's answer had none
        subtitlesLookupController?.onFormatInfo(video, formatInfo, formatClientValue)
        // The "Original language" subtitle row's language (see PlayerUIController#addOriginalOption)
        playerUIController?.onFormatInfo(video, formatInfo)
        censoredWordsController?.onFormatInfo(video, formatInfo)
        secondSubtitlesController?.onFormatInfo(video, formatInfo)
        endScreenController?.onFormatInfo(video, formatInfo)

        // Fix stretched video for a couple milliseconds (before the onVideoSizeChanged gets called)
        applyAspectRatio(formatInfo)

        if (formatInfo.paidContentText != null && sponsorBlockData.isPaidContentNotificationEnabled()) {
            MessageHelpers.showMessage(contextValue, formatInfo.paidContentText)
        }

        if (formatInfo.isUnplayable) {
            if (isEmbedPlayer()) {
                player.finish()
                return
            }

            player.updateTitle(formatInfo.playabilityReason)
            player.showProgressBar(false)
            suggestionsController?.loadSuggestions(videoProp)
            bgImageUrl = videoProp?.backgroundUrl

            // 18+ video or the video is hidden/removed
            player.showOverlay(true)
            loadNextVideo(5_000)

            // if (formatInfo.isUnknownError()) { // the bot error or the video not available
            //    scheduleRebootAppTimer(5_000);
            // } else { // 18+ video or the video is hidden/removed
            //    scheduleNextVideoTimer(5_000);
            // }
        } else if (acceptAdaptiveFormats(formatInfo) && formatInfo.containsSabrFormats()) {
            Log.d(TAG, "Loading video in sabr format...")
            formatProtocolValue = PROTOCOL_SABR
            player.openSabr(formatInfo)
        } else if (acceptAdaptiveFormats(formatInfo) && formatInfo.containsDashFormats()) {
            Log.d(TAG, "Loading regular video in dash format...")

            if (formatInfo.hasExtendedHlsFormats() && isHlsMergeAllowed() && !hasNativePremiumFormats(formatInfo)) {
                formatProtocolValue = PROTOCOL_DASH + "+" + PROTOCOL_HLS
                player.openMerged(formatInfo, requireNotNull(formatInfo.hlsManifestUrl))
            } else {
                formatProtocolValue = PROTOCOL_DASH
                player.openDash(formatInfo)
            }
        } else if (acceptDashLive(formatInfo)) {
            Log.d(TAG, "Loading live video (current or past live stream) in dash format...")
            formatProtocolValue = PROTOCOL_DASH_LIVE
            player.openDashUrl(requireNotNull(formatInfo.dashManifestUrl))
        } else if (formatInfo.isLive && formatInfo.containsHlsUrl()) {
            Log.d(TAG, "Loading live video (current or past live stream) in hls format...")
            formatProtocolValue = PROTOCOL_HLS
            player.openHlsUrl(requireNotNull(formatInfo.hlsManifestUrl))
        } else if (formatInfo.containsUrlFormats()) {
            Log.d(TAG, "Loading url list video. This is always LQ...")
            formatProtocolValue = PROTOCOL_URL_LIST
            player.openUrlList(formatInfo.createUrlList() ?: emptyList())
        } else {
            Log.d(TAG, "Empty format info received. Seems future live translation. No video data to pass to the player.")
            if (isLiveClientToSwitch(formatInfo)) {
                // The client says the live stream plays and has nothing to play it from (e.g. TV for some music channels): the same
                // client again would say the same
                MessageHelpers.showLongMessage(
                    contextValue,
                    requireNotNull(contextValue).getString(R.string.msg_live_no_media, formatClientValue ?: "YouTube")
                )
                YouTubeServiceManager.instance.switchNextClientNow()
                reloadVideo(0, KIND_EMPTY_FORMATS)
                isRefetched = true
            } else {
                val reason = formatInfo.playabilityReason
                player.updateTitle(reason ?: requireNotNull(contextValue).getString(R.string.msg_no_media_retry))
                player.showProgressBar(false)
                suggestionsController?.loadSuggestions(videoProp)
                bgImageUrl = videoProp?.backgroundUrl
                player.showOverlay(true)
                reloadVideo(getEmptyFormatsReloadMs(formatInfo, System.currentTimeMillis()), KIND_EMPTY_FORMATS)
            }
        }

        // Where a live stream's segments begin, for its join (see VideoStateController#setLiveSegmentDurationUs): the manifest made of
        // the formats (SABR's, or DASH's) has one every segment duration from the start of its timeline. A DASH or HLS URL's isn't known.
        videoStateController?.let { stateController ->
            val isMadeOfFormats = PROTOCOL_SABR == formatProtocolValue || PROTOCOL_DASH == formatProtocolValue
            stateController.setLiveSegmentDurationUs(
                videoProp?.videoId,
                if (formatInfo.isLive && isMadeOfFormats) formatInfo.segmentDurationUs.toLong() else -1L
            )
        }

        if (!isRefetched) {
        }

        scheduleStreamsRefresh()

        if (formatProtocolValue != null) {
            membersSkips = 0 // one plays: the next run of members' videos is skipped again
        }

        player.showBackground(bgImageUrl) // remove bg (if video playing) or set another bg
    }

    /**
     * The answer carries the Premium itags itself (a signed-in Premium account's DASH/SABR
     * formats): nothing for the legacy HLS merge to add then
     */
    private fun hasNativePremiumFormats(formatInfo: MediaItemFormatInfo): Boolean {
        val adaptiveFormats = formatInfo.adaptiveFormats ?: return false

        for (format in adaptiveFormats) {
            if (TrackSelectorUtil.isHighBitrateITag(format.iTag)) {
                return true
            }
        }

        return false
    }

    /**
     * The high-bitrate HLS formats are merged into the DASH ones (dash+hls) on a client the order or the user chose, not on one a fault
     * moved the video or the run to (see ErrorFixerController): TV_SAMSUNG's dash+hls played 0 of 6 starts on 20TP218P and 2M97DBJ5,
     * reached by a client switch each time, where its plain DASH played. 20TP218P's were held by the load control (see
     * TimedLoadControl#shouldContinueLoading), 2M97DBJ5's had a load that never opened.
     */
    private fun isHlsMergeAllowed(): Boolean {
        val client = formatClientValue
        val order = MediaServiceData.instance.clientOrder

        return client == null || order.isEmpty() || client == order[0] || client == pickedClient
    }

    /**
     * Of the video playing (or failing to): null when it has none yet
     */
    open val formatClient: String? get() = if (isFormatOfVideo()) formatClientValue else null

    /**
     * See PROTOCOL_ constants. Of the video playing (or failing to): null when it has none yet.
     */
    open val formatProtocol: String? get() = if (isFormatOfVideo()) formatProtocolValue else null

    /**
     * The formats the player has are of the video: they reached the player (see processFormatInfo). The video before's until then.
     */
    fun isFormatOfVideo(): Boolean {
        val video = videoProp
        return video != null && formatVideoId != null && formatVideoId == video.videoId
    }

    /**
     * The YouTube client's name, e.g. TV
     */
    private fun getClientName(formatInfo: MediaItemFormatInfo): String? {
        val client = formatInfo.clientInfo ?: return null

        return if (client is Enum<*>) client.name else client.clientName
    }

    /**
     * A live stream the client says plays (not one that's yet to start), for the first few times: another client may have it
     */
    private fun isLiveClientToSwitch(formatInfo: MediaItemFormatInfo): Boolean {
        val video = videoProp ?: return false

        if (!formatInfo.isLive || "OK" != formatInfo.playabilityStatus) {
            return false
        }

        if (!Helpers.equals(video.videoId, liveSwitchVideoId)) {
            liveSwitchVideoId = video.videoId
            liveClientSwitches = 0
        }

        val isToSwitch = ++liveClientSwitches <= MAX_LIVE_CLIENT_SWITCHES
        rememberLiveSwitches(video.videoId, isToSwitch)
        rememberLiveSwitches(formatInfo.channelId, isToSwitch)

        return isToSwitch
    }

    private fun rememberLiveSwitches(@Nullable id: String?, isToSwitch: Boolean) {
        if (id == null) {
            return
        }

        if (isToSwitch) {
            liveSwitches[id] = liveClientSwitches
        } else {
            liveSwitches.remove(id) // none of them had it
        }
    }

    // What the formats had, of the ones the player plays from: a live stream's answer may have none of them

    /**
     * Of the video playing: its formats are fetched again, asked of the client first and of the order's others after it, and it plays
     * on from where it is. For this video only: another one plays on the order of the settings (see resetPickedClient).
     *
     * @param client e.g. WEB, one of the order's (see MediaServiceData#getClientOrder)
     */
    fun pickClient(client: String?) {
        val video = videoProp

        if (playerProp == null || video == null || video.videoId == null || client == null) {
            return
        }

        pickedClientValue = client
        pickedClientVideoId = video.videoId
        isPickedClientFallbackShown = false
        YouTubeServiceManager.instance.pickClient(video.videoId, client)
        reloadVideo(0, REASON_PICK_CLIENT)
    }

    /**
     * The video playing is refused by the client its formats came from (e.g. TV's SABR, see ErrorFixerController): its formats are
     * asked of the client the order has after that one, for this video only, and remembered for when it's opened again once it plays
     * there (see VideoClientPicks, confirmClientPick). The other videos play on the order's first client. The caller reloads it.
     *
     * @return the client picked, null with no other one to pick (e.g. the order has one client)
     */
    @Nullable
    open fun pickNextClientForVideo(): String? {
        val video = videoProp

        if (video == null || video.videoId == null) {
            return null
        }

        val order = MediaServiceData.instance.clientOrder
        val index = order.indexOf(formatClient)

        if (order.size < 2 || index < 0) {
            return null
        }

        val next = getNextClient(order, index) { client ->
            YouTubeServiceManager.instance.isClientAtBotCheck(client) || isRefusedForVideo(video.videoId, client)
        }
        pendingPick = next
        pendingPickVideoId = video.videoId
        YouTubeServiceManager.instance.pickClient(video.videoId, next)
        knownPickVideoId = video.videoId
        knownPickClient = null

        return next
    }

    /**
     * The client the video's formats came from is one a fix moved it to in this opening (see pickNextClientForVideo), not yet played
     * there: the error fixer goes on from it for this video (see ErrorFixerController#applyAttestationWallSwitch)
     */
    open fun isMovedForVideo(): Boolean {
        val video = videoProp
        val client = formatClient

        return video != null && client != null && client == pendingPick && Helpers.equals(video.videoId, pendingPickVideoId)
    }

    /**
     * The client the video's formats came from is the video's own, not the order's first: picked for it in the player (see pickClient),
     * or remembered from a run or an opening before and asked first at this one (see applyKnownClientPick). It failed the video (see
     * ErrorFixerController#applyClientPickDrop): the pick is dropped, and its next formats are asked of the order's clients, from the
     * run's first. One picked in the player stays the one picked, so the user is told which client played it instead (see
     * showPickedClientFallback). Not one a fix moved it to in this opening (see isMovedForVideo): the error fixer goes on from that.
     * The caller reloads it.
     *
     * @return the client dropped, null when the formats' client isn't such a pick
     */
    @Nullable
    open fun dropClientPick(): String? {
        val video = videoProp
        val client = formatClient

        if (video == null || video.videoId == null || client == null) {
            return null
        }

        val order = MediaServiceData.instance.clientOrder

        // The order's first is the run's as much as the video's
        if (order.isNotEmpty() && client == order[0]) {
            return null
        }

        val isPickedInPlayer = client == pickedClient
        val isRemembered = client == knownPickClient && video.videoId == knownPickVideoId

        if (!isPickedInPlayer && !isRemembered) {
            return null
        }

        Log.d(TAG, String.format("%s failed on %s, the video's own client: asked of the order's clients again", video.videoId, client))
        knownPickClient = null
        VideoClientPicks.forget(contextValue, video.videoId)
        YouTubeServiceManager.instance.clearPickedClient()
        // The formats kept are the dropped client's, and the reload would take them again (the service drops them when a client is
        // picked, see FormatInfoWrapper#pickClient, not when the pick is cleared): the same client, the same failure, and its fix the
        // run's
        YouTubeServiceManager.instance.invalidateFormatCache()

        return client
    }

    /**
     * The video's stream was refused by the client's server (HTTP 401/403, see ErrorFixerController): that client isn't the next one for
     * it for a while (see isRefusedForVideo), whatever moves it next
     */
    fun onClientRefused(@Nullable client: String?) {
        val video = videoProp

        if (video == null || video.videoId == null || client == null) {
            return
        }

        if (video.videoId != refusedVideoId) {
            refusedVideoId = video.videoId
            refusedClients.clear()
        }

        refusedClients[client] = SystemClock.elapsedRealtime()
    }

    /**
     * The client's server refused the video in the last REFUSED_CLIENT_MS (see onClientRefused): a move of the video to the next client
     * passes over it. D4F2MAZ4 #7, #11, #14: VISIONOS's live DASH answered 403 and the user's pick of it was dropped, then a 503 of TV's
     * HLS 46 s later moved the video to VISIONOS again, which answered 403 again, 32 s on.
     */
    private fun isRefusedForVideo(videoId: String?, client: String): Boolean {
        val refusedMs = if (videoId == refusedVideoId) refusedClients[client] else null

        return refusedMs != null && SystemClock.elapsedRealtime() - refusedMs <= REFUSED_CLIENT_MS
    }

    /**
     * Of a client: it's passed over (see ServiceManager#isClientAtBotCheck, isRefusedForVideo)
     */
    fun interface BotCheck {
        fun isAt(client: String): Boolean
    }

    /**
     * The video plays on the client it was moved to (see pickNextClientForVideo): remembered for it now, not as it was picked, when it
     * may fail it too (H8ZP1GPV: TV_SAMSUNG answered 503 to every segment, and was asked first again when the video was reopened)
     */
    private fun confirmClientPick(@Nullable video: Video?) {
        if (video == null || pendingPick == null || !Helpers.equals(video.videoId, pendingPickVideoId) ||
            pendingPick != formatClient
        ) {
            return
        }

        VideoClientPicks.remember(contextValue, video.videoId, pendingPick)
        pendingPick = null
        pendingPickVideoId = null
    }

    /**
     * The video stopped at the attestation wall on the client its formats came from (see ErrorFixerController#countWallSwitch): what it
     * played there was the server's grace period, not the client playing it. Not remembered for it, nor confirmed when it plays there
     * again. A remembered pick the error fixer moves on from is forgotten when the next formats come (see forgetFailedClientPick), but
     * stopped at the wall, none come: it would be asked first for a week, signed in too (97Z1YWD3).
     */
    fun forgetWallClientPick() {
        val video = videoProp
        val client = formatClient

        if (video == null || video.videoId == null || client == null) {
            return
        }

        if (client == pendingPick && video.videoId == pendingPickVideoId) {
            pendingPick = null
            pendingPickVideoId = null
        }

        if (client == VideoClientPicks.get(contextValue, video.videoId)) {
            Log.d(TAG, String.format("%s stopped at the attestation wall on %s: not asked first again", video.videoId, client))
            VideoClientPicks.forget(contextValue, video.videoId)
        }
    }

    /**
     * The client remembered for the video (see VideoClientPicks) failed it, and isn't asked first again: asked, it didn't give the
     * formats (it refused it, or gave none), or the video played on it and its formats are another client's now (its segments failed,
     * and the error fixer moved on). Not when the user picked the client for it, nor for formats of another client it wasn't asked for
     * (e.g. fetched ahead as the next video).
     *
     * @param previousClient of the formats before, the video's when it's reloaded (see getFormatClient)
     */
    private fun forgetFailedClientPick(video: Video, @Nullable previousClient: String?, @Nullable client: String?) {
        val videoId = video.videoId
        if (videoId == null || client == null || videoId == pickedClientVideoId) {
            return
        }

        val remembered = VideoClientPicks.get(contextValue, videoId)

        if (remembered == null || remembered == client) {
            return
        }

        if (remembered == previousClient || hasFailedOn(videoId, remembered)) {
            Log.d(TAG, String.format("%s was moved to %s before, which failed it: asked of the order's clients again", videoId, remembered))
            VideoClientPicks.forget(contextValue, videoId)
        }
    }

    /**
     * The fetch of the video's formats asked the client, which didn't give them (see ClientAttempts)
     */
    private fun hasFailedOn(videoId: String, client: String): Boolean {
        val attempts = ClientAttempts.get(videoId) ?: return false

        for (attempt in attempts) {
            if (client == attempt.client && ClientAttempts.RESULT_OK != attempt.result) {
                return true
            }
        }

        return false
    }

    /**
     * Opened again, a video moved to another client before (see pickNextClientForVideo): asked of that one first, without a refusal
     * first. Not over the client the user picked for it, nor on its reloads (the error fixer may have switched past it since).
     */
    private fun applyKnownClientPick(video: Video) {
        val videoId = video.videoId
        if (videoId == null || videoId == knownPickVideoId) {
            return
        }

        knownPickVideoId = videoId
        knownPickClient = null

        if (videoId == pickedClientVideoId) {
            return
        }

        val client = VideoClientPicks.get(contextValue, videoId)

        if (client != null && MediaServiceData.instance.clientOrder.contains(client)) {
            Log.d(TAG, String.format("%s was moved to %s before: asked of it first", videoId, client))
            YouTubeServiceManager.instance.pickClient(videoId, client)
            knownPickClient = client
        }
    }

    /**
     * Picked for the video playing (see pickClient), null for none
     */
    @get:Nullable
    val pickedClient: String? get() {
        val video = videoProp

        return if (video != null && Helpers.equals(video.videoId, pickedClientVideoId)) pickedClientValue else null
    }

    /**
     * Another video than the one a client was picked for: the order's clients again, from the next one
     */
    private fun resetPickedClient(video: Video) {
        if (pickedClientVideoId == null || Helpers.equals(video.videoId, pickedClientVideoId)) {
            return
        }

        pickedClientValue = null
        pickedClientVideoId = null
        YouTubeServiceManager.instance.clearPickedClient()
    }

    /**
     * The client picked for the video didn't give the formats (it can't play it, or failed and was switched past): said once, with the
     * one that did. Not when none could: the player's title says why (see processFormatInfo).
     */
    private fun showPickedClientFallback(formatInfo: MediaItemFormatInfo) {
        val picked = pickedClient

        if (picked == null || picked == formatClientValue || formatInfo.isUnplayable || isPickedClientFallbackShown) {
            return
        }

        isPickedClientFallbackShown = true
        MessageHelpers.showLongMessage(
            contextValue,
            requireNotNull(contextValue).getString(R.string.msg_client_fallback, picked, formatClientValue ?: "YouTube")
        )
    }

    /**
     * A poToken's make couldn't connect, e.g. "TLS failed (www.google.com)" (see ServiceManager#takePoTokenNetworkFailure): said once a
     * run for each failure, the fetch or its warm-up's. N888ND4C: BotGuard's interpreter, from www.google.com, failed TLS for 5 days, each
     * start waited for it, and only the starts' timings said so. It isn't made again for a while (see PoTokenBackoff).
     */
    private fun showPoTokenNetworkFailure() {
        val failure = YouTubeServiceManager.instance.takePoTokenNetworkFailure()

        if (failure == null || contextValue == null || !toldPoTokenFailures.add(failure)) {
            return
        }

        MessageHelpers.showLongMessage(contextValue, requireNotNull(contextValue).getString(R.string.msg_potoken_network_failure, failure))
        // Told in the start's record too (see VideoStarts#onNotice)
        val video = videoProp
    }

    /**
     * Another video than the live stream the client was switched for: the first client again, or the switch would stay for all that's
     * played till the app restarts, without what that client has (e.g. being signed in)
     */
    private fun resetLiveClientSwitch(video: Video) {
        if (liveSwitchVideoId != null && !Helpers.equals(video.videoId, liveSwitchVideoId)) {
            liveSwitchVideoId = null
            liveClientSwitches = 0
            YouTubeServiceManager.instance.resetClient()
        }

        if (liveSwitchVideoId == null) {
            applyKnownLiveSwitches(video)
        }
    }

    /**
     * A live stream, or one of a channel, the first client had nothing for in this run: straight to the client that came after, without
     * the fetch and the message. Only for those: the first client has what others don't (e.g. being signed in).
     */
    private fun applyKnownLiveSwitches(video: Video) {
        var switches = liveSwitches[video.videoId]

        if (switches == null && video.isLive && video.channelId != null) {
            switches = liveSwitches[video.channelId]
        }

        if (switches == null) {
            return
        }

        liveSwitchVideoId = video.videoId
        liveClientSwitches = switches

        for (i in 0 until switches) {
            YouTubeServiceManager.instance.switchNextClientNow()
        }
    }

    /**
     * @param reason why, for the start it makes (see VideoStart#reason): e.g. the kind of failure the error fixer acted on
     */
    open fun reloadVideo(delayMs: Int, @Nullable reason: String?) {
        nextReloadReason = reason
        reloadVideo(delayMs)
    }

    /**
     * With the reason told for it (see #reloadVideo(int, String)), none otherwise
     */
    open fun reloadVideo(delayMs: Int) {
        val reason = nextReloadReason
        nextReloadReason = null
        // Another reload asked for takes its place (see Utils#postDelayed): a wait's only when asked as one, and posted
        val isWait = isNextReloadWait
        isNextReloadWait = false
        isReloadWait = false

        val player = playerProp ?: return

        if (player.isEngineInitialized()) {
            Log.d(TAG, "Reloading the video...")
            reloadReason = reason
            Utils.postDelayed(reloadVideoValue, delayMs.toLong())

            if (delayMs >= 0) { // posted (see Utils#postDelayed)
                reloadDueMs = SystemClock.elapsedRealtime() + delayMs
                isReloadWait = isWait
            }
        }
    }

    private fun loadNextVideo(delayMs: Int) {
        val player = playerProp ?: return

        if (player.isEngineInitialized()) {
            Log.d(TAG, "Starting the next video...")
            Utils.postDelayed(loadNextValue, delayMs.toLong())
        }
    }

    /**
     * @param delayMs e.g. longer each time a restart didn't help (see ErrorFixerController)
     * @param reason why, for the start it makes (see VideoStart#reason): e.g. the kind of failure the error fixer acted on
     */
    open fun restartEngine(delayMs: Int, @Nullable reason: String?) {
        nextRestartReason = reason
        restartEngine(delayMs)
    }

    /**
     * With the reason told for it (see #restartEngine(int, String)), none otherwise
     */
    open fun restartEngine(delayMs: Int) {
        val reason = nextRestartReason
        nextRestartReason = null

        if (playerProp != null) {
            Log.d(TAG, "Restarting the engine...")
            restartReason = reason
            // Asked for again: the one the keys put off before is this one now
            restartFirstDueMs = -1
            restartDeferrals = 0
            Utils.postDelayed(restartEngineValue, delayMs.toLong())

            if (delayMs >= 0) { // posted (see Utils#postDelayed)
                restartDueMs = SystemClock.elapsedRealtime() + delayMs
            }
        }
    }

    /**
     * A reload of the video or a restart of the engine was asked for and hasn't run yet: the player it replaces may still fail on its
     * way out (see ErrorFixerController#runEngineErrorAction)
     */
    fun isFixPending(): Boolean {
        val nowMs = SystemClock.elapsedRealtime()

        return (reloadDueMs >= 0 && nowMs < reloadDueMs) || (restartDueMs >= 0 && nowMs < restartDueMs)
    }

    /**
     * A reload at the end of a wait for the network or for a stalled load to go on (see ErrorFixerController#reloadLater): dropped when
     * the video plays before it (see cancelWaitReload)
     */
    fun reloadVideoAfterWait(delayMs: Int, @Nullable reason: String?) {
        isNextReloadWait = true
        reloadVideo(delayMs, reason)
    }

    /**
     * The video plays: the reload asked for at the end of a wait (see reloadVideoAfterWait) would only start it over. DQCZYZHS #47: a
     * 30 s wait's reload ran 14 s after the video played again, and restarted it.
     *
     * @return whether one was dropped
     */
    fun cancelWaitReload(): Boolean {
        if (!isReloadWait || reloadDueMs < 0) {
            return false
        }

        Utils.removeCallbacks(reloadVideoValue)
        reloadDueMs = -1
        isReloadWait = false

        return true
    }

    /**
     * A reload asked for later (e.g. a network wait's, see ErrorFixerController#onNetworkReturned) runs now, its reason kept
     *
     * @return whether one was waiting
     */
    open fun runPendingReloadNow(): Boolean {
        val nowMs = SystemClock.elapsedRealtime()

        if (reloadDueMs < 0 || nowMs >= reloadDueMs) {
            return false
        }

        Utils.postDelayed(reloadVideoValue, 0)
        reloadDueMs = nowMs

        return true
    }

    /**
     * What a reload or an engine restart asked for would reload isn't there any more (e.g. the live stream it was for ended, see
     * ErrorFixerController#checkLiveEnd): not run
     */
    open fun cancelPendingFixes() {
        Utils.removeCallbacks(reloadVideoValue, restartEngineValue)
        reloadDueMs = -1
        isReloadWait = false
        restartDueMs = -1
        restartFirstDueMs = -1
        restartDeferrals = 0
    }

    /**
     * @param trigger of the start of the video, see VideoStart#TRIGGER_NEXT
     */
    private fun openVideoInt(item: Video?, trigger: String) {
        if (item == null) {
            return
        }

        disposeActions()

        if (item.hasVideo()) {
            startVideoValue = item
            startTrigger = trigger

            if (!isEmbedPlayer()) { // a card's preview isn't timed
                isStartInProgress = true
                YouTubeServiceManager.instance.updateStartInProgress(true)
            }

            // NOTE: Next clicked: instant playback even a mix
            // NOTE: Bypass PIP fullscreen on next caused by startView
            mainController?.onNewVideo(item)
            // getPlayer().showOverlay(true);
        } else {
            VideoActionEntryPoint.from(contextValue).apply(item)
        }
    }

    /**
     * Not played: only the channel's members watch it, and the account can't (its formats) or the Members setting hides it (its
     * metadata). Started by autoplay or the Next button, the next one plays, as autoplay goes on, past the ones known to be such (see
     * MembersVideos). Opened by the user (a card, a link, the phone), it stays, with the reason. At most MAX_MEMBERS_SKIPS in a row.
     * Its formats failed before its metadata loaded (that loads once a video plays, see SuggestionsController.onVideoLoaded): what's
     * next isn't known, its metadata is loaded first, then the next one plays (see SuggestionsController.syncCurrentVideo).
     *
     * @return whether the next one is played, now or once its metadata loaded
     */
    fun skipMembersVideo(video: Video?): Boolean {
        val startVideo = startVideoValue
        val isStartedAsNext = video != null && startVideo != null && Helpers.equals(video.videoId, startVideo.videoId) &&
            Helpers.equalsAny(startTrigger, TRIGGER_AUTOPLAY, TRIGGER_NEXT)

        if (playerProp == null || video == null || !isStartedAsNext) {
            return false
        }

        // Skipped already, before its metadata said what's next: it has now
        val isPending = isMembersSkipPending(video)
        membersSkipVideoId = null

        if (!isPending && membersSkips >= MAX_MEMBERS_SKIPS) {
            return false
        }

        val hasNext = suggestionsController?.nextValue != null

        // Nothing to play instead (e.g. its suggestions are hidden too): it stays
        if (!hasNext && (isPending || video.isSynced)) {
            return false
        }

        if (!isPending) {
            membersSkips++
        }

        if (hasNext) {
            loadNext(TRIGGER_AUTOPLAY)
        } else {
            membersSkipVideoId = video.videoId
            suggestionsController?.loadSuggestions(video)
        }

        return true
    }

    /**
     * Skipped before its metadata loaded, which says what's next (see skipMembersVideo)
     */
    fun isMembersSkipPending(@Nullable video: Video?): Boolean = video != null && membersSkipVideoId != null && membersSkipVideoId == video.videoId

    private fun isActionsRunning(): Boolean = Coroutines.isAnyActionRunning(formatInfoAction)

    private fun disposeActions() {
        serviceManager.disposeActions()
        Coroutines.disposeActions(formatInfoAction, musicAutoplayAction, refreshStreamsAction)
        Utils.removeCallbacks(reloadVideoValue, loadNextValue, restartEngineValue, metadataSync, prefetchNextValue, refreshStreamsValue, stopEndedLiveValue)
        reloadDueMs = -1
        isReloadWait = false
        restartDueMs = -1
        restartFirstDueMs = -1
        restartDeferrals = 0
    }

    open fun restartEngine() {
        restartEngine(null as String?)
    }

    open fun restartEngine(@Nullable reason: String?) {
        restartEngine(1_000, reason)
    }

    open fun reloadVideo() {
        reloadVideo(null as String?)
    }

    open fun reloadVideo(@Nullable reason: String?) {
        reloadVideo(1_000, reason)
    }

    private fun applyPlaybackMode(playbackMode: Int) {
        if (playerProp == null) {
            return
        }

        val video = videoProp
        // Fix simultaneous videos loading (e.g. when playback ends and user opens new video)
        if (video == null || isActionsRunning()) {
            return
        }

        var mode = playbackMode

        if (isEmbedPlayer()) {
            mode = PlayerConstants.PLAYBACK_MODE_CLOSE
        } else if (isNextVideoMode(video, mode) && musicAutoplayManager.isMusicVideo(video)) {
            applyMusicPlaybackMode(video, mode)
            return
        }

        applyPlaybackModeInt(video, mode)
    }

    private fun applyPlaybackModeInt(video: Video, playbackMode: Int) {
        val step = getEndStep(video, playbackMode)

        if (step == END_NEXT) {
            loadNext(TRIGGER_AUTOPLAY)
            return
        }

        if (step == END_PREVIOUS) {
            onPreviousClicked()
            return
        }

        when (playbackMode) {
            PlayerConstants.PLAYBACK_MODE_REVERSE_LIST -> {
                // The first video of its list or channel: stops after it
            }

            PlayerConstants.PLAYBACK_MODE_ONE -> {
                if (!requireNotNull(playerProp).containsMedia()) {
                    // An error ended it (see ErrorFixerController): a seek doesn't play an idle player. Reloaded from its start.
                    stateService.save(State(video, 0L, requireNotNull(playerProp).durationMsValue, requireNotNull(playerProp).speedValue))
                    reloadVideo(REASON_REPEAT)
                } else {
                    requireNotNull(playerProp).updatePositionMs(0)
                }
            }

            PlayerConstants.PLAYBACK_MODE_CLOSE -> {
                // Close player if suggestions not shown
                val dialog = appDialogPresenter
                if (!requireNotNull(playerProp).isSuggestionsShown() && (!dialog.isDialogShown() || dialog.isOverlay())) {
                    dialog.closeDialog()
                    requireNotNull(playerProp).finishReally()
                }
            }

            PlayerConstants.PLAYBACK_MODE_PAUSE -> {
                // Stop player after each video.
                stopPlayback()
            }

            PlayerConstants.PLAYBACK_MODE_LIST -> {
                // The end of the playlist
                // restartPlaylistIfNeeded();
                stopPlayback()
            }

            else -> Log.e(TAG, "Undetected repeat mode $playbackMode")
        }
    }

    /**
     * Whether the end of the video in the mode opens another video (see applyPlaybackModeInt): END_NEXT, END_PREVIOUS, or END_STAY
     * for what the mode does with this one (repeats it, stops, closes…)
     */
    private fun getEndStep(video: Video, playbackMode: Int): Int = when (playbackMode) {
        PlayerConstants.PLAYBACK_MODE_REVERSE_LIST -> {
            if (video.hasPlaylist() || video.belongsToChannelUploads() || video.belongsToChannel()) {
                val group = video.group
                // stop after first
                if (group != null && group.indexOf(video) != 0) END_PREVIOUS else END_STAY
            } else {
                END_NEXT
            }
        }

        PlayerConstants.PLAYBACK_MODE_ALL, PlayerConstants.PLAYBACK_MODE_SHUFFLE -> END_NEXT

        // Except when playing from queue
        PlayerConstants.PLAYBACK_MODE_CLOSE, PlayerConstants.PLAYBACK_MODE_PAUSE ->
            if (hasQueuedNext() && !playerTweaksData.isQueueRespectsPlaybackMode) END_NEXT else END_STAY

        // if video has a playlist load next
        PlayerConstants.PLAYBACK_MODE_LIST -> if (video.hasNextPlaylist() || playlistValue.next != null) END_NEXT else END_STAY

        else -> END_STAY
    }

    /**
     * The video played next (the queue's first, see SuggestionsController#getNext) is of the queue after this one, added to it and not
     * played yet (see Video#isQueued). The queue keeps the videos played too: after Previous, its next one is the video played after it,
     * and Close and Pause after each video played it on.
     */
    private fun hasQueuedNext(): Boolean {
        val next = suggestionsController?.nextValue
        return next != null && next.isQueued && playlistValue.containsAfterCurrent(next)
    }

    /**
     * The video is played: of the videos played before now, no longer one waiting in the queue (see Video#isQueued). The queue's own
     * object too, when another of the same video was opened (e.g. its card in the suggestions).
     */
    private fun unqueue(item: Video) {
        item.isQueued = false

        for (video in playlistValue.all) {
            if (video.isQueued && video == item) {
                video.isQueued = false
            }
        }
    }

    /**
     * A music video goes on to the next one only when it's music too, the playback mode of the other videos decides otherwise
     * (e.g. a mix whose next video is a vlog stops with Pause after each video).<br/>
     * Waits for the category of the next video when it isn't known yet: it's usually looked up with the metadata (see resolveMusicCategory).
     * A video still unknown after that isn't music.
     */
    private fun applyMusicPlaybackMode(video: Video, playbackMode: Int) {
        val next = suggestionsController?.nextValue
        // Not ended when it's the Next button of the child mode (see onNextClicked)
        val isEnded = isEnded()

        Coroutines.disposeActions(musicAutoplayAction)
        musicAutoplayAction = Coroutines.execute(
            VideoCategoryEntryPoint.from(contextValue).resolveVideos(listOf(next?.videoId)),
            null,
            { onNextVideoResolved(video, isEnded, playbackMode) },
            { onNextVideoResolved(video, isEnded, playbackMode) }
        )
    }

    private fun onNextVideoResolved(video: Video, isEnded: Boolean, playbackMode: Int) {
        // Another video was opened, or the user went on with this one meanwhile
        if (playerProp == null || video != videoProp || (isEnded && !isEnded())) {
            return
        }

        // The next video may have changed meanwhile (e.g. added to the queue)
        val mode = if (!isNextMusic()) {
            Log.d(TAG, "Music autoplay: the next video isn't music, the playback mode of the other videos applies")
            playerData.playbackMode
        } else {
            playbackMode
        }

        applyPlaybackModeInt(video, mode)
    }

    /**
     * The category of the next video is known, and it's music (see applyMusicPlaybackMode)
     */
    private fun isNextMusic(): Boolean {
        val next = suggestionsController?.nextValue

        return next != null && VideoCategoryEntryPoint.from(contextValue).isMusic(next.videoId)
    }

    /**
     * The video the end of this one opens by itself, as applyPlaybackMode decides it now: null for none (e.g. it repeats, stops after
     * it, or nothing's known to come next yet). A music video with Music autoplay goes on in the mode of the music videos only to
     * music, with the category of the next video known by now (see resolveMusicCategory). Not an embed's: it's a card's preview.
     */
    @get:Nullable
    private val videoAtEnd: Video? get() {
        val video = videoProp

        if (video == null || isEmbedPlayer()) {
            return null
        }

        var playbackMode = playbackModeValue

        if (isNextVideoMode(video, playbackMode) && musicAutoplayManager.isMusicVideo(video) && !isNextMusic()) {
            playbackMode = playerData.playbackMode
        }

        return when (getEndStep(video, playbackMode)) {
            END_NEXT -> suggestionsController?.nextValue
            END_PREVIOUS -> suggestionsController?.previousValue
            else -> null
        }
    }

    /**
     * About 20 s of the video before its end (in real time, at its speed), the formats of the one the end opens are fetched: that video
     * starts without a fetch (see FormatInfoWrapper#prefetchFormatInfo). Looked at again when the time left changes (it plays again, a
     * seek, the speed), and when the next video may have (the metadata, the category of the next video). Only while it plays: not over
     * a video that starts or buffers.
     */
    private fun prefetchNextIfNeeded() {
        Utils.removeCallbacks(prefetchNextValue)

        val player = playerProp
        val video = videoProp

        if (player == null || video == null || video.isLive || !player.isPlaying()) {
            return
        }

        val durationMs = player.durationMsValue

        if (durationMs <= 0) {
            return
        }

        val speed = if (player.speedValue > 0) player.speedValue else 1.0f
        val positionMs = player.positionMsValue
        var endMs = durationMs
        // A skip that runs to the end ends the video where it begins (SponsorBlock's outro, its credits): the lead is of that. BPK85E69
        // _WGVY3EIX2M: the video before skipped from 27:45 to 28:05.5 of 28:05.6, past the point 20 s before its end, so the prefetch
        // began 0.1 s before it ended, and the autoplay waited 1.1 s for it.
        val skipFromMs = sponsorBlockController?.skipToEndStartMs ?: -1

        if (skipFromMs >= 0) {
            endMs = Math.min(endMs, Math.max(skipFromMs, positionMs))
        }

        val untilMs = ((endMs - positionMs - PREFETCH_BEFORE_END_MS) / speed).toLong()

        if (untilMs > 0) {
            Utils.postDelayed(prefetchNextValue, untilMs)
            return
        }

        prefetchNext(videoAtEnd)
    }

    /**
     * Where the video ends changed (e.g. SponsorBlock's segments came, see SponsorBlockController#getSkipToEndStartMs): when to fetch the
     * next video's formats is looked at again
     */
    fun onVideoEndChanged() {
        prefetchNextIfNeeded()
    }

    /**
     * One at a time: when it's done, the video at the end is looked at again, it may have changed meanwhile (e.g. one added to the
     * queue). Once per video while this one plays: one that failed is fetched by its start, as without it.
     * Not while offline, nor when a poToken would be made: its WebView runs on the main thread mostly, the start of the video makes it.
     */
    private fun prefetchNext(@Nullable next: Video?) {
        val video = videoProp
        val nextVideoId = next?.videoId

        if (next == null || nextVideoId == null || !next.hasVideo() || next.isLive || next.isUpcoming || video == null ||
            nextVideoId == video.videoId || nextVideoId == nextPrefetchVideoId ||
            Coroutines.isAnyActionRunning(nextPrefetchAction) || !isPrefetchAllowed()
        ) {
            return
        }

        Log.d(TAG, String.format("Fetching the formats of the video the end opens: %s", nextVideoId))
        setNextPrefetchVideoId(nextVideoId)
        nextPrefetchAction = Coroutines.execute(
            getPrefetchObserve(nextVideoId),
            null,
            { error -> Log.e(TAG, String.format("Can't fetch the formats of the next video: %s", error?.message)) },
            { prefetchNextIfNeeded() }
        )
    }

    private fun setNextPrefetchVideoId(@Nullable videoId: String?) {
        nextPrefetchVideoId = videoId
        heldNextPrefetchVideoId = videoId
    }

    @VisibleForTesting
    open fun isPrefetchAllowed(): Boolean = isPrefetchAllowedNow()

    @VisibleForTesting
    open fun getPrefetchObserve(videoId: String): Flow<Unit> = YouTubeServiceManager.instance.mediaItemService.prefetchFormatInfoObserve(videoId)

    /**
     * The mode goes on to the next video (the queue aside). The reverse order is the next video too outside a playlist or a channel.
     */
    private fun isNextVideoMode(video: Video, playbackMode: Int): Boolean = playbackMode == PlayerConstants.PLAYBACK_MODE_ALL || playbackMode == PlayerConstants.PLAYBACK_MODE_SHUFFLE ||
        (playbackMode == PlayerConstants.PLAYBACK_MODE_LIST && video.hasNextPlaylist()) ||
        (
            playbackMode == PlayerConstants.PLAYBACK_MODE_REVERSE_LIST &&
                !(video.hasPlaylist() || video.belongsToChannelUploads() || video.belongsToChannel())
            )

    private fun isEnded(): Boolean {
        val player = playerProp ?: return false
        return player.positionMsValue >= player.durationMsValue
    }

    /**
     * Music autoplay: the current video is looked up when it's loaded, the next one with the metadata. The player button shows the mode
     * of the music videos once the current one is known to be music, and the end of the video doesn't wait for the next one.
     */
    private fun resolveMusicCategory(item: Video?) {
        val current = videoProp

        if (item == null || current == null || !musicAutoplayManager.isEnabled()) {
            return
        }

        // Not disposed with the video: the categories are kept for later
        Coroutines.execute(
            VideoCategoryEntryPoint.from(contextValue).resolveVideos(listOf(item.videoId)),
            {
                if (current != videoProp) {
                    return@execute
                }

                updateRepeatButton()
                // The mode that applies at its end may be another one now
                prefetchNextIfNeeded()

                // The metadata came before the video was known to be music, with another mode (see onMetadata)
                if (Helpers.equals(item.videoId, current.videoId)) {
                    applyShuffle()
                }
            }
        )
    }

    /**
     * The playback mode of the video: a music video has its own with Music autoplay on (see MusicAutoplayManager)
     */
    private fun updateRepeatButton() {
        val video = videoProp

        val player = playerProp ?: return
        if (video == null) {
            return
        }

        player.setButtonState(
            R.id.action_repeat,
            if (video.finishOnEnded) {
                PlayerConstants.PLAYBACK_MODE_CLOSE
            } else {
                musicAutoplayManager.getPlaybackMode(video)
            }
        )
    }

    private fun stopPlayback() {
        if (playerProp == null) {
            return
        }

        val video = videoProp

        // A live stream that ended (see ErrorFixerController#checkLiveEnd): sent to its live end and left prepared, its loader went on
        // asking for the segments past it, and their 404s and SABR backoffs were recorded as failures, with actions, after the end
        // (RFH1606Q #10-#12, #81, #110). Nothing is left to load: its player is stopped.
        if (video != null && video.isLive && video.isLiveEnd) {
            requireNotNull(playerProp).updatePlayWhenReady(false)
            requireNotNull(playerProp).showSuggestions(true)
            // After the other controllers have had the end (e.g. its position saved, see VideoStateController#onPlayEnd)
            Utils.post(stopEndedLiveValue)
            return
        }

        requireNotNull(playerProp).updatePositionMs(stopPositionMs)
        requireNotNull(playerProp).updatePlayWhenReady(false)
        requireNotNull(playerProp).showSuggestions(true)
    }

    /**
     * The live stream that ended is left at its end with nothing loading (see stopPlayback). Not once it plays again.
     */
    private fun stopEndedLive() {
        val video = videoProp
        val player = playerProp

        if (player == null || video == null || !video.isLive || !video.isLiveEnd || player.playWhenReady) {
            return
        }

        Log.d(TAG, String.format("The live stream ended: its player is stopped, nothing more to load: %s", video.videoId))
        stoppedLiveVideoId = video.videoId
        player.resetPlayerState()
    }

    /**
     * Of a live stream that ended, stopped at its end (see stopEndedLive): its player has no media to play, a play loads it again, as
     * what the server has of it now
     */
    override fun onPlayClicked() {
        val video = videoProp
        val player = playerProp

        if (player == null || video == null || stoppedLiveVideoId == null || stoppedLiveVideoId != video.videoId ||
            player.containsMedia()
        ) {
            return
        }

        stoppedLiveVideoId = null
        reloadVideo(0)
    }

    /**
     * A second before the end of a video. At its length the player is past the media (e.g. 1972 s of 9lKpEOEbr0U's 1971.719 s)
     * and over DASH never gets ready there: the stall check reloaded the video, from 0:00. A live stream is left at its end
     */
    private val stopPositionMs: Long get() {
        val player = playerProp ?: return 0
        val durationMs = player.durationMsValue
        val video = videoProp

        if ((video != null && video.isLive) || durationMs <= STOP_BEFORE_END_MS) {
            return durationMs
        }

        return durationMs - STOP_BEFORE_END_MS
    }

    private fun restartPlaylistIfNeeded() {
        if (playerProp == null || videoProp == null) {
            return
        }

        val group = requireNotNull(videoProp).group // Get the VideoGroup (playlist)

        if (group != null && !group.isEmpty() && requireNotNull(videoProp).belongsToSamePlaylistGroup()) {
            openVideoInt(group.get(0), TRIGGER_AUTOPLAY)
        } else {
            Log.e(TAG, "VideoGroup is null or empty. Can't restart playlist.")
            stopPlayback()
        }
    }

    private fun acceptAdaptiveFormats(formatInfo: MediaItemFormatInfo): Boolean {
        if (playerData.isLegacyCodecsForced && formatInfo.containsUrlFormats()) {
            return false
        }

        if (playerTweaksData.isHlsStreamsForced && formatInfo.isLive && formatInfo.containsHlsUrl()) {
            return false
        }

        // Not enough info for full length live streams
        if (formatInfo.isLive && formatInfo.startTimeMs == 0L) {
            return false
        }

        // Live dash url doesn't work with None buffer
        // if (formatInfo.isLive() && (getPlayerTweaksData().isDashUrlStreamsForced() || getPlayerData().getVideoBufferType() == PlayerData.BUFFER_NONE)) {
        if (formatInfo.isLive && playerTweaksData.isDashUrlStreamsForced && formatInfo.containsDashUrl()) {
            return false
        }

        if (formatInfo.isLive && playerTweaksData.isHlsStreamsForced && formatInfo.containsHlsUrl()) {
            return false
        }

        return true
    }

    private fun acceptDashLive(formatInfo: MediaItemFormatInfo): Boolean {
        if (playerTweaksData.isHlsStreamsForced && formatInfo.isLive && formatInfo.containsHlsUrl()) {
            return false
        }

        return formatInfo.isLive && formatInfo.containsDashUrl()
    }

    override fun onMetadata(metadata: MediaItemMetadata?) {
        initShuffle(metadata)
        resolveMusicCategory(suggestionsController?.nextValue)
        prefetchNextIfNeeded()
    }

    /**
     * The playback mode was changed in the player (its button, its dialog) while the video plays: Shuffle picks the next video now,
     * another mode goes back to YouTube's next one (see applyShuffle)
     */
    fun onPlaybackModeChanged() {
        applyShuffle()
    }

    /**
     * The metadata of the video playing was just synced (see SuggestionsController.syncCurrentVideo): its next video is YouTube's
     */
    private fun initShuffle(metadata: MediaItemMetadata?) {
        val current = videoProp

        resetShuffle()

        if (current == null) {
            return
        }

        current.isShuffled = false
        shuffleVideo = current
        sequentialNext = current.nextMediaItem
        val playlistInfo = current.playlistInfo

        if (playlistInfo != null) {
            wholePlaylistValue = findWholePlaylist(
                metadata?.suggestions?.filterNotNull(),
                getShufflePlaylistId(current),
                current.videoId,
                playlistInfo.size
            )
        }

        applyShuffle()
    }

    /**
     * Shuffle: the next video is a random one of the playlist of the video playing, never the one playing. Another mode goes on with
     * YouTube's next one. Only a playlist that has a size: YouTube gives none (-1) for a mix or another list it makes, which it orders
     * itself. The queue and a group of Shorts still come first (see SuggestionsController.getNextInt).<br/>
     * Applied once the video's metadata is there (see initShuffle).
     */
    private fun applyShuffle() {
        val current = videoProp

        if (playerProp == null || current == null || current !== shuffleVideo) {
            return
        }

        if (musicAutoplayManager.getPlaybackMode(current) != PlayerConstants.PLAYBACK_MODE_SHUFFLE) {
            Coroutines.disposeActions(shuffleAction)

            if (current.isShuffled) {
                unshuffle(current)
                onNextChanged()
            }
        } else if (!current.isShuffled && !Coroutines.isAnyActionRunning(shuffleAction)) {
            shuffleNext(current)
        }
    }

    /**
     * The random video is of the playlist's videos when the metadata has them all, without another request. Of a bigger one, fetched by
     * its index: the metadata has only about 20 videos of the playlist around the one playing (e.g. from the 10th of 11, the last 7).
     */
    private fun shuffleNext(current: Video) {
        val playlistInfo = current.playlistInfo

        if (playlistInfo == null || playlistInfo.size <= 1) {
            return
        }

        val wholePlaylist = wholePlaylistValue
        if (wholePlaylist != null) {
            val next = pickRandomOther(wholePlaylist, current.videoId, randomValue)

            if (next != null) {
                setShuffledNext(current, next)
            }

            return
        }

        val playlistId = getShufflePlaylistId(current)
        val index = pickRandomIndex(playlistInfo.currentIndex, playlistInfo.size, randomValue)

        if (playlistId == null || index < 0) {
            return
        }

        shuffleAction = Coroutines.execute(
            getShuffleObserve(playlistId, index),
            { metadata ->
                if (metadata == null) {
                    return@execute
                }

                // Another video or another mode meanwhile (its metadata loaded again disposes it, see initShuffle)
                if (current != videoProp || current !== shuffleVideo || current.isShuffled ||
                    musicAutoplayManager.getPlaybackMode(current) != PlayerConstants.PLAYBACK_MODE_SHUFFLE
                ) {
                    return@execute
                }

                // Not the playlist's, or the one playing (its index unknown)
                if (metadata.nextVideo == null || metadata.videoId == null ||
                    metadata.videoId == current.videoId
                ) {
                    return@execute
                }

                setShuffledNext(current, SimpleMediaItem.from(metadata))
            },
            { error -> Log.e(TAG, String.format("Can't fetch the random video of the playlist: %s", error?.message)) }
        )
    }

    /**
     * The video of the playlist at the index, which YouTube honours without the video's id (e.g. 2000 of 4779 uploads)
     */
    @VisibleForTesting
    fun getShuffleObserve(playlistId: String, index: Int): Flow<MediaItemMetadata> = YouTubeServiceManager.instance.mediaItemService.getMetadataObserve(null, playlistId, index, null)

    private fun setShuffledNext(current: Video, next: MediaItem) {
        current.nextMediaItem = next
        current.isShuffled = true
        onNextChanged()
    }

    /**
     * YouTube's next video is the next one again, of a video Shuffle picked another one for (see applyShuffle)
     */
    private fun unshuffle(video: Video) {
        if (video.isShuffled && video === shuffleVideo) {
            video.nextMediaItem = sequentialNext
        }

        video.isShuffled = false
    }

    private fun resetShuffle() {
        Coroutines.disposeActions(shuffleAction)
        shuffleVideo = null
        sequentialNext = null
        wholePlaylistValue = null
    }

    private fun onNextChanged() {
        if (playerProp == null) {
            return
        }

        requireNotNull(playerProp).updateNextTitle(suggestionsController?.nextValue)
        prefetchNextIfNeeded()
    }

    /**
     * Of the playlist YouTube says the video is in, whose size and index its metadata gives
     */
    @Nullable
    private fun getShufflePlaylistId(video: Video): String? {
        val playlistId = video.playlistInfo?.playlistId

        return playlistId ?: video.resolvedPlaylistId()
    }

    /**
     * Loop Shorts repeats any Short, wherever its card is (Subscriptions, Search, a channel…), not only one of a Shorts group (see
     * Video#belongsToShortsGroup, issue #134). Only isShorts tells it: a Short played as a regular video (issue #133) has to be one
     * without it, to play by the playback mode.
     */
    private val playbackModeValue: Int get() {
        val video = videoProp
        var playbackMode = musicAutoplayManager.getPlaybackMode(video)

        if (video != null && video.finishOnEnded) {
            playbackMode = PlayerConstants.PLAYBACK_MODE_CLOSE
        } else if (video != null && video.isShorts && playerTweaksData.isLoopShortsEnabled) {
            playbackMode = PlayerConstants.PLAYBACK_MODE_ONE
        }
        return playbackMode
    }

    /**
     * Fix stretched video for a couple milliseconds (before the onVideoSizeChanged gets called)
     */
    private fun applyAspectRatio(formatInfo: MediaItemFormatInfo) {
        val player = playerProp ?: return

        // Fix stretched video for a couple milliseconds (before the onVideoSizeChanged gets called)
        if (formatInfo.containsDashFormats()) {
            val format = requireNotNull(formatInfo.adaptiveFormats)[0]
            val width = format.width
            val height = format.height
            val isShorts = width < height
            if (width > 0 && height > 0 && (playerData.aspectRatio == PlayerConstants.ASPECT_RATIO_DEFAULT || isShorts)) {
                player.updateAspectRatio(width.toFloat() / height)
            } else {
                player.updateAspectRatio(playerData.aspectRatio)
            }
        }
    }

    companion object {
        const val PROTOCOL_DASH = "dash"
        const val PROTOCOL_SABR = "sabr"
        const val PROTOCOL_DASH_LIVE = "dash_live"
        const val PROTOCOL_HLS = "hls"
        const val PROTOCOL_URL_LIST = "url_list"

        private const val TRIGGER_AUTOPLAY = "autoplay"
        private const val TRIGGER_NEXT = "next"
        private const val TRIGGER_PREVIOUS = "previous"
        private const val TRIGGER_SUGGESTION = "suggestion"
        private const val REASON_STREAMS_EXPIRED = "streams_expired"
        private const val REASON_STREAMS_REFRESH_FAILED = "streams_refresh_failed"
        private const val REASON_PICK_CLIENT = "pick_client"
        private const val REASON_REPEAT = "repeat"
        private const val KIND_EMPTY_FORMATS = "empty_formats"

        /**
         * A premiere or a live stream that hasn't started (e.g. "Premieres in 88 minutes")
         */
        @VisibleForTesting
        fun isUpcoming(formatInfo: MediaItemFormatInfo): Boolean = STATUS_LIVE_STREAM_OFFLINE == formatInfo.playabilityStatus

        /**
         * Of one with no formats: every 30 s. Of a premiere or a live stream that starts later, half the time till it's to start, between
         * 30 s and 10 min, so the reload after it starts comes 30 s after at most (E3RZYG50: "Premieres in 88 minutes" was reloaded every
         * 30 s, ~176 times).
         */
        @VisibleForTesting
        fun getEmptyFormatsReloadMs(formatInfo: MediaItemFormatInfo, nowMs: Long): Int {
            val startMs = if (isUpcoming(formatInfo)) DateHelper.toUnixTimeMs(formatInfo.startTimestamp) else 0

            if (startMs <= nowMs) {
                return EMPTY_FORMATS_RELOAD_MS
            }

            return Math.max(EMPTY_FORMATS_RELOAD_MS.toLong(), Math.min(MAX_UPCOMING_RELOAD_MS.toLong(), (startMs - nowMs) / 2)).toInt()
        }

        /**
         * The order's client after the one at the index, past those at YouTube's bot check (see ServiceManager#isClientAtBotCheck): one would
         * ask for a sign-in, and the fetch would go on to the next anyway (N888ND4C #9-#15: TV_SAMSUNG's streams answered 403, each video was
         * moved to VISIONOS, which asked for a sign-in every time, and TV_DOWNGRADED played). Past those that refused the video lately too
         * (see isRefusedForVideo). The next one when every other one is.
         */
        @VisibleForTesting
        fun getNextClient(order: List<String>, index: Int, botCheck: BotCheck): String {
            for (step in 1 until order.size) {
                val client = order[(index + step) % order.size]

                if (!botCheck.isAt(client)) {
                    return client
                }
            }

            return order[(index + 1) % order.size]
        }

        /**
         * The videos of the playlist, when a group of the suggestions has them all: the group of the videos of the playlist that has the one
         * playing (not by its position: the chapters or the queue may come first). The first group of YouTube's is a window of about 20 videos
         * of the playlist around the one playing, the whole playlist for a short one only. Null when the group has part of it only.
         *
         * @param playlistSize as YouTube gives it (see PlaylistInfo.getSize), -1 for none
         */
        @VisibleForTesting
        @Nullable
        fun findWholePlaylist(
            @Nullable groups: List<MediaGroup>?,
            @Nullable playlistId: String?,
            @Nullable videoId: String?,
            playlistSize: Int
        ): List<MediaItem>? {
            if (groups == null || playlistId == null || videoId == null || playlistSize <= 1) {
                return null
            }

            for (group in groups) {
                val items = group.mediaItems

                if (items == null) {
                    continue
                }

                val playlist = ArrayList<MediaItem>()
                var hasCurrent = false

                for (item in items) {
                    if (item != null && item.videoId != null && playlistId == item.playlistId) {
                        playlist.add(item)
                        hasCurrent = hasCurrent or (videoId == item.videoId)
                    }
                }

                if (hasCurrent) {
                    return if (playlist.size >= playlistSize) playlist else null
                }
            }

            return null
        }

        /**
         * A random one of the videos, never the one playing (nor its other entries, in the playlist twice) nor one that's yet to start. Null
         * when there's no other.
         */
        @VisibleForTesting
        @Nullable
        fun pickRandomOther(items: List<MediaItem>, @Nullable videoId: String?, random: Random): MediaItem? {
            val others = ArrayList<MediaItem>()

            for (item in items) {
                if (!Helpers.equals(item.videoId, videoId) && !item.isUpcoming) {
                    others.add(item)
                }
            }

            return if (others.isEmpty()) null else others[random.nextInt(others.size)]
        }

        /**
         * A random index of the playlist, never the one playing: -1 for a playlist of one video, or of no known size. Any index when the
         * current one isn't known.
         */
        @VisibleForTesting
        fun pickRandomIndex(currentIndex: Int, playlistSize: Int, random: Random): Int {
            if (playlistSize <= 1) {
                return -1
            }

            if (currentIndex < 0 || currentIndex >= playlistSize) {
                return random.nextInt(playlistSize)
            }

            val index = random.nextInt(playlistSize - 1)

            return if (index >= currentIndex) index + 1 else index
        }

        private val TAG = VideoLoaderController::class.java.simpleName
        private val randomValue = Random.Default

        /**
         * A live stream a client answered OK for with nothing to play it from: the clients tried for it, one after another, before it's
         * only reloaded (see processFormatInfo)
         */
        private const val MAX_LIVE_CLIENT_SWITCHES = 3
        private const val EMPTY_FORMATS_RELOAD_MS = 30_000

        /**
         * A client whose server refused the video is passed over by its next move this long (see isRefusedForVideo): as long as a client's
         * refusal of another video tells it's the client's (see ErrorFixerController#FORBIDDEN_WINDOW_MS)
         */
        private const val REFUSED_CLIENT_MS = 10 * 60_000L

        /**
         * A premiere or a live stream that hasn't started: it has no formats yet, and that's no failure (see processFormatInfo)
         */
        private const val STATUS_LIVE_STREAM_OFFLINE = "LIVE_STREAM_OFFLINE"

        /**
         * The longest wait between the reloads of one that starts later (see getEmptyFormatsReloadMs)
         */
        private const val MAX_UPCOMING_RELOAD_MS = 10 * 60 * 1_000

        /**
         * Where a stopped video is left, before its end: its length is whole seconds (lengthSeconds), up to a second past its media
         * (see stopPlayback)
         */
        const val STOP_BEFORE_END_MS = 1_000L

        /**
         * Of the video's media left to play, when the formats of the one its end opens are fetched (see prefetchNextIfNeeded)
         */
        @VisibleForTesting
        const val PREFETCH_BEFORE_END_MS = 20_000L

        /**
         * Played again this close to when its streams expire (YouTube gives them about 6 h), the video's are fetched again first. Resumed
         * 7.6 min before, a video played 8 min and the server stopped it for a reload (FARAJV5R #100). See onPlay.
         */
        @VisibleForTesting
        const val RESUME_REFRESH_BEFORE_EXPIRY_MS = 30 * 60_000L

        /**
         * While a SABR video plays, this long before its streams expire they're fetched again and played on with, without a reload (see
         * refreshStreamsWhilePlaying). The cached formats are fetched again from then too (see MediaItemFormatInfo#STREAMS_EXPIRE_MARGIN_MS).
         */
        @VisibleForTesting
        const val STREAMS_REFRESH_BEFORE_EXPIRY_MS = MediaItemFormatInfo.STREAMS_EXPIRE_MARGIN_MS

        /**
         * With less left, the streams fetched again might come after the ones in use expired: the video is reloaded instead (see onPlay)
         */
        @VisibleForTesting
        const val MIN_REFRESH_WHILE_PLAYING_MS = 60_000L

        /**
         * What the end of a video does, of the videos (see getEndStep): opens the next one, the previous one, or stays with it (repeats it,
         * stops, closes…)
         */
        private const val END_NEXT = 0
        private const val END_PREVIOUS = 1
        private const val END_STAY = 2

        /**
         * After the user's last key, an engine restart with a reason that the keys put off runs (see deferRestartForKeys)
         */
        @VisibleForTesting
        const val RESTART_AFTER_KEYS_MS = 1_500L

        /**
         * Of a card, the focus resting on it this long fetches the formats of its video ahead (see #prefetchFocused): not each card the
         * user scrolls past
         */
        const val FOCUS_PREFETCH_DWELL_MS = 600L

        /**
         * The fetch ahead of the formats of the focused card's video (see #prefetchFocused): one at a time, never disposed, as the next
         * video's (see mNextPrefetchAction). Its video, and the one focused while it ran, fetched after it. On the main thread.
         */
        @Nullable
        private var focusPrefetchAction: Job? = null

        @Nullable
        private var focusPrefetchVideoId: String? = null

        @Nullable
        private var focusPendingVideoId: String? = null

        /**
         * The video the end opens, its formats fetched ahead while this one plays (see prefetchNext): a card's fetch ahead doesn't replace
         * them, one video's are kept fetched ahead (see FormatInfoCache). On the main thread.
         */
        @Nullable
        private var heldNextPrefetchVideoId: String? = null

        /**
         * A video start goes on: its formats are being fetched and switched in.
         */
        @Volatile
        private var isStartInProgress = false

        /**
         * The poToken's network failures said this run (see showPoTokenNetworkFailure), e.g. "TLS failed (www.google.com)"
         */
        private val toldPoTokenFailures: MutableSet<String> = HashSet()

        /**
         * In a row, at most: each one skipped asks for its formats first
         */
        private const val MAX_MEMBERS_SKIPS = 5

        /**
         * The focus rested on the video's card (see FOCUS_PREFETCH_DWELL_MS): its formats are fetched ahead, apart from the ones of a video
         * playing, and its start then takes them without a request (see FormatInfoWrapper#prefetchFormatInfo). A start's formats stage
         * took 0.6-0.75 s at its median, against about 0.1 s cached (4A6ZHHRE: 25 of its 30 slow starts would drop under 2 s; X1VT1GQG;
         * AX3FKJJ1). One at a time: the card focused while a fetch runs is fetched after it. As the next video's (see #prefetchNext): not a
         * live stream nor one yet to begin, not offline nor when a poToken would be made, and not while a video starts, whose fetch would
         * wait for this one.
         */
        fun prefetchFocused(@Nullable video: Video?) {
            val videoId = video?.videoId
            if (video == null || videoId == null || !video.hasVideo() || video.isLive || video.isUpcoming) {
                return
            }

            if (Coroutines.isAnyActionRunning(focusPrefetchAction)) {
                focusPendingVideoId = if (videoId == focusPrefetchVideoId) null else videoId
                return
            }

            startFocusPrefetch(videoId)
        }

        /**
         * The focus left the video's card: not fetched after the fetch running (see #prefetchFocused)
         */
        fun onFocusLeft(@Nullable video: Video?) {
            if (video != null && video.videoId != null && video.videoId == focusPendingVideoId) {
                focusPendingVideoId = null
            }
        }

        private fun startFocusPrefetch(videoId: String) {
            focusPendingVideoId = null

            if (!isPrefetchAllowedNow() || isStartInProgress) {
                return
            }

            // The next video's, fetched ahead near the end of the one playing, stay for its autoplay (e.g. a suggestion's card rested on):
            // the cache keeps one video's fetched ahead (see FormatInfoCache). Here, for the card fetched after the one running too.
            if (heldNextPrefetchVideoId != null && heldNextPrefetchVideoId != videoId) {
                return
            }

            Log.d(TAG, String.format("Fetching the formats of the focused video: %s", videoId))
            focusPrefetchVideoId = videoId
            // Named as the focused card's in a start's lock wait (see FormatInfoWrapper#LOCK_FOCUS_PREFETCH in MediaServiceCore)
            val prefetch = YouTubeServiceManager.instance.mediaItemService.prefetchFocusedFormatInfoObserve(videoId)
            focusPrefetchAction = Coroutines.execute(
                prefetch,
                null,
                { error ->
                    Log.e(TAG, String.format("Can't fetch the formats of the focused video: %s", error?.message))
                    onFocusPrefetchEnded()
                },
                { onFocusPrefetchEnded() }
            )
        }

        private fun onFocusPrefetchEnded() {
            val pending = focusPendingVideoId
            focusPrefetchVideoId = null

            if (pending != null) {
                startFocusPrefetch(pending)
            }
        }

        /**
         * Online, and no poToken would be made: its WebView runs on the main thread mostly, the start of the video makes it
         */
        private fun isPrefetchAllowedNow(): Boolean = ValidatedNetwork.isAvailable() && !YouTubeServiceManager.instance.isPoTokenToMake()
    }
}
