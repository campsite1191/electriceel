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
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.media.youtubeapi.actions.ActionsService
import com.campsite1191.cove.media.youtubeapi.actions.ActionsServiceWrapper
import com.campsite1191.cove.media.youtubeapi.aislist.AiSListService
import com.campsite1191.cove.media.youtubeapi.block.SponsorBlockService
import com.campsite1191.cove.media.youtubeapi.browse.v2.BrowseApiHelper
import com.campsite1191.cove.media.youtubeapi.browse.v2.HistoryShortsCache
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediaitem.BaseMediaItem
import com.campsite1191.cove.media.youtubeapi.dearrow.DeArrowService
import com.campsite1191.cove.media.youtubeapi.feedback.FeedbackService
import com.campsite1191.cove.media.youtubeapi.next.infocards.InfoCardsService
import com.campsite1191.cove.media.youtubeapi.next.v2.WatchNextService
import com.campsite1191.cove.media.youtubeapi.next.v2.WatchNextServiceWrapper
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
import com.campsite1191.cove.media.youtubeapi.videoinfo.V2.VideoInfoService
import kotlinx.coroutines.flow.Flow
import java.io.File
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe

class YouTubeMediaItemService private constructor() : MediaItemService {
    companion object {
        private val TAG = YouTubeMediaItemService::class.java.simpleName
        private var sInstance: YouTubeMediaItemService? = null

        @JvmStatic
        fun instance(): YouTubeMediaItemService {
            if (sInstance == null) {
                sInstance = YouTubeMediaItemService()
            }

            return sInstance!!
        }

        private fun getSignInService(): YouTubeSignInService = YouTubeSignInService.instance()

        private fun getSponsorBlockService(): SponsorBlockService = SponsorBlockService.instance()

        private fun getTrackingService(): TrackingService = TrackingService.instance()

        private fun getVideoInfoService(): VideoInfoService = VideoInfoService.instance()

        private fun getActionsService(): ActionsService = ActionsServiceWrapper.instance()

        private fun getPlaylistService(): PlaylistService = PlaylistServiceWrapper.instance()

        private fun getFeedbackService(): FeedbackService = FeedbackService.instance()

        private fun getPanelService(): PanelService = PanelService

        private fun getWatchNextService(): WatchNextService = WatchNextServiceWrapper

        /**
         * The id of a channel known by its handle (e.g. a channel page opened from a link): YouTube and the channels kept on the device
         * take the id
         */
        private fun canonicalChannelId(channelId: String?): String? {
            return Helpers.firstNonNull(UtilsService.canonicalChannelId(channelId), channelId)
        }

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
    override fun getFormatInfo(item: MediaItem?): MediaItemFormatInfo? {
        return getFormatInfo(item!!.videoId, item.clickTrackingParams)
    }

    override fun getFormatInfo(videoId: String?): MediaItemFormatInfo? {
        return getFormatInfo(videoId, null)
    }

    override fun getFormatInfo(videoId: String?, clickTrackingParams: String?): MediaItemFormatInfo? {
        return FormatInfoWrapper.getFormatInfo(videoId!!, clickTrackingParams)
    }

    override fun getFormatInfoObserve(item: MediaItem?): Flow<MediaItemFormatInfo> {
        return Coroutines.fromCallable { getFormatInfo(item) }
    }

    override fun getFormatInfoObserve(videoId: String?): Flow<MediaItemFormatInfo> {
        return Coroutines.fromCallable { getFormatInfo(videoId) }
    }

    override fun getFormatInfoObserve(videoId: String?, clickTrackingParams: String?): Flow<MediaItemFormatInfo> {
        return Coroutines.fromCallable { getFormatInfo(videoId, clickTrackingParams) }
    }

    override fun prefetchFormatInfoObserve(videoId: String?): Flow<Unit> {
        return prefetchFormatInfoObserve(videoId, false)
    }

    override fun prefetchFocusedFormatInfoObserve(videoId: String?): Flow<Unit> {
        return prefetchFormatInfoObserve(videoId, true)
    }

    private fun prefetchFormatInfoObserve(videoId: String?, isFocused: Boolean): Flow<Unit> {
        return Coroutines.fromRunnable {
            FormatInfoWrapper.prefetchFormatInfo(videoId, isFocused)
            // Out of the fetches' lock: the next video's start finds its server's name looked up
            FormatInfoWrapper.resolvePrefetchedHost(videoId)
        }
    }

    override fun getStoryboard(item: MediaItem?): MediaItemStoryboard? {
        return getStoryboard(item!!.videoId)
    }

    override fun getStoryboard(videoId: String?): MediaItemStoryboard? {
        val format = getFormatInfo(videoId)
        return format?.createStoryboard()
    }

    override fun getStoryboardObserve(item: MediaItem?): Flow<MediaItemStoryboard> {
        return Coroutines.fromCallable { getStoryboard(item) }
    }

    override fun getStoryboardObserve(videoId: String?): Flow<MediaItemStoryboard> {
        return Coroutines.fromCallable { getStoryboard(videoId) }
    }

    override fun getMetadata(item: MediaItem?): MediaItemMetadata? {
        return getMetadata(item!!.videoId, item.playlistId, item.playlistIndex, item.params)
    }

    override fun getMetadata(videoId: String?, playlistId: String?, playlistIndex: Int, playlistParams: String?): MediaItemMetadata? {
        return getWatchNextService().getMetadata(videoId, playlistId, playlistIndex, playlistParams)
    }

    override fun getMetadata(videoId: String?): MediaItemMetadata? {
        return getWatchNextService().getMetadata(videoId!!)
    }

    override fun getMetadataObserve(item: MediaItem?): Flow<MediaItemMetadata> {
        return Coroutines.create { emitter ->
            val metadata = getMetadata(item)

            if (metadata != null) {
                syncItem(item, metadata)
                emitter.emit(metadata)
            } else {
                Coroutines.onError("getMetadataObserve result is null")
            }
        }
    }

    override fun getMetadataObserve(videoId: String?): Flow<MediaItemMetadata> {
        return Coroutines.fromCallable { getMetadata(videoId) }
    }

    /**
     * Fails with why there's none and from where (a NoAnswerException, see RetrofitHelper#takeNoAnswerReason), e.g. "HTTP 429
     * (www.youtube.com)": a proxy refusing YouTube's /next read as "fromNullable result is null", which the player's suggestions kept
     * quiet, and the end of the video waited for it for good (electriceel#157)
     */
    override fun getMetadataObserve(
        videoId: String?, playlistId: String?, playlistIndex: Int, playlistParams: String?
    ): Flow<MediaItemMetadata> {
        return Coroutines.create { emitter ->
            // Of a request before on this thread
            RetrofitHelper.takeNoAnswerReason()
            val metadata = getMetadata(videoId, playlistId, playlistIndex, playlistParams)

            if (metadata != null) {
                emitter.emit(metadata)
            } else {
                throw NoAnswerException(RetrofitHelper.takeNoAnswerReason())
            }
        }
    }

    override fun updateHistoryPosition(item: MediaItem?, positionSec: Float) {
        checkSigned()

        updateHistoryPosition(item!!.videoId, positionSec)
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

        getTrackingService().updateWatchTime(
            formatInfo.videoId, positionSec, Helpers.parseFloat(formatInfo.lengthSeconds), formatInfo.eventId,
            formatInfo.visitorMonitoringData, formatInfo.ofParam
        )
    }

    override fun updateHistoryPositionObserve(item: MediaItem?, positionSec: Float): Flow<Unit> {
        return Coroutines.fromRunnable { updateHistoryPosition(item, positionSec) }
    }

    override fun updateHistoryPositionObserve(videoId: String?, positionSec: Float): Flow<Unit> {
        return Coroutines.fromRunnable { updateHistoryPosition(videoId, positionSec) }
    }

    override fun subscribeObserve(item: MediaItem?): Flow<Unit> {
        return Coroutines.fromRunnable { subscribe(item) }
    }

    override fun subscribeObserve(channelId: String?): Flow<Unit> {
        return Coroutines.fromRunnable { subscribe(channelId) }
    }

    override fun unsubscribeObserve(item: MediaItem?): Flow<Unit> {
        return Coroutines.fromRunnable { unsubscribe(item) }
    }

    override fun unsubscribeObserve(channelId: String?): Flow<Unit> {
        return Coroutines.fromRunnable { unsubscribe(channelId) }
    }

    override fun setLikeObserve(item: MediaItem?): Flow<Unit> {
        return Coroutines.fromRunnable { setLike(item) }
    }

    override fun removeLikeObserve(item: MediaItem?): Flow<Unit> {
        return Coroutines.fromRunnable { removeLike(item) }
    }

    override fun setDislikeObserve(item: MediaItem?): Flow<Unit> {
        return Coroutines.fromRunnable { setDislike(item) }
    }

    override fun removeDislikeObserve(item: MediaItem?): Flow<Unit> {
        return Coroutines.fromRunnable { removeDislike(item) }
    }

    override fun setLike(item: MediaItem?) {
        checkSigned()

        getActionsService().setLike(item!!.videoId)
    }

    override fun removeLike(item: MediaItem?) {
        checkSigned()

        getActionsService().removeLike(item!!.videoId)
    }

    override fun setDislike(item: MediaItem?) {
        checkSigned()

        getActionsService().setDislike(item!!.videoId)
    }

    override fun removeDislike(item: MediaItem?) {
        checkSigned()

        getActionsService().removeDislike(item!!.videoId)
    }

    override fun subscribe(item: MediaItem?) {
        val mediaItem = item!!
        subscribe(mediaItem.channelId, mediaItem.params)
    }

    override fun subscribe(channelId: String?) {
        subscribe(channelId, null)
    }

    private fun subscribe(channelId: String?, params: String?) {
        checkSigned()

        getActionsService().subscribe(canonicalChannelId(channelId), params)
    }

    override fun unsubscribe(item: MediaItem?) {
        unsubscribe(item!!.channelId)
    }

    override fun unsubscribe(channelId: String?) {
        checkSigned()

        getActionsService().unsubscribe(canonicalChannelId(channelId))
    }

    override fun markAsNotInterested(feedbackToken: String?) {
        checkSigned()

        getFeedbackService().markAsNotInterested(feedbackToken)
        // Removed from History: a short leaves the kept ones too
        HistoryShortsCache.remove(feedbackToken)
    }

    override fun markAsNotInterestedObserve(feedbackToken: String?): Flow<Unit> {
        return Coroutines.fromRunnable { markAsNotInterested(feedbackToken) }
    }

    override fun getFeedbackReasons(feedbackToken: String?): FeedbackReasons? {
        checkSigned()

        return getFeedbackService().getReasons(feedbackToken)
    }

    override fun getFeedbackReasonsObserve(feedbackToken: String?): Flow<FeedbackReasons> {
        return Coroutines.fromCallable { getFeedbackReasons(feedbackToken) }
    }

    override fun getFeedbackTokens(endpoint: FeedbackEndpoint?): List<String>? {
        checkSigned()

        return getPanelService().getFeedbackTokens(endpoint!!)
    }

    override fun getFeedbackTokensObserve(endpoint: FeedbackEndpoint?): Flow<List<String>> {
        return Coroutines.fromCallable { getFeedbackTokens(endpoint) }
    }

    override fun getHomeFeedbackEndpoint(videoId: String?): FeedbackEndpoint? {
        return getPanelService().getHomeFeedbackEndpoint(videoId!!)
    }

    override fun getPlaylistsInfo(videoId: String?): List<PlaylistInfo>? {
        checkSigned()

        return getPlaylistService().getPlaylistsInfo(videoId)
    }

    private fun addToPlaylist(playlistId: String?, videoId: String?) {
        checkSigned()

        getPlaylistService().addToPlaylist(playlistId, videoId)
    }

    private fun addToPlaylist(playlistId: String?, item: MediaItem?) {
        checkSigned()

        PlaylistGroupServiceImpl.cachedItem = item
        getPlaylistService().addToPlaylist(playlistId, item!!.videoId)
    }

    override fun removeFromPlaylist(playlistId: String?, videoId: String?) {
        checkSigned()

        getPlaylistService().removeFromPlaylist(playlistId, videoId)
    }

    override fun removeWatchedFromWatchLater() {
        checkSigned()

        getPlaylistService().removeWatched(BrowseApiHelper.WATCH_LATER_PLAYLIST)
    }

    override fun renamePlaylist(playlistId: String?, newName: String?) {
        checkSigned()

        getPlaylistService().renamePlaylist(playlistId, newName)
    }

    override fun setPlaylistOrder(playlistId: String?, playlistOrder: Int) {
        checkSigned()

        getPlaylistService().setPlaylistOrder(playlistId, playlistOrder)
    }

    private fun savePlaylist(playlistId: String?) {
        checkSigned()

        getPlaylistService().savePlaylist(playlistId)
    }

    private fun savePlaylist(item: MediaItem?) {
        checkSigned()

        PlaylistGroupServiceImpl.cachedItem = item
        getPlaylistService().savePlaylist(item!!.playlistId)
    }

    override fun removePlaylist(playlistId: String?) {
        checkSigned()

        getPlaylistService().removePlaylist(playlistId!!)
    }

    private fun createPlaylist(playlistName: String?, videoId: String?) {
        checkSigned()

        getPlaylistService().createPlaylist(playlistName, videoId)
    }

    private fun createPlaylist(playlistName: String?, item: MediaItem?) {
        checkSigned()

        PlaylistGroupServiceImpl.cachedItem = item
        getPlaylistService().createPlaylist(playlistName, item?.videoId)
    }

    override fun getSponsorSegments(videoId: String?): List<SponsorSegment>? {
        val segmentList = getSponsorBlockService().getSegmentList(videoId)

        return YouTubeSponsorSegment.from(segmentList)
    }

    override fun getSponsorSegments(videoId: String?, categories: Set<String>?): List<SponsorSegment>? {
        val segmentList = getSponsorBlockService().getSegmentList(videoId, categories)

        return YouTubeSponsorSegment.from(segmentList)
    }

    override fun getPlaylistsInfoObserve(videoId: String?): Flow<List<PlaylistInfo>> {
        return Coroutines.fromCallable { getPlaylistsInfo(videoId) }
    }

    override fun addToPlaylistObserve(playlistId: String?, videoId: String?): Flow<Unit> {
        return Coroutines.fromRunnable { addToPlaylist(playlistId, videoId) }
    }

    override fun addToPlaylistObserve(playlistId: String?, item: MediaItem?): Flow<Unit> {
        return Coroutines.fromRunnable { addToPlaylist(playlistId, item) }
    }

    override fun removeFromPlaylistObserve(playlistId: String?, videoId: String?): Flow<Unit> {
        return Coroutines.fromRunnable { removeFromPlaylist(playlistId, videoId) }
    }

    override fun removeWatchedFromWatchLaterObserve(): Flow<Unit> {
        return Coroutines.fromRunnable(this::removeWatchedFromWatchLater)
    }

    override fun renamePlaylistObserve(playlistId: String?, newName: String?): Flow<Unit> {
        return Coroutines.fromRunnable { renamePlaylist(playlistId, newName) }
    }

    override fun setPlaylistOrderObserve(playlistId: String?, playlistOrder: Int): Flow<Unit> {
        return Coroutines.fromRunnable { setPlaylistOrder(playlistId, playlistOrder) }
    }

    override fun savePlaylistObserve(playlistId: String?): Flow<Unit> {
        return Coroutines.fromRunnable { savePlaylist(playlistId) }
    }

    override fun savePlaylistObserve(item: MediaItem?): Flow<Unit> {
        return Coroutines.fromRunnable { savePlaylist(item) }
    }

    override fun removePlaylistObserve(playlistId: String?): Flow<Unit> {
        return Coroutines.fromRunnable { removePlaylist(playlistId) }
    }

    override fun createPlaylistObserve(playlistName: String?, videoId: String?): Flow<Unit> {
        return Coroutines.fromRunnable { createPlaylist(playlistName, videoId) }
    }

    override fun createPlaylistObserve(playlistName: String?, item: MediaItem?): Flow<Unit> {
        return Coroutines.fromRunnable { createPlaylist(playlistName, item) }
    }

    /**
     * A playlist kept on this device only, never sent to YouTube
     */
    fun createLocalPlaylistObserve(playlistName: String?): Flow<Unit> {
        return Coroutines.fromRunnable { PlaylistServiceWrapper.instance().createLocalPlaylist(playlistName!!) }
    }

    /**
     * A playlist kept on this device only (not on YouTube)
     */
    fun isLocalPlaylist(playlistId: String?): Boolean {
        return PlaylistServiceWrapper.isCachedPlaylist(playlistId)
    }

    /**
     * YouTube tells about an edit only a while after it's saved, so this comes before what it tells
     *
     * @return the video was added to the playlist (true) or removed from it (false) in the app, null when it wasn't
     */
    fun getRecentPlaylistEdit(playlistId: String?, videoId: String?): Boolean? {
        return PlaylistServiceWrapper.instance().getRecentEdit(playlistId, videoId)
    }

    /**
     * The playlists of the add dialog by title, Watch later and Liked videos still on top. getPlaylistsInfoObserve gives them as
     * YouTube does, the latest edited first.
     */
    fun sortPlaylistsByTitle(playlistInfos: List<PlaylistInfo>): List<PlaylistInfo> {
        return PlaylistServiceWrapper.sortByTitle(playlistInfos)
    }

    /**
     * Creates a playlist kept on this device on YouTube, with its videos
     */
    fun copyPlaylistToYouTubeObserve(playlistId: String?): Flow<Unit> {
        return Coroutines.fromRunnable {
            checkSigned()
            PlaylistServiceWrapper.instance().copyCachedPlaylist(playlistId)
        }
    }

    /**
     * Adds the videos of a playlist kept on this device to a playlist on YouTube, the ones it hasn't yet. Both stay.
     * On a thread of its own: one request a video, so a big playlist would hold one of the pool's few threads for long
     * (see Coroutines.fromCallableNow).
     */
    fun mergePlaylistToYouTubeObserve(playlistId: String?, youTubePlaylistId: String?): Flow<PlaylistMergeResult> {
        return Coroutines.createLong { emitter ->
            checkSigned()
            emitter.emit(PlaylistServiceWrapper.instance().mergeCachedPlaylist(playlistId, youTubePlaylistId))
        }
    }

    /**
     * The titles of the playlists on YouTube and on this device, which a new playlist can't have
     */
    fun getPlaylistTitlesObserve(): Flow<Set<String>> {
        return Coroutines.fromCallable { PlaylistServiceWrapper.instance().getPlaylistTitles() }
    }

    /**
     * An entry of the Playlists section that is a playlist kept on this device (its videos are exported from here), not one on YouTube
     */
    fun isKeptOnDevice(playlist: MediaItem): Boolean {
        return PlaylistServiceWrapper.isKeptOnDevice(playlist)
    }

    /**
     * A playlist of the add dialog (see getPlaylistsInfoObserve) kept on this device, not one on YouTube
     */
    fun isKeptOnDevice(playlist: PlaylistInfo): Boolean {
        return PlaylistServiceWrapper.isKeptOnDevice(playlist)
    }

    /**
     * A row of the Playlists section with the videos of a playlist kept on this device, not of one on YouTube
     */
    fun isKeptOnDevice(playlist: MediaGroup): Boolean {
        return PlaylistServiceWrapper.isKeptOnDevice(playlist)
    }

    /**
     * The playlists of the Playlists section as a file, videos included. One on YouTube is read whole, page after page.
     */
    fun exportPlaylistsObserve(playlists: List<MediaItem>): Flow<String> {
        return Coroutines.fromCallable { PlaylistServiceWrapper.instance().exportPlaylists(playlists) }
    }

    /**
     * The playlists in a file made by exportPlaylistsObserve, or in a list of YouTube links or video ids, one a line.
     * Not added anywhere yet (see importPlaylistsObserve).
     */
    fun readPlaylistsObserve(file: File): Flow<List<ItemGroup>> {
        return Coroutines.fromCallable { PlaylistFile.read(file) }
    }

    /**
     * Adds the playlists read from a file, each a new playlist on this device or on YouTube
     *
     * @param playlists keyed by the title each is added under, one not taken (see getPlaylistTitlesObserve)
     */
    fun importPlaylistsObserve(playlists: Map<String, ItemGroup>, toYouTube: Boolean): Flow<Unit> {
        return Coroutines.fromRunnable {
            if (toYouTube) {
                checkSigned()
            }

            PlaylistServiceWrapper.instance().importPlaylists(playlists, toYouTube)
        }
    }

    override fun getEndScreenObserve(videoId: String?): Flow<List<EndScreenItem>> {
        return Coroutines.fromCallable { ArrayList<EndScreenItem>(getVideoInfoService().getEndScreen(videoId!!)) }
    }

    override fun getSubtitlesObserve(videoId: String?): Flow<List<MediaSubtitle>> {
        return Coroutines.fromCallable {
            val subtitles: MutableList<MediaSubtitle> = ArrayList()

            // Fails when it isn't known whether there are any (see VideoInfoService#getCaptionTracks): not taken for none
            for (track in getVideoInfoService().getCaptionTracks(videoId!!)) {
                subtitles.add(YouTubeMediaSubtitle.from(track))
            }

            subtitles
        }
    }

    override fun getInfoCardsObserve(videoId: String?): Flow<List<InfoCardItem>> {
        return Coroutines.fromCallable { ArrayList<InfoCardItem>(InfoCardsService.instance().getInfoCards(videoId)) }
    }

    override fun getSponsorSegmentsObserve(videoId: String?): Flow<List<SponsorSegment>> {
        return Coroutines.fromCallable { getSponsorSegments(videoId) }
    }

    override fun getSponsorSegmentsObserve(videoId: String?, categories: Set<String>?): Flow<List<SponsorSegment>> {
        return Coroutines.fromCallable { getSponsorSegments(videoId, categories) }
    }

    override fun getDeArrowDataObserve(videoId: String?): Flow<DeArrowData> {
        return Coroutines.fromCallable { getDeArrowData(videoId) }
    }

    override fun getDeArrowDataObserve(videoIds: List<String>?): Flow<DeArrowData> {
        return Coroutines.create { emitter ->
            for (videoId in videoIds!!) {
                val result = getDeArrowData(videoId)
                if (result != null) {
                    emitter.emit(result)
                }
            }
        }
    }

    private fun getDeArrowData(videoId: String?): DeArrowData? {
        return DeArrowService.getData(videoId)
    }

    override fun getAiSListDataObserve(): Flow<AiSListData> {
        return Coroutines.fromCallable { AiSListService.getData() }
    }

    override fun reportAiSListChannelObserve(
        channelHandle: String?, videoUrl: String?, username: String?
    ): Flow<AiSListReport> {
        return Coroutines.fromCallable { AiSListService.report(channelHandle!!, videoUrl!!, username!!) }
    }

    override fun getChannelHandlesObserve(videoId: String?): Flow<Map<String, String?>> {
        return Coroutines.fromCallable { getWatchNextService().getChannelHandles(videoId) }
    }

    override fun getVideoChannelsObserve(videoIds: List<String>?): Flow<Map<String, VideoChannel>> {
        return Coroutines.fromCallable { VideoCategoryService.getVideoChannels(videoIds!!) }
    }

    override fun getVideoCategoriesObserve(videoIds: List<String>?): Flow<Map<String, VideoCategory>> {
        return Coroutines.fromCallable { VideoCategoryService.getCategories(videoIds!!) }
    }

    override fun getVideoTopicsObserve(videoIds: List<String>?): Flow<Map<String, VideoCategory>> {
        return Coroutines.fromCallable { VideoCategoryService.getTopics(videoIds!!) }
    }

    override fun getPublishedDatesObserve(videoIds: List<String>?): Flow<Map<String, Long>> {
        return Coroutines.fromCallable { VideoCategoryService.getPublishedDates(videoIds!!) }
    }

    override fun getStreamedObserve(videoIds: List<String>?): Flow<Map<String, Boolean>> {
        return Coroutines.fromCallable { VideoCategoryService.getStreamed(videoIds!!) }
    }

    override fun checkDataApiKeyObserve(key: String?): Flow<String> {
        return Coroutines.fromCallable { VideoCategoryService.checkKey(key!!) }
    }

    override fun getDislikeDataObserve(videoId: String?): Flow<DislikeData> {
        return Coroutines.fromCallable { getWatchNextService().getDislikeData(videoId) }
    }

    override fun getUnlocalizedTitleObserve(videoId: String?): Flow<String> {
        return Coroutines.fromCallable { getWatchNextService().getUnlocalizedTitle(videoId) }
    }

    private fun checkSigned() {
        getSignInService().checkAuth()
    }
}
