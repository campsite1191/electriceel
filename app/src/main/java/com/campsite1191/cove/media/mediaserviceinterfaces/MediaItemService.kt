package com.campsite1191.cove.media.mediaserviceinterfaces

import com.campsite1191.cove.media.mediaserviceinterfaces.data.AiSListData
import com.campsite1191.cove.media.mediaserviceinterfaces.data.AiSListReport
import com.campsite1191.cove.media.mediaserviceinterfaces.data.DeArrowData
import com.campsite1191.cove.media.mediaserviceinterfaces.data.DislikeData
import com.campsite1191.cove.media.mediaserviceinterfaces.data.EndScreenItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.FeedbackEndpoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.FeedbackReasons
import com.campsite1191.cove.media.mediaserviceinterfaces.data.InfoCardItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemStoryboard
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaSubtitle
import com.campsite1191.cove.media.mediaserviceinterfaces.data.PlaylistInfo
import com.campsite1191.cove.media.mediaserviceinterfaces.data.SponsorSegment
import com.campsite1191.cove.media.mediaserviceinterfaces.data.VideoCategory
import com.campsite1191.cove.media.mediaserviceinterfaces.data.VideoChannel
import io.reactivex.Observable

interface MediaItemService {
    // Blocking interfaces
    fun getFormatInfo(item: MediaItem?): MediaItemFormatInfo?
    fun getFormatInfo(videoId: String?): MediaItemFormatInfo?
    fun getFormatInfo(videoId: String?, clickTrackingParams: String?): MediaItemFormatInfo?
    fun getStoryboard(item: MediaItem?): MediaItemStoryboard?
    fun getStoryboard(videoId: String?): MediaItemStoryboard?
    fun getMetadata(item: MediaItem?): MediaItemMetadata?
    fun getMetadata(videoId: String?): MediaItemMetadata?
    fun getMetadata(videoId: String?, playlistId: String?, playlistIndex: Int, playlistParams: String?): MediaItemMetadata?
    fun updateHistoryPosition(item: MediaItem?, positionSec: Float)
    fun updateHistoryPosition(videoId: String?, positionSec: Float)
    fun setLike(item: MediaItem?)
    fun removeLike(item: MediaItem?)
    fun setDislike(item: MediaItem?)
    fun removeDislike(item: MediaItem?)
    fun subscribe(item: MediaItem?)
    fun subscribe(channelId: String?)
    fun unsubscribe(item: MediaItem?)
    fun unsubscribe(channelId: String?)
    fun markAsNotInterested(feedbackToken: String?)
    fun getFeedbackReasons(feedbackToken: String?): FeedbackReasons?
    fun getFeedbackTokens(endpoint: FeedbackEndpoint?): List<String>?

    /**
     * The feedback of the video as on a Home tile, for the videos that come without it
     */
    fun getHomeFeedbackEndpoint(videoId: String?): FeedbackEndpoint?
    fun getPlaylistsInfo(videoId: String?): List<PlaylistInfo>?
    fun removeFromPlaylist(playlistId: String?, videoId: String?)

    /**
     * Removes the watched videos from Watch later, the ones YouTube picks: every one with any of it watched
     */
    fun removeWatchedFromWatchLater()
    fun renamePlaylist(playlistId: String?, newName: String?)
    fun setPlaylistOrder(playlistId: String?, playlistOrder: Int)
    fun removePlaylist(playlistId: String?)
    fun getSponsorSegments(videoId: String?): List<SponsorSegment>?
    fun getSponsorSegments(videoId: String?, categories: Set<String>?): List<SponsorSegment>?

    // RxJava interfaces
    fun getFormatInfoObserve(item: MediaItem?): Observable<MediaItemFormatInfo>
    fun getFormatInfoObserve(videoId: String?): Observable<MediaItemFormatInfo>
    fun getFormatInfoObserve(videoId: String?, clickTrackingParams: String?): Observable<MediaItemFormatInfo>

    /**
     * The formats of the video that plays next (e.g. by autoplay), fetched while another one plays: getting them then needs no
     * request. The ones of the video playing stay cached. Disposing it may cancel its request: a client that failed that way would be
     * thought to fail.
     */
    fun prefetchFormatInfoObserve(videoId: String?): Observable<Void>

    /**
     * As prefetchFormatInfoObserve, for a card the focus rests on: its start, if it comes, waits for it named as such
     */
    fun prefetchFocusedFormatInfoObserve(videoId: String?): Observable<Void>
    fun getStoryboardObserve(item: MediaItem?): Observable<MediaItemStoryboard>
    fun getStoryboardObserve(videoId: String?): Observable<MediaItemStoryboard>
    fun getMetadataObserve(item: MediaItem?): Observable<MediaItemMetadata>
    fun getMetadataObserve(videoId: String?): Observable<MediaItemMetadata>
    fun getMetadataObserve(videoId: String?, playlistId: String?, playlistIndex: Int, playlistParams: String?): Observable<MediaItemMetadata>
    fun updateHistoryPositionObserve(item: MediaItem?, positionSec: Float): Observable<Void>
    fun updateHistoryPositionObserve(videoId: String?, positionSec: Float): Observable<Void>
    fun subscribeObserve(item: MediaItem?): Observable<Void>
    fun subscribeObserve(channelId: String?): Observable<Void>
    fun unsubscribeObserve(item: MediaItem?): Observable<Void>
    fun unsubscribeObserve(channelId: String?): Observable<Void>
    fun markAsNotInterestedObserve(feedbackToken: String?): Observable<Void>
    fun getFeedbackReasonsObserve(feedbackToken: String?): Observable<FeedbackReasons>
    fun getFeedbackTokensObserve(endpoint: FeedbackEndpoint?): Observable<List<String>>
    fun setLikeObserve(item: MediaItem?): Observable<Void>
    fun removeLikeObserve(item: MediaItem?): Observable<Void>
    fun setDislikeObserve(item: MediaItem?): Observable<Void>
    fun removeDislikeObserve(item: MediaItem?): Observable<Void>
    fun getPlaylistsInfoObserve(videoId: String?): Observable<List<PlaylistInfo>>
    fun addToPlaylistObserve(playlistId: String?, videoId: String?): Observable<Void>
    fun addToPlaylistObserve(playlistId: String?, item: MediaItem?): Observable<Void>
    fun removeFromPlaylistObserve(playlistId: String?, videoId: String?): Observable<Void>
    fun removeWatchedFromWatchLaterObserve(): Observable<Void>
    fun renamePlaylistObserve(playlistId: String?, newName: String?): Observable<Void>
    fun setPlaylistOrderObserve(playlistId: String?, playlistOrder: Int): Observable<Void>
    fun savePlaylistObserve(playlistId: String?): Observable<Void>
    fun savePlaylistObserve(item: MediaItem?): Observable<Void>
    fun removePlaylistObserve(playlistId: String?): Observable<Void>
    fun createPlaylistObserve(playlistName: String?, videoId: String?): Observable<Void>
    fun createPlaylistObserve(playlistName: String?, item: MediaItem?): Observable<Void>

    /**
     * The end screen of a video whose format info doesn't tell it (see MediaItemFormatInfo#getEndScreen), asked of a client that sends
     * it. Empty when the video has none.
     */
    fun getEndScreenObserve(videoId: String?): Observable<List<EndScreenItem>>

    /**
     * The subtitles of a video whose format info had none at all (see MediaItemFormatInfo#getSubtitles), asked of another client:
     * TV's answer leaves them out for some videos (e.g. ones with styled captions). Empty when that client has none either. Fails
     * when that isn't known (its request failed, or its answer was unplayable).
     */
    fun getSubtitlesObserve(videoId: String?): Observable<List<MediaSubtitle>>

    /**
     * The cards the creator put partway through the video (see InfoCardItem), in no particular order. Empty when it has none.
     */
    fun getInfoCardsObserve(videoId: String?): Observable<List<InfoCardItem>>
    fun getSponsorSegmentsObserve(videoId: String?): Observable<List<SponsorSegment>>
    fun getSponsorSegmentsObserve(videoId: String?, categories: Set<String>?): Observable<List<SponsorSegment>>
    fun getDeArrowDataObserve(videoId: String?): Observable<DeArrowData>
    fun getDeArrowDataObserve(videoIds: List<String>?): Observable<DeArrowData>
    fun getAiSListDataObserve(): Observable<AiSListData>

    /**
     * Sends the channel to AiSList's review as one that publishes AI-generated content.
     * @param channelHandle the handle with the leading "@"
     * @param videoUrl a video of the channel, the evidence
     * @param username who the report is credited to, e.g. "Anonymous"
     */
    fun reportAiSListChannelObserve(channelHandle: String?, videoUrl: String?, username: String?): Observable<AiSListReport>

    /**
     * The channel handles (e.g. "@handle") of the video's owners -> their channel ids (or null), the uploader first.
     * A collaboration has one per channel. An error when none is found.
     */
    fun getChannelHandlesObserve(videoId: String?): Observable<Map<String, String?>>

    /**
     * Video id -> the channel that uploaded the video, with its handle, from the user's Data API key only
     * (the uploader alone, not each channel of a collaboration).<br></br>
     * Empty without a usable key. Videos whose channel has no handle, or whose lookup failed, are left out.
     */
    fun getVideoChannelsObserve(videoIds: List<String>?): Observable<Map<String, VideoChannel>>

    /**
     * Video id -> the category of the video and, with the user's Data API key, its topics.<br></br>
     * Videos whose lookup failed are left out.
     */
    fun getVideoCategoriesObserve(videoIds: List<String>?): Observable<Map<String, VideoCategory>>

    /**
     * Video id -> the category and the topics of the video, from the user's Data API key only.<br></br>
     * Empty without a usable key. Videos whose lookup failed are left out.
     */
    fun getVideoTopicsObserve(videoIds: List<String>?): Observable<Map<String, VideoCategory>>

    /**
     * Video id -> the time the video was published (ms), 0 when it has none (e.g. private).<br></br>
     * From the user's Data API key, or the player without one. Videos whose lookup failed are left out.
     */
    fun getPublishedDatesObserve(videoIds: List<String>?): Observable<Map<String, Long>>

    /**
     * Video id -> the video is a live stream that ended (a premiere isn't one). From the player, a request per video.
     * Live and upcoming videos are left out, like the ones the response doesn't tell (e.g. removed) or whose lookup failed.
     */
    fun getStreamedObserve(videoIds: List<String>?): Observable<Map<String, Boolean>>

    /**
     * Tries the user's Data API key with one request.
     * @return why the key doesn't work, empty when it works
     */
    fun checkDataApiKeyObserve(key: String?): Observable<String>
    fun getDislikeDataObserve(videoId: String?): Observable<DislikeData>
    fun getUnlocalizedTitleObserve(videoId: String?): Observable<String>

    companion object {
        const val PLAYLIST_ORDER_ADDED_DATE_NEWER_FIRST = 1
        const val PLAYLIST_ORDER_ADDED_DATE_OLDER_FIRST = 2
        const val PLAYLIST_ORDER_POPULARITY = 3
        const val PLAYLIST_ORDER_PUBLISHED_DATE_NEWER_FIRST = 4
        const val PLAYLIST_ORDER_PUBLISHED_DATE_OLDER_FIRST = 5
    }
}
