package com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.text.TextUtils
import android.util.Log
import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaFormat
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.mediaserviceinterfaces.data.PlaylistInfo
import com.campsite1191.cove.sharedutils.helpers.DateHelper
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Playlist
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SimpleMediaItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.BasePlayerController
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.manager.PlayerConstants
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.service.VideoStateService.State
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.VideoActionPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.views.PlaybackView
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.FormatAttempts
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.PlayerFailure
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.Plays
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.RunClient
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.VideoStart
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.VideoStarts
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.TrackSelectorUtil
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.MusicAutoplayManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.VideoCategoryManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.VideoClientPicks
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerData
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.youtubeapi.videoinfo.V2.ClientAttempts
import com.campsite1191.cove.smartyoutubetv2.sabr.ValidatedNetwork
import io.reactivex.Observable
import io.reactivex.android.schedulers.AndroidSchedulers
import io.reactivex.disposables.Disposable
import java.util.Collections
import java.util.HashMap
import java.util.HashSet
import java.util.Random

open class VideoLoaderController : BasePlayerController() {
    private val mPlaylist: Playlist
    private var mPendingVideo: Video? = null
    private var mSuggestionsController: SuggestionsController? = null
    private var mErrorFixerController: ErrorFixerController? = null
    private var mCensoredWordsController: CensoredWordsController? = null
    private var mSecondSubtitlesController: SecondSubtitlesController? = null
    private var mEndScreenController: EndScreenController? = null
    private var mSubtitlesLookupController: SubtitlesLookupController? = null
    private var mPlayerUIController: PlayerUIController? = null
    private var mVideoStateController: VideoStateController? = null
    private var mSponsorBlockController: SponsorBlockController? = null
    private var mFormatInfoAction: Disposable? = null

    /**
     * The streams of the SABR video playing, fetched again to play on with (see refreshStreams)
     */
    private var mRefreshStreamsAction: Disposable? = null

    /**
     * Fetched while the engine starts (see prefetchFormatInfo), for the video in mPrefetchVideoId
     */
    private var mPrefetchedFormatInfo: Observable<MediaItemFormatInfo>? = null
    private var mPrefetchVideoId: String? = null

    /**
     * When the prefetch asked for its formats, and when the load asked for the ones it plays (the prefetch's when it took them), on the
     * wall clock: formats made before were cached (see FormatAttempts#onFormatsMade)
     */
    private var mPrefetchAskedMs = 0L
    private var mFormatsAskedMs = 0L

    /**
     * The fetch of the formats of the video the end opens, ahead of it (see prefetchNext): one at a time, never disposed (that would
     * cancel its request, and its client would be thought to fail). Its video, once per load of the video playing.
     */
    private var mNextPrefetchAction: Disposable? = null
    private var mNextPrefetchVideoId: String? = null
    private var mMusicAutoplayAction: Disposable? = null

    /**
     * Shuffle (see applyShuffle), of the video in mShuffleVideo, from its metadata (see initShuffle): YouTube's next video, put back when
     * another mode is picked while it plays, and the videos of its playlist when the metadata has them all (see findWholePlaylist). Null
     * till its metadata is there.
     */
    private var mShuffleVideo: Video? = null
    private var mSequentialNext: MediaItem? = null

    @Nullable
    private var mWholePlaylist: List<MediaItem>? = null

    /**
     * The random video of a playlist the metadata has part of only, fetched by its index (see shuffleNext). Not the shared action of
     * MediaServiceManager: switching to Shuffle would cancel another load.
     */
    private var mShuffleAction: Disposable? = null

    /**
     * Where the formats in use are from and how they're played (see PlayerFailure#source), of the video in mFormatVideoId
     */
    private var mFormatVideoId: String? = null
    private var mFormatClient: String? = null
    private var mFormatProtocol: String? = null

    /**
     * When the streams of the formats in use expire (see MediaItemFormatInfo#getStreamsExpireTimeMs), of the video in mFormatVideoId:
     * 0 when unknown, or once they're being fetched again for it
     */
    private var mStreamsExpireTimeMs = 0L

    /**
     * How long the server gave them, from when they were made: 0 when unknown (see onPlay)
     */
    private var mStreamsLifetimeMs = 0L

    /**
     * The live stream the clients are switched for, and how many times (see MAX_LIVE_CLIENT_SWITCHES)
     */
    private var mLiveSwitchVideoId: String? = null
    private var mLiveClientSwitches = 0

    /**
     * By video and channel: the switches a live stream took in this run (see applyKnownLiveSwitches)
     */
    private val mLiveSwitches = HashMap<String, Int>()

    /**
     * The client picked in the player for the video in mPickedClientVideoId, its formats asked of it first (see pickClient)
     */
    private var mPickedClient: String? = null
    private var mPickedClientVideoId: String? = null

    /**
     * The video the client it was moved to before was picked for again (see applyKnownClientPick): once per opening, not on its reloads,
     * where the error fixer may have switched past it
     */
    private var mKnownPickVideoId: String? = null

    /**
     * The client remembered for the video in mKnownPickVideoId from a run or an opening before, asked first at this opening (see
     * applyKnownClientPick): null when it had none, or was moved since (see pickNextClientForVideo)
     */
    @Nullable
    private var mKnownPickClient: String? = null

    /**
     * The client the video was moved to (see pickNextClientForVideo), remembered for it once it plays there (see confirmClientPick)
     */
    private var mPendingPick: String? = null
    private var mPendingPickVideoId: String? = null

    /**
     * Of the video in mRefusedVideoId, the clients whose servers refused it and when, elapsed realtime (see onClientRefused)
     */
    private val mRefusedClients = HashMap<String, Long>()

    @Nullable
    private var mRefusedVideoId: String? = null

    /**
     * The formats came from another client than the one picked, said once (see showPickedClientFallback)
     */
    private var mIsPickedClientFallbackShown = false

    /**
     * The video openVideoInt started last and how (see VideoStart#TRIGGER_AUTOPLAY): a video only the channel's members watch is skipped
     * when it came next, not when the user opened it (see skipMembersVideo). Null once a video starts another way (see onNewVideo).
     */
    private var mStartVideo: Video? = null
    private var mStartTrigger: String? = null

    /**
     * The videos skipped in a row for only the channel's members watching them (see skipMembersVideo), till one plays
     */
    private var mMembersSkips = 0

    /**
     * Skipped before its metadata loaded, which says what's next: the next one plays once it has (see skipMembersVideo)
     */
    private var mMembersSkipVideoId: String? = null

    /**
     * When the reload and the engine restart asked for run (elapsed realtime), -1 for none asked for (see isFixPending)
     */
    private var mReloadDueMs = -1L
    private var mRestartDueMs = -1L

    /**
     * The reload asked for ends a wait for the network or a stalled load (see reloadVideoAfterWait): not needed once the video plays
     */
    private var mIsReloadWait = false

    /**
     * The reload asked for next is a wait's (see reloadVideoAfterWait), taken by #reloadVideo(int)
     */
    private var mIsNextReloadWait = false

    /**
     * Why the reload and the engine restart asked for last are done, for their start (see VideoStart#reason): the kind of failure the
     * error fixer acted on, or a VideoStart.REASON_ constant. Null when not told.
     */
    @Nullable
    private var mReloadReason: String? = null

    @Nullable
    private var mRestartReason: String? = null

    /**
     * The reason told for the reload or restart being asked for (see #reloadVideo(int, String)), taken by the one asked for: one
     * asked for without (see #reloadVideo(int)) has none
     */
    @Nullable
    private var mNextReloadReason: String? = null

    @Nullable
    private var mNextRestartReason: String? = null

    /**
     * An engine restart with a reason (the error fixer's, see #restartEngine(int, String)) that the user's keys put off (see
     * deferRestartForKeys): when it was due first (elapsed realtime), -1 for none, and how many times it was put off
     */
    private var mRestartFirstDueMs = -1L
    private var mRestartDeferrals = 0
    private val mReloadVideo = Runnable {
        mReloadDueMs = -1
        mIsReloadWait = false
        val video = getVideo()

        if (video != null) {
            video.fromReload = true
            VideoStarts.onReload(video.videoId, mReloadReason)
        }

        getMainController()?.onNewVideo(video)
    }
    private val mLoadNext = Runnable { loadNext(VideoStart.TRIGGER_AUTOPLAY) }
    private val mMetadataSync = Runnable {
        if (getPlayer() != null) {
            pollNextVideo()
        }
    }

    /**
     * Of the start of the next video, while the end of the video or the Next button waits for it (see waitMetadataSync)
     */
    private var mNextWaitTrigger: String = VideoStart.TRIGGER_AUTOPLAY
    private val mRestartEngine = Runnable {
        mRestartDueMs = -1
        // Put off by the user's keys (see deferRestartForKeys): its start says how long
        val deferredMs = if (mRestartFirstDueMs >= 0) Math.max(0, SystemClock.elapsedRealtime() - mRestartFirstDueMs) else 0
        val deferrals = mRestartDeferrals
        mRestartFirstDueMs = -1
        mRestartDeferrals = 0

        val player = getPlayer()
        if (player != null) {
            val video = getVideo()

            if (video != null) {
                VideoStarts.onReload(video.videoId, mRestartReason, deferredMs)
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
    private val mStopEndedLive = Runnable { stopEndedLive() }

    /**
     * The live stream that ended whose player was stopped (see stopEndedLive): a play loads it again. Null for none.
     */
    @Nullable
    private var mStoppedLiveVideoId: String? = null
    private val mOnApplyPlaybackMode = Runnable {
        if (getPlayer() != null && getPlayer()!!.getPositionMs() >= getPlayer()!!.getDurationMs()) {
            applyPlaybackMode(getPlaybackMode())
        }
    }
    private val mShowProgressBar = Runnable {
        if (getPlayer() != null) {
            getPlayer()!!.showProgressBar(true)
        }
    }
    private val mPrefetchNext = Runnable { prefetchNextIfNeeded() }
    private val mRefreshStreams = Runnable { refreshStreamsWhilePlaying() }

    init {
        mPlaylist = Playlist.instance()
    }

    override fun onInit() {
        mSuggestionsController = getController(SuggestionsController::class.java)
        mErrorFixerController = getController(ErrorFixerController::class.java)
        mCensoredWordsController = getController(CensoredWordsController::class.java)
        mSecondSubtitlesController = getController(SecondSubtitlesController::class.java)
        mEndScreenController = getController(EndScreenController::class.java)
        mVideoStateController = getController(VideoStateController::class.java)
        mSubtitlesLookupController = getController(SubtitlesLookupController::class.java)
        mSponsorBlockController = getController(SponsorBlockController::class.java)
        mPlayerUIController = getController(PlayerUIController::class.java)
    }

    override fun onNewVideo(item: Video?) {
        if (item == null) {
            return
        }

        // Loaded (again): it has media to play (see stopEndedLive)
        mStoppedLiveVideoId = null

        // Not started by openVideoInt (a card, a link, the queue): it didn't come next. A reload is of the same video.
        if (item !== mStartVideo) {
            mStartVideo = null
            mStartTrigger = null
        }

        // A reload of the same video too: its metadata, loaded again, picks again (see onMetadata)
        unshuffle(item)
        resetShuffle()

        if (!item.fromQueue && !item.belongsToPlaybackQueue()) {
            mPlaylist.add(item)
        } else {
            item.fromQueue = false
        }

        // A card's preview isn't a play of it
        if (!isEmbedPlayer()) {
            unqueue(item)
        }

        val player = getPlayer()
        if (player != null && player.isEngineInitialized()) { // player is initialized
            // Fix improperly resized video after exit from PIP (Device Formuler Z8 Pro)
            loadVideo(item) // force play immediately even the same video
        } else {
            VideoStarts.onEngineWait(item.videoId)
            mPendingVideo = item
            prefetchFormatInfo(item)
        }
    }

    override fun onEngineInitialized() {
        if (getPlayer() == null) {
            return
        }

        VideoStarts.onEngineInitialized()
        loadVideo(Helpers.firstNonNull(mPendingVideo, getVideo()))
        updateRepeatButton()
        mPendingVideo = null
    }

    override fun onEngineReleased() {
        disposeActions()
        // The player closed (or restarts): the cards' fetches ahead go on
        sNextPrefetchVideoId = null
    }

    override fun onVideoLoaded(video: Video?) {
        if (getPlayer() == null) {
            return
        }

        updateRepeatButton()
        resolveMusicCategory(video)
        // Can't set title at this point
        //checkSleepTimer();
    }

    override fun onPreviousClicked(): Boolean {
        loadPrevious()

        return true
    }

    override fun onNextClicked(): Boolean {
        if (getGeneralData().isChildModeEnabled) {
            onPlayEnd()
        } else {
            loadNext()
        }

        return true
    }

    fun loadPrevious() {
        if (getPlayer() == null) {
            return
        }

        openVideoInt(mSuggestionsController?.getPrevious(), VideoStart.TRIGGER_PREVIOUS)

        if (getPlayerTweaksData().isPlayerUiOnNextEnabled()) {
            getPlayer()!!.showOverlay(true)
        }
    }

    fun loadNext() {
        loadNext(VideoStart.TRIGGER_NEXT)
    }

    /**
     * @param trigger of the start of the next video, see VideoStart#TRIGGER_NEXT
     */
    private fun loadNext(trigger: String) {
        if (getPlayer() == null || getVideo() == null) {
            return
        }

        val next = mSuggestionsController?.getNext()

        if (next != null) {
            openVideoInt(next, trigger)
        } else if (mSuggestionsController?.isShortsGroupPlaying() == true) {
            // The last of its group's cards: the group's next page has the next Short, never YouTube's next video (SmartTube #6490)
            mSuggestionsController?.loadNextShort { loadNext(trigger) }
        } else {
            waitMetadataSync(getVideo()!!, trigger)
        }

        if (getPlayerTweaksData().isPlayerUiOnNextEnabled()) {
            getPlayer()!!.showOverlay(true)
        }
    }

    /**
     * Played again, e.g. after a long pause: when its streams expire before long, the server would refuse the next segment (SABR
     * asks for the player response again, a URL answers 403). Fetched again: a SABR video's while it plays on, when they haven't
     * expired yet; else first, reloaded from where it is.
     */
    override fun onPlay() {
        val video = getVideo()
        confirmClientPick(video)

        // Streams given for no longer than that: the ones fetched again would be as close to expiring, fetched again at their start, and
        // so on. Only their last minutes then, as before.
        val marginMs = if (mStreamsLifetimeMs > RESUME_REFRESH_BEFORE_EXPIRY_MS)
            RESUME_REFRESH_BEFORE_EXPIRY_MS else MediaItemFormatInfo.STREAMS_EXPIRE_MARGIN_MS

        if (getPlayer() == null || video == null || video.isLive || !isFormatOfVideo() || mStreamsExpireTimeMs <= 0
            || System.currentTimeMillis() < mStreamsExpireTimeMs - marginMs
        ) {
            // Not with a reload: its fetch would wait for the prefetch
            prefetchNextIfNeeded()
            return
        }

        val leftMs = mStreamsExpireTimeMs - System.currentTimeMillis()
        // Once for these formats: the ones fetched have their own time
        mStreamsExpireTimeMs = 0

        if (PlayerFailure.PROTOCOL_SABR == mFormatProtocol && leftMs >= MIN_REFRESH_WHILE_PLAYING_MS) {
            Log.d(TAG, "The streams expire in " + leftMs / 1_000 + " s: fetching them again while it plays on")
            refreshStreams(video, true)
            return
        }

        Log.d(TAG, "The streams expire: fetching them again before playing on")
        YouTubeServiceManager.instance().reloadPlayerResponse(video.videoId, null)
        reloadVideo(0, VideoStart.REASON_STREAMS_EXPIRED)
    }

    /**
     * Its formats were fetched again as the SABR server asked, or for its requests crawling (see SabrSessionRefresher): the streams in
     * use now expire when theirs do. Played again after a pause, it isn't reloaded for the ones before, and they're fetched again before
     * they expire.
     */
    override fun onStreamsRefreshed(formatInfo: MediaItemFormatInfo?) {
        if (formatInfo != null && isFormatOfVideo() && Helpers.equals(formatInfo.videoId, mFormatVideoId)) {
            setStreamsExpireTime(formatInfo)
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
        val video = getVideo()
        val player = getPlayer()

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
        Utils.removeCallbacks(mRefreshStreams)

        if (!isStreamsToRefresh()) {
            return
        }

        val delayMs = mStreamsExpireTimeMs - STREAMS_REFRESH_BEFORE_EXPIRY_MS - System.currentTimeMillis()

        // As close to expiring when they came (e.g. streams given for less than that): the ones fetched again would be too, fetched
        // again at once, and so on. Played again, onPlay sees to them.
        if (delayMs <= 0) {
            return
        }

        Utils.postDelayed(mRefreshStreams, delayMs)
    }

    /**
     * A SABR video's whose streams expire at a known time: a live stream's are fetched again by the player
     */
    private fun isStreamsToRefresh(): Boolean {
        val video = getVideo()

        return video != null && !video.isLive && isFormatOfVideo() && PlayerFailure.PROTOCOL_SABR == mFormatProtocol
                && mStreamsExpireTimeMs > 0
    }

    /**
     * The video's streams are fetched again, the cached ones being those in use, and the player plays on with them (see
     * PlayerEngine#refreshSabr)
     *
     * @param reloadOnFailure when they can't be played on with: reloaded (e.g. on a resume, where the video waits anyway), or left to
     *                        the server's ask for a reload when they expire (see ErrorFixerController#applySabrReloadPlayerAction)
     */
    private fun refreshStreams(video: Video, reloadOnFailure: Boolean) {
        Utils.removeCallbacks(mRefreshStreams)
        RxHelper.disposeActions(mRefreshStreamsAction)
        val videoId = video.videoId
        val client = mFormatClient
        YouTubeServiceManager.instance().reloadPlayerResponse(videoId, null)
        // The cache is cleared: the next video's formats fetched ahead too
        setNextPrefetchVideoId(null)

        mRefreshStreamsAction = fetchStreams(videoId)
            .subscribe(
                { formatInfo -> onStreamsRefreshed(videoId, client, formatInfo, reloadOnFailure) },
                { error ->
                    Log.e(TAG, "The streams weren't fetched again: " + error.message)
                    onStreamsRefreshed(videoId, client, null, reloadOnFailure)
                }
            )
    }

    private fun setStreamsExpireTime(formatInfo: MediaItemFormatInfo) {
        mStreamsExpireTimeMs = formatInfo.streamsExpireTimeMs
        mStreamsLifetimeMs = if (mStreamsExpireTimeMs > 0 && formatInfo.createdTimeMs > 0)
            mStreamsExpireTimeMs - formatInfo.createdTimeMs else 0
    }

    @VisibleForTesting
    open fun fetchStreams(videoId: String?): Observable<MediaItemFormatInfo> = getFormatInfoObserve(videoId)

    /**
     * @param formatInfo null when they weren't fetched
     */
    private fun onStreamsRefreshed(
        videoId: String?, @Nullable client: String?, @Nullable formatInfo: MediaItemFormatInfo?,
        reloadOnFailure: Boolean
    ) {
        val player = getPlayer()

        // Another video, or the formats again (e.g. a reload), came meanwhile
        if (player == null || !isFormatOfVideo() || videoId != mFormatVideoId || PlayerFailure.PROTOCOL_SABR != mFormatProtocol
            || !Helpers.equals(client, mFormatClient)
        ) {
            return
        }

        val newClient = if (formatInfo != null) getClientName(formatInfo) else null

        if (formatInfo != null && Helpers.equals(client, newClient) && player.refreshSabr(formatInfo)) {
            Log.d(TAG, "Playing on with the streams fetched again")
            setStreamsExpireTime(formatInfo)
            scheduleStreamsRefresh()
            return
        }

        if (formatInfo != null) {
            Log.w(TAG, "The streams fetched again don't fit the ones in use: " + client + " → " + newClient)
        }

        if (reloadOnFailure) {
            reloadVideo(0, VideoStart.REASON_STREAMS_REFRESH_FAILED)
        }
    }

    override fun onSeekEnd() {
        prefetchNextIfNeeded()
    }

    override fun onSpeedChanged(speed: Float) {
        prefetchNextIfNeeded()
    }

    override fun onPlayEnd() {
        if (getPlayer() == null) {
            return
        }

        // Stop the playback if the user is browsing options or reading comments
        val playbackMode = getPlaybackMode()
        if (getAppDialogPresenter().isDialogShown() && !getAppDialogPresenter().isOverlay() && playbackMode != PlayerConstants.PLAYBACK_MODE_ONE) {
            getAppDialogPresenter().setOnFinish(mOnApplyPlaybackMode)
        } else {
            applyPlaybackMode(playbackMode)
        }
    }

    override fun onSuggestionItemClicked(item: Video?) {
        if (item == null) {
            return
        }

        openVideoInt(item, VideoStart.TRIGGER_SUGGESTION)

        getPlayer()?.showControls(false)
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
        if (mRestartDueMs < 0) {
            return
        }

        if (mRestartReason == null) {
            Utils.removeCallbacks(mRestartEngine)
            mRestartDueMs = -1
            mRestartFirstDueMs = -1
            mRestartDeferrals = 0
            return
        }

        val nowMs = SystemClock.elapsedRealtime()
        val delayMs = Math.max(mRestartDueMs - nowMs, RESTART_AFTER_KEYS_MS)

        if (mRestartFirstDueMs < 0) {
            mRestartFirstDueMs = mRestartDueMs
        }

        mRestartDeferrals++
        Utils.postDelayed(mRestartEngine, delayMs.toLong())
        mRestartDueMs = nowMs + delayMs
    }

    /**
     * Force load and play!
     */
    private fun loadVideo(item: Video?) {
        if (getPlayer() != null && item != null) {
            mPlaylist.setCurrent(item)
            getPlayer()!!.setVideo(item)
            getPlayer()!!.resetPlayerState()
            loadFormatInfo(item)
        }
    }

    /**
     * Force load suggestions.
     */
    private fun loadSuggestions(item: Video?) {
        if (getPlayer() == null) {
            return
        }

        if (item != null) {
            mPlaylist.setCurrent(item)
            getPlayer()!!.setVideo(item)
            mSuggestionsController?.loadSuggestions(item)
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
        val next = if (current.nextMediaItem != null) mSuggestionsController?.getNext() else null

        if (next != null) {
            openVideoInt(next, trigger)
        } else if (!current.isSynced) { // Maybe there's nothing left. E.g. when casting from phone
            val isNextButton = VideoStart.TRIGGER_NEXT == trigger
            val by = if (isNextButton) Plays.METADATA_NEXT else Plays.METADATA_END
            // Of the load before this one, if it failed
            val error = mSuggestionsController?.getMetadataError()

            mSuggestionsController?.requestMetadata(current, by)
            Plays.onNextWait(by)
            val context = getContext()

            if (context != null) {
                MessageHelpers.showMessage(
                    context, if (error != null) context.getString(R.string.msg_next_video_retry, error)
                    else context.getString(R.string.wait_data_loading)
                )
            }

            // Short videos next fix (suggestions aren't loaded yet). The Next button's opens it too, once known.
            Utils.removeCallbacks(mMetadataSync)

            if (isNextButton || isAtEnd()) {
                mNextWaitTrigger = trigger
                Utils.postDelayed(mMetadataSync, 1_000)
            }
        }
    }

    /**
     * Waiting for the next video (see waitMetadataSync): opened once its metadata says what it is, waited for while a load of it goes on
     * or is due, the user told why when none is (asked again till it gave up, see SuggestionsController#METADATA_RETRY_MS)
     */
    private fun pollNextVideo() {
        val current = getVideo() ?: return

        val next = mSuggestionsController?.getNext()

        if (next != null) {
            Plays.onNextWaitEnd(Plays.NEXT_WAIT_OPENED)
            openVideoInt(next, mNextWaitTrigger)
        } else if (current.isSynced) {
            // Nothing plays next (e.g. its suggestions are hidden): it stays, as with its metadata loaded before the end
            Plays.onNextWaitEnd(Plays.NEXT_WAIT_NONE)
        } else if (mSuggestionsController?.isMetadataPending() == true) {
            Utils.postDelayed(mMetadataSync, 1_000)
        } else {
            val error = mSuggestionsController?.getMetadataError()
            val ofRow = getNextOfRow(current)

            if (ofRow != null) {
                // What YouTube plays next never came: the card after the video in the row it was opened from plays instead of nothing.
                // YA5NJ51X: every /next refused for two days (Google's "automated queries" page), no autoplay, and Next did nothing.
                Plays.onNextWaitEnd(Plays.NEXT_WAIT_ROW)
                openVideoInt(ofRow, mNextWaitTrigger)
                return
            }

            Plays.onNextWaitEnd(Plays.NEXT_WAIT_GAVE_UP)
            val context = getContext()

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
        val group = current.getGroup() ?: return null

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
        val player = getPlayer() ?: return false
        return isEnded() || Math.abs(player.getDurationMs() - player.getPositionMs()) < 100
    }

    private fun loadFormatInfo(video: Video) {
        if (getPlayer() == null) {
            return
        }

        resetPickedClient(video)
        resetLiveClientSwitch(video)
        applyKnownClientPick(video)
        // Fix no progress on next video (the engine may still buffering a bit)
        //getPlayer().showProgressBar(true);
        Utils.post(mShowProgressBar)
        disposeActions()
        // Its own next video, or the same one fetched again (e.g. a reload dropped it, see FormatInfoWrapper#invalidateCache)
        setNextPrefetchVideoId(null)

        if (mPrefetchedFormatInfo == null || !Helpers.equals(video.videoId, mPrefetchVideoId)) {
            VideoStarts.onFetch(video.videoId) // a prefetch was timed when it started
            mFormatsAskedMs = System.currentTimeMillis()
        } else {
            mFormatsAskedMs = mPrefetchAskedMs
        }

        mFormatInfoAction = takeFormatInfoObserve(video)
            .subscribe(
                { processFormatInfo(it) },
                { error ->
                    getPlayer()?.showProgressBar(false)
                    showPoTokenNetworkFailure()
                    mErrorFixerController?.runFormatErrorAction(error)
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
        if (YouTubeServiceManager.instance().isPoTokenToMake()) {
            return
        }

        VideoStarts.onFetch(videoId)
        mPrefetchAskedMs = System.currentTimeMillis()
        // Cached: its fetch isn't disposed with the load, which waits for it rather than fetching again
        val prefetched = getFormatInfoObserve(videoId).cache()
        mPrefetchedFormatInfo = prefetched
        mPrefetchVideoId = videoId
        RxHelper.execute(prefetched, { }) // the load handles the error
    }

    /**
     * The formats fetched while the engine started, once. A reload of the video fetches them again.
     */
    private fun takeFormatInfoObserve(video: Video): Observable<MediaItemFormatInfo> {
        val prefetched = if (Helpers.equals(video.videoId, mPrefetchVideoId)) mPrefetchedFormatInfo else null

        mPrefetchedFormatInfo = null
        mPrefetchVideoId = null

        // Delivered after the load returns, like a fetch: a prefetch that's done (e.g. its formats were cached) would otherwise reach
        // the player inside onEngineInitialized, before the other controllers have had theirs
        return if (prefetched != null) prefetched.observeOn(AndroidSchedulers.mainThread()) else getFormatInfoObserve(video.videoId)
    }

    /**
     * The player waits for them: not queued behind the pool's other tasks (see MediaServiceManager#getFormatInfoObserveNow)
     */
    private fun getFormatInfoObserve(videoId: String?): Observable<MediaItemFormatInfo> =
        MediaServiceManager.getFormatInfoObserveNow(videoId)

    private fun processFormatInfo(formatInfo: MediaItemFormatInfo) {
        val player = getPlayer() ?: return
        val video = getVideo() ?: return

        var bgImageUrl: String? = null

        VideoStarts.onFormats(video.videoId, getClientName(formatInfo), formatInfo.createdTimeMs)
        // Before the video takes its formats' live state (see Video#sync): whether it was listed live
        VideoStarts.onLiveState(
            video.videoId,
            VideoStarts.describeLiveState(formatInfo.isLive, formatInfo.isLiveContent, video.isLive)
        )
        VideoStarts.onClientReason(video.videoId, describeClientReason(video.videoId, getClientName(formatInfo)))
        video.sync(formatInfo)

        // Of the formats before, the same video's (e.g. a reload's) or another's
        val previousClient = getFormatClient()
        mFormatVideoId = video.videoId
        mFormatClient = getClientName(formatInfo)
        forgetFailedClientPick(video, previousClient, mFormatClient)
        mFormatProtocol = null
        setStreamsExpireTime(formatInfo)
        showPickedClientFallback(formatInfo)
        showPoTokenNetworkFailure()
        // Fetched again from another client: the start goes on (see VideoStarts#onFetch)
        var isRefetched = false

        // Before the others read the subtitles: the ones another client was asked for when the client's answer had none
        mSubtitlesLookupController?.onFormatInfo(video, formatInfo, mFormatClient)
        // The "Original language" subtitle row's language (see PlayerUIController#addOriginalOption)
        mPlayerUIController?.onFormatInfo(video, formatInfo)
        VideoStarts.timeOpenStep(VideoStarts.STAGE_CENSORED_WORDS, null) {
            mCensoredWordsController?.onFormatInfo(video, formatInfo)
        }
        mSecondSubtitlesController?.onFormatInfo(video, formatInfo)
        VideoStarts.timeOpenStep(VideoStarts.STAGE_END_SCREEN, null) {
            mEndScreenController?.onFormatInfo(video, formatInfo)
        }

        // Fix stretched video for a couple milliseconds (before the onVideoSizeChanged gets called)
        applyAspectRatio(formatInfo)

        if (formatInfo.paidContentText != null && getSponsorBlockData().isPaidContentNotificationEnabled()) {
            MessageHelpers.showMessage(getContext(), formatInfo.paidContentText)
        }

        if (formatInfo.isUnplayable) {
            val failure = newFailure(PlayerFailure.KIND_UNPLAYABLE, formatInfo)

            if (isEmbedPlayer()) {
                failure.action("finish_embed").record()
                player.finish()
                return
            }

            failure.action("load_next_video").record()

            player.setTitle(formatInfo.playabilityReason)
            player.showProgressBar(false)
            mSuggestionsController?.loadSuggestions(getVideo())
            bgImageUrl = getVideo()?.getBackgroundUrl()

            // 18+ video or the video is hidden/removed
            player.showOverlay(true)
            loadNextVideo(5_000)

            //if (formatInfo.isUnknownError()) { // the bot error or the video not available
            //    scheduleRebootAppTimer(5_000);
            //} else { // 18+ video or the video is hidden/removed
            //    scheduleNextVideoTimer(5_000);
            //}
        } else if (acceptAdaptiveFormats(formatInfo) && formatInfo.containsSabrFormats()) {
            Log.d(TAG, "Loading video in sabr format...")
            mFormatProtocol = PlayerFailure.PROTOCOL_SABR
            player.openSabr(formatInfo)
        } else if (acceptAdaptiveFormats(formatInfo) && formatInfo.containsDashFormats()) {
            Log.d(TAG, "Loading regular video in dash format...")

            if (formatInfo.hasExtendedHlsFormats() && isHlsMergeAllowed() && !hasNativePremiumFormats(formatInfo)) {
                mFormatProtocol = PlayerFailure.PROTOCOL_DASH + "+" + PlayerFailure.PROTOCOL_HLS
                player.openMerged(formatInfo, formatInfo.hlsManifestUrl!!)
            } else {
                mFormatProtocol = PlayerFailure.PROTOCOL_DASH
                player.openDash(formatInfo)
            }
        } else if (acceptDashLive(formatInfo)) {
            Log.d(TAG, "Loading live video (current or past live stream) in dash format...")
            mFormatProtocol = PlayerFailure.PROTOCOL_DASH_LIVE
            player.openDashUrl(formatInfo.dashManifestUrl!!)
        } else if (formatInfo.isLive && formatInfo.containsHlsUrl()) {
            Log.d(TAG, "Loading live video (current or past live stream) in hls format...")
            mFormatProtocol = PlayerFailure.PROTOCOL_HLS
            player.openHlsUrl(formatInfo.hlsManifestUrl!!)
        } else if (formatInfo.containsUrlFormats()) {
            Log.d(TAG, "Loading url list video. This is always LQ...")
            mFormatProtocol = PlayerFailure.PROTOCOL_URL_LIST
            player.openUrlList(formatInfo.createUrlList() ?: emptyList())
        } else {
            Log.d(TAG, "Empty format info received. Seems future live translation. No video data to pass to the player.")
            val failure = newFailure(PlayerFailure.KIND_EMPTY_FORMATS, formatInfo)
            addMediaDetails(failure, formatInfo)

            if (isLiveClientToSwitch(formatInfo)) {
                // The client says the live stream plays and has nothing to play it from (e.g. TV for some music channels): the same
                // client again would say the same
                failure.action("switch_next_client_now").action("reload_video").record()
                MessageHelpers.showLongMessage(
                    getContext(),
                    getContext()!!.getString(R.string.msg_live_no_media, mFormatClient ?: "YouTube")
                )
                YouTubeServiceManager.instance().switchNextClientNow()
                reloadVideo(0, failure.kind)
                isRefetched = true
            } else {
                // Not started yet: a reload when it does is all there is to do
                if (!isUpcoming(formatInfo)) {
                    failure.action("reload_video").record()
                } else {
                    VideoStarts.onUpcoming(video.videoId)
                }

                val reason = formatInfo.playabilityReason
                player.setTitle(reason ?: getContext()!!.getString(R.string.msg_no_media_retry))
                player.showProgressBar(false)
                mSuggestionsController?.loadSuggestions(getVideo())
                bgImageUrl = getVideo()?.getBackgroundUrl()
                player.showOverlay(true)
                reloadVideo(getEmptyFormatsReloadMs(formatInfo, System.currentTimeMillis()), failure.kind)
            }
        }

        // Where a live stream's segments begin, for its join (see VideoStateController#setLiveSegmentDurationUs): the manifest made of
        // the formats (SABR's, or DASH's) has one every segment duration from the start of its timeline. A DASH or HLS URL's isn't known.
        mVideoStateController?.let { stateController ->
            val isMadeOfFormats = PlayerFailure.PROTOCOL_SABR == mFormatProtocol || PlayerFailure.PROTOCOL_DASH == mFormatProtocol
            stateController.setLiveSegmentDurationUs(
                getVideo()?.videoId,
                if (formatInfo.isLive && isMadeOfFormats) formatInfo.segmentDurationUs.toLong() else -1L
            )
        }

        if (!isRefetched) {
            VideoStarts.onProtocol(mFormatProtocol) // none: the video isn't played
        }

        scheduleStreamsRefresh()

        if (mFormatProtocol != null) {
            mMembersSkips = 0 // one plays: the next run of members' videos is skipped again
        }

        // Their average bitrates, before the player's tracks are known (see FormatAttempts#onTracks)
        FormatAttempts.onFormats(if (mFormatProtocol != null) formatInfo.adaptiveFormats else null)
        FormatAttempts.onSource(mFormatClient, mFormatProtocol)
        FormatAttempts.onFormatsMade(formatInfo.createdTimeMs, mFormatsAskedMs)
        player.showBackground(bgImageUrl) // remove bg (if video playing) or set another bg
    }

    /**
     * Why the video's formats came from another client than the order's first (see VideoStarts#onClientReason), null when they came from
     * it
     */
    @Nullable
    private fun describeClientReason(@Nullable videoId: String?, @Nullable client: String?): String? {
        val order = MediaServiceData.instance().getClientOrder()

        if (videoId == null || client == null || order.isEmpty() || client == order[0]) {
            return null
        }

        if (client == getPickedClient()) {
            return "picked in the player"
        }

        if (videoId == mPendingPickVideoId && client == mPendingPick) {
            return "moved for the video"
        }

        // Moved for the video to another client, whose fetch gave nothing: which, and what it answered. KZT4NKF7 #14, V621CS34 #2: moved
        // to VISIONOS, the reload ran TV_SAMSUNG, and nothing said why not VISIONOS.
        if (videoId == mPendingPickVideoId && mPendingPick != null) {
            return "moved for the video to " + describeClientAttempt(videoId, mPendingPick!!)
        }

        if (client == VideoClientPicks.get(getContext(), videoId)) {
            return "remembered for the video"
        }

        // Tried after others: why those gave nothing
        val failed = ArrayList<String>()

        for (attempt in ClientAttempts.get(videoId)) {
            if (client != attempt.client && ClientAttempts.RESULT_OK != attempt.result && failed.size < 4) {
                failed.add(attempt.client.toString() + " " + attempt.result)
            }
        }

        // Since when and how it is the run's: its failure is found by them. With the clients YouTube's bot check put after the others
        // (see ServiceManager#describeClientsAtBotCheck): PQ34S8DM and GSBC0QCD read "the run's client" on VISIONOS and WEB, nothing
        // telling that TV was at the bot check.
        val botCheck = if (failed.isEmpty()) YouTubeServiceManager.instance().describeClientsAtBotCheck() else null
        val runClient = "the run's client" + RunClient.describe() + (if (botCheck != null) " (" + botCheck + ")" else "")

        return if (failed.isEmpty()) runClient else "after " + TextUtils.join(", ", failed)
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
        val client = mFormatClient
        val order = MediaServiceData.instance().getClientOrder()

        return client == null || order.isEmpty() || client == order[0] || client == getPickedClient()
    }

    /**
     * Of the video playing (or failing to): null when it has none yet
     */
    open fun getFormatClient(): String? = if (isFormatOfVideo()) mFormatClient else null

    /**
     * See PlayerFailure.PROTOCOL_ constants. Of the video playing (or failing to): null when it has none yet.
     */
    open fun getFormatProtocol(): String? = if (isFormatOfVideo()) mFormatProtocol else null

    /**
     * The formats the player has are of the video: they reached the player (see processFormatInfo). The video before's until then.
     */
    fun isFormatOfVideo(): Boolean {
        val video = getVideo()
        return video != null && mFormatVideoId != null && mFormatVideoId == video.videoId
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
        val video = getVideo() ?: return false

        if (!formatInfo.isLive || "OK" != formatInfo.playabilityStatus) {
            return false
        }

        if (!Helpers.equals(video.videoId, mLiveSwitchVideoId)) {
            mLiveSwitchVideoId = video.videoId
            mLiveClientSwitches = 0
        }

        val isToSwitch = ++mLiveClientSwitches <= MAX_LIVE_CLIENT_SWITCHES
        rememberLiveSwitches(video.videoId, isToSwitch)
        rememberLiveSwitches(formatInfo.channelId, isToSwitch)

        return isToSwitch
    }

    private fun rememberLiveSwitches(@Nullable id: String?, isToSwitch: Boolean) {
        if (id == null) {
            return
        }

        if (isToSwitch) {
            mLiveSwitches[id] = mLiveClientSwitches
        } else {
            mLiveSwitches.remove(id) // none of them had it
        }
    }

    /**
     * What the formats had, of the ones the player plays from: a live stream's answer may have none of them
     */

    /**
     * Of the video playing: its formats are fetched again, asked of the client first and of the order's others after it, and it plays
     * on from where it is. For this video only: another one plays on the order of the settings (see resetPickedClient).
     *
     * @param client e.g. WEB, one of the order's (see MediaServiceData#getClientOrder)
     */
    fun pickClient(client: String?) {
        val video = getVideo()

        if (getPlayer() == null || video == null || video.videoId == null || client == null) {
            return
        }

        mPickedClient = client
        mPickedClientVideoId = video.videoId
        mIsPickedClientFallbackShown = false
        YouTubeServiceManager.instance().pickClient(video.videoId, client)
        reloadVideo(0, VideoStart.REASON_PICK_CLIENT)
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
        val video = getVideo()

        if (video == null || video.videoId == null) {
            return null
        }

        val order = MediaServiceData.instance().getClientOrder()
        val index = order.indexOf(getFormatClient())

        if (order.size < 2 || index < 0) {
            return null
        }

        val next = getNextClient(order, index) { client ->
            YouTubeServiceManager.instance().isClientAtBotCheck(client) || isRefusedForVideo(video.videoId, client)
        }
        mPendingPick = next
        mPendingPickVideoId = video.videoId
        YouTubeServiceManager.instance().pickClient(video.videoId, next)
        mKnownPickVideoId = video.videoId
        mKnownPickClient = null

        return next
    }

    /**
     * The client the video's formats came from is one a fix moved it to in this opening (see pickNextClientForVideo), not yet played
     * there: the error fixer goes on from it for this video (see ErrorFixerController#applyAttestationWallSwitch)
     */
    open fun isMovedForVideo(): Boolean {
        val video = getVideo()
        val client = getFormatClient()

        return video != null && client != null && client == mPendingPick && Helpers.equals(video.videoId, mPendingPickVideoId)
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
        val video = getVideo()
        val client = getFormatClient()

        if (video == null || video.videoId == null || client == null) {
            return null
        }

        val order = MediaServiceData.instance().getClientOrder()

        // The order's first is the run's as much as the video's
        if (order.isNotEmpty() && client == order[0]) {
            return null
        }

        val isPickedInPlayer = client == getPickedClient()
        val isRemembered = client == mKnownPickClient && video.videoId == mKnownPickVideoId

        if (!isPickedInPlayer && !isRemembered) {
            return null
        }

        Log.d(TAG, String.format("%s failed on %s, the video's own client: asked of the order's clients again", video.videoId, client))
        mKnownPickClient = null
        VideoClientPicks.forget(getContext(), video.videoId)
        YouTubeServiceManager.instance().clearPickedClient()
        // The formats kept are the dropped client's, and the reload would take them again (the service drops them when a client is
        // picked, see FormatInfoWrapper#pickClient, not when the pick is cleared): the same client, the same failure, and its fix the
        // run's
        YouTubeServiceManager.instance().invalidateFormatCache()

        return client
    }

    /**
     * The video's stream was refused by the client's server (HTTP 401/403, see ErrorFixerController): that client isn't the next one for
     * it for a while (see isRefusedForVideo), whatever moves it next
     */
    fun onClientRefused(@Nullable client: String?) {
        val video = getVideo()

        if (video == null || video.videoId == null || client == null) {
            return
        }

        if (video.videoId != mRefusedVideoId) {
            mRefusedVideoId = video.videoId
            mRefusedClients.clear()
        }

        mRefusedClients[client] = SystemClock.elapsedRealtime()
    }

    /**
     * The client's server refused the video in the last REFUSED_CLIENT_MS (see onClientRefused): a move of the video to the next client
     * passes over it. D4F2MAZ4 #7, #11, #14: VISIONOS's live DASH answered 403 and the user's pick of it was dropped, then a 503 of TV's
     * HLS 46 s later moved the video to VISIONOS again, which answered 403 again, 32 s on.
     */
    private fun isRefusedForVideo(videoId: String?, client: String): Boolean {
        val refusedMs = if (videoId == mRefusedVideoId) mRefusedClients[client] else null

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
        if (video == null || mPendingPick == null || !Helpers.equals(video.videoId, mPendingPickVideoId)
            || mPendingPick != getFormatClient()
        ) {
            return
        }

        VideoClientPicks.remember(getContext(), video.videoId, mPendingPick)
        mPendingPick = null
        mPendingPickVideoId = null
    }

    /**
     * The video stopped at the attestation wall on the client its formats came from (see ErrorFixerController#countWallSwitch): what it
     * played there was the server's grace period, not the client playing it. Not remembered for it, nor confirmed when it plays there
     * again. A remembered pick the error fixer moves on from is forgotten when the next formats come (see forgetFailedClientPick), but
     * stopped at the wall, none come: it would be asked first for a week, signed in too (97Z1YWD3).
     */
    fun forgetWallClientPick() {
        val video = getVideo()
        val client = getFormatClient()

        if (video == null || video.videoId == null || client == null) {
            return
        }

        if (client == mPendingPick && video.videoId == mPendingPickVideoId) {
            mPendingPick = null
            mPendingPickVideoId = null
        }

        if (client == VideoClientPicks.get(getContext(), video.videoId)) {
            Log.d(TAG, String.format("%s stopped at the attestation wall on %s: not asked first again", video.videoId, client))
            VideoClientPicks.forget(getContext(), video.videoId)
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
        if (videoId == null || client == null || videoId == mPickedClientVideoId) {
            return
        }

        val remembered = VideoClientPicks.get(getContext(), videoId)

        if (remembered == null || remembered == client) {
            return
        }

        if (remembered == previousClient || hasFailedOn(videoId, remembered)) {
            Log.d(TAG, String.format("%s was moved to %s before, which failed it: asked of the order's clients again", videoId, remembered))
            VideoClientPicks.forget(getContext(), videoId)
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
        if (videoId == null || videoId == mKnownPickVideoId) {
            return
        }

        mKnownPickVideoId = videoId
        mKnownPickClient = null

        if (videoId == mPickedClientVideoId) {
            return
        }

        val client = VideoClientPicks.get(getContext(), videoId)

        if (client != null && MediaServiceData.instance().getClientOrder().contains(client)) {
            Log.d(TAG, String.format("%s was moved to %s before: asked of it first", videoId, client))
            YouTubeServiceManager.instance().pickClient(videoId, client)
            mKnownPickClient = client
        }
    }

    /**
     * Picked for the video playing (see pickClient), null for none
     */
    @Nullable
    fun getPickedClient(): String? {
        val video = getVideo()

        return if (video != null && Helpers.equals(video.videoId, mPickedClientVideoId)) mPickedClient else null
    }

    /**
     * Another video than the one a client was picked for: the order's clients again, from the next one
     */
    private fun resetPickedClient(video: Video) {
        if (mPickedClientVideoId == null || Helpers.equals(video.videoId, mPickedClientVideoId)) {
            return
        }

        mPickedClient = null
        mPickedClientVideoId = null
        YouTubeServiceManager.instance().clearPickedClient()
    }

    /**
     * The client picked for the video didn't give the formats (it can't play it, or failed and was switched past): said once, with the
     * one that did. Not when none could: the player's title says why (see processFormatInfo).
     */
    private fun showPickedClientFallback(formatInfo: MediaItemFormatInfo) {
        val picked = getPickedClient()

        if (picked == null || picked == mFormatClient || formatInfo.isUnplayable || mIsPickedClientFallbackShown) {
            return
        }

        mIsPickedClientFallbackShown = true
        MessageHelpers.showLongMessage(
            getContext(), getContext()!!.getString(R.string.msg_client_fallback, picked, mFormatClient ?: "YouTube")
        )
    }

    /**
     * A poToken's make couldn't connect, e.g. "TLS failed (www.google.com)" (see ServiceManager#takePoTokenNetworkFailure): said once a
     * run for each failure, the fetch or its warm-up's. N888ND4C: BotGuard's interpreter, from www.google.com, failed TLS for 5 days, each
     * start waited for it, and only the starts' timings said so. It isn't made again for a while (see PoTokenBackoff).
     */
    private fun showPoTokenNetworkFailure() {
        val failure = YouTubeServiceManager.instance().takePoTokenNetworkFailure()

        if (failure == null || getContext() == null || !sToldPoTokenFailures.add(failure)) {
            return
        }

        MessageHelpers.showLongMessage(getContext(), getContext()!!.getString(R.string.msg_potoken_network_failure, failure))
        // Told in the start's record too (see VideoStarts#onNotice)
        val video = getVideo()
        VideoStarts.onNotice(if (video != null) video.videoId else null, "poToken: " + failure)
    }

    /**
     * Another video than the live stream the client was switched for: the first client again, or the switch would stay for all that's
     * played till the app restarts, without what that client has (e.g. being signed in)
     */
    private fun resetLiveClientSwitch(video: Video) {
        if (mLiveSwitchVideoId != null && !Helpers.equals(video.videoId, mLiveSwitchVideoId)) {
            mLiveSwitchVideoId = null
            mLiveClientSwitches = 0
            YouTubeServiceManager.instance().resetClient()
        }

        if (mLiveSwitchVideoId == null) {
            applyKnownLiveSwitches(video)
        }
    }

    /**
     * A live stream, or one of a channel, the first client had nothing for in this run: straight to the client that came after, without
     * the fetch and the message. Only for those: the first client has what others don't (e.g. being signed in).
     */
    private fun applyKnownLiveSwitches(video: Video) {
        var switches = mLiveSwitches[video.videoId]

        if (switches == null && video.isLive && video.channelId != null) {
            switches = mLiveSwitches[video.channelId]
        }

        if (switches == null) {
            return
        }

        mLiveSwitchVideoId = video.videoId
        mLiveClientSwitches = switches

        for (i in 0 until switches) {
            YouTubeServiceManager.instance().switchNextClientNow()
        }
    }

    /**
     * Of a video that has no formats to play
     */
    private fun newFailure(kind: String, formatInfo: MediaItemFormatInfo): PlayerFailure {
        val video = getVideo()

        return addPickedClient(
            PlayerFailure.create(getContext()!!, kind)
                .video(video)
                .embed(isEmbedPlayer())
                .source(mFormatClient, null)
                .playability(formatInfo.playabilityStatus, formatInfo.playabilityReason)
                .clientAttempts(if (video != null) ClientAttempts.get(video.videoId) else null)
        )
    }

    /**
     * The client picked in the player for the video, when there's one (see pickClient): its attempt comes first, not the order's
     */
    fun addPickedClient(failure: PlayerFailure): PlayerFailure {
        val picked = getPickedClient()

        if (picked != null) {
            failure.detail("pickedClient", picked)
        }

        // Moved for the video to a client that didn't run (its fetch gave nothing): which, and what it answered, e.g. "VISIONOS http_403"
        // (KZT4NKF7 #14, V621CS34 #2: the failures after the move were TV_SAMSUNG's, and nothing said why not VISIONOS)
        val video = getVideo()

        if (video != null && video.videoId != null && video.videoId == mPendingPickVideoId && mPendingPick != null
            && isFormatOfVideo() && mPendingPick != mFormatClient
        ) {
            failure.detail("movedClientFailed", describeClientAttempt(video.videoId!!, mPendingPick!!))
        }

        return failure
    }

    /**
     * The client's last attempt at the video, e.g. "VISIONOS http_403", "VISIONOS unplayable", "VISIONOS not asked" for none
     */
    private fun describeClientAttempt(videoId: String, client: String): String {
        var result: String? = null

        for (attempt in ClientAttempts.get(videoId)) {
            if (client == attempt.client) {
                result = attempt.result
            }
        }

        return client + " " + (result ?: "not asked")
    }

    /**
     * @param reason why, for the start it makes (see VideoStart#reason): e.g. the kind of failure the error fixer acted on
     */
    open fun reloadVideo(delayMs: Int, @Nullable reason: String?) {
        mNextReloadReason = reason
        reloadVideo(delayMs)
    }

    /**
     * With the reason told for it (see #reloadVideo(int, String)), none otherwise
     */
    open fun reloadVideo(delayMs: Int) {
        val reason = mNextReloadReason
        mNextReloadReason = null
        // Another reload asked for takes its place (see Utils#postDelayed): a wait's only when asked as one, and posted
        val isWait = mIsNextReloadWait
        mIsNextReloadWait = false
        mIsReloadWait = false

        val player = getPlayer() ?: return

        if (player.isEngineInitialized()) {
            Log.d(TAG, "Reloading the video...")
            mReloadReason = reason
            Utils.postDelayed(mReloadVideo, delayMs.toLong())

            if (delayMs >= 0) { // posted (see Utils#postDelayed)
                mReloadDueMs = SystemClock.elapsedRealtime() + delayMs
                mIsReloadWait = isWait
            }
        }
    }

    private fun loadNextVideo(delayMs: Int) {
        val player = getPlayer() ?: return

        if (player.isEngineInitialized()) {
            Log.d(TAG, "Starting the next video...")
            Utils.postDelayed(mLoadNext, delayMs.toLong())
        }
    }

    /**
     * @param delayMs e.g. longer each time a restart didn't help (see ErrorFixerController)
     * @param reason why, for the start it makes (see VideoStart#reason): e.g. the kind of failure the error fixer acted on
     */
    open fun restartEngine(delayMs: Int, @Nullable reason: String?) {
        mNextRestartReason = reason
        restartEngine(delayMs)
    }

    /**
     * With the reason told for it (see #restartEngine(int, String)), none otherwise
     */
    open fun restartEngine(delayMs: Int) {
        val reason = mNextRestartReason
        mNextRestartReason = null

        if (getPlayer() != null) {
            Log.d(TAG, "Restarting the engine...")
            mRestartReason = reason
            // Asked for again: the one the keys put off before is this one now
            mRestartFirstDueMs = -1
            mRestartDeferrals = 0
            Utils.postDelayed(mRestartEngine, delayMs.toLong())

            if (delayMs >= 0) { // posted (see Utils#postDelayed)
                mRestartDueMs = SystemClock.elapsedRealtime() + delayMs
            }
        }
    }

    /**
     * A reload of the video or a restart of the engine was asked for and hasn't run yet: the player it replaces may still fail on its
     * way out (see ErrorFixerController#runEngineErrorAction)
     */
    fun isFixPending(): Boolean {
        val nowMs = SystemClock.elapsedRealtime()

        return mReloadDueMs >= 0 && nowMs < mReloadDueMs || mRestartDueMs >= 0 && nowMs < mRestartDueMs
    }

    /**
     * A reload at the end of a wait for the network or for a stalled load to go on (see ErrorFixerController#reloadLater): dropped when
     * the video plays before it (see cancelWaitReload)
     */
    fun reloadVideoAfterWait(delayMs: Int, @Nullable reason: String?) {
        mIsNextReloadWait = true
        reloadVideo(delayMs, reason)
    }

    /**
     * The video plays: the reload asked for at the end of a wait (see reloadVideoAfterWait) would only start it over. DQCZYZHS #47: a
     * 30 s wait's reload ran 14 s after the video played again, and restarted it.
     *
     * @return whether one was dropped
     */
    fun cancelWaitReload(): Boolean {
        if (!mIsReloadWait || mReloadDueMs < 0) {
            return false
        }

        Utils.removeCallbacks(mReloadVideo)
        mReloadDueMs = -1
        mIsReloadWait = false

        return true
    }

    /**
     * A reload asked for later (e.g. a network wait's, see ErrorFixerController#onNetworkReturned) runs now, its reason kept
     *
     * @return whether one was waiting
     */
    open fun runPendingReloadNow(): Boolean {
        val nowMs = SystemClock.elapsedRealtime()

        if (mReloadDueMs < 0 || nowMs >= mReloadDueMs) {
            return false
        }

        Utils.postDelayed(mReloadVideo, 0)
        mReloadDueMs = nowMs

        return true
    }

    /**
     * What a reload or an engine restart asked for would reload isn't there any more (e.g. the live stream it was for ended, see
     * ErrorFixerController#checkLiveEnd): not run
     */
    open fun cancelPendingFixes() {
        Utils.removeCallbacks(mReloadVideo, mRestartEngine)
        mReloadDueMs = -1
        mIsReloadWait = false
        mRestartDueMs = -1
        mRestartFirstDueMs = -1
        mRestartDeferrals = 0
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
            mStartVideo = item
            mStartTrigger = trigger

            if (!isEmbedPlayer()) { // a card's preview isn't timed
                VideoStarts.start(item.videoId, trigger)
            }

            // NOTE: Next clicked: instant playback even a mix
            // NOTE: Bypass PIP fullscreen on next caused by startView
            getMainController()?.onNewVideo(item)
            //getPlayer().showOverlay(true);
        } else {
            VideoActionPresenter.instance(getContext()).apply(item)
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
        val startVideo = mStartVideo
        val isStartedAsNext = video != null && startVideo != null && Helpers.equals(video.videoId, startVideo.videoId)
                && Helpers.equalsAny(mStartTrigger, VideoStart.TRIGGER_AUTOPLAY, VideoStart.TRIGGER_NEXT)

        if (getPlayer() == null || video == null || !isStartedAsNext) {
            return false
        }

        // Skipped already, before its metadata said what's next: it has now
        val isPending = isMembersSkipPending(video)
        mMembersSkipVideoId = null

        if (!isPending && mMembersSkips >= MAX_MEMBERS_SKIPS) {
            return false
        }

        val hasNext = mSuggestionsController?.getNext() != null

        // Nothing to play instead (e.g. its suggestions are hidden too): it stays
        if (!hasNext && (isPending || video.isSynced)) {
            return false
        }

        if (!isPending) {
            mMembersSkips++
        }

        if (hasNext) {
            loadNext(VideoStart.TRIGGER_AUTOPLAY)
        } else {
            mMembersSkipVideoId = video.videoId
            mSuggestionsController?.loadSuggestions(video)
        }

        return true
    }

    /**
     * Skipped before its metadata loaded, which says what's next (see skipMembersVideo)
     */
    fun isMembersSkipPending(@Nullable video: Video?): Boolean =
        video != null && mMembersSkipVideoId != null && mMembersSkipVideoId == video.videoId

    private fun isActionsRunning(): Boolean = RxHelper.isAnyActionRunning(mFormatInfoAction)

    private fun disposeActions() {
        MediaServiceManager.instance().disposeActions()
        RxHelper.disposeActions(mFormatInfoAction, mMusicAutoplayAction, mRefreshStreamsAction)
        Utils.removeCallbacks(mReloadVideo, mLoadNext, mRestartEngine, mMetadataSync, mPrefetchNext, mRefreshStreams, mStopEndedLive)
        mReloadDueMs = -1
        mIsReloadWait = false
        mRestartDueMs = -1
        mRestartFirstDueMs = -1
        mRestartDeferrals = 0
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
        if (getPlayer() == null) {
            return
        }

        val video = getVideo()
        // Fix simultaneous videos loading (e.g. when playback ends and user opens new video)
        if (video == null || isActionsRunning()) {
            return
        }

        var mode = playbackMode

        if (isEmbedPlayer()) {
            mode = PlayerConstants.PLAYBACK_MODE_CLOSE
        } else if (isNextVideoMode(video, mode) && MusicAutoplayManager.isMusicVideo(getContext(), video)) {
            applyMusicPlaybackMode(video, mode)
            return
        }

        applyPlaybackModeInt(video, mode)
    }

    private fun applyPlaybackModeInt(video: Video, playbackMode: Int) {
        val step = getEndStep(video, playbackMode)

        if (step == END_NEXT) {
            loadNext(VideoStart.TRIGGER_AUTOPLAY)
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
                if (Build.VERSION.SDK_INT <= 19) {
                    // Fix frozen image on Android 4
                    restartEngine(VideoStart.REASON_REPEAT)
                } else if (!getPlayer()!!.containsMedia()) {
                    // An error ended it (see ErrorFixerController): a seek doesn't play an idle player. Reloaded from its start.
                    getStateService().save(State(video, 0L, getPlayer()!!.getDurationMs(), getPlayer()!!.getSpeed()))
                    reloadVideo(VideoStart.REASON_REPEAT)
                } else {
                    getPlayer()!!.setPositionMs(0)
                }
            }
            PlayerConstants.PLAYBACK_MODE_CLOSE -> {
                // Close player if suggestions not shown
                val dialog = getAppDialogPresenter()
                if (!getPlayer()!!.isSuggestionsShown() && (!dialog.isDialogShown() || dialog.isOverlay())) {
                    dialog.closeDialog()
                    getPlayer()!!.finishReally()
                }
            }
            PlayerConstants.PLAYBACK_MODE_PAUSE -> {
                // Stop player after each video.
                stopPlayback()
            }
            PlayerConstants.PLAYBACK_MODE_LIST -> {
                // The end of the playlist
                //restartPlaylistIfNeeded();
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
                val group = video.getGroup()
                // stop after first
                if (group != null && group.indexOf(video) != 0) END_PREVIOUS else END_STAY
            } else END_NEXT
        }
        PlayerConstants.PLAYBACK_MODE_ALL, PlayerConstants.PLAYBACK_MODE_SHUFFLE -> END_NEXT
        // Except when playing from queue
        PlayerConstants.PLAYBACK_MODE_CLOSE, PlayerConstants.PLAYBACK_MODE_PAUSE ->
            if (hasQueuedNext() && !getPlayerTweaksData().isQueueRespectsPlaybackMode()) END_NEXT else END_STAY
        // if video has a playlist load next
        PlayerConstants.PLAYBACK_MODE_LIST -> if (video.hasNextPlaylist() || mPlaylist.getNext() != null) END_NEXT else END_STAY
        else -> END_STAY
    }

    /**
     * The video played next (the queue's first, see SuggestionsController#getNext) is of the queue after this one, added to it and not
     * played yet (see Video#isQueued). The queue keeps the videos played too: after Previous, its next one is the video played after it,
     * and Close and Pause after each video played it on.
     */
    private fun hasQueuedNext(): Boolean {
        val next = mSuggestionsController?.getNext()
        return next != null && next.isQueued && mPlaylist.containsAfterCurrent(next)
    }

    /**
     * The video is played: of the videos played before now, no longer one waiting in the queue (see Video#isQueued). The queue's own
     * object too, when another of the same video was opened (e.g. its card in the suggestions).
     */
    private fun unqueue(item: Video) {
        item.isQueued = false

        for (video in mPlaylist.getAll()) {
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
        val next = mSuggestionsController?.getNext()
        // Not ended when it's the Next button of the child mode (see onNextClicked)
        val isEnded = isEnded()

        RxHelper.disposeActions(mMusicAutoplayAction)
        mMusicAutoplayAction = RxHelper.execute(
            VideoCategoryManager.instance(getContext()).resolveVideos(Collections.singletonList(next?.videoId)),
            null,
            { onNextVideoResolved(video, isEnded, playbackMode) },
            { onNextVideoResolved(video, isEnded, playbackMode) }
        )
    }

    private fun onNextVideoResolved(video: Video, isEnded: Boolean, playbackMode: Int) {
        // Another video was opened, or the user went on with this one meanwhile
        if (getPlayer() == null || video != getVideo() || (isEnded && !isEnded())) {
            return
        }

        // The next video may have changed meanwhile (e.g. added to the queue)
        val mode = if (!isNextMusic()) {
            Log.d(TAG, "Music autoplay: the next video isn't music, the playback mode of the other videos applies")
            getPlayerData().playbackMode
        } else playbackMode

        applyPlaybackModeInt(video, mode)
    }

    /**
     * The category of the next video is known, and it's music (see applyMusicPlaybackMode)
     */
    private fun isNextMusic(): Boolean {
        val next = mSuggestionsController?.getNext()

        return next != null && VideoCategoryManager.instance(getContext()).isMusic(next.videoId)
    }

    /**
     * The video the end of this one opens by itself, as applyPlaybackMode decides it now: null for none (e.g. it repeats, stops after
     * it, or nothing's known to come next yet). A music video with Music autoplay goes on in the mode of the music videos only to
     * music, with the category of the next video known by now (see resolveMusicCategory). Not an embed's: it's a card's preview.
     */
    @Nullable
    private fun getVideoAtEnd(): Video? {
        val video = getVideo()

        if (video == null || isEmbedPlayer()) {
            return null
        }

        var playbackMode = getPlaybackMode()

        if (isNextVideoMode(video, playbackMode) && MusicAutoplayManager.isMusicVideo(getContext(), video) && !isNextMusic()) {
            playbackMode = getPlayerData().playbackMode
        }

        return when (getEndStep(video, playbackMode)) {
            END_NEXT -> mSuggestionsController?.getNext()
            END_PREVIOUS -> mSuggestionsController?.getPrevious()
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
        Utils.removeCallbacks(mPrefetchNext)

        val player = getPlayer()
        val video = getVideo()

        if (player == null || video == null || video.isLive || !player.isPlaying()) {
            return
        }

        val durationMs = player.getDurationMs()

        if (durationMs <= 0) {
            return
        }

        val speed = if (player.getSpeed() > 0) player.getSpeed() else 1.0f
        val positionMs = player.getPositionMs()
        var endMs = durationMs
        // A skip that runs to the end ends the video where it begins (SponsorBlock's outro, its credits): the lead is of that. BPK85E69
        // _WGVY3EIX2M: the video before skipped from 27:45 to 28:05.5 of 28:05.6, past the point 20 s before its end, so the prefetch
        // began 0.1 s before it ended, and the autoplay waited 1.1 s for it.
        val skipFromMs = mSponsorBlockController?.getSkipToEndStartMs() ?: -1

        if (skipFromMs >= 0) {
            endMs = Math.min(endMs, Math.max(skipFromMs, positionMs))
        }

        val untilMs = ((endMs - positionMs - PREFETCH_BEFORE_END_MS) / speed).toLong()

        if (untilMs > 0) {
            Utils.postDelayed(mPrefetchNext, untilMs)
            return
        }

        prefetchNext(getVideoAtEnd())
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
        val video = getVideo()
        val nextVideoId = next?.videoId

        if (next == null || nextVideoId == null || !next.hasVideo() || next.isLive || next.isUpcoming || video == null
            || nextVideoId == video.videoId || nextVideoId == mNextPrefetchVideoId
            || RxHelper.isAnyActionRunning(mNextPrefetchAction) || !isPrefetchAllowed()
        ) {
            return
        }

        Log.d(TAG, String.format("Fetching the formats of the video the end opens: %s", nextVideoId))
        setNextPrefetchVideoId(nextVideoId)
        mNextPrefetchAction = RxHelper.execute(
            getPrefetchObserve(nextVideoId),
            null,
            { error -> Log.e(TAG, String.format("Can't fetch the formats of the next video: %s", error?.message)) },
            { prefetchNextIfNeeded() }
        )
    }

    private fun setNextPrefetchVideoId(@Nullable videoId: String?) {
        mNextPrefetchVideoId = videoId
        sNextPrefetchVideoId = videoId
    }

    @VisibleForTesting
    open fun isPrefetchAllowed(): Boolean = isPrefetchAllowedNow()

    @VisibleForTesting
    open fun getPrefetchObserve(videoId: String): Observable<Void> =
        YouTubeServiceManager.instance().getMediaItemService().prefetchFormatInfoObserve(videoId)

    /**
     * The mode goes on to the next video (the queue aside). The reverse order is the next video too outside a playlist or a channel.
     */
    private fun isNextVideoMode(video: Video, playbackMode: Int): Boolean =
        playbackMode == PlayerConstants.PLAYBACK_MODE_ALL || playbackMode == PlayerConstants.PLAYBACK_MODE_SHUFFLE ||
                (playbackMode == PlayerConstants.PLAYBACK_MODE_LIST && video.hasNextPlaylist()) ||
                (playbackMode == PlayerConstants.PLAYBACK_MODE_REVERSE_LIST &&
                        !(video.hasPlaylist() || video.belongsToChannelUploads() || video.belongsToChannel()))

    private fun isEnded(): Boolean {
        val player = getPlayer() ?: return false
        return player.getPositionMs() >= player.getDurationMs()
    }

    /**
     * Music autoplay: the current video is looked up when it's loaded, the next one with the metadata. The player button shows the mode
     * of the music videos once the current one is known to be music, and the end of the video doesn't wait for the next one.
     */
    private fun resolveMusicCategory(item: Video?) {
        val current = getVideo()

        if (item == null || current == null || !MusicAutoplayManager.isEnabled(getContext())) {
            return
        }

        // Not disposed with the video: the categories are kept for later
        RxHelper.execute(
            VideoCategoryManager.instance(getContext()).resolveVideos(Collections.singletonList(item.videoId)),
            {
                if (current != getVideo()) {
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
        val video = getVideo()

        val player = getPlayer() ?: return
        if (video == null) {
            return
        }

        player.setButtonState(
            R.id.action_repeat, if (video.finishOnEnded) PlayerConstants.PLAYBACK_MODE_CLOSE
            else MusicAutoplayManager.getPlaybackMode(getContext(), video)
        )
    }

    private fun stopPlayback() {
        if (getPlayer() == null) {
            return
        }

        val video = getVideo()

        // A live stream that ended (see ErrorFixerController#checkLiveEnd): sent to its live end and left prepared, its loader went on
        // asking for the segments past it, and their 404s and SABR backoffs were recorded as failures, with actions, after the end
        // (RFH1606Q #10-#12, #81, #110). Nothing is left to load: its player is stopped.
        if (video != null && video.isLive && video.isLiveEnd) {
            getPlayer()!!.setPlayWhenReady(false)
            getPlayer()!!.showSuggestions(true)
            // After the other controllers have had the end (e.g. its position saved, see VideoStateController#onPlayEnd)
            Utils.post(mStopEndedLive)
            return
        }

        getPlayer()!!.setPositionMs(getStopPositionMs())
        getPlayer()!!.setPlayWhenReady(false)
        getPlayer()!!.showSuggestions(true)
    }

    /**
     * The live stream that ended is left at its end with nothing loading (see stopPlayback). Not once it plays again.
     */
    private fun stopEndedLive() {
        val video = getVideo()
        val player = getPlayer()

        if (player == null || video == null || !video.isLive || !video.isLiveEnd || player.getPlayWhenReady()) {
            return
        }

        Log.d(TAG, String.format("The live stream ended: its player is stopped, nothing more to load: %s", video.videoId))
        mStoppedLiveVideoId = video.videoId
        player.resetPlayerState()
    }

    /**
     * Of a live stream that ended, stopped at its end (see stopEndedLive): its player has no media to play, a play loads it again, as
     * what the server has of it now
     */
    override fun onPlayClicked() {
        val video = getVideo()
        val player = getPlayer()

        if (player == null || video == null || mStoppedLiveVideoId == null || mStoppedLiveVideoId != video.videoId
            || player.containsMedia()
        ) {
            return
        }

        mStoppedLiveVideoId = null
        reloadVideo(0)
    }

    /**
     * A second before the end of a video. At its length the player is past the media (e.g. 1972 s of 9lKpEOEbr0U's 1971.719 s)
     * and over DASH never gets ready there: the stall check reloaded the video, from 0:00. A live stream is left at its end
     */
    private fun getStopPositionMs(): Long {
        val player = getPlayer() ?: return 0
        val durationMs = player.getDurationMs()
        val video = getVideo()

        if ((video != null && video.isLive) || durationMs <= STOP_BEFORE_END_MS) {
            return durationMs
        }

        return durationMs - STOP_BEFORE_END_MS
    }

    private fun restartPlaylistIfNeeded() {
        if (getPlayer() == null || getVideo() == null) {
            return
        }

        val group = getVideo()!!.getGroup() // Get the VideoGroup (playlist)

        if (group != null && !group.isEmpty() && getVideo()!!.belongsToSamePlaylistGroup()) {
            openVideoInt(group.get(0), VideoStart.TRIGGER_AUTOPLAY)
        } else {
            Log.e(TAG, "VideoGroup is null or empty. Can't restart playlist.")
            stopPlayback()
        }
    }

    private fun acceptAdaptiveFormats(formatInfo: MediaItemFormatInfo): Boolean {
        if (getPlayerData().isLegacyCodecsForced && formatInfo.containsUrlFormats()) {
            return false
        }

        if (getPlayerTweaksData().isHlsStreamsForced() && formatInfo.isLive && formatInfo.containsHlsUrl()) {
            return false
        }

        // Not enough info for full length live streams
        if (formatInfo.isLive && formatInfo.startTimeMs == 0L) {
            return false
        }

        // Live dash url doesn't work with None buffer
        //if (formatInfo.isLive() && (getPlayerTweaksData().isDashUrlStreamsForced() || getPlayerData().getVideoBufferType() == PlayerData.BUFFER_NONE)) {
        if (formatInfo.isLive && getPlayerTweaksData().isDashUrlStreamsForced() && formatInfo.containsDashUrl()) {
            return false
        }

        if (formatInfo.isLive && getPlayerTweaksData().isHlsStreamsForced() && formatInfo.containsHlsUrl()) {
            return false
        }

        return true
    }

    private fun acceptDashLive(formatInfo: MediaItemFormatInfo): Boolean {
        if (getPlayerTweaksData().isHlsStreamsForced() && formatInfo.isLive && formatInfo.containsHlsUrl()) {
            return false
        }

        return formatInfo.isLive && formatInfo.containsDashUrl()
    }

    override fun onMetadata(metadata: MediaItemMetadata?) {
        initShuffle(metadata)
        resolveMusicCategory(mSuggestionsController?.getNext())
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
        val current = getVideo()

        resetShuffle()

        if (current == null) {
            return
        }

        current.isShuffled = false
        mShuffleVideo = current
        mSequentialNext = current.nextMediaItem
        val playlistInfo = current.playlistInfo

        if (playlistInfo != null) {
            mWholePlaylist = findWholePlaylist(
                metadata?.suggestions?.filterNotNull(), getShufflePlaylistId(current), current.videoId,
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
        val current = getVideo()

        if (getPlayer() == null || current == null || current !== mShuffleVideo) {
            return
        }

        if (MusicAutoplayManager.getPlaybackMode(getContext(), current) != PlayerConstants.PLAYBACK_MODE_SHUFFLE) {
            RxHelper.disposeActions(mShuffleAction)

            if (current.isShuffled) {
                unshuffle(current)
                onNextChanged()
            }
        } else if (!current.isShuffled && !RxHelper.isAnyActionRunning(mShuffleAction)) {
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

        val wholePlaylist = mWholePlaylist
        if (wholePlaylist != null) {
            val next = pickRandomOther(wholePlaylist, current.videoId, sRandom)

            if (next != null) {
                setShuffledNext(current, next)
            }

            return
        }

        val playlistId = getShufflePlaylistId(current)
        val index = pickRandomIndex(playlistInfo.currentIndex, playlistInfo.size, sRandom)

        if (playlistId == null || index < 0) {
            return
        }

        mShuffleAction = RxHelper.execute(
            getShuffleObserve(playlistId, index),
            { metadata ->
                if (metadata == null) {
                    return@execute
                }

                // Another video or another mode meanwhile (its metadata loaded again disposes it, see initShuffle)
                if (current != getVideo() || current !== mShuffleVideo || current.isShuffled ||
                    MusicAutoplayManager.getPlaybackMode(getContext(), current) != PlayerConstants.PLAYBACK_MODE_SHUFFLE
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
    fun getShuffleObserve(playlistId: String, index: Int): Observable<MediaItemMetadata> =
        YouTubeServiceManager.instance().getMediaItemService().getMetadataObserve(null, playlistId, index, null)

    private fun setShuffledNext(current: Video, next: MediaItem) {
        current.nextMediaItem = next
        current.isShuffled = true
        onNextChanged()
    }

    /**
     * YouTube's next video is the next one again, of a video Shuffle picked another one for (see applyShuffle)
     */
    private fun unshuffle(video: Video) {
        if (video.isShuffled && video === mShuffleVideo) {
            video.nextMediaItem = mSequentialNext
        }

        video.isShuffled = false
    }

    private fun resetShuffle() {
        RxHelper.disposeActions(mShuffleAction)
        mShuffleVideo = null
        mSequentialNext = null
        mWholePlaylist = null
    }

    private fun onNextChanged() {
        if (getPlayer() == null) {
            return
        }

        getPlayer()!!.setNextTitle(mSuggestionsController?.getNext())
        prefetchNextIfNeeded()
    }

    /**
     * Of the playlist YouTube says the video is in, whose size and index its metadata gives
     */
    @Nullable
    private fun getShufflePlaylistId(video: Video): String? {
        val playlistId = video.playlistInfo?.playlistId

        return playlistId ?: video.getPlaylistId()
    }

    /**
     * Loop Shorts repeats any Short, wherever its card is (Subscriptions, Search, a channel…), not only one of a Shorts group (see
     * Video#belongsToShortsGroup, issue #134). Only isShorts tells it: a Short played as a regular video (issue #133) has to be one
     * without it, to play by the playback mode.
     */
    private fun getPlaybackMode(): Int {
        val video = getVideo()
        var playbackMode = MusicAutoplayManager.getPlaybackMode(getContext(), video)

        if (video != null && video.finishOnEnded) {
            playbackMode = PlayerConstants.PLAYBACK_MODE_CLOSE
        } else if (video != null && video.isShorts && getPlayerTweaksData().isLoopShortsEnabled()) {
            playbackMode = PlayerConstants.PLAYBACK_MODE_ONE
        }
        return playbackMode
    }

    /**
     * Fix stretched video for a couple milliseconds (before the onVideoSizeChanged gets called)
     */
    private fun applyAspectRatio(formatInfo: MediaItemFormatInfo) {
        val player = getPlayer() ?: return

        // Fix stretched video for a couple milliseconds (before the onVideoSizeChanged gets called)
        if (formatInfo.containsDashFormats()) {
            val format = formatInfo.adaptiveFormats!![0]
            val width = format.width
            val height = format.height
            val isShorts = width < height
            if (width > 0 && height > 0 && (getPlayerData().aspectRatio == PlayerConstants.ASPECT_RATIO_DEFAULT || isShorts)) {
                player.setAspectRatio(width.toFloat() / height)
            } else {
                player.setAspectRatio(getPlayerData().aspectRatio)
            }
        }
    }

    companion object {
        /**
         * What the formats had, for the failure of one that gave nothing. Static as the tests read it by reflection.
         */
        @JvmStatic
        private fun addMediaDetails(failure: PlayerFailure, formatInfo: MediaItemFormatInfo) {
            failure.detail("live", formatInfo.isLive)
                .detail("liveContent", formatInfo.isLiveContent)
                .detail("startTimeMs", formatInfo.startTimeMs)
                .detail("sabrFormats", formatInfo.containsSabrFormats())
                .detail("dashFormats", formatInfo.containsDashFormats())
                .detail("hlsManifest", formatInfo.containsHlsUrl())
                .detail("dashManifest", formatInfo.containsDashUrl())
                .detail("urlFormats", formatInfo.containsUrlFormats())
                .detail("serverAbrUrl", formatInfo.serverAbrStreamingUrl != null)
        }

    /**
     * A premiere or a live stream that hasn't started (e.g. "Premieres in 88 minutes")
     */
    @VisibleForTesting
    @JvmStatic
    fun isUpcoming(formatInfo: MediaItemFormatInfo): Boolean =
        STATUS_LIVE_STREAM_OFFLINE == formatInfo.playabilityStatus

    /**
     * Of one with no formats: every 30 s. Of a premiere or a live stream that starts later, half the time till it's to start, between
     * 30 s and 10 min, so the reload after it starts comes 30 s after at most (E3RZYG50: "Premieres in 88 minutes" was reloaded every
     * 30 s, ~176 times).
     */
    @VisibleForTesting
    @JvmStatic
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
    @JvmStatic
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
    @JvmStatic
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
    @JvmStatic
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
    @JvmStatic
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
        private val sRandom = Random()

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
        private var sFocusPrefetchAction: Disposable? = null

        @Nullable
        private var sFocusPrefetchVideoId: String? = null

        @Nullable
        private var sFocusPendingVideoId: String? = null

        /**
         * The video the end opens, its formats fetched ahead while this one plays (see prefetchNext): a card's fetch ahead doesn't replace
         * them, one video's are kept fetched ahead (see FormatInfoCache). On the main thread.
         */
        @Nullable
        private var sNextPrefetchVideoId: String? = null

        /**
         * The poToken's network failures said this run (see showPoTokenNetworkFailure), e.g. "TLS failed (www.google.com)"
         */
        private val sToldPoTokenFailures: MutableSet<String> = HashSet()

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
        @JvmStatic
        fun prefetchFocused(@Nullable video: Video?) {
            val videoId = video?.videoId
            if (video == null || videoId == null || !video.hasVideo() || video.isLive || video.isUpcoming) {
                return
            }

            if (RxHelper.isAnyActionRunning(sFocusPrefetchAction)) {
                sFocusPendingVideoId = if (videoId == sFocusPrefetchVideoId) null else videoId
                return
            }

            startFocusPrefetch(videoId)
        }

        /**
         * The focus left the video's card: not fetched after the fetch running (see #prefetchFocused)
         */
        @JvmStatic
        fun onFocusLeft(@Nullable video: Video?) {
            if (video != null && video.videoId != null && video.videoId == sFocusPendingVideoId) {
                sFocusPendingVideoId = null
            }
        }

        private fun startFocusPrefetch(videoId: String) {
            sFocusPendingVideoId = null

            if (!isPrefetchAllowedNow() || VideoStarts.isStartInProgress()) {
                return
            }

            // The next video's, fetched ahead near the end of the one playing, stay for its autoplay (e.g. a suggestion's card rested on):
            // the cache keeps one video's fetched ahead (see FormatInfoCache). Here, for the card fetched after the one running too.
            if (sNextPrefetchVideoId != null && sNextPrefetchVideoId != videoId) {
                return
            }

            Log.d(TAG, String.format("Fetching the formats of the focused video: %s", videoId))
            sFocusPrefetchVideoId = videoId
            // Named as the focused card's in a start's lock wait (see FormatInfoWrapper#LOCK_FOCUS_PREFETCH in MediaServiceCore)
            val prefetch = YouTubeServiceManager.instance().getMediaItemService().prefetchFocusedFormatInfoObserve(videoId)
            sFocusPrefetchAction = RxHelper.execute(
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
            val pending = sFocusPendingVideoId
            sFocusPrefetchVideoId = null

            if (pending != null) {
                startFocusPrefetch(pending)
            }
        }

        /**
         * Online, and no poToken would be made: its WebView runs on the main thread mostly, the start of the video makes it
         */
        private fun isPrefetchAllowedNow(): Boolean =
            ValidatedNetwork.isAvailable() && !YouTubeServiceManager.instance().isPoTokenToMake()
    }
}
