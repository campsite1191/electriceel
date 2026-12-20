package com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers

import android.util.Log
import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Playlist
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.BasePlayerController
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.manager.PlayerUI
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.service.VideoStateService
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.service.VideoStateService.State
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.selector.FormatItem
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.utils.AppDialogUtil
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import java.util.HashSet

open class VideoStateController : BasePlayerController() {
    private var mIsPlayEnabled = false

    /**
     * What blocks the play state restored at a load (see blockPlay), e.g. the AFR's hold for a mode switch
     */
    private val mPlayBlocks = HashSet<String>()

    /**
     * A load's play state, and the controls with it, wait for the blocks to let go (see restorePlayState)
     */
    private var mIsPlayStatePending = false
    private var mTickleCount = 0
    private var mIncognito = false

    /**
     * The video the temp (dialog-picked) video format was restored for: a pick is for that video only
     */
    private var mTempVideoFormatVideoId: String? = null
    private val mUpdateHistory = Runnable { saveState() }
    private var mNewVideoTimeMs = 0L

    @Nullable
    private var mIsRestoreActualLive: Boolean? = null

    /**
     * The live position is being restored (see restoreActualLivePosition): the play after that seek's buffering isn't a new one
     */
    private var mIsRestoringActualLive = false

    /**
     * The start has played (onPlay since onSourceChanged): before, the position is the one restorePosition placed
     */
    private var mIsStartPlayed = false

    /**
     * Of the live stream in mLiveSegmentsVideoId: how long its segments are on its timeline (see setLiveSegmentDurationUs), -1 when not
     * known
     */
    @Nullable
    private var mLiveSegmentsVideoId: String? = null
    private var mLiveSegmentDurationUs = -1L

    /**
     * Fired after user clicked on video in browse activity<br/>
     * or video is opened from the intent
     */
    override fun onNewVideo(item: Video?) {
        val player = getPlayer()
        // Ensure that we aren't running on presenter init stage
        if (player != null && player.containsMedia()) {
            //if (!item.equals(getVideo())) { // a video might be opened twice (when remote connection enabled). Fix for that.

            // NOTE: even for the same videos it's good to save state (switch from embed, video reload etc)
            // Reset auto-save history timer
            mTickleCount = 0
            // Save state of the previous video.
            // In case video opened from phone and other stuff.
            saveState()
        }

        if (item != null && item != getVideo()) {
            mNewVideoTimeMs = System.currentTimeMillis()
        }

        mIsPlayStatePending = false
        setPlayEnabled(true) // video just added

        getPlayerData().setTempVideoFormat(null)

        // The audio format picked in the player is for that video only. Kept when it's reloaded.
        val video = getVideo()
        if (item == null || video == null || !Helpers.equals(item.videoId, video.videoId)) {
            getPlayerData().setTempAudioFormat(null)
        }

        enableIncognitoIfNeeded(item)

        // Don't do reset on videoLoaded state because this will influences minimized music videos.
        resetPositionIfNeeded(item)
        resetGlobalSpeedIfNeeded()
    }

    override fun onPreviousClicked(): Boolean {
        // Seek to the start on prev
        val player = getPlayer()
        if (player != null && player.getPositionMs() > BEGIN_THRESHOLD_MS) {
            if (refuseRewind(START_POSITION_MS)) {
                return true // said: not the previous video instead
            }

            saveState() // in case the user wants to go to previous video
            player.setPositionMs(START_POSITION_MS)
            mIsRestoreActualLive = false
            return true
        }

        // Pass to others handlers
        return false
    }

    override fun onNextClicked(): Boolean {
        // Seek to the actual live position on next
        if (seekToActualLivePosition()) {
            return true
        }

        setPlayEnabled(true)

        saveState()

        clearStateOfNextVideo()

        return false
    }

    override fun onLiveClicked() {
        seekToActualLivePosition()
    }

    override fun onSuggestionItemClicked(item: Video?) {
        setPlayEnabled(true) // autoplay video from suggestions

        saveState()
    }

    override fun onEngineInitialized() {
        // Reset auto-save history timer
        mTickleCount = 0

        // Show user info instead of black screen.
        //if (getPlayer() != null && !getPlayEnabled()) {
        //    getPlayer().showOverlay(true);
        //}
    }

    override fun onEngineReleased() {
        mIsPlayStatePending = false

        val player = getPlayer() ?: return

        // Save previous state
        if (player.containsMedia()) {
            setPlayEnabled(player.getPlayWhenReady())
            saveState()
        }
    }

    override fun onKeyDown(keyCode: Int): Boolean = false

    override fun onTickle() {
        val player = getPlayer() ?: return
        if (!player.isEngineInitialized()) {
            return
        }

        if (++mTickleCount > HISTORY_UPDATE_INTERVAL_MINUTES && player.isPlaying()) {
            mTickleCount = 0
            saveState()
        }
    }

    override fun onMetadata(metadata: MediaItemMetadata?) {
        // Channel info should be loaded at this point
        val video = getVideo()
        if (video != null && !video.isRemote) {
            restoreSubtitleFormat()
        }

        // Need to contain channel id
        restoreSpeedAndPositionIfNeeded()

        // NOTE: needed for the restore after oom crash?
        saveState() // start watching?
    }

    override fun onSeekPositionChanged(positionMs: Long) {
        // Need a delay while player internal state changed
        Utils.post(mUpdateHistory)
        mIsRestoreActualLive = false
    }

    override fun onEngineError(type: Int, rendererIndex: Int, error: Throwable?) {
        val player = getPlayer() ?: return

        // Oops. Error happens while playing (network lost etc). At the start, before it played, a position of 0 isn't saved over the
        // resume point; once it played, where it is now is (the user's seek to 0:00 too). EMSTDCVP #1: played 3 min, sent back to 0:00
        // by the user and paused there, and the network reload restored 2:54.4, the place saved before the seek.
        if (player.getPositionMs() > 1_000 || mIsStartPlayed) {
            saveState()
        }
    }

    override fun onVideoLoaded(item: Video?) {
        // Actual video that match currently loaded one.
        //mVideo = item;

        // Restore formats again.
        // Maybe this could help with Shield format problem.
        // NOTE: produce multi thread exception:
        // Attempt to read from field 'java.util.TreeMap$TreeMapEntry java.util.TreeMap$TreeMapEntry.left' on a null object reference (TrackSelectorManager.java:181)
        //restoreFormats();

        // In this state video length is not undefined.
        restoreState()
    }

    override fun onPlay() {
        mIsStartPlayed = true
        setPlayEnabled(true)

        // throttle seeking calls
        Utils.removeCallbacks(mUpdateHistory)

        if (mIsRestoringActualLive) {
            mIsRestoringActualLive = false
        } else if (isRestoreActualLive()) {
            restoreActualLivePosition()
        }

        // Not on the start's buffering: the time it took is taken as the live stream left behind, and seeking to the live position
        // then buffers again
        setRestoreActualLive()
    }

    override fun onPause() {
        // FIX: not the AFR's own pause, for its hold or pause (see blockPlay): taken as the user's, the play state it restores once let go
        // paused the video and showed the controls, and the AFR played it on under them
        if (mPlayBlocks.isEmpty()) {
            setPlayEnabled(false)
        }

        // throttle seeking calls
        Utils.postDelayed(mUpdateHistory, 10_000)
    }

    override fun onTrackSelected(track: FormatItem?) {
        //if (!getPlayer().isInPIPMode()) {
        //    if (track.getType() == FormatItem.TYPE_VIDEO) {
        //        if (getPlayerData().getFormat(FormatItem.TYPE_VIDEO).isPreset()) {
        //            mTempVideoFormat = track;
        //        } else {
        //            mTempVideoFormat = null;
        //            getPlayerData().setFormat(track);
        //        }
        //    } else {
        //        getPlayerData().setFormat(track);
        //    }
        //}

        //if (!getPlayer().isInPIPMode()) {
        //    if (track.getType() == FormatItem.TYPE_VIDEO) {
        //        mTempVideoFormat = getPlayerData().getFormat(FormatItem.TYPE_VIDEO).isPreset() ? track : null;
        //    }
        //}
    }

    override fun onPlayEnd() {
        saveState()
    }

    override fun onBuffering() {
        // Restore speed on LIVE end or after seek
        restoreSpeedAndPositionIfNeeded()
    }

    override fun onSourceChanged(item: Video?) {
        // At this stage video isn't loaded yet. So format switch isn't take any resources.
        restoreFormats()

        // A new start (see setRestoreActualLive), not the previous video's
        mIsRestoreActualLive = null
        mIsRestoringActualLive = false
        mIsStartPlayed = false
    }

    override fun onSpeedChanged(speed: Float) {
        val video = getVideo() ?: return

        getPlayerData().setSpeed(video.channelId, speed)
    }

    override fun onButtonClicked(buttonId: Int, buttonState: Int) {
        if (buttonId == R.id.action_video_speed) {
            onSpeedClicked(buttonState == PlayerUI.BUTTON_ON)
        }
    }

    override fun onButtonLongClicked(buttonId: Int, buttonState: Int) {
        if (buttonId == R.id.action_video_speed) {
            onSpeedLongClicked(buttonState == PlayerUI.BUTTON_ON)
        }
    }

    private fun onSpeedClicked(enabled: Boolean) {
        val player = getPlayer() ?: return
        val video = getVideo() ?: return

        fitVideoIntoDialog()

        var lastSpeed = getPlayerData().getSpeed(video.channelId)
        if (Helpers.floatEquals(lastSpeed, 1.0f)) {
            lastSpeed = getPlayerData().getLastSpeed()
        }
        val state = getStateService().getByVideoId(video.videoId)
        if (state != null && getPlayerData().isSpeedPerVideoEnabled) {
            lastSpeed = if (!Helpers.floatEquals(1.0f, state.speed)) state.speed else lastSpeed
            getStateService().save(State(state.video, state.positionMs, state.durationMs, if (enabled) 1.0f else lastSpeed))
        }

        if (Helpers.floatEquals(lastSpeed, 1.0f) || getPlayerTweaksData().isSpeedButtonOldBehaviorEnabled) {
            onSpeedLongClicked(enabled)
        } else {
            player.setSpeed(if (enabled) 1.0f else lastSpeed)
        }
    }

    private fun onSpeedLongClicked(enabled: Boolean) {
        fitVideoIntoDialog()

        val context = getContext() ?: return
        val settingsPresenter = AppDialogPresenter.instance(context)

        // suppose live stream if buffering near the end
        // boolean isStream = Math.abs(player.getDuration() - player.getCurrentPosition()) < 10_000;
        settingsPresenter.appendCategory(AppDialogUtil.createSpeedListCategory(context, getPlayer()))

        settingsPresenter.showDialog(context.getString(R.string.video_speed)) {
            val video = getVideo()
            val state = getStateService().getByVideoId(video?.videoId)
            if (state != null && getPlayerData().isSpeedPerVideoEnabled) {
                getStateService().save(State(state.video, state.positionMs, state.durationMs, getPlayerData().getSpeed(video?.channelId)))
            }
        }
    }

    override fun onFinish() {
        mIncognito = false
        mIsPlayStatePending = false
    }

    private fun clearStateOfNextVideo() {
        val video = getVideo()
        val nextMediaItem = video?.nextMediaItem
        if (nextMediaItem != null) {
            resetPosition(Video.from(nextMediaItem))
        }
    }

    /**
     * Reset position of currently opened music and live videos.
     */
    private fun resetPositionIfNeeded(item: Video?) {
        if (item == null) {
            return
        }

        // A reload stays where it was. "Ended" near its end, it played again from 0:00
        val isReload = item.fromReload
        item.fromReload = false

        if (item.fromCrashRestorer) {
            item.fromCrashRestorer = false
            return
        }

        val state = getStateService().getByVideoId(item.videoId)

        // Reset position of music videos
        var isShort = state != null && state.durationMs < MUSIC_VIDEO_MAX_DURATION_MS &&
                !getPlayerTweaksData().isRememberPositionOfShortVideosEnabled
        val isVideoEnded = !isReload && state != null && state.durationMs - state.positionMs < 3_000
        var isLive = item.isLive

        if (getPlayerTweaksData().isRememberPositionOfLiveVideosEnabled && item.isFullLive()) {
            isLive = false
        }

        // Don't reset if doing switch from the embed to the fullscreen one
        val sameVideo = item == getVideo()
        if (sameVideo) {
            isShort = false
        }

        if (isShort || isVideoEnded || isLive) {
            resetPosition(item)
        }
    }

    private fun resetGlobalSpeedIfNeeded() {
        if (!getPlayerData().isAllSpeedEnabled) {
            getPlayerData().setSpeed(1.0f)
        }
    }

    private fun resetPosition(video: Video?) {
        if (video == null) {
            return
        }

        video.markNotViewed()
        val state = getStateService().getByVideoId(video.videoId)

        if (state != null) {
            if (getPlayerData().isSpeedPerVideoEnabled) {
                getStateService().save(State(video, 0L, state.durationMs, state.speed))
            } else {
                getStateService().removeByVideoId(video.videoId)
            }
        }
    }

    private fun enableIncognitoIfNeeded(item: Video?) {
        if (item == null) {
            return
        }

        // Enable incognito per session
        // Reset to default when player finished
        if (item.incognito) {
            mIncognito = true
            item.incognito = false
        }
    }

    private fun restoreVideoFormat() {
        val player = getPlayer() ?: return

        // A pick in the dialog is for this video only: another video's temp format is gone
        val video = player.getVideo()
        val videoId = video?.videoId

        if (!Helpers.equals(videoId, mTempVideoFormatVideoId)) {
            getPlayerData().setTempVideoFormat(null)
            mTempVideoFormatVideoId = videoId
        }

        // Audio only (see PlayerData#setVideoOff): over the format picked for this video
        val tempVideoFormat = getPlayerData().getTempVideoFormat()
        if (tempVideoFormat != null && !getPlayerData().isVideoOff) {
            player.setFormat(tempVideoFormat)
        } else if (getPlayerData().isVideoOff) {
            player.setFormat(FormatItem.NO_VIDEO)
        } else {
            // Nothing persists across videos: the policy ranking (see VideoTrack#compareByPolicy)
            player.selectVideoByPolicy()
        }
    }

    private fun restoreAudioFormat() {
        val player = getPlayer() ?: return

        // The temp format is cleared per video in onNewVideo (a pick is for that video only)
        val tempAudioFormat = getPlayerData().getTempAudioFormat()
        if (tempAudioFormat != null && !getPlayerData().isSoundOff) {
            player.setFormat(tempAudioFormat)
        } else if (getPlayerData().isSoundOff) {
            player.setFormat(FormatItem.NO_AUDIO)
        } else {
            // Nothing persists across videos: the policy ranking (see AudioTrack#compareByPolicy)
            player.selectAudioByPolicy()
        }
    }

    private fun restoreSubtitleFormat() {
        val player = getPlayer() ?: return

        var result = getPlayerData().getFormat(FormatItem.TYPE_SUBTITLE)
        val video = player.getVideo()

        if (getPlayerData().isSubtitlesPerChannelEnabled) {
            result = if (getPlayerData().isSubtitlesPerChannelEnabled(video?.channelId))
                getPlayerData().getLastSubtitleFormat() else FormatItem.SUBTITLE_NONE
        }

        // Off for this video by the error fixer (e.g. their server answered 429 too many requests), for a while (see
        // PlayerData#setSubtitlesOffFor). Another video's restore, a card's preview among them, no longer turns it back on: it did, and
        // the video's subtitles failed again when it was opened again (EQ82C19S, 5BNBH1NN).
        if (video != null && getPlayerData().isSubtitlesOffFor(video.videoId)) {
            result = FormatItem.SUBTITLE_NONE
        }

        player.setFormat(result)
    }

    private fun saveState() {
        // Skip mini player, but don't save for the previews (mute enabled)
        if (isMutedEmbed()) {
            return
        }

        savePosition()

        if (!isBeginEmbed()) {
            updateHistory()
            syncWithNotifications()
        }
    }

    private fun restoreState() {
        if (getPlayer() == null) {
            return
        }

        restorePosition()
        restorePendingPosition()
        // Player thinks that subs not enabled if I enable it too early (e.g. on source change event).
        //restoreSubtitleFormat();

        restoreVolume()
        restorePitch()
    }

    //private void persistState() {
    //    // Skip mini player, but don't save for the previews (mute enabled)
    //    if (isMutedEmbed() || isBeginEmbed()) {
    //        return;
    //    }
    //
    //    getStateService().persistState();
    //}

    private fun savePosition() {
        val video = getVideo() ?: return
        val player = getPlayer() ?: return
        if (!player.containsMedia()) {
            return
        }

        // Exceptional cases:
        // 1) Track is ended
        // 2) Pause on end enabled
        // 3) Watching live stream in real time
        val durationMs = player.getDurationMs()
        val positionMs = player.getPositionMs()
        val remainsMs = durationMs - positionMs
        val isPositionActual = remainsMs > 1_000
        val isLiveBroken = video.isLive && durationMs <= 30_000 // live without a history
        if (isPositionActual && !isLiveBroken) { // partially viewed
            val state = State(video, positionMs, durationMs, player.getSpeed())
            getStateService().save(state)
            // Sync video. You could safely use it later to restore state.
            video.sync(state)
        } else { // fully viewed
            // Mark video as fully viewed. This could help to restore proper progress marker on the video card later.
            getStateService().save(State(video, durationMs, durationMs, player.getSpeed()))
            video.markFullyViewed()
        }

        Playlist.instance().sync(video)
    }

    private fun restorePosition() {
        val player = getPlayer() ?: return
        val item = getVideo() ?: return

        var state: State? = getStateService().getByVideoId(item.videoId)

        val stateIsOutdated = isStateOutdated(state, item)
        if (stateIsOutdated) { // check that the user logged in
            // Web state is buggy on short videos (e.g. video clips)
            val isLongVideo = player.getDurationMs() > MUSIC_VIDEO_MAX_DURATION_MS
            if (isLongVideo) {
                state = State(item, item.getPositionMs())
            }
        }

        // Set actual position for live videos with uncommon length. At 0 its position was reset with its speed kept (see resetPosition):
        // it played from the start of its window.
        var isLiveJoin = false

        if (item.isLive && (state == null || state.positionMs <= 0
                    || state.durationMs - state.positionMs < Math.max(RESTORE_LIVE_BUFFER_MS, getLiveThreshold()))
        ) {
            // Add buffer. The start of the segment that has it is joined (see getLiveJoinMs).
            state = State(item, player.getDurationMs() - getLiveBuffer())
            isLiveJoin = true
        }

        val currentState = state

        // Do I need to check that item isn't live? (state != null && !item.isLive)
        if (currentState != null) {
            if (isLiveJoin) {
                // The start of a segment: a keyframe
                player.setPositionMs(getLiveJoinMs(item, currentState.positionMs))
            } else {
                // From the keyframe before it, without decoding every frame to it first. A live stream's place in its window too:
                // JKNY4QKW 19:27:52 decoded 132 frames in 3.8 s to a live restore 15.9 s before the end, from a chunk 1.6 s before it.
                player.setResumePositionMs(if (item.isLive) currentState.positionMs else getBeforeEndMs(currentState.positionMs))
            }
        }

        restorePlayState()
    }

    /**
     * The play state of the video loaded, and the controls if it's paused. While blocked (see blockPlay), once the last block lets go.
     */
    @VisibleForTesting
    fun restorePlayState() {
        if (mPlayBlocks.isNotEmpty()) {
            mIsPlayStatePending = true
            return
        }

        val player = getPlayer() ?: return

        val playEnabled = isPlayEnabled()
        player.setPlayWhenReady(playEnabled)
        if (!player.isOverlayShown()) {
            player.showOverlay(!playEnabled)
        }
    }

    /**
     * How long the segments of the live stream are on its timeline: one begins every segment duration from its start, as the manifest made
     * of its formats has them (see SabrManifestBuilder#parseSegmentTemplate, YouTubeDashManifestFactory#parseSegmentTemplate), anchored at the
     * server's head (see MediaItemFormatInfo#getStartSegmentTimeUs). Told with its formats (see VideoLoaderController#processFormatInfo).
     *
     * @param segmentDurationUs -1 when not known (e.g. a DASH or HLS URL's manifest)
     */
    fun setLiveSegmentDurationUs(@Nullable videoId: String?, segmentDurationUs: Long) {
        mLiveSegmentsVideoId = videoId
        mLiveSegmentDurationUs = segmentDurationUs
    }

    /**
     * Where the live stream is joined at its live position: from the start of the segment that has it, when that's within
     * LIVE_JOIN_MAX_BACK_MS, rather than mid-segment. There the decoder first decoded every frame from the segment's keyframe to the
     * position, unseen: 0.3-3.7 s for 37-287 frames (6BX0H5B1's 17 head starts; X1VT1GQG and MN33MSW2, 16 of 20 joins, e.g. a segment
     * from 15:00.6 joined at 15:01.8, 72 frames in 402 ms). A resume's keyframe go-back can't do it: it goes back from 500 ms saved
     * (see KeyframeResume), more than most of these. The position as it is when the segments aren't known.
     */
    private fun getLiveJoinMs(video: Video, positionMs: Long): Long {
        val videoId = video.videoId
        val segmentUs = if (videoId != null && videoId == mLiveSegmentsVideoId) mLiveSegmentDurationUs else -1L

        if (segmentUs <= 0 || positionMs <= 0) {
            return positionMs
        }

        val segmentStartUs = positionMs * 1_000 / segmentUs * segmentUs
        // Rounded up to the ms: rounded down, it's in the segment before
        val joinMs = (segmentStartUs + 999) / 1_000 + LIVE_JOIN_PAST_SEGMENT_MS
        val backMs = positionMs - joinMs

        return if (backMs > 0 && backMs <= LIVE_JOIN_MAX_BACK_MS) joinMs else positionMs
    }

    /**
     * A video's position, no later than a second before its end (as a stopped one is left, see VideoLoaderController): at its
     * length, past its media, the player doesn't get ready
     */
    private fun getBeforeEndMs(positionMs: Long): Long {
        val lastMs = getPlayer()!!.getDurationMs() - VideoLoaderController.STOP_BEFORE_END_MS

        return if (lastMs > 0 && positionMs > lastMs) lastMs else positionMs
    }

    private fun updateHistory() {
        val video = getVideo() ?: return
        val player = getPlayer() ?: return
        if (mIncognito || !player.containsMedia()
            || getGeneralData().isHistoryPaused
        ) {
            return
        }

        MediaServiceManager.instance().updateHistory(video, maxOf(player.getPositionMs(), 3_000L)) // 0 == fully watched
    }

    /**
     * Restore position from description time code
     */
    private fun restorePendingPosition() {
        val video = getVideo() ?: return

        if (getPlayer() == null) {
            return
        }

        if (video.pendingPosMs > 0) {
            getPlayer()!!.setPositionMs(video.pendingPosMs)
            video.pendingPosMs = 0

            // The user picked this position: don't jump back to the live edge on play
            if (video.isLive) {
                mIsRestoreActualLive = false
            }
        }
    }

    private fun restoreSpeedAndPositionIfNeeded() {
        val player = getPlayer() ?: return
        val item = getVideo() ?: return

        val liveEnd = isLiveEnd()

        // Position: back to the live position from the end the playback caught up with. Not before the start has played:
        // restorePosition has just placed it, and each such seek cancelled the loads in flight (MD8RQZM2: 6 live starts with 2-3
        // seeks each). Nor with the buffer on streams off: the live position is the end itself, so the position was at the end again
        // straight away, and each call sent it to the end as it was by then (2M1DY5CD -BwLZBMKW4g: placed at the end at 0.74 s, sent
        // there again 26 ms and 1.02 s later, the last cutting off its first media loads; 4961 ms).
        if (liveEnd && mIsStartPlayed && getLiveBuffer() > LIVE_END_MS) {
            player.setPositionMs(player.getDurationMs() - getLiveBuffer())
        }

        // Speed
        if (liveEnd || isMusicVideo()) {
            player.setSpeed(1.0f)
        } else {
            val state = getStateService().getByVideoId(item.videoId)
            val speed = getPlayerData().getSpeed(item.channelId)
            player.setSpeed(
                if (state != null && getPlayerData().isSpeedPerVideoEnabled) state.speed
                else if (getPlayerData().isAllSpeedEnabled || item.channelId != null) speed else 1.0f
            )
        }
    }

    /**
     * Blocks the play state restored at a load (see restorePlayState) for the owner, e.g. the AFR's hold for a mode switch, or lets go.
     * Each owner's block is its own: one let go doesn't end another's. The play state skipped meanwhile, and the controls with it, are
     * restored once the last lets go.<br/>
     * FIX: a reload during the AFR's pause with the video paused came back without the controls: the load skipped them while blocked,
     * and the AFR restored the play state only
     */
    fun blockPlay(owner: String, block: Boolean) {
        if (block) {
            mPlayBlocks.add(owner)
        } else if (mPlayBlocks.remove(owner) && mPlayBlocks.isEmpty() && mIsPlayStatePending) {
            mIsPlayStatePending = false
            restorePlayState()
        }
    }

    /**
     * Drops the owner's block without restoring a pending play state (e.g. when leaving the player or switching videos).
     */
    fun dropPlayBlock(owner: String) {
        if (mPlayBlocks.remove(owner) && mPlayBlocks.isEmpty()) {
            mIsPlayStatePending = false
        }
    }

    fun isPlayEnabled(): Boolean = mIsPlayEnabled

    fun setPlayEnabled(isPlayEnabled: Boolean) {
        Log.d(TAG, String.format("setPlayEnabled %s", isPlayEnabled))
        mIsPlayEnabled = isPlayEnabled
    }

    private fun restoreVolume() {
        val video = getVideo() ?: return
        val player = getPlayer() ?: return

        var newVolume = getPlayerData().getPlayerVolume()

        if (getPlayerTweaksData().isPlayerAutoVolumeEnabled) {
            //newVolume *= getVideo().volume;
            //newVolume = getVideo().volume;
            if (newVolume < 1f) {
                newVolume *= video.volume
            } else {
                newVolume = video.volume
            }
        }

        if (video.isShorts) {
            newVolume /= 2
        }

        player.setVolume(newVolume)
    }

    private fun restorePitch() {
        if (getPlayer() == null) {
            return
        }

        getPlayer()!!.setPitch(getPlayerData().getPitch())
    }

    private fun restoreFormats() {
        restoreVideoFormat()
        restoreAudioFormat()
        // We don't know yet do we really need a subs.
        // NOTE: Some subs can hang the app.
        restoreSubtitleFormat()
    }

    private fun isMusicVideo(): Boolean {
        val item = getVideo() ?: return false

        return item.belongsToMusic()
    }

    //private void setPositionMs(long positionMs) {
    //    boolean samePositions = Math.abs(positionMs - getPlayer().getPositionMs()) < BEGIN_THRESHOLD_MS;
    //    if (!samePositions) {
    //        getPlayer().setPositionMs(positionMs);
    //    }
    //}

    private fun isStateOutdated(state: State?, item: Video): Boolean {
        if (state == null) {
            return true
        }

        // Web live position is broken. Ignore it.
        if (item.isLive || item.getPositionMs() <= 0) {
            return false
        }

        val posPercents1 = state.positionMs * 100f / state.durationMs
        val posPercents2 = item.getPositionMs() * 100f / item.getDurationMs()

        return (posPercents2 != 0f && Math.abs(posPercents1 - posPercents2) > 3f) && state.timestamp < item.timestamp
    }

    private fun syncWithNotifications() {
        val video = getVideo() ?: return

        if (getGeneralData().isHideWatchedFromNotificationsEnabled) { // remove any watched length
            MediaServiceManager.instance().hideNotification(video)
        }
    }

    private fun isLiveEnd(): Boolean {
        val player = getPlayer() ?: return false
        val video = getVideo() ?: return false

        if (!video.isLive) {
            return false
        }

        return player.getDurationMs() - player.getPositionMs() <= LIVE_END_MS
    }

    private fun getLiveThreshold(): Long = LiveEdge.getThresholdMs(getPlayerTweaksData().isBufferOnStreamsDisabled)

    private fun getLiveBuffer(): Long = LiveEdge.getBufferMs(getPlayerTweaksData().isBufferOnStreamsDisabled)

    private fun isMutedEmbed(): Boolean {
        val player = getPlayer()
        return isEmbedPlayer() && player != null && Helpers.floatEquals(player.getVolume(), 0f)
    }

    private fun isBeginEmbed(): Boolean {
        val player = getPlayer()
        return isEmbedPlayer() && System.currentTimeMillis() - mNewVideoTimeMs <= EMBED_THRESHOLD_MS &&
                player != null && player.getPositionMs() < player.getDurationMs()
    }

    private fun seekToActualLivePosition(): Boolean {
        val player = getPlayer()
        if (player != null && isBehindActualLive()) {
            player.setPositionMs(player.getDurationMs() - getLiveBuffer())
            mIsRestoreActualLive = true
            return true
        }

        return false
    }

    /**
     * Back toward the live position after the playback fell behind (buffered or paused), within what's loaded: the live position by
     * the clock may not exist yet (a broadcaster behind real time), and seeking past what's loaded buffers again
     */
    private fun restoreActualLivePosition() {
        val player = getPlayer() ?: return

        val targetMs = Math.min(player.getDurationMs() - getLiveBuffer(), player.getBufferedPositionMs() - LIVE_RESTORE_MARGIN_MS)

        if (targetMs - player.getPositionMs() >= LIVE_RESTORE_MIN_GAIN_MS) {
            mIsRestoringActualLive = true
            player.setPositionMs(targetMs)
        }
    }

    private fun isRestoreActualLive(): Boolean = mIsRestoreActualLive == true && isBehindActualLive()

    private fun setRestoreActualLive() {
        if (mIsRestoreActualLive == null) {
            mIsRestoreActualLive = isInsideActualLive()
        }
    }

    private fun isBehindActualLive(): Boolean {
        val video = getVideo() ?: return false
        val player = getPlayer() ?: return false

        return video.isLive && LiveEdge.isBehind(
            player.getDurationMs(), player.getPositionMs(),
            getPlayerTweaksData().isBufferOnStreamsDisabled
        )
    }

    private fun isInsideActualLive(): Boolean {
        val video = getVideo() ?: return false
        val player = getPlayer() ?: return false

        return video.isLive && (player.getDurationMs() - player.getPositionMs() < Math.max(RESTORE_LIVE_BUFFER_MS, getLiveThreshold()))
    }

    companion object {
        /**
         * The start of the video. Above 0, as a [Video.pendingPosMs] of 0 means "none".
         */
        const val START_POSITION_MS = 100L
        private val TAG = VideoStateController::class.java.simpleName
        private const val MUSIC_VIDEO_MAX_DURATION_MS = 6 * 60 * 1000L
        private const val RESTORE_LIVE_BUFFER_MS = 60_000L

        /**
         * Loaded past the position the live one is restored to (see restoreActualLivePosition): the player's buffer after a rebuffer
         * (DefaultLoadControl#bufferForPlaybackAfterRebufferMs), so it plays at once
         */
        private const val LIVE_RESTORE_MARGIN_MS = 5_000L

        /**
         * The least a restore of the live position gains (see restoreActualLivePosition): its seek buffers for a moment. After a
         * rebuffer only a second or two is loaded past the margin, after a pause up to the whole buffer (30 s by default).
         */
        private const val LIVE_RESTORE_MIN_GAIN_MS = 5_000L

        /**
         * Within this of the end of its window, a live stream has caught up with it (see restoreSpeedAndPositionIfNeeded)
         */
        private const val LIVE_END_MS = 1_000L

        /**
         * A live stream joined at its live position is played from the start of the segment that has it, when that's this far back at most
         * (see getLiveJoinMs): inside LiveEdge's margin behind its buffer (5 s), with room left for the time the start takes
         */
        private const val LIVE_JOIN_MAX_BACK_MS = 3_000L

        /**
         * Past the start of the segment as the timeline has it: the server's first keyframe of it may come a few frames later, and a
         * position before that one is in the segment before, decoded whole to get there
         */
        private const val LIVE_JOIN_PAST_SEGMENT_MS = 100L
        private const val BEGIN_THRESHOLD_MS = 10_000L
        private const val EMBED_THRESHOLD_MS = 30_000L
        private const val HISTORY_UPDATE_INTERVAL_MINUTES = 3 // Sync history every x minutes
    }
}
