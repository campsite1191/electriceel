package com.campsite1191.cove.media.youtubeapi.common.models.impl.mediaitem

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.FeedbackEndpoint
import kotlin.math.abs

open class BaseMediaItem : MediaItem {
    private var _titleItem: String? = null
        get() = field ?: titleItem
    private var _secondTitleItem: CharSequence? = null
        get() = field ?: secondTitleItem
    private var _channelIdItem: String? = null
        get() = field ?: channelIdItem
    private var _reloadPageKeyItem: String? = null
        get() = field ?: reloadPageKeyItem
    private var _cardThumbImageUrl: String? = null
        get() = field ?: cardThumbImageUrl
    private var _backgroundThumbImageUrl: String? = null
        get() = field ?: backgroundThumbImageUrl
    private var _videoIdItem: String? = null
        get() = field ?: videoIdItem
    private var _playlistIdItem: String? = null
        get() = field ?: playlistIdItem
    private var _playlistIndexItem: Int? = null
        get() = field ?: playlistIndexItem
    private var _paramsItem: String? = null
        get() = field ?: playlistParamsItem
    private var _isShortsItem: Boolean? = null
        get() = field ?: isShortsItem
    private var _contentFlags = 0
    private var isSecondTitleSet = false

    private val _id by lazy { hashCode() }
    // TODO: time conversion doesn't take into account locale specific delimiters
    private val durationMsItem by lazy { ServiceHelper.timeTextToMillis(lengthText ?: badgeTextItem) }

    protected open val reloadPageKeyItem: String? = null
    protected open val badgeTextItem: String? = null
    protected open val typeItem: Int = MediaItem.TYPE_VIDEO
    protected open val videoIdItem: String? = null
    protected open val titleItem: String? = null
    protected open val secondTitleItem: CharSequence? = null
    protected open val subTitle: CharSequence? = null
    protected open val userName: String? = null
    protected open val publishedTime: String? = null
    protected open val viewCountText: CharSequence? = null
    protected open val upcomingEventText: String? = null
    protected open val lengthText: String? = null
    protected open val cardThumbImageUrl: String? = null
    protected open val backgroundThumbImageUrl: String? = null
    protected open val previewUrl: String? = null
    protected open val playlistIdItem: String? = null
    protected open val playlistIndexItem: Int? = null
    protected open val channelIdItem: String? = null
    protected open val channelHandleItem: String? = null
    protected open val playlistParamsItem: String? = null
    protected open val isLiveItem: Boolean? = null
    protected open val isUpcomingItem: Boolean? = null
    protected open val isShortsItem: Boolean? = null
    protected open val hasPortraitThumbnailItem: Boolean? = null
    protected open val isDateMissingItem: Boolean? = null
    protected open val isMovieItem: Boolean? = null
    protected open val isShowItem: Boolean? = null
    protected open val membersLabelItem: String? = null
    protected open val channelTabItem: Int? = null
    protected open val feedbackTokenItem: String? = null
    protected open val feedbackTokenItem2: String? = null
    protected open val feedbackEndpointItem: FeedbackEndpoint? = null
    protected open val percentWatchedItem: Int? = null
    protected open val startTimeSecondsItem: Int? = null
    protected open val hasNewContentItem: Boolean? = null
    protected open val hasUploadsItem: Boolean? = null
    protected open val searchQueryItem: String? = null

    protected companion object {
        //var sId: Int = 0
        fun fromString(spec: String?): MediaItem? {
            if (spec == null) {
                return null
            }
            val split = spec.split("&mi;".toRegex()).toTypedArray()
            if (split.size != 7) {
                return null
            }
            val mediaItem = BaseMediaItem()
            mediaItem._reloadPageKeyItem = Helpers.parseStr(split[0])
            mediaItem._titleItem = Helpers.parseStr(split[1])
            mediaItem._secondTitleItem = Helpers.parseStr(split[2])
            mediaItem._cardThumbImageUrl = Helpers.parseStr(split[3])
            mediaItem._videoIdItem = Helpers.parseStr(split[4])
            mediaItem._playlistIdItem = Helpers.parseStr(split[5])
            mediaItem._channelIdItem = Helpers.parseStr(split[6])
            return mediaItem
        }
    }

    override val id: Int get() {
        return abs(_id)
    }

    override val type: Int get() {
        return typeItem
    }

    override val title: String? get() {
        return _titleItem
    }

    fun setTitle(title: String?) {
        _titleItem = title
    }

    override val secondTitle: CharSequence? get() {
        return _secondTitleItem
    }

    fun setSecondTitle(details: CharSequence?) {
        _secondTitleItem = details
        isSecondTitleSet = true
    }

    override val videoId: String? get() {
        return _videoIdItem
    }

    override val productionDate: String? get() {
        return publishedTime
    }

    override val publishedDate: Long get() {
        return -1
    }

    override val cardImageUrl: String? get() {
        return _cardThumbImageUrl
    }

    override val backgroundImageUrl: String? get() {
        return _backgroundThumbImageUrl
    }

    override val params: String? get() {
        return _paramsItem
    }

    fun setParams(params: String?) {
        _paramsItem = params
    }

    override val reloadPageKey: String? get() {
        return _reloadPageKeyItem
    }

    override val durationMs: Long get() {
        return durationMsItem
    }

    override val badgeText: String? get() {
        return lengthText ?: badgeTextItem
    }

    override val playlistId: String? get() {
        return _playlistIdItem
    }

    override val channelId: String? get() {
        return _channelIdItem
    }

    fun setChannelId(channelId: String?) {
        _channelIdItem = channelId
    }

    override val channelHandle: String? get() {
        return channelHandleItem
    }

    override val playlistIndex: Int get() {
        return _playlistIndexItem ?: -1
    }

    fun setPlaylistIndex(index: Int) {
        _playlistIndexItem = index
    }

    override val isLive: Boolean get() {
        return isLiveItem ?: false
    }

    override val isUpcoming: Boolean get() {
        return isUpcomingItem ?: false
    }

    override val isShorts: Boolean get() {
        return _isShortsItem ?: false
    }

    fun setShorts(isShorts: Boolean) {
        _isShortsItem = isShorts
    }

    override val contentFlags: Int get() {
        return _contentFlags
    }

    /**
     * What the Hide content filters of its row found it to be (see BaseMediaGroup.findContentFlags, MediaItem.getContentFlags)
     */
    fun setContentFlags(flags: Int) {
        _contentFlags = flags
    }

    override fun hasPortraitThumbnail(): Boolean {
        return hasPortraitThumbnailItem ?: false
    }

    override val isDateMissing: Boolean get() {
        // A second title given afterwards (e.g. the metadata of the video, see sync) has the date
        return isShorts && !isLive && !isUpcoming && isDateMissingItem == true && !isSecondTitleSet
    }

    override val isMovie: Boolean get() {
        return isMovieItem ?: false
    }

    override val isShow: Boolean get() {
        return isShowItem ?: false
    }

    override val membersLabel: String? get() {
        return membersLabelItem
    }

    override val channelTab: Int get() {
        return channelTabItem ?: MediaItem.CHANNEL_TAB_NONE
    }

    override fun hasNewContent(): Boolean {
        return hasNewContentItem ?: false
    }

    override fun hasUploads(): Boolean {
        return hasUploadsItem ?: false
    }

    override val percentWatched: Int get() {
        return percentWatchedItem ?: -1
    }

    override val startTimeSeconds: Int get() {
        return startTimeSecondsItem ?: -1
    }

    override val author: String? get() {
        return subTitle?.toString()
    }

    override val feedbackToken: String? get() {
        return feedbackTokenItem
    }

    override val feedbackToken2: String? get() {
        return feedbackTokenItem2
    }

    override val feedbackEndpoint: FeedbackEndpoint? get() {
        return feedbackEndpointItem
    }

    override val contentType: String? get() {
        return null
    }

    override val videoPreviewUrl: String? get() {
        return previewUrl
    }

    override val clickTrackingParams: String? get() {
        return null
    }

    override val searchQuery: String? get() {
        return searchQueryItem
    }

    // Fake params

    override val width: Int get() {
        return 1280
    }

    override val height: Int get() {
        return 720
    }

    override val audioChannelConfig: String get() {
        return "2.0"
    }

    override val purchasePrice: String get() {
        return "$5.99"
    }

    override val rentalPrice: String get() {
        return "$4.99"
    }

    override val ratingStyle: Int get() {
        return 5
    }

    override val ratingScore: Double get() {
        return 4.0
    }

    // End Fake params

    fun sync(metadata: MediaItemMetadata?) {
        if (metadata == null) {
            return
        }
        setTitle(metadata.title)
        setSecondTitle(metadata.secondTitle)
        setChannelId(metadata.channelId)
    }

    override fun toString(): String {
        return String.format("%s&mi;%s&mi;%s&mi;%s&mi;%s&mi;%s&mi;%s", reloadPageKey, title, secondTitle, cardImageUrl, videoId, playlistId, channelId)
    }

    override fun equals(other: Any?): Boolean {
        if (other is MediaItem) {
            if (videoId != null) {
                return videoId == other.videoId
            }
            if (playlistId != null) {
                return playlistId == other.playlistId
            }
            if (channelId != null) {
                return channelId == other.channelId
            }
            if (reloadPageKey != null) {
                return reloadPageKey == other.reloadPageKey
            }
        }
        return false
    }

    override fun hashCode(): Int {
        //return Helpers.hashCode(videoId, playlistId, channelId, reloadPageKey)
        val hashCodeAny = YouTubeHelper.hashCodeAny(this)
        return if (hashCodeAny != -1) hashCodeAny else super.hashCode()
    }
}
