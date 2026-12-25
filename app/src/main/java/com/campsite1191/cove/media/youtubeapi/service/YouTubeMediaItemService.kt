package com.campsite1191.cove.media.youtubeapi.service

import android.util.Log
import com.campsite1191.cove.media.googlecommon.common.helpers.NoAnswerException
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.AiSListData
import com.campsite1191.cove.media.mediaserviceinterfaces.data.AiSListReport
import com.campsite1191.cove.media.mediaserviceinterfaces.data.DeArrowData
import com.campsite1191.cove.media.mediaserviceinterfaces.data.DislikeData
import com.campsite1191.cove.media.mediaserviceinterfaces.data.EndScreenItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.FeedbackEndpoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.FeedbackReasons
import com.campsite1191.cove.media.mediaserviceinterfaces.data.InfoCardItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ItemGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemStoryboard
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaSubtitle
import com.campsite1191.cove.media.mediaserviceinterfaces.data.PlaylistInfo
import com.campsite1191.cove.media.mediaserviceinterfaces.data.SponsorSegment
import com.campsite1191.cove.media.mediaserviceinterfaces.data.VideoCategory
import com.campsite1191.cove.media.mediaserviceinterfaces.data.VideoChannel
import com.campsite1191.cove.media.youtubeapi.actions.ActionsService
import com.campsite1191.cove.media.youtubeapi.actions.ActionsServiceWrapper
import com.campsite1191.cove.media.youtubeapi.aislist.AiSListService
import com.campsite1191.cove.media.youtubeapi.block.SponsorBlockService
import com.campsite1191.cove.media.youtubeapi.browse.BrowseApiHelper
import com.campsite1191.cove.media.youtubeapi.browse.HistoryShortsCache
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediaitem.BaseMediaItem
import com.campsite1191.cove.media.youtubeapi.dearrow.DeArrowService
import com.campsite1191.cove.media.youtubeapi.feedback.FeedbackService
import com.campsite1191.cove.media.youtubeapi.next.WatchNextService
import com.campsite1191.cove.media.youtubeapi.next.WatchNextServiceWrapper
import com.campsite1191.cove.media.youtubeapi.next.infocards.InfoCardsService
import com.campsite1191.cove.media.youtubeapi.panel.PanelService
import com.campsite1191.cove.media.youtubeapi.playlist.PlaylistMergeResult
import com.campsite1191.cove.media.youtubeapi.playlist.PlaylistService
import com.campsite1191.cove.media.youtubeapi.playlist.PlaylistServiceWrapper
import com.campsite1191.cove.media.youtubeapi.playlistgroups.PlaylistFile
import com.campsite1191.cove.media.youtubeapi.playlistgroups.PlaylistGroupServiceImpl
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaItem
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeMediaSubtitle
import com.campsite1191.cove.media.youtubeapi.service.data.YouTubeSponsorSegment
import com.campsite1191.cove.media.youtubeapi.service.internal.FormatInfoWrapper
import com.campsite1191.cove.media.youtubeapi.track.TrackingService
import com.campsite1191.cove.media.youtubeapi.utils.UtilsService
import com.campsite1191.cove.media.youtubeapi.videocategory.VideoCategoryService
import com.campsite1191.cove.media.youtubeapi.videoinfo.VideoInfoService
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe
import com.campsite1191.cove.util.helpers.Helpers
import java.io.File
import kotlinx.coroutines.flow.Flow

class YouTubeMediaItemService private constructor() : MediaItemService {
    companion object {
        private val TAG = YouTubeMediaItemService::class.java.simpleName
        private var singleton: YouTubeMediaItemService? = null

        val instance: YouTubeMediaItemService
            get() {

                if (singleton == null) {
                    singleton = YouTubeMediaItemService()
                }

                return requireNotNull(singleton)
                    }

        private val signInService: YouTubeSignInService get() = YouTubeSignInService.instance

        private val sponsorBlockService: SponsorBlockService get() = SponsorBlockService.instance

        private val trackingService: TrackingService get() = TrackingService.instance

        private val videoInfoService: VideoInfoService get() = VideoInfoService.instance

        private val actionsService: ActionsService get() = ActionsServiceWrapper.instance

        private val playlistService: PlaylistService get() = PlaylistServiceWrapper.instance

        private val feedbackService: FeedbackService get() = FeedbackService.instance

        private val panelService: PanelService get() = PanelService

        private val watchNextService: WatchNextService get() = WatchNextServiceWrapper

        /**
         * The id of a channel known by its handle (e.g. a channel page opened from a link): YouTube and the channels kept on the device
         * take the id
         */
        private fun canonicalChannelId(channelId: String?): String? = UtilsService.canonicalChannelId(channelId) ?: channelId

        private fun syncItem(item: MediaItem?, metadata: MediaItemMetadata?) {
            if (item is BaseMediaItem) {
                item.sync(metadata)
            } else if (item is YouTubeMediaItem) {
                item.sync(metadata)
            }
        }
    }

    /**
     * Format info is cached because it's supposed to run in multiple methods
     */
    override fun getFormatInfo(item: MediaItem?): MediaItemFormatInfo? = getFormatInfo(requireNotNull(item).videoId, item.clickTrackingParams)

    override fun getFormatInfo(videoId: String?): MediaItemFormatInfo? = getFormatInfo(videoId, null)

    override fun getFormatInfo(videoId: String?, clickTrackingParams: String?): MediaItemFormatInfo? = FormatInfoWrapper.getFormatInfo(requireNotNull(videoId), clickTrackingParams)

    override fun getFormatInfoObserve(item: MediaItem?): Flow<MediaItemFormatInfo> = Coroutines.fromCallable { getFormatInfo(item) }

    override fun getFormatInfoObserve(videoId: String?): Flow<MediaItemFormatInfo> = Coroutines.fromCallable { getFormatInfo(videoId) }

    override fun getFormatInfoObserve(videoId: String?, clickTrackingParams: String?): Flow<MediaItemFormatInfo> = Coroutines.fromCallable { getFormatInfo(videoId, clickTrackingParams) }

    override fun prefetchFormatInfoObserve(videoId: String?): Flow<Unit> = prefetchFormatInfoObserve(videoId, false)

    override fun prefetchFocusedFormatInfoObserve(videoId: String?): Flow<Unit> = prefetchFormatInfoObserve(videoId, true)

    private fun prefetchFormatInfoObserve(videoId: String?, isFocused: Boolean): Flow<Unit> = Coroutines.fromRunnable {
        FormatInfoWrapper.prefetchFormatInfo(videoId, isFocused)
        // Out of the fetches' lock: the next video's start finds its server's name looked up
        FormatInfoWrapper.resolvePrefetchedHost(videoId)
    }

    override fun getStoryboard(item: MediaItem?): MediaItemStoryboard? = getStoryboard(requireNotNull(item).videoId)

    override fun getStoryboard(videoId: String?): MediaItemStoryboard? {
        val format = getFormatInfo(videoId)
        return format?.createStoryboard()
    }

    override fun getStoryboardObserve(item: MediaItem?): Flow<MediaItemStoryboard> = Coroutines.fromCallable { getStoryboard(item) }

    override fun getStoryboardObserve(videoId: String?): Flow<MediaItemStoryboard> = Coroutines.fromCallable { getStoryboard(videoId) }

    override fun getMetadata(item: MediaItem?): MediaItemMetadata? = getMetadata(requireNotNull(item).videoId, item.playlistId, item.playlistIndex, item.params)

    override fun getMetadata(videoId: String?, playlistId: String?, playlistIndex: Int, playlistParams: String?): MediaItemMetadata? = watchNextService.getMetadata(videoId, playlistId, playlistIndex, playlistParams)

    override fun getMetadata(videoId: String?): MediaItemMetadata? = watchNextService.getMetadata(requireNotNull(videoId))

    override fun getMetadataObserve(item: MediaItem?): Flow<MediaItemMetadata> = Coroutines.create { emitter ->
        val metadata = getMetadata(item)

        if (metadata != null) {
            syncItem(item, metadata)
            emitter.emit(metadata)
        } else {
            Coroutines.onError("getMetadataObserve result is null")
        }
    }

    override fun getMetadataObserve(videoId: String?): Flow<MediaItemMetadata> = Coroutines.fromCallable { getMetadata(videoId) }

    /**
     * Fails with why there's none and from where (a NoAnswerException, see RetrofitHelper#takeNoAnswerReason), e.g. "HTTP 429
     * (www.youtube.com)": a proxy refusing YouTube's /next read as "fromNullable result is null", which the player's suggestions kept
     * quiet, and the end of the video waited for it for good (electriceel#157)
     */
    override fun getMetadataObserve(
        videoId: String?,
        playlistId: String?,
        playlistIndex: Int,
        playlistParams: String?
    ): Flow<MediaItemMetadata> = Coroutines.create { emitter ->
        // Of a request before on this thread
        RetrofitHelper.takeNoAnswerReason()
        val metadata = getMetadata(videoId, playlistId, playlistIndex, playlistParams)

        if (metadata != null) {
            emitter.emit(metadata)
        } else {
            throw NoAnswerException(RetrofitHelper.takeNoAnswerReason())
        }
    }

    override fun updateHistoryPosition(item: MediaItem?, positionSec: Float) {
        checkSigned()

        updateHistoryPosition(requireNotNull(item).videoId, positionSec)
    }

    override fun updateHistoryPosition(videoId: String?, positionSec: Float) {
        checkSigned()

        val formatInfo = getFormatInfo(videoId)

        if (formatInfo == null) {
            Log.e(TAG, String.format("Can't update history for video id %s. formatInfo == null", videoId))
            return
        }

        // Improve the performance by fetching the history data on the second run
        FormatInfoWrapper.syncWithAuthInfoIfNeeded(formatInfo)

        trackingService.updateWatchTime(
            formatInfo.videoId,
            positionSec,
            Helpers.parseFloat(formatInfo.lengthSeconds),
            formatInfo.eventId,
            formatInfo.visitorMonitoringData,
            formatInfo.ofParam
        )
    }

    override fun updateHistoryPositionObserve(item: MediaItem?, positionSec: Float): Flow<Unit> = Coroutines.fromRunnable { updateHistoryPosition(item, positionSec) }

    override fun updateHistoryPositionObserve(videoId: String?, positionSec: Float): Flow<Unit> = Coroutines.fromRunnable { updateHistoryPosition(videoId, positionSec) }

    override fun subscribeObserve(item: MediaItem?): Flow<Unit> = Coroutines.fromRunnable { subscribe(item) }

    override fun subscribeObserve(channelId: String?): Flow<Unit> = Coroutines.fromRunnable { subscribe(channelId) }

    override fun unsubscribeObserve(item: MediaItem?): Flow<Unit> = Coroutines.fromRunnable { unsubscribe(item) }

    override fun unsubscribeObserve(channelId: String?): Flow<Unit> = Coroutines.fromRunnable { unsubscribe(channelId) }

    override fun updateLikeObserve(item: MediaItem?): Flow<Unit> = Coroutines.fromRunnable { updateLike(item) }

    override fun removeLikeObserve(item: MediaItem?): Flow<Unit> = Coroutines.fromRunnable { removeLike(item) }

    override fun updateDislikeObserve(item: MediaItem?): Flow<Unit> = Coroutines.fromRunnable { updateDislike(item) }

    override fun removeDislikeObserve(item: MediaItem?): Flow<Unit> = Coroutines.fromRunnable { removeDislike(item) }

    override fun updateLike(item: MediaItem?) {
        checkSigned()

        actionsService.updateLike(requireNotNull(item).videoId)
    }

    override fun removeLike(item: MediaItem?) {
        checkSigned()

        actionsService.removeLike(requireNotNull(item).videoId)
    }

    override fun updateDislike(item: MediaItem?) {
        checkSigned()

        actionsService.updateDislike(requireNotNull(item).videoId)
    }

    override fun removeDislike(item: MediaItem?) {
        checkSigned()

        actionsService.removeDislike(requireNotNull(item).videoId)
    }

    override fun subscribe(item: MediaItem?) {
        val mediaItem = requireNotNull(item)
        subscribe(mediaItem.channelId, mediaItem.params)
    }

    override fun subscribe(channelId: String?) {
        subscribe(channelId, null)
    }

    private fun subscribe(channelId: String?, params: String?) {
        checkSigned()

        actionsService.subscribe(canonicalChannelId(channelId), params)
    }

    override fun unsubscribe(item: MediaItem?) {
        unsubscribe(requireNotNull(item).channelId)
    }

    override fun unsubscribe(channelId: String?) {
        checkSigned()

        actionsService.unsubscribe(canonicalChannelId(channelId))
    }

    override fun markAsNotInterested(feedbackToken: String?) {
        checkSigned()

        feedbackService.markAsNotInterested(feedbackToken)
        // Removed from History: a short leaves the kept ones too
        HistoryShortsCache.remove(feedbackToken)
    }

    override fun markAsNotInterestedObserve(feedbackToken: String?): Flow<Unit> = Coroutines.fromRunnable { markAsNotInterested(feedbackToken) }

    override fun getFeedbackReasons(feedbackToken: String?): FeedbackReasons? {
        checkSigned()

        return feedbackService.getReasons(feedbackToken)
    }

    override fun getFeedbackReasonsObserve(feedbackToken: String?): Flow<FeedbackReasons> = Coroutines.fromCallable { getFeedbackReasons(feedbackToken) }

    override fun getFeedbackTokens(endpoint: FeedbackEndpoint?): List<String>? {
        checkSigned()

        return panelService.getFeedbackTokens(requireNotNull(endpoint))
    }

    override fun getFeedbackTokensObserve(endpoint: FeedbackEndpoint?): Flow<List<String>> = Coroutines.fromCallable { getFeedbackTokens(endpoint) }

    override fun getHomeFeedbackEndpoint(videoId: String?): FeedbackEndpoint? = panelService.getHomeFeedbackEndpoint(requireNotNull(videoId))

    override fun getPlaylistsInfo(videoId: String?): List<PlaylistInfo>? {
        checkSigned()

        return playlistService.getPlaylistsInfo(videoId)
    }

    private fun addToPlaylist(playlistId: String?, videoId: String?) {
        checkSigned()

        playlistService.addToPlaylist(playlistId, videoId)
    }

    private fun addToPlaylist(playlistId: String?, item: MediaItem?) {
        checkSigned()

        PlaylistGroupServiceImpl.cachedItem = item
        playlistService.addToPlaylist(playlistId, requireNotNull(item).videoId)
    }

    override fun removeFromPlaylist(playlistId: String?, videoId: String?) {
        checkSigned()

        playlistService.removeFromPlaylist(playlistId, videoId)
    }

    override fun removeWatchedFromWatchLater() {
        checkSigned()

        playlistService.removeWatched(BrowseApiHelper.WATCH_LATER_PLAYLIST)
    }

    override fun renamePlaylist(playlistId: String?, newName: String?) {
        checkSigned()

        playlistService.renamePlaylist(playlistId, newName)
    }

    override fun setPlaylistOrder(playlistId: String?, playlistOrder: Int) {
        checkSigned()

        playlistService.setPlaylistOrder(playlistId, playlistOrder)
    }

    private fun savePlaylist(playlistId: String?) {
        checkSigned()

        playlistService.savePlaylist(playlistId)
    }

    private fun savePlaylist(item: MediaItem?) {
        checkSigned()

        PlaylistGroupServiceImpl.cachedItem = item
        playlistService.savePlaylist(requireNotNull(item).playlistId)
    }

    override fun removePlaylist(playlistId: String?) {
        checkSigned()

        playlistService.removePlaylist(requireNotNull(playlistId))
    }

    private fun createPlaylist(playlistName: String?, videoId: String?) {
        checkSigned()

        playlistService.createPlaylist(playlistName, videoId)
    }

    private fun createPlaylist(playlistName: String?, item: MediaItem?) {
        checkSigned()

        PlaylistGroupServiceImpl.cachedItem = item
        playlistService.createPlaylist(playlistName, item?.videoId)
    }

    override fun getSponsorSegments(videoId: String?): List<SponsorSegment>? {
        val segmentList = sponsorBlockService.getSegmentList(videoId)

        return YouTubeSponsorSegment.from(segmentList)
    }

    override fun getSponsorSegments(videoId: String?, categories: Set<String>?): List<SponsorSegment>? {
        val segmentList = sponsorBlockService.getSegmentList(videoId, categories)

        return YouTubeSponsorSegment.from(segmentList)
    }

    override fun getPlaylistsInfoObserve(videoId: String?): Flow<List<PlaylistInfo>> = Coroutines.fromCallable { getPlaylistsInfo(videoId) }

    override fun addToPlaylistObserve(playlistId: String?, videoId: String?): Flow<Unit> = Coroutines.fromRunnable { addToPlaylist(playlistId, videoId) }

    override fun addToPlaylistObserve(playlistId: String?, item: MediaItem?): Flow<Unit> = Coroutines.fromRunnable { addToPlaylist(playlistId, item) }

    override fun removeFromPlaylistObserve(playlistId: String?, videoId: String?): Flow<Unit> = Coroutines.fromRunnable { removeFromPlaylist(playlistId, videoId) }

    override fun removeWatchedFromWatchLaterObserve(): Flow<Unit> = Coroutines.fromRunnable(this::removeWatchedFromWatchLater)

    override fun renamePlaylistObserve(playlistId: String?, newName: String?): Flow<Unit> = Coroutines.fromRunnable { renamePlaylist(playlistId, newName) }

    override fun setPlaylistOrderObserve(playlistId: String?, playlistOrder: Int): Flow<Unit> = Coroutines.fromRunnable { setPlaylistOrder(playlistId, playlistOrder) }

    override fun savePlaylistObserve(playlistId: String?): Flow<Unit> = Coroutines.fromRunnable { savePlaylist(playlistId) }

    override fun savePlaylistObserve(item: MediaItem?): Flow<Unit> = Coroutines.fromRunnable { savePlaylist(item) }

    override fun removePlaylistObserve(playlistId: String?): Flow<Unit> = Coroutines.fromRunnable { removePlaylist(playlistId) }

    override fun createPlaylistObserve(playlistName: String?, videoId: String?): Flow<Unit> = Coroutines.fromRunnable { createPlaylist(playlistName, videoId) }

    override fun createPlaylistObserve(playlistName: String?, item: MediaItem?): Flow<Unit> = Coroutines.fromRunnable { createPlaylist(playlistName, item) }

    /**
     * A playlist kept on this device only, never sent to YouTube
     */
    fun createLocalPlaylistObserve(playlistName: String?): Flow<Unit> = Coroutines.fromRunnable { PlaylistServiceWrapper.instance.createLocalPlaylist(requireNotNull(playlistName)) }

    /**
     * A playlist kept on this device only (not on YouTube)
     */
    fun isLocalPlaylist(playlistId: String?): Boolean = PlaylistServiceWrapper.isCachedPlaylist(playlistId)

    /**
     * YouTube tells about an edit only a while after it's saved, so this comes before what it tells
     *
     * @return the video was added to the playlist (true) or removed from it (false) in the app, null when it wasn't
     */
    fun getRecentPlaylistEdit(playlistId: String?, videoId: String?): Boolean? = PlaylistServiceWrapper.instance.getRecentEdit(playlistId, videoId)

    /**
     * The playlists of the add dialog by title, Watch later and Liked videos still on top. getPlaylistsInfoObserve gives them as
     * YouTube does, the latest edited first.
     */
    fun sortPlaylistsByTitle(playlistInfos: List<PlaylistInfo>): List<PlaylistInfo> = PlaylistServiceWrapper.sortByTitle(playlistInfos)

    /**
     * Creates a playlist kept on this device on YouTube, with its videos
     */
    fun copyPlaylistToYouTubeObserve(playlistId: String?): Flow<Unit> = Coroutines.fromRunnable {
        checkSigned()
        PlaylistServiceWrapper.instance.copyCachedPlaylist(playlistId)
    }

    /**
     * Adds the videos of a playlist kept on this device to a playlist on YouTube, the ones it hasn't yet. Both stay.
     * On a thread of its own: one request a video, so a big playlist would hold one of the pool's few threads for long
     * (see Coroutines.fromCallableNow).
     */
    fun mergePlaylistToYouTubeObserve(playlistId: String?, youTubePlaylistId: String?): Flow<PlaylistMergeResult> = Coroutines.createLong { emitter ->
        checkSigned()
        emitter.emit(PlaylistServiceWrapper.instance.mergeCachedPlaylist(playlistId, youTubePlaylistId))
    }

    /**
     * The titles of the playlists on YouTube and on this device, which a new playlist can't have
     */
    val playlistTitlesObserve: Flow<Set<String>> get() = Coroutines.fromCallable { PlaylistServiceWrapper.instance.playlistTitles }

    /**
     * An entry of the Playlists section that is a playlist kept on this device (its videos are exported from here), not one on YouTube
     */
    fun isKeptOnDevice(playlist: MediaItem): Boolean = PlaylistServiceWrapper.isKeptOnDevice(playlist)

    /**
     * A playlist of the add dialog (see getPlaylistsInfoObserve) kept on this device, not one on YouTube
     */
    fun isKeptOnDevice(playlist: PlaylistInfo): Boolean = PlaylistServiceWrapper.isKeptOnDevice(playlist)

    /**
     * A row of the Playlists section with the videos of a playlist kept on this device, not of one on YouTube
     */
    fun isKeptOnDevice(playlist: MediaGroup): Boolean = PlaylistServiceWrapper.isKeptOnDevice(playlist)

    /**
     * The playlists of the Playlists section as a file, videos included. One on YouTube is read whole, page after page.
     */
    fun exportPlaylistsObserve(playlists: List<MediaItem>): Flow<String> = Coroutines.fromCallable { PlaylistServiceWrapper.instance.exportPlaylists(playlists) }

    /**
     * The playlists in a file made by exportPlaylistsObserve, or in a list of YouTube links or video ids, one a line.
     * Not added anywhere yet (see importPlaylistsObserve).
     */
    fun readPlaylistsObserve(file: File): Flow<List<ItemGroup>> = Coroutines.fromCallable { PlaylistFile.read(file) }

    /**
     * Adds the playlists read from a file, each a new playlist on this device or on YouTube
     *
     * @param playlists keyed by the title each is added under, one not taken (see getPlaylistTitlesObserve)
     */
    fun importPlaylistsObserve(playlists: Map<String, ItemGroup>, toYouTube: Boolean): Flow<Unit> = Coroutines.fromRunnable {
        if (toYouTube) {
            checkSigned()
        }

        PlaylistServiceWrapper.instance.importPlaylists(playlists, toYouTube)
    }

    override fun getEndScreenObserve(videoId: String?): Flow<List<EndScreenItem>> = Coroutines.fromCallable { ArrayList<EndScreenItem>(videoInfoService.getEndScreen(requireNotNull(videoId))) }

    override fun getSubtitlesObserve(videoId: String?): Flow<List<MediaSubtitle>> = Coroutines.fromCallable {
        val subtitles: MutableList<MediaSubtitle> = ArrayList()

        // Fails when it isn't known whether there are any (see VideoInfoService#getCaptionTracks): not taken for none
        for (track in videoInfoService.getCaptionTracks(requireNotNull(videoId))) {
            subtitles.add(YouTubeMediaSubtitle.from(track))
        }

        subtitles
    }

    override fun getInfoCardsObserve(videoId: String?): Flow<List<InfoCardItem>> = Coroutines.fromCallable { ArrayList<InfoCardItem>(InfoCardsService.instance.getInfoCards(videoId)) }

    override fun getSponsorSegmentsObserve(videoId: String?): Flow<List<SponsorSegment>> = Coroutines.fromCallable { getSponsorSegments(videoId) }

    override fun getSponsorSegmentsObserve(videoId: String?, categories: Set<String>?): Flow<List<SponsorSegment>> = Coroutines.fromCallable { getSponsorSegments(videoId, categories) }

    override fun getDeArrowDataObserve(videoId: String?): Flow<DeArrowData> = Coroutines.fromCallable { getDeArrowData(videoId) }

    override fun getDeArrowDataObserve(videoIds: List<String>?): Flow<DeArrowData> = Coroutines.create { emitter ->
        for (videoId in requireNotNull(videoIds)) {
            val result = getDeArrowData(videoId)
            if (result != null) {
                emitter.emit(result)
            }
        }
    }

    private fun getDeArrowData(videoId: String?): DeArrowData? = DeArrowService.getData(videoId)

    override val aiSListDataObserve: Flow<AiSListData> get() = Coroutines.fromCallable { AiSListService.dataProp }

    override fun reportAiSListChannelObserve(
        channelHandle: String?,
        videoUrl: String?,
        username: String?
    ): Flow<AiSListReport> = Coroutines.fromCallable { AiSListService.report(requireNotNull(channelHandle), requireNotNull(videoUrl), requireNotNull(username)) }

    override fun getChannelHandlesObserve(videoId: String?): Flow<Map<String, String?>> = Coroutines.fromCallable { watchNextService.getChannelHandles(videoId) }

    override fun getVideoChannelsObserve(videoIds: List<String>?): Flow<Map<String, VideoChannel>> = Coroutines.fromCallable { VideoCategoryService.getVideoChannels(requireNotNull(videoIds)) }

    override fun getVideoCategoriesObserve(videoIds: List<String>?): Flow<Map<String, VideoCategory>> = Coroutines.fromCallable { VideoCategoryService.getCategories(requireNotNull(videoIds)) }

    override fun getVideoTopicsObserve(videoIds: List<String>?): Flow<Map<String, VideoCategory>> = Coroutines.fromCallable { VideoCategoryService.getTopics(requireNotNull(videoIds)) }

    override fun getPublishedDatesObserve(videoIds: List<String>?): Flow<Map<String, Long>> = Coroutines.fromCallable { VideoCategoryService.getPublishedDates(requireNotNull(videoIds)) }

    override fun getStreamedObserve(videoIds: List<String>?): Flow<Map<String, Boolean>> = Coroutines.fromCallable { VideoCategoryService.getStreamed(requireNotNull(videoIds)) }

    override fun checkDataApiKeyObserve(key: String?): Flow<String> = Coroutines.fromCallable { VideoCategoryService.checkKey(requireNotNull(key)) }

    override fun getDislikeDataObserve(videoId: String?): Flow<DislikeData> = Coroutines.fromCallable { watchNextService.getDislikeData(videoId) }

    override fun getUnlocalizedTitleObserve(videoId: String?): Flow<String> = Coroutines.fromCallable { watchNextService.getUnlocalizedTitle(videoId) }

    private fun checkSigned() {
        signInService.checkAuth()
    }
}
