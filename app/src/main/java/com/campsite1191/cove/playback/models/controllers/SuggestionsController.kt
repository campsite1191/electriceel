package com.campsite1191.cove.playback.models.controllers

import android.text.TextUtils
import android.util.Log
import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting
import androidx.core.content.ContextCompat
import androidx.core.content.res.getColorOrThrow
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.di.BrowseProcessorManagerEntryPoint
import com.campsite1191.cove.di.GeneralDataEntryPoint
import com.campsite1191.cove.di.PlaybackEntryPoint
import com.campsite1191.cove.manager.BrowseProcessor
import com.campsite1191.cove.manager.EpisodeOrderResolver
import com.campsite1191.cove.manager.HiddenVideoResolver
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.manager.MembersVideos
import com.campsite1191.cove.manager.WatchLaterManager
import com.campsite1191.cove.media.googlecommon.common.helpers.ConnectionErrors
import com.campsite1191.cove.media.googlecommon.common.helpers.NoAnswerException
import com.campsite1191.cove.media.mediaserviceinterfaces.ContentService
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ChapterItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.media.mediaserviceinterfaces.data.PlaylistInfo
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.model.Playlist
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.playback.models.BasePlayerController
import com.campsite1191.cove.playback.models.ui.SeekBarSegment
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.util.ErrorMessages
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.helpers.MessageHelpers
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.properties.Delegates

open class SuggestionsController(
    private val hiddenVideoResolver: HiddenVideoResolver
) : BasePlayerController() {
    private val actions: MutableList<Job?> = ArrayList()
    @get:JvmName("mediaItemServiceField")
    override var mediaItemService: MediaItemService by Delegates.notNull()
    @get:JvmName("contentServiceField")
    override var contentService: ContentService by Delegates.notNull()
    private var browseProcessorBacking: BrowseProcessor? = null
    private var browseProcessor: BrowseProcessor
        get() = requireNotNull(browseProcessorBacking)
        set(value) { browseProcessorBacking = value }
    private var nextSectionVideo: Video? = null
    private var episodeOrderAction: Job? = null
    private var episodeOrderVideoId: String? = null
    private var episodeOrder: List<Video>? = null

    /**
     * Of the video playing, as its metadata gave them: a video to play instead of the next one the Members setting hides (see getNext)
     */
    private var suggestionsValue: List<MediaGroup?>? = null
    private var focusCount = 0
    private var nextRetryCount = 0
    private var chaptersValue: List<ChapterItem>? = null
    private val chapterHandler: Runnable = { startChapterNotificationServiceIfNeededInt() }

    /**
     * The load of the next page of a Shorts group (see continueShortsGroup): one at a time, of the group in mShortsContinueGroup. A new
     * video doesn't dispose it: the next Shorts play on with that page.
     */
    private var shortsContinueAction: Job? = null
    private var shortsContinueGroup: VideoGroup? = null

    /**
     * Waits for the next Short of mNextShortVideo, run once its group's next page has it (see loadNextShort)
     */
    private var nextShortCallback: Runnable? = null
    private var nextShortVideo: Video? = null

    /**
     * Of the last load of the metadata (see loadSuggestions): going on, failed or asked again soon
     */
    private var metadataVideoId: String? = null
    private var isMetadataLoadingValue = false
    private var isMetadataRetryDue = false

    /**
     * Of mMetadataVideoId, since its last load that answered, or the last round asked (see requestMetadata)
     */
    private var metadataFailures = 0

    /**
     * Why the last load of mMetadataVideoId failed, null when it answered
     */
    private var metadataErrorValue: String? = null
    private val retryMetadata: Runnable = {
        isMetadataRetryDue = false
        val video = videoProp

        if (video != null && Helpers.equals(video.videoId, metadataVideoId) && !video.isSynced) {
            loadSuggestions(video, METADATA_RETRY)
        }
    }

    private fun interface OnVideoGroup {
        fun onVideoGroup(group: VideoGroup)
    }

    private fun interface OnMetadata {
        fun onMetadata(metadata: MediaItemMetadata)
    }

    override fun onInit() {
        browseProcessor = BrowseProcessorManagerEntryPoint.from(contextValue)
            .create(PlaybackEntryPoint.from(requireNotNull(contextValue))::syncItem)
        mediaItemService = YouTubeServiceManager.instance.mediaItemService
        contentService = YouTubeServiceManager.instance.contentService
    }

    override fun onNewVideo(video: Video?) {
        // Remote control fix. Slow network fix. Suggestions may still be loading.
        // This could lead to changing current video info (title, id etc) to wrong one.
        disposeActions()
        disposeEpisodeOrder()
        // mCurrentGroup = video.getGroup(); // disable garbage collected
        // appendNextSectionVideoIfNeeded(video); // ConcurrentModificationException error
    }

    /**
     * Improve video load time by running a fetch after load event
     */
    override fun onVideoLoaded(item: Video?) {
        loadSuggestions(item, METADATA_START)
        resolveEpisodeOrder(item)
        continueShortsGroupIfNeeded(item)
    }

    // Could make negative impact on the video load time.
    // @Override
    // public void onSourceChanged(Video item) {
    //    loadSuggestions(item);
    // }

    override fun onEngineReleased() {
        disposeActions()
        disposeEpisodeOrder()
        disposeShortsActions()
    }

    override fun onFinish() {
        disposeActions()
        disposeEpisodeOrder()
        disposeShortsActions()
    }

    override fun onScrollEnd(item: Video?) {
        if (item == null) {
            Log.e(TAG, "Can't scroll. Video is null.")
            return
        }

        continueGroup(item.group)
    }

    override fun onScrollNearEnd(item: Video?) {
        if (item == null) {
            Log.e(TAG, "Can't scroll. Video is null.")
            return
        }

        continueGroup(item.group, false)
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
        if (playerProp == null) {
            return
        }

        if (requireNotNull(playerProp).isControlsShown()) {
            focusCurrentChapter()
        } else {
            startChapterNotificationServiceIfNeeded()
        }
    }

    override fun onSeekPositionChanged(positionMs: Long) {
        if (playerProp != null && requireNotNull(playerProp).isControlsShown()) {
            updateSeekPreviewTitle(positionMs)
        }
    }

    /**
     * To the previous chapter's start (or start of current chapter if >3s into it).
     */
    fun onPreviousChapter() {
        val player = playerProp ?: return
        val chapters = chaptersValue ?: return
        if (chapters.isEmpty()) return

        val posMs = player.positionMsValue
        val current = findChapterIndex(chapters, posMs)
        val target = when {
            current <= 0 -> chapters.first()
            posMs - chapters[current].startTimeMs > 3_000L -> chapters[current]
            else -> chapters[current - 1]
        }
        player.updatePositionMs(target.startTimeMs.coerceAtLeast(0L))
        if (!target.title.isNullOrBlank()) {
            MessageHelpers.showMessage(contextValue, target.title)
        }
    }

    private fun findChapterIndex(chapters: List<ChapterItem>, positionMs: Long): Int {
        var idx = 0
        for (i in chapters.indices) {
            if (chapters[i].startTimeMs <= positionMs) idx = i else break
        }
        return idx
    }

    /**
     * To the next chapter's start, or to the end of the video after the last one (or when it has none)
     */
    fun onNextChapter() {
        val player = playerProp ?: return

        val nextChapter = nextChapterValue
        player.updatePositionMs(nextChapter?.startTimeMs ?: player.durationMsValue)
        if (nextChapter != null) {
            MessageHelpers.showMessage(contextValue, nextChapter.title)
        }
    }

    override fun onTickle() {
        updateLiveDescription()
    }

    private fun updateLiveDescription() {
        val player = playerProp ?: return
        if (!player.isPlaying()) {
            return
        }

        val video = videoProp

        if (video == null || !video.isLive || Coroutines.isAnyActionRunning(actions)) {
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
        val player = playerProp
        if (player == null || group == null) {
            Log.e(TAG, "Can't continue group. The group is null.")
            return
        }

        Log.d(TAG, "continueGroup: start continue group: " + group.title)

        if (showLoading) {
            player.showProgressBar(true)
        }

        val mediaGroup = group.mediaGroup

        val continueAction = hiddenVideoResolver.resolveGroup(contentService.continueGroupObserve(mediaGroup), group.section)
            .subscribe(
                { continueMediaGroup ->
                    playerProp?.showProgressBar(false)

                    val videoGroup = VideoGroup.from(group, continueMediaGroup)
                    playerProp?.updateSuggestions(videoGroup)
                    browseProcessor.process(videoGroup)

                    mergeUserAndRemoteQueue(videoGroup)

                    if (callback != null) {
                        callback.onVideoGroup(videoGroup)
                    } else {
                        continueGroupIfNeeded(videoGroup)
                    }
                },
                { error ->
                    Log.e(TAG, String.format("continueGroup error: %s", error.message))
                    playerProp?.showProgressBar(false)
                },
                { playerProp?.showProgressBar(false) }
            )

        actions.add(continueAction)
    }

    /**
     * @return false when the video isn't played on (see skipMembersVideo): its suggestions aren't added
     */
    private fun syncCurrentVideo(mediaItemMetadata: MediaItemMetadata, video: Video): Boolean {
        val player = playerProp ?: return false

        video.sync(mediaItemMetadata)
        player.updateVideo(video)

        // Its own badge says it, not its card (e.g. YouTube's next one): a member account plays it, unless the Members setting hides it
        if (video.membersLabel != null) {
            MembersVideos.add(video.videoId)
        }

        val loader = getController(VideoLoaderController::class.java)

        // Or it was skipped before this said what's next (its formats failed first, see VideoLoaderController.skipMembersVideo)
        if (loader != null && (MembersVideos.isHidden(contextValue, video) || loader.isMembersSkipPending(video)) &&
            loader.skipMembersVideo(video)
        ) {
            return false
        }

        player.updateNextTitle(nextValue)

        appendDislikes(video)

        return true
    }

    fun loadSuggestions(video: Video?) {
        loadSuggestions(video, METADATA_OTHER)
    }

    /**
     * @param trigger what asked for it, one of the Plays.METADATA_ triggers
     */
    private fun loadSuggestions(video: Video?, trigger: String) {
        if (isEmbedPlayer()) {
            return
        }

        clearSuggestionsIfNeeded(video)
        loadMetadata(video, trigger) { metadata -> updateSuggestions(metadata, requireNotNull(video)) }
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

        if (Helpers.equals(video.videoId, metadataVideoId)) {
            metadataFailures = 0
        }

        loadSuggestions(video, trigger)
    }

    /**
     * A load of the metadata of the video playing goes on, or one is due after a failure (see METADATA_RETRY_MS)
     */
    open fun isMetadataPending(): Boolean {
        val video = videoProp

        return video != null && Helpers.equals(video.videoId, metadataVideoId) && (isMetadataLoadingValue || isMetadataRetryDue)
    }

    /**
     * Why the last load of the metadata of the video playing failed, and the host of the server it failed with (see
     * describeMetadataError), e.g. "HTTP 429 (www.youtube.com)" or "timed out (www.youtube.com)". Null when it answered, or none was
     * made.
     */
    open val metadataError: String? get() {
        val video = videoProp

        return if (video != null && Helpers.equals(video.videoId, metadataVideoId)) metadataErrorValue else null
    }

    private fun isMetadataLoading(video: Video): Boolean = isMetadataLoadingValue && Helpers.equals(video.videoId, metadataVideoId)

    /**
     * @param trigger what asked for it (one of the Plays.METADATA_ triggers): its load is tracked, asked again after a failure. Null
     *                for one that isn't (a live video's description, refreshed).
     */
    private fun loadMetadata(video: Video?, trigger: String?, callback: OnMetadata) {
        disposeActions()

        if (video == null) {
            Log.e(TAG, "loadSuggestions: video is null")
            return
        }

        // NOTE: Load suggestions from mediaItem isn't robust. Because playlistId may be initialized from RemoteControlManager.
        // Video might be loaded from Channels section (has playlistParams)
        val observable = mediaItemService.getMetadataObserve(video.videoId, video.resolvedPlaylistId(), video.playlistIndex, video.playlistParams)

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
                    if (!isNoAnswer(error) && (trigger == null || metadataFailures == 0)) {
                        MessageHelpers.showLongMessage(contextValue, "loadSuggestions error: %s", reason)
                    }

                    if (trigger != null) {
                        onMetadataFailed(video, reason)
                    }

                    error.printStackTrace()
                }
            )

        actions.add(metadataAction)
    }

    private fun onMetadataAsked(video: Video, trigger: String) {
        if (!Helpers.equals(video.videoId, metadataVideoId)) {
            metadataVideoId = video.videoId
            metadataFailures = 0
            metadataErrorValue = null
        }

        isMetadataLoadingValue = true
    }

    private fun onMetadataLoaded(video: Video) {
        isMetadataLoadingValue = false
        metadataFailures = 0
        metadataErrorValue = null
    }

    private fun onMetadataFailed(video: Video, reason: String) {
        isMetadataLoadingValue = false
        metadataErrorValue = reason

        if (metadataFailures < METADATA_RETRY_MS.size) {
            isMetadataRetryDue = true
            Utils.postDelayed(retryMetadata, METADATA_RETRY_MS[metadataFailures])
        }

        metadataFailures++
    }

    /**
     * Got no answer to read: the network failed, the server answered with an error or nothing (see RetrofitHelper#takeNoAnswerReason)
     */
    private fun isNoAnswer(error: Throwable?): Boolean = error is NoAnswerException || ConnectionErrors.isConnectionError(error) || error?.cause is IOException ||
        ErrorMessages.isNullResult(error)

    /**
     * The video played next: of the queue, the mix, the section the video was opened from, else YouTube's next one. A Short of the
     * Shorts section or of the Shorts row of Home goes on with its group only: null till the group's next page has the next one (see
     * getShortsGroup). Not one only the channel's members watch, which the Members setting hides (see MembersVideos): the queue's one
     * after it, else the first suggestion. YouTube's next one is only an id and a title: it's known to be such when a card of it was
     * seen (e.g. the suggestions), or once it was tried.
     */
    open val nextValue: Video? get() {
        if (playerProp == null || videoProp == null) {
            return null
        }

        val next = nextInt

        if (!MembersVideos.isHidden(contextValue, next)) {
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
        val queue = Playlist.instance.allAfterCurrent

        for (video in queue) {
            if (!MembersVideos.isHidden(contextValue, video)) {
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
        val suggestions = suggestionsValue ?: return null
        val current = videoProp ?: return null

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

                if (video.hasVideo() && !video.isChapter && !video.isUpcoming && !Helpers.equals(video.videoId, current.videoId) &&
                    !MembersVideos.isHidden(contextValue, video)
                ) {
                    return video
                }
            }
        }

        return null
    }

    private fun resolveEpisodeOrder(video: Video?) {
        disposeEpisodeOrder()

        val current = video ?: return
        val videoId = current.videoId ?: return
        if (current.isLive || current.isUpcoming || isEmbedPlayer()) {
            return
        }

        val activePlaylistId = current.findPlaylistId()
        val orderFlow: Flow<List<Video>?> = when {
            activePlaylistId != null && !isEpisodePlaylistId(activePlaylistId) -> flowOf(null)
            activePlaylistId != null -> contentService.getPlaylistVideosObserve(activePlaylistId).map { group ->
                findEpisodeOrder(current, group, current.group?.title ?: current.playlistInfo?.title)
            }
            else -> discoverEpisodeOrder(current)
        }

        episodeOrderAction = orderFlow.subscribe(
            { order ->
                if (videoProp?.videoId == videoId) {
                    episodeOrderVideoId = videoId.takeIf { order != null }
                    episodeOrder = order
                    playerProp?.updateNextTitle(nextValue)
                }
            },
            { error -> Log.e(TAG, String.format("episode order lookup error: %s", error.message)) }
        )
    }

    private fun discoverEpisodeOrder(video: Video): Flow<List<Video>?> = flow {
        val videoId = video.videoId
        if (videoId == null) {
            emit(null)
            return@flow
        }

        val playlists = mediaItemService.getPlaylistsInfoObserve(videoId).first()
            .filter { it.isSelected && isEpisodePlaylistId(it.playlistId) }
        val semaphore = Semaphore(MAX_EPISODE_PLAYLIST_LOOKUPS)
        val orders = coroutineScope {
            playlists.map { playlist ->
                async {
                    semaphore.withPermit { loadEpisodeOrder(video, playlist) }
                }
            }.awaitAll().filterNotNull()
        }
        val nextVideoId = EpisodeOrderResolver.agreeingNextVideoId(videoId, orders.map { order -> order.mapNotNull { it.videoId } })
        emit(orders.firstOrNull { order -> order.any { it.videoId == nextVideoId } }.takeIf { nextVideoId != null })
    }

    private suspend fun loadEpisodeOrder(video: Video, playlist: PlaylistInfo): List<Video>? {
        val playlistId = playlist.playlistId ?: return null

        return try {
            val group = contentService.getPlaylistVideosObserve(playlistId).first()
            findEpisodeOrder(video, group, playlist.title)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Log.e(TAG, String.format("episode playlist lookup error: %s", error.message))
            null
        }
    }

    private fun findEpisodeOrder(video: Video, group: MediaGroup, playlistTitle: String?): List<Video>? {
        val videos = group.mediaItems.orEmpty().mapNotNull { item -> Video.from(item) }
        val indexes = EpisodeOrderResolver.resolve(
            playlistTitle ?: group.title,
            videos.map { item ->
                EpisodeOrderResolver.Episode(
                    item.unlocalizedTitle ?: item.title,
                    item.hasVideo() && !item.isLive && !item.isUpcoming && !item.isChapter
                )
            }
        ) ?: return null
        val order = indexes.map(videos::get)

        return order.takeIf { episodes -> episodes.any { isSameVideo(it.videoId, video) } }
    }

    private fun getEpisodeNextVideo(current: Video): Video? {
        if (current.isShuffled || !Helpers.equals(episodeOrderVideoId, current.videoId)) {
            return null
        }

        val order = episodeOrder ?: return null
        val currentIndex = order.indexOfFirst { isSameVideo(it.videoId, current) }
        if (currentIndex < 0) {
            return null
        }

        return order.drop(currentIndex + 1).firstOrNull { item ->
            item.hasVideo() && !item.isLive && !item.isUpcoming && !isSameVideo(item.videoId, current)
        }
    }

    private fun isEpisodePlaylistId(playlistId: String?): Boolean = playlistId != null &&
        !Helpers.equalsAny(playlistId, WatchLaterManager.WATCH_LATER_PLAYLIST_ID, LIKED_PLAYLIST_ID, Video.PLAYLIST_LIKED_MUSIC) &&
        !playlistId.startsWith(MIX_PLAYLIST_PREFIX)

    private fun disposeEpisodeOrder() {
        Coroutines.disposeActions(episodeOrderAction)
        episodeOrderAction = null
        episodeOrderVideoId = null
        episodeOrder = null
    }

    private val nextInt: Video? get() {
        val current = videoProp ?: return null
        var result: Video? = null
        val next = Playlist.instance.next
        val shortsGroup = getShortsGroup(current)
        val episodeNext = getEpisodeNextVideo(current)
        // YouTube's next video, but the one playing (see isSameVideo)
        val hasNextItem = current.nextMediaItem != null && !isSameVideo(current.nextMediaItem?.videoId, current)

        if (next != null && !isSameVideo(next.videoId, current)) {
            next.fromQueue = true
            result = next
        } else if (shortsGroup != null) {
            result = getNextFromGroup(current, shortsGroup)
        } else if (!current.isShuffled &&
            Helpers.startsWith(current.resolvedPlaylistId(), MIX_PLAYLIST_PREFIX) &&
            current.hasNextPlaylist() && hasNextItem
        ) {
            result = current.nextMediaItem?.let { Video.from(it) }
        } else if (episodeNext != null) {
            result = episodeNext
        } else if (nextSectionVideo != null && !current.isShuffled) {
            result = nextSectionVideo
        } else if (hasNextItem) {
            result = current.nextMediaItem?.let { Video.from(it) }
        }

        return result
    }

    /**
     * The video playing again: the next video is never it, which played it again with Repeat off. YouTube's next one is it when a
     * playlist has it twice in a row; the cards of a row and the queue are told apart by the video (see Video#equals), checked anyway.
     */
    private fun isSameVideo(videoId: String?, current: Video?): Boolean = videoId != null && current != null && videoId == current.videoId

    /**
     * The group of a Short of the Shorts section or of the Shorts row of Home (see Video.belongsToShortsGroup): the next video is its next
     * one, as the previous one is (see getPreviousFromGroup), never YouTube's next video (SmartTube #6490), whatever the section playlist
     * setting. Null for another video, or one its group doesn't have.
     */
    @Nullable
    private fun getShortsGroup(video: Video?): VideoGroup? {
        if (video == null || !video.belongsToShortsGroup()) {
            return null
        }

        val group = video.group // read once: a weak reference

        return if (group != null && group.indexOf(video) >= 0) group else null
    }

    /**
     * The video playing is a Short that goes on with its group (see getShortsGroup)
     */
    open fun isShortsGroupPlaying(): Boolean = getShortsGroup(videoProp) != null

    /**
     * In its group, the first video after it that plays: not one the Members setting hides (see MembersVideos), nor it again (see
     * isSameVideo). Null when the cards of the group have none (yet).
     */
    @Nullable
    private fun getNextFromGroup(current: Video?, group: VideoGroup): Video? {
        var found = false

        for (item in group.videos) {
            if (found && item.hasVideo() && !item.isUpcoming && !isSameVideo(item.videoId, current) &&
                !MembersVideos.isHidden(contextValue, item)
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
        val video = videoProp
        val group = getShortsGroup(video)

        if (group == null) {
            return
        }

        nextShortVideo = video
        nextShortCallback = onNextShort
        MessageHelpers.showMessage(contextValue, R.string.wait_data_loading)
        continueShortsGroup(group)
    }

    /**
     * A few Shorts before the end of its group's cards (see SHORTS_CONTINUE_AHEAD), the group's next page is loaded ahead: the next Short
     * is there when it's asked for (see loadNextShort). Not when there's none to load.
     */
    private fun continueShortsGroupIfNeeded(video: Video?) {
        val group = getShortsGroup(video) ?: return
        val mediaGroup = group.mediaGroup

        if (mediaGroup == null || mediaGroup.nextPageKey == null) {
            return
        }

        if (group.size - 1 - group.indexOf(video) <= SHORTS_CONTINUE_AHEAD) {
            continueShortsGroup(group)
        }
    }

    /**
     * The group's next page, added to it: one load at a time
     */
    private fun continueShortsGroup(group: VideoGroup) {
        if (shortsContinueGroup === group && Coroutines.isAnyActionRunning(shortsContinueAction)) {
            return
        }

        Coroutines.disposeActions(shortsContinueAction)
        shortsContinueGroup = group

        Log.d(TAG, String.format("continueShortsGroup: %s", group.title))

        shortsContinueAction = hiddenVideoResolver.resolveGroup(
            contentService.continueGroupObserve(group.mediaGroup),
            group.section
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
        browseProcessor.process(videoGroup)
        val video = videoProp
        val player = playerProp

        if (player != null && video != null && getShortsGroup(video) === group) {
            if (video.isSectionPlaylistEnabled(contextValue)) {
                player.updateSuggestions(videoGroup) // its row (see appendSectionPlaylistIfNeeded)
            }

            player.updateNextTitle(nextValue)
        }

        answerNextShort(group)
    }

    /**
     * Runs the callback waiting for the next Short (see loadNextShort) once the group has it, else says why the Short stays: there are no
     * more Shorts (no next page), or the page didn't load or had none
     */
    private fun answerNextShort(group: VideoGroup) {
        val callback = nextShortCallback
        val video = nextShortVideo
        nextShortCallback = null
        nextShortVideo = null

        if (callback == null || video !== videoProp || getShortsGroup(video) !== group) {
            return
        }

        if (getNextFromGroup(video, group) != null) {
            callback.run()
            return
        }

        val mediaGroup = group.mediaGroup
        val isEnd = mediaGroup == null || mediaGroup.nextPageKey == null
        MessageHelpers.showMessage(contextValue, if (isEnd) R.string.shorts_no_more else R.string.shorts_not_loaded)
    }

    private fun disposeShortsActions() {
        Coroutines.disposeActions(shortsContinueAction)
        shortsContinueGroup = null
        nextShortCallback = null
        nextShortVideo = null
    }

    open val previousValue: Video? get() {
        if (playerProp == null || videoProp == null) {
            return null
        }

        var result = getPreviousFromGroup(videoProp)

        if (result == null) {
            val previous = Playlist.instance.previous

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
            val group = current.group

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
        val player = playerProp ?: return
        if (video == null) {
            return
        }

        // Frees a lot of memory
        if (video.isRemote || !player.isSuggestionsShown()) {
            player.clearSuggestions()
        }
    }

    private fun updateSuggestions(mediaItemMetadata: MediaItemMetadata, video: Video) {
        suggestionsValue = mediaItemMetadata.suggestions

        if (!syncCurrentVideo(mediaItemMetadata, video)) {
            return
        }

        appendSuggestions(video, mediaItemMetadata)

        // After video suggestions
        callListener(mediaItemMetadata)
    }

    private fun appendSuggestions(video: Video?, mediaItemMetadata: MediaItemMetadata) {
        val player = playerProp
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
            val msg = "loadSuggestions: Can't obtain suggestions for video: " + video.displayTitle()
            Log.e(TAG, msg)
            return
        }

        var suggestRows = -1

        if (GeneralDataEntryPoint.from(contextValue).isChildModeEnabled || playerTweaksData.isSuggestionsDisabled) {
            suggestRows = if (video.hasPlaylist()) 1 else 0
        }

        // Only the rows shown
        val shown: List<MediaGroup> =
            (if (suggestRows != -1 && suggestRows < suggestions.size) ArrayList(suggestions.subList(0, suggestRows)) else suggestions)
                .filterNotNull()

        // Held until the channels AiSList hides are known, so their videos never appear (see HiddenVideoResolver).
        // A new video disposes it with the rest.
        actions.add(
            hiddenVideoResolver.resolveGroups(flowOf(shown), null)
                .subscribe(
                    { resolved -> appendSuggestionRows(video, resolved) },
                    { error -> Log.e(TAG, String.format("appendSuggestions error: %s", error.message)) }
                )
        )
    }

    private fun appendSuggestionRows(video: Video, suggestions: List<MediaGroup>) {
        val player = playerProp ?: return

        var groupIndex = -1

        for (group in suggestions) {
            groupIndex++

            // Remove duplicated playlist
            if (groupIndex == 0 && video.isSectionPlaylistEnabled(contextValue) && video.belongsToSamePlaylistGroup()) {
                continue
            }

            if (group != null && !group.isEmpty()) {
                val videoGroup = VideoGroup.from(group)

                if (TextUtils.isEmpty(videoGroup.title)) {
                    videoGroup.title = contextValue?.getString(R.string.suggestions)
                    if (playerTweaksData.isSuggestionsHorizontallyScrolled) {
                        videoGroup.id = requireNotNull(videoGroup.title).hashCode() // merge by the id
                    }
                }

                player.updateSuggestions(videoGroup)
                browseProcessor.process(videoGroup)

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
        if (playerProp == null) {
            return
        }

        val video = videoProp ?: return
        if (videoGroup.isQueue) {
            markAsQueued(videoGroup.videos, video)
            Playlist.instance.addAll(videoGroup.videos)
            Playlist.instance.current = video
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
        val player = playerProp ?: return

        val playlist = Playlist.instance

        if (playlist.hasNext()) {
            val queue = playlist.allAfterCurrent

            val videoGroup = VideoGroup.from(queue)
            videoGroup.title = contextValue?.getString(R.string.action_playback_queue)
            videoGroup.id = requireNotNull(videoGroup.title).hashCode()
            videoGroup.type = MediaGroup.TYPE_PLAYBACK_QUEUE

            player.updateSuggestions(videoGroup)
        }
    }

    private fun appendRemoteQueueIfNeeded(video: Video, remoteGroup: VideoGroup) {
        val player = playerProp ?: return

        remoteGroup.removeAllBefore(video)
        remoteGroup.stripPlaylistInfo() // prefer user queue even when a phone disconnected

        if (remoteGroup.contains(video)) {
            val playlist = Playlist.instance
            playlist.removeAllAfterCurrent()
            markAsQueued(remoteGroup.videos, video)
            playlist.addAll(remoteGroup.videos)
            playlist.current = video
        }

        remoteGroup.title = contextValue?.getString(R.string.action_playback_queue)
        remoteGroup.id = requireNotNull(remoteGroup.title).hashCode()
        remoteGroup.type = MediaGroup.TYPE_PLAYBACK_QUEUE
        remoteGroup.isQueue = true

        remoteGroup.action = VideoGroup.ACTION_REPLACE
        player.updateSuggestions(remoteGroup)

        if (!remoteGroup.contains(video) && remoteGroup.size < 100) {
            continueGroup(remoteGroup, { group -> appendRemoteQueueIfNeeded(video, group) }, false)
        }
    }

    private fun addChapterMarkersIfNeeded() {
        val player = playerProp ?: return
        val chapters = chaptersValue ?: return

        player.updateChapters(chapters)
    }

    private fun appendChapterSuggestionsIfNeeded() {
        val player = playerProp ?: return
        val chapters = chaptersValue ?: return

        val videoGroup = VideoGroup.fromChapters(chapters, contextValue?.getString(R.string.chapters))

        player.updateSuggestions(videoGroup)
    }

    private fun startChapterNotificationServiceIfNeeded() {
        if (playerTweaksData.isChapterNotificationEnabled) {
            Utils.postDelayed(chapterHandler, 1_000) // small delay to give a chance to complete dialog transitions
        }
    }

    private fun startChapterNotificationServiceIfNeededInt() {
        // Posted with a delay: the player may be gone by then
        val player = playerProp ?: return

        Utils.removeCallbacks(chapterHandler)

        val currentChapter = currentChapterValue
        showChapterDialog(currentChapter?.first)

        if (chaptersValue == null) {
            return
        }

        val positionMs = player.positionMsValue

        val chapter = nextChapterValue

        if (chapter != null) {
            Utils.postDelayed(chapterHandler, ((chapter.startTimeMs - positionMs) * player.speedValue).toLong())
        }
    }

    private fun appendChaptersIfNeeded(mediaItemMetadata: MediaItemMetadata) {
        chaptersValue = mediaItemMetadata.chapters

        addChapterMarkersIfNeeded()
        appendChapterSuggestionsIfNeeded()
        startChapterNotificationServiceIfNeeded()
        focusCurrentChapter()
    }

    private fun appendSectionPlaylistIfNeeded(video: Video) {
        val player = playerProp ?: return

        if (!video.isSectionPlaylistEnabled(contextValue)) {
            // Important fix. Gives priority to playlist or suggestion.
            nextSectionVideo = null
            return
        }

        val group = video.group

        if (group != null) {
            // Make the index consistent with the other sections.
            group.position = -1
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

        val afterCurrent = Playlist.instance.allAfterCurrent

        if (afterCurrent.contains(item)) {
            item.fromQueue = true
        }
    }

    private fun focusCurrentChapter() {
        val player = playerProp ?: return
        if (!player.isControlsShown() || !player.isSuggestionsShown()) {
            return
        }

        val group = player.getSuggestionsByIndex(0)

        if (group == null || group.isEmpty() || !group.videos[0].isChapter) {
            return
        }

        val currentChapter = currentChapterValue

        if (currentChapter != null) {
            player.focusSuggestedItem(currentChapter.second)
            player.applySeekPreviewTitle(currentChapter.first.title)
        }
    }

    private fun updateSeekPreviewTitle(positionMs: Long) {
        val player = playerProp ?: return
        if (!player.isControlsShown()) {
            return
        }

        val currentChapter = getCurrentChapter(positionMs)

        if (currentChapter != null) {
            player.applySeekPreviewTitle(currentChapter.first.title)
        }
    }

    private fun toSeekBarSegments(chapters: List<ChapterItem>?): List<SeekBarSegment>? {
        if (chapters == null) {
            return null
        }

        val player = playerProp ?: return null
        val context = contextValue ?: return null

        val result = ArrayList<SeekBarSegment>()
        val markLengthMs = player.durationMsValue / 10000

        for (chapter in chapters) {
            if (chapter.startTimeMs == 0L) {
                continue
            }

            val seekBarSegment = SeekBarSegment()
            val startRatio = chapter.startTimeMs.toFloat() / player.durationMsValue // Range: [0, 1]
            val endRatio = (chapter.startTimeMs + markLengthMs).toFloat() / player.durationMsValue // Range: [0, 1]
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
        val player = playerProp ?: return

        if (serviceManager.shouldContinueRowGroup(contextValue, group)) {
            continueGroup(group, player.isSuggestionsShown())
        }
    }

    private fun focusAndContinueIfNeeded(group: VideoGroup?) {
        focusAndContinueIfNeeded(group) { }
    }

    private fun focusAndContinueIfNeeded(group: VideoGroup?, onDone: Runnable) {
        val player = playerProp ?: return

        val video = videoProp

        if (group == null || group.isEmpty() || video == null || !video.hasVideo()) {
            return
        }

        val index = group.videos.indexOf(video)

        if (index >= 0) { // continuation group starts with zero index
            Log.d(TAG, String.format("Found current video index: %s", index))
            val found = group.videos[index]
            if (!found.isMix() || video.isSectionPlaylistEnabled(contextValue)) {
                player.focusSuggestedItem(found)
            }
            focusCount = 0 // Stop the continuation loop
            onDone.run()
        } else if (focusCount > MAX_PLAYLIST_CONTINUATIONS || !video.hasPlaylist()) {
            // Stop the continuation loop. Maybe the video isn't there.
            focusCount = 0
            onDone.run()
        } else {
            // load more and repeat
            continueGroup(group, { newGroup -> focusAndContinueIfNeeded(newGroup, onDone) }, player.isSuggestionsShown())
            focusCount++
        }
    }

    private fun findNextSectionVideoIfNeeded(video: Video) {
        // if (getPlayerData().getPlaybackMode() == PlayerConstants.PLAYBACK_MODE_SHUFFLE) {
        //    findRandomSectionVideo(video);
        // } else {
        //    findNextSectionVideo(video);
        // }

        findNextSectionVideo(video)
    }

    private fun findRandomSectionVideo(video: Video) {
        val player = playerProp ?: return

        nextSectionVideo = null

        val group = video.group

        if (group == null || group.isEmpty()) {
            return
        }

        val currentIdx = group.indexOf(video)

        val nextIdx = Utils.getRandomIndex(currentIdx, group.size)

        nextSectionVideo = group.get(nextIdx)
        player.updateNextTitle(nextSectionVideo)
    }

    private fun findNextSectionVideo(video: Video) {
        val player = playerProp ?: return

        nextSectionVideo = null

        val group = video.group

        if (group == null || group.isEmpty()) {
            return
        }

        val videos = group.videos
        var found = false

        for (current in videos) {
            if (found && current.hasVideo() && !current.isUpcoming && !isSameVideo(current.videoId, video)) {
                nextRetryCount = 0
                nextSectionVideo = current
                player.updateNextTitle(nextSectionVideo)
                return
            }

            if (current == video) {
                found = true
            }
        }

        if (nextRetryCount > 0) {
            nextRetryCount = 0
        } else {
            continueGroup(group, { continuation -> findNextSectionVideoIfNeeded(video) }, player.isSuggestionsShown())
            nextRetryCount++
        }
    }

    private fun showChapterDialog(chapter: ChapterItem?) {
        val dialogPresenter = AppDialogEntryPoint.from(contextValue)

        if (dialogPresenter.isDialogShown() && dialogPresenter.id != CHAPTER_NOTIFICATION_ID) {
            // Another dialog is opened. Don't distract a user.
            return
        }

        if (dialogPresenter.isDialogShown() && playerProp != null && !requireNotNull(playerProp).isPlaying()) {
            return
        }

        dialogPresenter.closeDialog() // remove previous dialog

        if (chapter == null || playerProp == null || requireNotNull(playerProp).isOverlayShown()) {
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
        dialogPresenter.updateCloseTimeoutMs(CHAPTER_NOTIFICATION_TIMEOUT_MS)

        dialogPresenter.enableTransparent(true)
        dialogPresenter.enableOverlay(true)
        dialogPresenter.enableExpandable(false)
        dialogPresenter.updateId(CHAPTER_NOTIFICATION_ID)
        dialogPresenter.showDialog()
    }

    private val nextChapterValue: ChapterItem? get() {
        val player = playerProp ?: return null
        val chapters = chaptersValue ?: return null

        val positionMs = player.positionMsValue
        for (chapter in chapters) {
            if (chapter.startTimeMs > (positionMs + 3_000)) {
                return chapter
            }
        }

        return null
    }

    private val currentChapterValue: Pair<ChapterItem, Int>? get() {
        val player = playerProp ?: return null
        if (chaptersValue == null) {
            return null
        }

        return getCurrentChapter(player.positionMsValue)
    }

    private fun getCurrentChapter(positionMs: Long): Pair<ChapterItem, Int>? {
        val chapters = chaptersValue ?: return null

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
        mainController?.onMetadata(mediaItemMetadata)
    }

    private fun disposeActions() {
        Coroutines.disposeActions(actions)
        Utils.removeCallbacks(retryMetadata)
        isMetadataRetryDue = false

        // Dropped: asked again when the next video waits for it (see requestMetadata)
        if (isMetadataLoadingValue) {
            isMetadataLoadingValue = false
        }

        chaptersValue = null
        playerProp?.updateChapters(null)
        nextSectionVideo = null
        suggestionsValue = null
        if ((browseProcessorBacking != null)) {
            browseProcessor.dispose()
        }
    }

    private fun appendDislikes(video: Video?) {
        if (video == null) {
            return
        }

        if (!playerTweaksData.isLikesCounterEnabled) {
            video.likeCount = null
            video.dislikeCount = null
            playerProp?.updateVideo(video)
            return
        }

        val dislikeDataObserve = mediaItemService.getDislikeDataObserve(video.videoId)

        val dislikeAction = dislikeDataObserve.subscribe(
            { dislikeData ->
                video.sync(dislikeData)
                playerProp?.updateVideo(video)
            },
            { Log.e(TAG, "Dislike not working...") }
        )

        actions.add(dislikeAction)
    }

    companion object {
        private val TAG = SuggestionsController::class.java.simpleName
        private const val MAX_PLAYLIST_CONTINUATIONS = 20
        private const val MAX_EPISODE_PLAYLIST_LOOKUPS = 4
        private const val MIX_PLAYLIST_PREFIX = "RD"
        private const val LIKED_PLAYLIST_ID = "LL"
        private const val CHAPTER_NOTIFICATION_ID = 565
        private const val CHAPTER_NOTIFICATION_TIMEOUT_MS = 3_000L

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
        val METADATA_RETRY_MS = longArrayOf(2_000, 5_000, 15_000)

        const val METADATA_END = "end"
        const val METADATA_NEXT = "next"
        private const val METADATA_START = "start"
        private const val METADATA_RETRY = "retry"
        private const val METADATA_OTHER = "other"

        /**
         * What the user is told, and the diagnostics have: why, and the host of the server it failed with (see ErrorMessages#describe),
         * e.g. "HTTP 429 (www.youtube.com)" or "timed out (www.youtube.com)", not the IllegalStateException that carries it
         */
        @VisibleForTesting
        fun describeMetadataError(error: Throwable): String {
            val description = ErrorMessages.describe(error)

            return description ?: error.javaClass.simpleName
        }
    }
}
