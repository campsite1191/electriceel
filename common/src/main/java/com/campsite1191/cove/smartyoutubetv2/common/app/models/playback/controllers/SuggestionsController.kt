package com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers

import android.text.TextUtils
import android.util.Log
import android.util.Pair
import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting
import androidx.core.content.ContextCompat
import com.campsite1191.cove.googlecommon.common.helpers.ConnectionErrors
import com.campsite1191.cove.googlecommon.common.helpers.NoAnswerException
import com.campsite1191.cove.mediaserviceinterfaces.ContentService
import com.campsite1191.cove.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.mediaserviceinterfaces.data.ChapterItem
import com.campsite1191.cove.mediaserviceinterfaces.data.DislikeData
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Playlist
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.BasePlayerController
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.SeekBarSegment
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.PlaybackPresenter
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.NextRequests
import com.campsite1191.cove.smartyoutubetv2.common.diagnostics.Plays
import com.campsite1191.cove.smartyoutubetv2.common.misc.BrowseProcessorManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.HiddenVideoResolver
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.MembersVideos
import com.campsite1191.cove.smartyoutubetv2.common.prefs.GeneralData
import com.campsite1191.cove.smartyoutubetv2.common.utils.ErrorMessages
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.youtubeapi.service.YouTubeServiceManager
import io.reactivex.Observable
import io.reactivex.disposables.Disposable
import java.io.IOException

open class SuggestionsController : BasePlayerController() {
    private val mActions: MutableList<Disposable?> = ArrayList()
    private lateinit var mMediaItemService: MediaItemService
    private lateinit var mContentService: ContentService
    private lateinit var mBrowseProcessor: BrowseProcessorManager
    private var mNextSectionVideo: Video? = null

    /**
     * Of the video playing, as its metadata gave them: a video to play instead of the next one the Members setting hides (see getNext)
     */
    private var mSuggestions: List<MediaGroup?>? = null
    private var mFocusCount = 0
    private var mNextRetryCount = 0
    private var mChapters: List<ChapterItem>? = null
    private val mChapterHandler = Runnable { startChapterNotificationServiceIfNeededInt() }

    /**
     * The load of the next page of a Shorts group (see continueShortsGroup): one at a time, of the group in mShortsContinueGroup. A new
     * video doesn't dispose it: the next Shorts play on with that page.
     */
    private var mShortsContinueAction: Disposable? = null
    private var mShortsContinueGroup: VideoGroup? = null

    /**
     * Waits for the next Short of mNextShortVideo, run once its group's next page has it (see loadNextShort)
     */
    private var mNextShortCallback: Runnable? = null
    private var mNextShortVideo: Video? = null

    /**
     * Of the last load of the metadata (see loadSuggestions): going on, failed or asked again soon
     */
    @Nullable
    private var mMetadataVideoId: String? = null
    private var mIsMetadataLoading = false
    private var mIsMetadataRetryDue = false

    /**
     * Of mMetadataVideoId, since its last load that answered, or the last round asked (see requestMetadata)
     */
    private var mMetadataFailures = 0

    /**
     * Why the last load of mMetadataVideoId failed, null when it answered
     */
    @Nullable
    private var mMetadataError: String? = null
    private val mRetryMetadata = Runnable {
        mIsMetadataRetryDue = false
        val video = getVideo()

        if (video != null && Helpers.equals(video.videoId, mMetadataVideoId) && !video.isSynced) {
            loadSuggestions(video, Plays.METADATA_RETRY)
        }
    }

    private fun interface OnVideoGroup {
        fun onVideoGroup(group: VideoGroup)
    }

    private fun interface OnMetadata {
        fun onMetadata(metadata: MediaItemMetadata)
    }

    override fun onInit() {
        mBrowseProcessor = BrowseProcessorManager(getContext(), PlaybackPresenter.instance(getContext())::syncItem)
        mMediaItemService = YouTubeServiceManager.instance().getMediaItemService()
        mContentService = YouTubeServiceManager.instance().getContentService()
    }

    override fun onNewVideo(video: Video?) {
        // Remote control fix. Slow network fix. Suggestions may still be loading.
        // This could lead to changing current video info (title, id etc) to wrong one.
        disposeActions()
        //mCurrentGroup = video.getGroup(); // disable garbage collected
        //appendNextSectionVideoIfNeeded(video); // ConcurrentModificationException error
    }

    /**
     * Improve video load time by running a fetch after load event
     */
    override fun onVideoLoaded(item: Video?) {
        loadSuggestions(item, Plays.METADATA_START)
        continueShortsGroupIfNeeded(item)
    }

    // Could make negative impact on the video load time.
    //@Override
    //public void onSourceChanged(Video item) {
    //    loadSuggestions(item);
    //}

    override fun onEngineReleased() {
        disposeActions()
        disposeShortsActions()
    }

    override fun onFinish() {
        disposeActions()
        disposeShortsActions()
    }

    override fun onScrollEnd(item: Video?) {
        if (item == null) {
            Log.e(TAG, "Can't scroll. Video is null.")
            return
        }

        continueGroup(item.getGroup())
    }

    override fun onScrollNearEnd(item: Video?) {
        if (item == null) {
            Log.e(TAG, "Can't scroll. Video is null.")
            return
        }

        continueGroup(item.getGroup(), false)
    }

    override fun onSuggestionItemClicked(item: Video?) {
        markAsQueueIfNeeded(item)
    }

    override fun onControlsShown(shown: Boolean) {
        if (shown) {
            focusCurrentChapter()
        } else {
            startChapterNotificationServiceIfNeeded()
        }
    }

    override fun onSeekEnd() {
        if (getPlayer() == null) {
            return
        }

        if (getPlayer()!!.isControlsShown()) {
            focusCurrentChapter()
        } else {
            startChapterNotificationServiceIfNeeded()
        }
    }

    override fun onSeekPositionChanged(positionMs: Long) {
        if (getPlayer() != null && getPlayer()!!.isControlsShown()) {
            updateSeekPreviewTitle(positionMs)
        }
    }

    /**
     * To the next chapter's start, or to the end of the video after the last one (or when it has none)
     */
    fun onNextChapter() {
        val player = getPlayer() ?: return

        val nextChapter = getNextChapter()
        player.setPositionMs(nextChapter?.startTimeMs ?: player.getDurationMs())
        if (nextChapter != null) {
            MessageHelpers.showMessage(getContext(), nextChapter.title)
        }
    }

    override fun onTickle() {
        updateLiveDescription()
    }

    private fun updateLiveDescription() {
        val player = getPlayer() ?: return
        if (!player.isPlaying()) {
            return
        }

        val video = getVideo()

        if (video == null || !video.isLive || RxHelper.isAnyActionRunning(mActions)) {
            return
        }

        loadMetadata(video, null) { metadata -> syncCurrentVideo(metadata, video) }
    }

    private fun continueGroup(group: VideoGroup?) {
        continueGroup(group, null, true)
    }

    private fun continueGroup(group: VideoGroup?, showLoading: Boolean) {
        continueGroup(group, null, showLoading)
    }

    private fun continueGroup(group: VideoGroup?, callback: OnVideoGroup?, showLoading: Boolean) {
        val player = getPlayer()
        if (player == null || group == null) {
            Log.e(TAG, "Can't continue group. The group is null.")
            return
        }

        Log.d(TAG, "continueGroup: start continue group: " + group.getTitle())

        if (showLoading) {
            player.showProgressBar(true)
        }

        val mediaGroup = group.getMediaGroup()

        val continueAction = HiddenVideoResolver.resolveGroup(getContext(), mContentService.continueGroupObserve(mediaGroup), group.getSection())
            .subscribe(
                { continueMediaGroup ->
                    getPlayer()?.showProgressBar(false)

                    val videoGroup = VideoGroup.from(group, continueMediaGroup)
                    getPlayer()?.updateSuggestions(videoGroup)
                    mBrowseProcessor.process(videoGroup)

                    mergeUserAndRemoteQueue(videoGroup)

                    if (callback != null) {
                        callback.onVideoGroup(videoGroup)
                    } else {
                        continueGroupIfNeeded(videoGroup)
                    }
                },
                { error ->
                    Log.e(TAG, String.format("continueGroup error: %s", error.message))
                    getPlayer()?.showProgressBar(false)
                },
                { getPlayer()?.showProgressBar(false) }
            )

        mActions.add(continueAction)
    }

    /**
     * @return false when the video isn't played on (see skipMembersVideo): its suggestions aren't added
     */
    private fun syncCurrentVideo(mediaItemMetadata: MediaItemMetadata, video: Video): Boolean {
        val player = getPlayer() ?: return false

        video.sync(mediaItemMetadata)
        player.setVideo(video)

        // Its own badge says it, not its card (e.g. YouTube's next one): a member account plays it, unless the Members setting hides it
        if (video.membersLabel != null) {
            MembersVideos.add(video.videoId)
        }

        val loader = getController(VideoLoaderController::class.java)

        // Or it was skipped before this said what's next (its formats failed first, see VideoLoaderController.skipMembersVideo)
        if (loader != null && (MembersVideos.isHidden(getContext(), video) || loader.isMembersSkipPending(video))
            && loader.skipMembersVideo(video)
        ) {
            return false
        }

        player.setNextTitle(getNext())

        appendDislikes(video)

        return true
    }

    fun loadSuggestions(video: Video?) {
        loadSuggestions(video, Plays.METADATA_OTHER)
    }

    /**
     * @param trigger what asked for it, one of the Plays.METADATA_ triggers
     */
    private fun loadSuggestions(video: Video?, trigger: String) {
        if (isEmbedPlayer()) {
            return
        }

        clearSuggestionsIfNeeded(video)
        loadMetadata(video, trigger) { metadata -> updateSuggestions(metadata, video!!) }
    }

    /**
     * The video playing waits for what plays next (its end, the Next button, see VideoLoaderController#waitMetadataSync): its
     * metadata, which says it, is asked now, unless a load of it goes on. A round of loads of its own: asked again after a failure
     * (see METADATA_RETRY_MS) till none is due (see isMetadataPending).
     *
     * @param trigger Plays.METADATA_END or Plays.METADATA_NEXT
     */
    open fun requestMetadata(video: Video?, trigger: String) {
        if (video == null || isMetadataLoading(video)) {
            return
        }

        if (Helpers.equals(video.videoId, mMetadataVideoId)) {
            mMetadataFailures = 0
        }

        loadSuggestions(video, trigger)
    }

    /**
     * A load of the metadata of the video playing goes on, or one is due after a failure (see METADATA_RETRY_MS)
     */
    open fun isMetadataPending(): Boolean {
        val video = getVideo()

        return video != null && Helpers.equals(video.videoId, mMetadataVideoId) && (mIsMetadataLoading || mIsMetadataRetryDue)
    }

    /**
     * Why the last load of the metadata of the video playing failed, and the host of the server it failed with (see
     * describeMetadataError), e.g. "HTTP 429 (www.youtube.com)" or "timed out (www.youtube.com)". Null when it answered, or none was
     * made.
     */
    @Nullable
    open fun getMetadataError(): String? {
        val video = getVideo()

        return if (video != null && Helpers.equals(video.videoId, mMetadataVideoId)) mMetadataError else null
    }

    private fun isMetadataLoading(video: Video): Boolean = mIsMetadataLoading && Helpers.equals(video.videoId, mMetadataVideoId)

    /**
     * @param trigger what asked for it (one of the Plays.METADATA_ triggers): its load is tracked, asked again after a failure. Null
     *                for one that isn't (a live video's description, refreshed).
     */
    private fun loadMetadata(video: Video?, @Nullable trigger: String?, callback: OnMetadata) {
        disposeActions()

        if (video == null) {
            Log.e(TAG, "loadSuggestions: video is null")
            return
        }

        // NOTE: Load suggestions from mediaItem isn't robust. Because playlistId may be initialized from RemoteControlManager.
        // Video might be loaded from Channels section (has playlistParams)
        val observable = mMediaItemService.getMetadataObserve(video.videoId, video.getPlaylistId(), video.playlistIndex, video.playlistParams)

        if (trigger != null) {
            onMetadataAsked(video, trigger)
        }

        val metadataAction = observable
            .subscribe(
                { metadata ->
                    if (trigger != null) {
                        onMetadataLoaded(video)
                    }

                    callback.onMetadata(metadata)
                },
                { error ->
                    val reason = describeMetadataError(error)
                    Log.e(TAG, String.format("loadSuggestions error: %s", reason))

                    // Usual errors here is something with title parsing. One of the network's or the server's is said when the
                    // next video waits for it (see VideoLoaderController#waitMetadataSync), after it's asked again.
                    if (!isNoAnswer(error) && (trigger == null || mMetadataFailures == 0)) {
                        MessageHelpers.showLongMessage(getContext(), "loadSuggestions error: %s", reason)
                    }

                    if (trigger != null) {
                        onMetadataFailed(video, reason)
                    }

                    error.printStackTrace()
                }
            )

        mActions.add(metadataAction)
    }

    private fun onMetadataAsked(video: Video, trigger: String) {
        if (!Helpers.equals(video.videoId, mMetadataVideoId)) {
            mMetadataVideoId = video.videoId
            mMetadataFailures = 0
            mMetadataError = null
        }

        mIsMetadataLoading = true
        Plays.onMetadataAsked(video.videoId, trigger)
    }

    private fun onMetadataLoaded(video: Video) {
        mIsMetadataLoading = false
        mMetadataFailures = 0
        mMetadataError = null
        Plays.onMetadataDone(video.videoId, Plays.METADATA_OK, null)
    }

    private fun onMetadataFailed(video: Video, reason: String) {
        mIsMetadataLoading = false
        mMetadataError = reason
        Plays.onMetadataDone(video.videoId, Plays.METADATA_FAILED, reason)

        if (mMetadataFailures < METADATA_RETRY_MS.size) {
            mIsMetadataRetryDue = true
            Utils.postDelayed(mRetryMetadata, METADATA_RETRY_MS[mMetadataFailures])
        }

        mMetadataFailures++
    }

    /**
     * Got no answer to read: the network failed, the server answered with an error or nothing (see RetrofitHelper#takeNoAnswerReason)
     */
    private fun isNoAnswer(error: Throwable?): Boolean =
        error is NoAnswerException || ConnectionErrors.isConnectionError(error) || error?.cause is IOException ||
                ErrorMessages.isNullResult(error)

    /**
     * The video played next: of the queue, the mix, the section the video was opened from, else YouTube's next one. A Short of the
     * Shorts section or of the Shorts row of Home goes on with its group only: null till the group's next page has the next one (see
     * getShortsGroup). Not one only the channel's members watch, which the Members setting hides (see MembersVideos): the queue's one
     * after it, else the first suggestion. YouTube's next one is only an id and a title: it's known to be such when a card of it was
     * seen (e.g. the suggestions), or once it was tried.
     */
    open fun getNext(): Video? {
        if (getPlayer() == null || getVideo() == null) {
            return null
        }

        val next = getNextInt()

        if (!MembersVideos.isHidden(getContext(), next)) {
            return next
        }

        // The queue goes on: a suggestion would end it (see Playlist.add)
        val queued = if (next?.fromQueue == true) findQueuedToPlay() else null

        return queued ?: findSuggestionToPlay()
    }

    /**
     * Of the queue after the video playing, the first one not hidden (see MembersVideos)
     */
    @Nullable
    private fun findQueuedToPlay(): Video? {
        val queue = Playlist.instance().getAllAfterCurrent()

        for (video in queue) {
            if (!MembersVideos.isHidden(getContext(), video)) {
                video.fromQueue = true
                return video
            }
        }

        return null
    }

    /**
     * The first video of the suggestions, which leave out the ones hidden (see VideoGroup.isHiddenMembers), not the one playing. In a
     * row that has the one playing (e.g. its playlist, its mix), one after it: the playlist goes on, not from its start. Null before
     * they're loaded.
     */
    @Nullable
    private fun findSuggestionToPlay(): Video? {
        val suggestions = mSuggestions ?: return null
        val current = getVideo() ?: return null

        for (group in suggestions) {
            val videoGroup = if (group != null && !group.isEmpty()) VideoGroup.from(group) else null
            val videos = videoGroup?.videos

            if (videos == null) {
                continue
            }

            var start = 0

            for (i in videos.indices) {
                if (Helpers.equals(videos[i].videoId, current.videoId)) {
                    start = i + 1
                    break
                }
            }

            for (i in start until videos.size) {
                val video = videos[i]

                if (video.hasVideo() && !video.isChapter && !video.isUpcoming && !Helpers.equals(video.videoId, current.videoId)
                    && !MembersVideos.isHidden(getContext(), video)
                ) {
                    return video
                }
            }
        }

        return null
    }

    private fun getNextInt(): Video? {
        val current = getVideo() ?: return null
        var result: Video? = null
        val next = Playlist.instance().getNext()
        val shortsGroup = getShortsGroup(current)
        // YouTube's next video, but the one playing (see isSameVideo)
        val hasNextItem = current.nextMediaItem != null && !isSameVideo(current.nextMediaItem?.videoId, current)

        if (next != null && !isSameVideo(next.videoId, current)) {
            next.fromQueue = true
            result = next
        } else if (shortsGroup != null) {
            result = getNextFromGroup(current, shortsGroup)
        } else if (!current.isShuffled &&
            Helpers.startsWith(current.getPlaylistId(), "RD") &&
            current.hasNextPlaylist() && hasNextItem
        ) {
            result = current.nextMediaItem?.let { Video.from(it) }
        } else if (mNextSectionVideo != null && !current.isShuffled) {
            result = mNextSectionVideo
        } else if (hasNextItem) {
            result = current.nextMediaItem?.let { Video.from(it) }
        }

        return result
    }

    /**
     * The video playing again: the next video is never it, which played it again with Repeat off. YouTube's next one is it when a
     * playlist has it twice in a row; the cards of a row and the queue are told apart by the video (see Video#equals), checked anyway.
     */
    private fun isSameVideo(@Nullable videoId: String?, @Nullable current: Video?): Boolean =
        videoId != null && current != null && videoId == current.videoId

    /**
     * The group of a Short of the Shorts section or of the Shorts row of Home (see Video.belongsToShortsGroup): the next video is its next
     * one, as the previous one is (see getPreviousFromGroup), never YouTube's next video (SmartTube #6490), whatever the section playlist
     * setting. Null for another video, or one its group doesn't have.
     */
    @Nullable
    private fun getShortsGroup(@Nullable video: Video?): VideoGroup? {
        if (video == null || !video.belongsToShortsGroup()) {
            return null
        }

        val group = video.getGroup() // read once: a weak reference

        return if (group != null && group.indexOf(video) >= 0) group else null
    }

    /**
     * The video playing is a Short that goes on with its group (see getShortsGroup)
     */
    open fun isShortsGroupPlaying(): Boolean = getShortsGroup(getVideo()) != null

    /**
     * In its group, the first video after it that plays: not one the Members setting hides (see MembersVideos), nor it again (see
     * isSameVideo). Null when the cards of the group have none (yet).
     */
    @Nullable
    private fun getNextFromGroup(current: Video?, group: VideoGroup): Video? {
        var found = false

        for (item in group.videos) {
            if (found && item.hasVideo() && !item.isUpcoming && !isSameVideo(item.videoId, current)
                && !MembersVideos.isHidden(getContext(), item)
            ) {
                return item
            }

            if (item == current) {
                found = true
            }
        }

        return null
    }

    /**
     * Asked for the next Short (see getNext) when the Short playing is the last of its group's cards (see getShortsGroup): the group's
     * next page is loaded, or the load ahead of it waited for (see continueShortsGroupIfNeeded). The callback runs once the page has the
     * next Short, while that Short still plays. Asked again meanwhile, only the last callback runs. Without a next Short in the page, the
     * Short stays and it says why: there are no more Shorts, or the page didn't load (asked again, it's loaded again).
     */
    open fun loadNextShort(onNextShort: Runnable) {
        val video = getVideo()
        val group = getShortsGroup(video)

        if (group == null) {
            return
        }

        mNextShortVideo = video
        mNextShortCallback = onNextShort
        MessageHelpers.showMessage(getContext(), R.string.wait_data_loading)
        continueShortsGroup(group)
    }

    /**
     * A few Shorts before the end of its group's cards (see SHORTS_CONTINUE_AHEAD), the group's next page is loaded ahead: the next Short
     * is there when it's asked for (see loadNextShort). Not when there's none to load.
     */
    private fun continueShortsGroupIfNeeded(video: Video?) {
        val group = getShortsGroup(video) ?: return
        val mediaGroup = group.getMediaGroup()

        if (mediaGroup == null || mediaGroup.nextPageKey == null) {
            return
        }

        if (group.getSize() - 1 - group.indexOf(video) <= SHORTS_CONTINUE_AHEAD) {
            continueShortsGroup(group)
        }
    }

    /**
     * The group's next page, added to it: one load at a time
     */
    private fun continueShortsGroup(group: VideoGroup) {
        if (mShortsContinueGroup === group && RxHelper.isAnyActionRunning(mShortsContinueAction)) {
            return
        }

        RxHelper.disposeActions(mShortsContinueAction)
        mShortsContinueGroup = group

        Log.d(TAG, String.format("continueShortsGroup: %s", group.getTitle()))

        mShortsContinueAction = HiddenVideoResolver.resolveGroup(
            getContext(), mContentService.continueGroupObserve(group.getMediaGroup()), group.getSection()
        )
            .subscribe(
                { page -> onShortsPage(group, page) },
                { error ->
                    Log.e(TAG, String.format("continueShortsGroup error: %s", error.message))
                    answerNextShort(group)
                },
                { answerNextShort(group) } // without a page: the callback still waits
            )
    }

    private fun onShortsPage(group: VideoGroup, page: MediaGroup?) {
        val videoGroup = VideoGroup.from(group, page) // added to the group
        mBrowseProcessor.process(videoGroup)
        val video = getVideo()
        val player = getPlayer()

        if (player != null && video != null && getShortsGroup(video) === group) {
            if (video.isSectionPlaylistEnabled(getContext())) {
                player.updateSuggestions(videoGroup) // its row (see appendSectionPlaylistIfNeeded)
            }

            player.setNextTitle(getNext())
        }

        answerNextShort(group)
    }

    /**
     * Runs the callback waiting for the next Short (see loadNextShort) once the group has it, else says why the Short stays: there are no
     * more Shorts (no next page), or the page didn't load or had none
     */
    private fun answerNextShort(group: VideoGroup) {
        val callback = mNextShortCallback
        val video = mNextShortVideo
        mNextShortCallback = null
        mNextShortVideo = null

        if (callback == null || video !== getVideo() || getShortsGroup(video) !== group) {
            return
        }

        if (getNextFromGroup(video, group) != null) {
            callback.run()
            return
        }

        val mediaGroup = group.getMediaGroup()
        val isEnd = mediaGroup == null || mediaGroup.nextPageKey == null
        MessageHelpers.showMessage(getContext(), if (isEnd) R.string.shorts_no_more else R.string.shorts_not_loaded)
    }

    private fun disposeShortsActions() {
        RxHelper.disposeActions(mShortsContinueAction)
        mShortsContinueGroup = null
        mNextShortCallback = null
        mNextShortVideo = null
    }

    open fun getPrevious(): Video? {
        if (getPlayer() == null || getVideo() == null) {
            return null
        }

        var result = getPreviousFromGroup(getVideo())

        if (result == null) {
            val previous = Playlist.instance().getPrevious()

            if (previous != null) {
                previous.fromQueue = true
                result = previous
            }
        }

        return result
    }

    private fun getPreviousFromGroup(current: Video?): Video? {
        var result: Video? = null

        if (current != null) {
            val group = current.getGroup()

            if (group != null && !group.isEmpty()) {
                var previous: Video? = null

                for (item in group.videos) {
                    if (item == current) {
                        result = previous
                        break
                    }

                    if (item.hasVideo() && !item.isUpcoming) {
                        previous = item
                    }
                }
            }
        }

        return result
    }

    private fun clearSuggestionsIfNeeded(video: Video?) {
        val player = getPlayer() ?: return
        if (video == null) {
            return
        }

        // Frees a lot of memory
        if (video.isRemote || !player.isSuggestionsShown()) {
            player.clearSuggestions()
        }
    }

    private fun updateSuggestions(mediaItemMetadata: MediaItemMetadata, video: Video) {
        mSuggestions = mediaItemMetadata.suggestions

        if (!syncCurrentVideo(mediaItemMetadata, video)) {
            return
        }

        appendSuggestions(video, mediaItemMetadata)

        // After video suggestions
        callListener(mediaItemMetadata)
    }

    private fun appendSuggestions(video: Video?, mediaItemMetadata: MediaItemMetadata) {
        val player = getPlayer()
        if (video == null || player == null) {
            return
        }

        if (!video.isRemote && player.isSuggestionsShown()) {
            Log.d(TAG, "Suggestions is opened. Seems that user want to stay here.")
            return
        }

        player.clearSuggestions() // clear previous videos

        appendChaptersIfNeeded(mediaItemMetadata)

        mergePlaybackAndRemoteQueueIfNeeded(video, mediaItemMetadata)

        appendSectionPlaylistIfNeeded(video)

        val suggestions = mediaItemMetadata.suggestions

        if (suggestions == null) {
            val msg = "loadSuggestions: Can't obtain suggestions for video: " + video.getTitle()
            Log.e(TAG, msg)
            return
        }

        var suggestRows = -1

        if (GeneralData.instance(getContext()).isChildModeEnabled || getPlayerTweaksData().isSuggestionsDisabled()) {
            suggestRows = if (video.hasPlaylist()) 1 else 0
        }

        // Only the rows shown
        val shown: List<MediaGroup> =
            (if (suggestRows != -1 && suggestRows < suggestions.size) ArrayList(suggestions.subList(0, suggestRows)) else suggestions)
                .filterNotNull()

        // Held until the channels AiSList hides are known, so their videos never appear (see HiddenVideoResolver).
        // A new video disposes it with the rest.
        mActions.add(
            HiddenVideoResolver.resolveGroups(getContext(), Observable.just(shown), null)
                .subscribe(
                    { resolved -> appendSuggestionRows(video, resolved) },
                    { error -> Log.e(TAG, String.format("appendSuggestions error: %s", error.message)) }
                )
        )
    }

    private fun appendSuggestionRows(video: Video, suggestions: List<MediaGroup>) {
        val player = getPlayer() ?: return

        var groupIndex = -1

        for (group in suggestions) {
            groupIndex++

            // Remove duplicated playlist
            if (groupIndex == 0 && video.isSectionPlaylistEnabled(getContext()) && video.belongsToSamePlaylistGroup()) {
                continue
            }

            if (group != null && !group.isEmpty()) {
                val videoGroup = VideoGroup.from(group)

                if (TextUtils.isEmpty(videoGroup.getTitle())) {
                    videoGroup.setTitle(getContext()?.getString(R.string.suggestions))
                    if (getPlayerTweaksData().isSuggestionsHorizontallyScrolled()) {
                        videoGroup.setId(videoGroup.getTitle()!!.hashCode()) // merge by the id
                    }
                }

                player.updateSuggestions(videoGroup)
                mBrowseProcessor.process(videoGroup)

                if (groupIndex == 0) {
                    focusAndContinueIfNeeded(videoGroup)
                } else {
                    continueGroupIfNeeded(videoGroup)
                }
            }
        }
    }

    /**
     * Merge remote queue with player's queue (when phone cast just started or user clicked on playlist item)
     */
    private fun mergePlaybackAndRemoteQueueIfNeeded(video: Video, metadata: MediaItemMetadata) {
        // Ensure that the user pressed video thumb on the phone
        if (video.isRemote && video.remotePlaylistId != null) {
            // Create user queue from remote queue

            val suggestions = metadata.suggestions

            if (suggestions != null && suggestions.isNotEmpty()) {
                val remoteRow = suggestions[0]

                val remoteGroup = VideoGroup.from(remoteRow)

                (suggestions as MutableList<MediaGroup?>).remove(remoteRow)
                appendRemoteQueueIfNeeded(video, remoteGroup)
            }
        } else {
            appendPlaybackQueueIfNeeded()
        }
    }

    private fun mergeUserAndRemoteQueue(videoGroup: VideoGroup) {
        if (getPlayer() == null)
            return

        val video = getVideo() ?: return
        if (videoGroup.isQueue) {
            markAsQueued(videoGroup.videos, video)
            Playlist.instance().addAll(videoGroup.videos)
            Playlist.instance().setCurrent(video)
        }
    }

    /**
     * The phone's queue, but the video playing: Close and Pause after each video go on with it, as with one added to the queue here
     * (see Video#isQueued)
     */
    private fun markAsQueued(videos: List<Video>, current: Video) {
        for (item in videos) {
            if (item != current) {
                item.isQueued = true
            }
        }
    }

    private fun appendPlaybackQueueIfNeeded() {
        val player = getPlayer() ?: return

        val playlist = Playlist.instance()

        if (playlist.hasNext()) {
            val queue = playlist.getAllAfterCurrent()

            val videoGroup = VideoGroup.from(queue)
            videoGroup.setTitle(getContext()?.getString(R.string.action_playback_queue))
            videoGroup.setId(videoGroup.getTitle()!!.hashCode())
            videoGroup.setType(MediaGroup.TYPE_PLAYBACK_QUEUE)

            player.updateSuggestions(videoGroup)
        }
    }

    private fun appendRemoteQueueIfNeeded(video: Video, remoteGroup: VideoGroup) {
        val player = getPlayer() ?: return

        remoteGroup.removeAllBefore(video)
        remoteGroup.stripPlaylistInfo() // prefer user queue even when a phone disconnected

        if (remoteGroup.contains(video)) {
            val playlist = Playlist.instance()
            playlist.removeAllAfterCurrent()
            markAsQueued(remoteGroup.videos, video)
            playlist.addAll(remoteGroup.videos)
            playlist.setCurrent(video)
        }

        remoteGroup.setTitle(getContext()?.getString(R.string.action_playback_queue))
        remoteGroup.setId(remoteGroup.getTitle()!!.hashCode())
        remoteGroup.setType(MediaGroup.TYPE_PLAYBACK_QUEUE)
        remoteGroup.isQueue = true

        remoteGroup.setAction(VideoGroup.ACTION_REPLACE)
        player.updateSuggestions(remoteGroup)

        if (!remoteGroup.contains(video) && remoteGroup.getSize() < 100) {
            continueGroup(remoteGroup, { group -> appendRemoteQueueIfNeeded(video, group) }, false)
        }
    }

    private fun addChapterMarkersIfNeeded() {
        val player = getPlayer() ?: return
        val chapters = mChapters ?: return

        player.setSeekBarSegments(toSeekBarSegments(chapters))
    }

    private fun appendChapterSuggestionsIfNeeded() {
        val player = getPlayer() ?: return
        val chapters = mChapters ?: return

        val videoGroup = VideoGroup.fromChapters(chapters, getContext()?.getString(R.string.chapters))

        player.updateSuggestions(videoGroup)
    }

    private fun startChapterNotificationServiceIfNeeded() {
        if (getPlayerTweaksData().isChapterNotificationEnabled()) {
            Utils.postDelayed(mChapterHandler, 1_000) // small delay to give a chance to complete dialog transitions
        }
    }

    private fun startChapterNotificationServiceIfNeededInt() {
        // Posted with a delay: the player may be gone by then
        val player = getPlayer() ?: return

        Utils.removeCallbacks(mChapterHandler)

        val currentChapter = getCurrentChapter()
        showChapterDialog(currentChapter?.first)

        if (mChapters == null) {
            return
        }

        val positionMs = player.getPositionMs()

        val chapter = getNextChapter()

        if (chapter != null) {
            Utils.postDelayed(mChapterHandler, ((chapter.startTimeMs - positionMs) * player.getSpeed()).toLong())
        }
    }

    private fun appendChaptersIfNeeded(mediaItemMetadata: MediaItemMetadata) {
        mChapters = mediaItemMetadata.chapters

        addChapterMarkersIfNeeded()
        appendChapterSuggestionsIfNeeded()
        startChapterNotificationServiceIfNeeded()
        focusCurrentChapter()
    }

    private fun appendSectionPlaylistIfNeeded(video: Video) {
        val player = getPlayer() ?: return

        if (!video.isSectionPlaylistEnabled(getContext())) {
            // Important fix. Gives priority to playlist or suggestion.
            mNextSectionVideo = null
            return
        }

        val group = video.getGroup()

        if (group != null) {
            // Make the index consistent with the other sections.
            group.setPosition(-1)
            player.updateSuggestions(group)

            if (getShortsGroup(video) != null) {
                // A Short goes on with its group without it, which loads the group's next page once (see continueShortsGroup)
                focusAndContinueIfNeeded(group)
            } else {
                focusAndContinueIfNeeded(group) { findNextSectionVideoIfNeeded(video) }
            }
        }
    }

    private fun markAsQueueIfNeeded(item: Video?) {
        if (item == null) {
            return
        }

        val afterCurrent = Playlist.instance().getAllAfterCurrent()

        if (afterCurrent.contains(item)) {
            item.fromQueue = true
        }
    }

    private fun focusCurrentChapter() {
        val player = getPlayer() ?: return
        if (!player.isControlsShown()) {
            return
        }

        val group = player.getSuggestionsByIndex(0)

        if (group == null || group.isEmpty() || !group.videos[0].isChapter) {
            return
        }

        val currentChapter = getCurrentChapter()

        if (currentChapter != null) {
            player.focusSuggestedItem(currentChapter.second)
            player.setSeekPreviewTitle(currentChapter.first.title)
        }
    }

    private fun updateSeekPreviewTitle(positionMs: Long) {
        val player = getPlayer() ?: return
        if (!player.isControlsShown()) {
            return
        }

        val currentChapter = getCurrentChapter(positionMs)

        if (currentChapter != null) {
            player.setSeekPreviewTitle(currentChapter.first.title)
        }
    }

    private fun toSeekBarSegments(chapters: List<ChapterItem>?): List<SeekBarSegment>? {
        if (chapters == null) {
            return null
        }

        val player = getPlayer() ?: return null
        val context = getContext() ?: return null

        val result = ArrayList<SeekBarSegment>()
        val markLengthMs = player.getDurationMs() / 10000

        for (chapter in chapters) {
            if (chapter.startTimeMs == 0L) {
                continue
            }

            val seekBarSegment = SeekBarSegment()
            val startRatio = chapter.startTimeMs.toFloat() / player.getDurationMs() // Range: [0, 1]
            val endRatio = (chapter.startTimeMs + markLengthMs).toFloat() / player.getDurationMs() // Range: [0, 1]
            seekBarSegment.startProgress = startRatio
            seekBarSegment.endProgress = endRatio
            seekBarSegment.color = ContextCompat.getColor(context, R.color.black)
            result.add(seekBarSegment)
        }

        return result
    }

    /**
     * Most tiny ui has 8 cards in a row or 24 in grid.
     */
    private fun continueGroupIfNeeded(group: VideoGroup) {
        val player = getPlayer() ?: return

        if (MediaServiceManager.instance().shouldContinueRowGroup(getContext(), group)) {
            continueGroup(group, player.isSuggestionsShown())
        }
    }

    private fun focusAndContinueIfNeeded(group: VideoGroup?) {
        focusAndContinueIfNeeded(group) { }
    }

    private fun focusAndContinueIfNeeded(group: VideoGroup?, onDone: Runnable) {
        val player = getPlayer() ?: return

        val video = getVideo()

        if (group == null || group.isEmpty() || video == null || !video.hasVideo()) {
            return
        }

        val index = group.videos.indexOf(video)

        if (index >= 0) { // continuation group starts with zero index
            Log.d(TAG, String.format("Found current video index: %s", index))
            val found = group.videos[index]
            if (!found.isMix() || video.isSectionPlaylistEnabled(getContext())) {
                player.focusSuggestedItem(found)
            }
            mFocusCount = 0 // Stop the continuation loop
            onDone.run()
        } else if (mFocusCount > MAX_PLAYLIST_CONTINUATIONS || !video.hasPlaylist()) {
            // Stop the continuation loop. Maybe the video isn't there.
            mFocusCount = 0
            onDone.run()
        } else {
            // load more and repeat. Each page is a /next: the report tells how long before each /next the last walk was.
            NextRequests.onPlaylistWalkPage(mFocusCount == 0)
            continueGroup(group, { newGroup -> focusAndContinueIfNeeded(newGroup, onDone) }, player.isSuggestionsShown())
            mFocusCount++
        }
    }

    private fun findNextSectionVideoIfNeeded(video: Video) {
        //if (getPlayerData().getPlaybackMode() == PlayerConstants.PLAYBACK_MODE_SHUFFLE) {
        //    findRandomSectionVideo(video);
        //} else {
        //    findNextSectionVideo(video);
        //}

        findNextSectionVideo(video)
    }

    private fun findRandomSectionVideo(video: Video) {
        val player = getPlayer() ?: return

        mNextSectionVideo = null

        val group = video.getGroup()

        if (group == null || group.isEmpty()) {
            return
        }

        val currentIdx = group.indexOf(video)

        val nextIdx = Utils.getRandomIndex(currentIdx, group.getSize())

        mNextSectionVideo = group.get(nextIdx)
        player.setNextTitle(mNextSectionVideo)
    }

    private fun findNextSectionVideo(video: Video) {
        val player = getPlayer() ?: return

        mNextSectionVideo = null

        val group = video.getGroup()

        if (group == null || group.isEmpty()) {
            return
        }

        val videos = group.videos
        var found = false

        for (current in videos) {
            if (found && current.hasVideo() && !current.isUpcoming && !isSameVideo(current.videoId, video)) {
                mNextRetryCount = 0
                mNextSectionVideo = current
                player.setNextTitle(mNextSectionVideo)
                return
            }

            if (current == video) {
                found = true
            }
        }

        if (mNextRetryCount > 0) {
            mNextRetryCount = 0
        } else {
            continueGroup(group, { continuation -> findNextSectionVideoIfNeeded(video) }, player.isSuggestionsShown())
            mNextRetryCount++
        }
    }

    private fun showChapterDialog(chapter: ChapterItem?) {
        val dialogPresenter = AppDialogPresenter.instance(getContext())

        if (dialogPresenter.isDialogShown() && dialogPresenter.id != CHAPTER_NOTIFICATION_Id) {
            // Another dialog is opened. Don't distract a user.
            return
        }

        if (dialogPresenter.isDialogShown() && getPlayer() != null && !getPlayer()!!.isPlaying()) {
            return
        }

        dialogPresenter.closeDialog() // remove previous dialog

        if (chapter == null || getPlayer() == null || getPlayer()!!.isOverlayShown()) {
            return
        }

        val acceptOption = UiOptionItem.from(
            chapter.title,
            {
                // return to previous dialog or close if no other dialogs in stack
                dialogPresenter.closeDialog()
                onNextChapter()
            }
        )

        dialogPresenter.appendSingleButton(acceptOption)

        dialogPresenter.enableTransparent(true)
        dialogPresenter.enableOverlay(true)
        dialogPresenter.enableExpandable(false)
        dialogPresenter.setId(CHAPTER_NOTIFICATION_Id)
        dialogPresenter.showDialog()
    }

    private fun getNextChapter(): ChapterItem? {
        val player = getPlayer() ?: return null
        val chapters = mChapters ?: return null

        val positionMs = player.getPositionMs()
        for (chapter in chapters) {
            if (chapter.startTimeMs > (positionMs + 3_000)) {
                return chapter
            }
        }

        return null
    }

    private fun getCurrentChapter(): Pair<ChapterItem, Int>? {
        val player = getPlayer() ?: return null
        if (mChapters == null) {
            return null
        }

        return getCurrentChapter(player.getPositionMs())
    }

    private fun getCurrentChapter(positionMs: Long): Pair<ChapterItem, Int>? {
        val chapters = mChapters ?: return null

        var currentChapter: ChapterItem? = null
        var idx = -1

        for (chapter in chapters) {
            if (chapter.startTimeMs > (positionMs + 3_000)) {
                break
            }
            currentChapter = chapter
            idx++
        }

        return if (currentChapter != null) Pair(currentChapter, idx) else null
    }

    private fun callListener(mediaItemMetadata: MediaItemMetadata) {
        getMainController()?.onMetadata(mediaItemMetadata)
    }

    private fun disposeActions() {
        RxHelper.disposeActions(mActions)
        Utils.removeCallbacks(mRetryMetadata)
        mIsMetadataRetryDue = false

        // Dropped: asked again when the next video waits for it (see requestMetadata)
        if (mIsMetadataLoading) {
            mIsMetadataLoading = false
            Plays.onMetadataDone(mMetadataVideoId, Plays.METADATA_CANCELLED, null)
        }

        mChapters = null
        mNextSectionVideo = null
        mSuggestions = null
        if (this::mBrowseProcessor.isInitialized) {
            mBrowseProcessor.dispose()
        }
    }

    private fun appendDislikes(video: Video?) {
        if (video == null) {
            return
        }

        if (!getPlayerTweaksData().isLikesCounterEnabled()) {
            video.likeCount = null
            video.dislikeCount = null
            getPlayer()?.setVideo(video)
            return
        }

        val dislikeDataObserve = mMediaItemService.getDislikeDataObserve(video.videoId)

        val dislikeAction = dislikeDataObserve.subscribe(
            { dislikeData ->
                video.sync(dislikeData)
                getPlayer()?.setVideo(video)
            },
            { Log.e(TAG, "Dislike not working...") }
        )

        mActions.add(dislikeAction)
    }

    companion object {
        private val TAG = SuggestionsController::class.java.simpleName
        private const val MAX_PLAYLIST_CONTINUATIONS = 20
        private const val CHAPTER_NOTIFICATION_Id = 565

        /**
         * At most this many cards after the Short playing in its group, the group's next page is loaded ahead (see
         * continueShortsGroupIfNeeded)
         */
        private const val SHORTS_CONTINUE_AHEAD = 5

        /**
         * A failed load of the video's metadata (YouTube's /next, which says what plays next) is asked again after these, one after
         * another: its one load failing on a proxy left the end of the video waiting for it for good, the last frame up and Next doing
         * nothing (YFYMBQ6A, electriceel#157). The next video waited for asks a round of its own (see requestMetadata).
         */
        @JvmField
        val METADATA_RETRY_MS = longArrayOf(2_000, 5_000, 15_000)

        /**
         * What the user is told, and the diagnostics have: why, and the host of the server it failed with (see ErrorMessages#describe),
         * e.g. "HTTP 429 (www.youtube.com)" or "timed out (www.youtube.com)", not the IllegalStateException that carries it
         */
        @VisibleForTesting
        @JvmStatic
        fun describeMetadataError(error: Throwable): String {
            val description = ErrorMessages.describe(error)

            return description ?: error.javaClass.simpleName
        }
    }
}
