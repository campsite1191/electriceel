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
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.media.youtubeapi.actions.ActionsService
import com.campsite1191.cove.media.youtubeapi.actions.ActionsServiceWrapper
import com.campsite1191.cove.media.youtubeapi.aislist.AiSListService
import com.campsite1191.cove.media.youtubeapi.block.SponsorBlockService
import com.campsite1191.cove.media.youtubeapi.block.data.SegmentList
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
import io.reactivex.Observable
import java.io.File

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

    override fun getFormatInfoObserve(item: MediaItem?): Observable<MediaItemFormatInfo> {
        return RxHelper.fromCallable { getFormatInfo(item) }
    }

    override fun getFormatInfoObserve(videoId: String?): Observable<MediaItemFormatInfo> {
        return RxHelper.fromCallable { getFormatInfo(videoId) }
    }

    override fun getFormatInfoObserve(videoId: String?, clickTrackingParams: String?): Observable<MediaItemFormatInfo> {
        return RxHelper.fromCallable { getFormatInfo(videoId, clickTrackingParams) }
    }

    override fun prefetchFormatInfoObserve(videoId: String?): Observable<Void> {
        return prefetchFormatInfoObserve(videoId, false)
    }

    override fun prefetchFocusedFormatInfoObserve(videoId: String?): Observable<Void> {
        return prefetchFormatInfoObserve(videoId, true)
    }

    private fun prefetchFormatInfoObserve(videoId: String?, isFocused: Boolean): Observable<Void> {
        return RxHelper.fromRunnable {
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

    override fun getStoryboardObserve(item: MediaItem?): Observable<MediaItemStoryboard> {
        return RxHelper.fromCallable { getStoryboard(item) }
    }

    override fun getStoryboardObserve(videoId: String?): Observable<MediaItemStoryboard> {
        return RxHelper.fromCallable { getStoryboard(videoId) }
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

    override fun getMetadataObserve(item: MediaItem?): Observable<MediaItemMetadata> {
        return RxHelper.create { emitter ->
            val metadata = getMetadata(item)

            if (metadata != null) {
                syncItem(item, metadata)
                emitter.onNext(metadata)
                emitter.onComplete()
            } else {
                RxHelper.onError(emitter, "getMetadataObserve result is null")
            }
        }
    }

    override fun getMetadataObserve(videoId: String?): Observable<MediaItemMetadata> {
        return RxHelper.fromCallable { getMetadata(videoId) }
    }

    /**
     * Fails with why there's none and from where (a NoAnswerException, see RetrofitHelper#takeNoAnswerReason), e.g. "HTTP 429
     * (www.youtube.com)": a proxy refusing YouTube's /next read as "fromNullable result is null", which the player's suggestions kept
     * quiet, and the end of the video waited for it for good (electriceel#157)
     */
    override fun getMetadataObserve(
        videoId: String?, playlistId: String?, playlistIndex: Int, playlistParams: String?
    ): Observable<MediaItemMetadata> {
        return RxHelper.create { emitter ->
            // Of a request before on this thread
            RetrofitHelper.takeNoAnswerReason()
            val metadata = getMetadata(videoId, playlistId, playlistIndex, playlistParams)

            if (metadata != null) {
                emitter.onNext(metadata)
                emitter.onComplete()
            } else {
                emitter.tryOnError(NoAnswerException(RetrofitHelper.takeNoAnswerReason()))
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

    override fun updateHistoryPositionObserve(item: MediaItem?, positionSec: Float): Observable<Void> {
        return RxHelper.fromRunnable { updateHistoryPosition(item, positionSec) }
    }

    override fun updateHistoryPositionObserve(videoId: String?, positionSec: Float): Observable<Void> {
        return RxHelper.fromRunnable { updateHistoryPosition(videoId, positionSec) }
    }

    override fun subscribeObserve(item: MediaItem?): Observable<Void> {
        return RxHelper.fromRunnable { subscribe(item) }
    }

    override fun subscribeObserve(channelId: String?): Observable<Void> {
        return RxHelper.fromRunnable { subscribe(channelId) }
    }

    override fun unsubscribeObserve(item: MediaItem?): Observable<Void> {
        return RxHelper.fromRunnable { unsubscribe(item) }
    }

    override fun unsubscribeObserve(channelId: String?): Observable<Void> {
        return RxHelper.fromRunnable { unsubscribe(channelId) }
    }

    override fun setLikeObserve(item: MediaItem?): Observable<Void> {
        return RxHelper.fromRunnable { setLike(item) }
    }

    override fun removeLikeObserve(item: MediaItem?): Observable<Void> {
        return RxHelper.fromRunnable { removeLike(item) }
    }

    override fun setDislikeObserve(item: MediaItem?): Observable<Void> {
        return RxHelper.fromRunnable { setDislike(item) }
    }

    override fun removeDislikeObserve(item: MediaItem?): Observable<Void> {
        return RxHelper.fromRunnable { removeDislike(item) }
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

    override fun markAsNotInterestedObserve(feedbackToken: String?): Observable<Void> {
        return RxHelper.fromRunnable { markAsNotInterested(feedbackToken) }
    }

    override fun getFeedbackReasons(feedbackToken: String?): FeedbackReasons? {
        checkSigned()

        return getFeedbackService().getReasons(feedbackToken)
    }

    override fun getFeedbackReasonsObserve(feedbackToken: String?): Observable<FeedbackReasons> {
        return RxHelper.fromCallable { getFeedbackReasons(feedbackToken) }
    }

    override fun getFeedbackTokens(endpoint: FeedbackEndpoint?): List<String>? {
        checkSigned()

        return getPanelService().getFeedbackTokens(endpoint!!)
    }

    override fun getFeedbackTokensObserve(endpoint: FeedbackEndpoint?): Observable<List<String>> {
        return RxHelper.fromCallable { getFeedbackTokens(endpoint) }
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

    override fun getPlaylistsInfoObserve(videoId: String?): Observable<List<PlaylistInfo>> {
        return RxHelper.fromCallable { getPlaylistsInfo(videoId) }
    }

    override fun addToPlaylistObserve(playlistId: String?, videoId: String?): Observable<Void> {
        return RxHelper.fromRunnable { addToPlaylist(playlistId, videoId) }
    }

    override fun addToPlaylistObserve(playlistId: String?, item: MediaItem?): Observable<Void> {
        return RxHelper.fromRunnable { addToPlaylist(playlistId, item) }
    }

    override fun removeFromPlaylistObserve(playlistId: String?, videoId: String?): Observable<Void> {
        return RxHelper.fromRunnable { removeFromPlaylist(playlistId, videoId) }
    }

    override fun removeWatchedFromWatchLaterObserve(): Observable<Void> {
        return RxHelper.fromRunnable(this::removeWatchedFromWatchLater)
    }

    override fun renamePlaylistObserve(playlistId: String?, newName: String?): Observable<Void> {
        return RxHelper.fromRunnable { renamePlaylist(playlistId, newName) }
    }

    override fun setPlaylistOrderObserve(playlistId: String?, playlistOrder: Int): Observable<Void> {
        return RxHelper.fromRunnable { setPlaylistOrder(playlistId, playlistOrder) }
    }

    override fun savePlaylistObserve(playlistId: String?): Observable<Void> {
        return RxHelper.fromRunnable { savePlaylist(playlistId) }
    }

    override fun savePlaylistObserve(item: MediaItem?): Observable<Void> {
        return RxHelper.fromRunnable { savePlaylist(item) }
    }

    override fun removePlaylistObserve(playlistId: String?): Observable<Void> {
        return RxHelper.fromRunnable { removePlaylist(playlistId) }
    }

    override fun createPlaylistObserve(playlistName: String?, videoId: String?): Observable<Void> {
        return RxHelper.fromRunnable { createPlaylist(playlistName, videoId) }
    }

    override fun createPlaylistObserve(playlistName: String?, item: MediaItem?): Observable<Void> {
        return RxHelper.fromRunnable { createPlaylist(playlistName, item) }
    }

    /**
     * A playlist kept on this device only, never sent to YouTube
     */
    fun createLocalPlaylistObserve(playlistName: String?): Observable<Void> {
        return RxHelper.fromRunnable { PlaylistServiceWrapper.instance().createLocalPlaylist(playlistName!!) }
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
    fun copyPlaylistToYouTubeObserve(playlistId: String?): Observable<Void> {
        return RxHelper.fromRunnable {
            checkSigned()
            PlaylistServiceWrapper.instance().copyCachedPlaylist(playlistId)
        }
    }

    /**
     * Adds the videos of a playlist kept on this device to a playlist on YouTube, the ones it hasn't yet. Both stay.
     * On a thread of its own: one request a video, so a big playlist would hold one of the pool's few threads for long
     * (see RxHelper.fromCallableNow).
     */
    fun mergePlaylistToYouTubeObserve(playlistId: String?, youTubePlaylistId: String?): Observable<PlaylistMergeResult> {
        return RxHelper.createLong { emitter ->
            checkSigned()
            emitter.onNext(PlaylistServiceWrapper.instance().mergeCachedPlaylist(playlistId, youTubePlaylistId))
            emitter.onComplete()
        }
    }

    /**
     * The titles of the playlists on YouTube and on this device, which a new playlist can't have
     */
    fun getPlaylistTitlesObserve(): Observable<Set<String>> {
        return RxHelper.fromCallable { PlaylistServiceWrapper.instance().getPlaylistTitles() }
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
    fun exportPlaylistsObserve(playlists: List<MediaItem>): Observable<String> {
        return RxHelper.fromCallable { PlaylistServiceWrapper.instance().exportPlaylists(playlists) }
    }

    /**
     * The playlists in a file made by exportPlaylistsObserve, or in a list of YouTube links or video ids, one a line.
     * Not added anywhere yet (see importPlaylistsObserve).
     */
    fun readPlaylistsObserve(file: File): Observable<List<ItemGroup>> {
        return RxHelper.fromCallable { PlaylistFile.read(file) }
    }

    /**
     * Adds the playlists read from a file, each a new playlist on this device or on YouTube
     *
     * @param playlists keyed by the title each is added under, one not taken (see getPlaylistTitlesObserve)
     */
    fun importPlaylistsObserve(playlists: Map<String, ItemGroup>, toYouTube: Boolean): Observable<Void> {
        return RxHelper.fromRunnable {
            if (toYouTube) {
                checkSigned()
            }

            PlaylistServiceWrapper.instance().importPlaylists(playlists, toYouTube)
        }
    }

    override fun getEndScreenObserve(videoId: String?): Observable<List<EndScreenItem>> {
        return RxHelper.fromCallable { ArrayList<EndScreenItem>(getVideoInfoService().getEndScreen(videoId!!)) }
    }

    override fun getSubtitlesObserve(videoId: String?): Observable<List<MediaSubtitle>> {
        return RxHelper.fromCallable {
            val subtitles: MutableList<MediaSubtitle> = ArrayList()

            // Fails when it isn't known whether there are any (see VideoInfoService#getCaptionTracks): not taken for none
            for (track in getVideoInfoService().getCaptionTracks(videoId!!)) {
                subtitles.add(YouTubeMediaSubtitle.from(track))
            }

            subtitles
        }
    }

    override fun getInfoCardsObserve(videoId: String?): Observable<List<InfoCardItem>> {
        return RxHelper.fromCallable { ArrayList<InfoCardItem>(InfoCardsService.instance().getInfoCards(videoId)) }
    }

    override fun getSponsorSegmentsObserve(videoId: String?): Observable<List<SponsorSegment>> {
        return RxHelper.fromCallable { getSponsorSegments(videoId) }
    }

    override fun getSponsorSegmentsObserve(videoId: String?, categories: Set<String>?): Observable<List<SponsorSegment>> {
        return RxHelper.fromCallable { getSponsorSegments(videoId, categories) }
    }

    override fun getDeArrowDataObserve(videoId: String?): Observable<DeArrowData> {
        return RxHelper.fromCallable { getDeArrowData(videoId) }
    }

    override fun getDeArrowDataObserve(videoIds: List<String>?): Observable<DeArrowData> {
        return RxHelper.create { emitter ->
            for (videoId in videoIds!!) {
                val result = getDeArrowData(videoId)
                if (result != null) {
                    emitter.onNext(result)
                }
            }
            emitter.onComplete()
        }
    }

    private fun getDeArrowData(videoId: String?): DeArrowData? {
        return DeArrowService.getData(videoId)
    }

    override fun getAiSListDataObserve(): Observable<AiSListData> {
        return RxHelper.fromCallable { AiSListService.getData() }
    }

    override fun reportAiSListChannelObserve(
        channelHandle: String?, videoUrl: String?, username: String?
    ): Observable<AiSListReport> {
        return RxHelper.fromCallable { AiSListService.report(channelHandle!!, videoUrl!!, username!!) }
    }

    override fun getChannelHandlesObserve(videoId: String?): Observable<Map<String, String?>> {
        return RxHelper.fromCallable { getWatchNextService().getChannelHandles(videoId) }
    }

    override fun getVideoChannelsObserve(videoIds: List<String>?): Observable<Map<String, VideoChannel>> {
        return RxHelper.fromCallable { VideoCategoryService.getVideoChannels(videoIds!!) }
    }

    override fun getVideoCategoriesObserve(videoIds: List<String>?): Observable<Map<String, VideoCategory>> {
        return RxHelper.fromCallable { VideoCategoryService.getCategories(videoIds!!) }
    }

    override fun getVideoTopicsObserve(videoIds: List<String>?): Observable<Map<String, VideoCategory>> {
        return RxHelper.fromCallable { VideoCategoryService.getTopics(videoIds!!) }
    }

    override fun getPublishedDatesObserve(videoIds: List<String>?): Observable<Map<String, Long>> {
        return RxHelper.fromCallable { VideoCategoryService.getPublishedDates(videoIds!!) }
    }

    override fun getStreamedObserve(videoIds: List<String>?): Observable<Map<String, Boolean>> {
        return RxHelper.fromCallable { VideoCategoryService.getStreamed(videoIds!!) }
    }

    override fun checkDataApiKeyObserve(key: String?): Observable<String> {
        return RxHelper.fromCallable { VideoCategoryService.checkKey(key!!) }
    }

    override fun getDislikeDataObserve(videoId: String?): Observable<DislikeData> {
        return RxHelper.fromCallable { getWatchNextService().getDislikeData(videoId) }
    }

    override fun getUnlocalizedTitleObserve(videoId: String?): Observable<String> {
        return RxHelper.fromCallable { getWatchNextService().getUnlocalizedTitle(videoId) }
    }

    private fun checkSigned() {
        getSignInService().checkAuth()
    }
}
