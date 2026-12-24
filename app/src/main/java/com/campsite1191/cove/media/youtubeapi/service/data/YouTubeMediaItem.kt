package com.campsite1191.cove.media.youtubeapi.service.data

import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.FeedbackEndpoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.media.youtubeapi.common.models.TileItem
import com.campsite1191.cove.media.youtubeapi.common.models.items.ChannelItem
import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper
import com.campsite1191.cove.media.youtubeapi.common.models.items.MusicItem
import com.campsite1191.cove.media.youtubeapi.common.models.items.PlaylistItem
import com.campsite1191.cove.media.youtubeapi.common.models.items.RadioItem
import com.campsite1191.cove.media.youtubeapi.common.models.items.VideoItem
import com.campsite1191.cove.util.helpers.Helpers

class YouTubeMediaItem : MediaItem {
    private var idValue: Int = 0
    private var titleValue: String? = null
    private var secondTitleValue: CharSequence? = null
    private var videoIdValue: String? = null
    private var channelIdValue: String? = null
    private var channelHandleValue: String? = null
    private var playlistIdValue: String? = null
    private var cardImageUrlValue: String? = null
    private var backgroundImageUrlValue: String? = null
    private var contentTypeValue: String? = null
    private var isLiveValue: Boolean = false
    private var isShortsValue: Boolean = false
    private var hasPortraitThumbnailValue: Boolean = false
    private var isUpcomingValue: Boolean = false
    private var lengthText: String? = null
    private var badgeTextValue: String? = null
    private var productionDateValue: String? = null
    private var widthValue: Int = 0
    private var heightValue: Int = 0
    private var audioChannelConfigValue: String? = null
    private var purchasePriceValue: String? = null
    private var rentalPriceValue: String? = null
    private var ratingStyleValue: Int = 0
    private var ratingScoreValue: Double = 0.0
    private var mediaItemType: Int = 0
    private var percentWatchedValue: Int = -1
    private var startTimeSecondsValue: Int = 0
    private var authorValue: String? = null
    private var videoPreviewUrlValue: String? = null
    private var playlistIndexValue: Int = 0
    private var reloadPageKeyValue: String? = null
    private var hasNewContentValue: Boolean = false
    private var feedbackTokenValue: String? = null
    private var paramsValue: String? = null
    private var clickTrackingParamsValue: String? = null
    private var isMovieValue: Boolean = false
    private var isShowValue: Boolean = false
    private var contentFlagsValue: Int = 0
    private var membersLabelValue: String? = null
    private var publishedDateValue: Long = 0
    private var updatedDateValue: Long = 0
    private var descriptionValue: String? = null
    private var viewCountValue: Int = 0

    override val id: Int get() {
        if (idValue == 0) {
            idValue = hashCode()
        }

        return idValue
    }

    override val title: String? get() = titleValue

    fun setTitle(title: String?) {
        titleValue = title
    }

    override val secondTitle: CharSequence? get() = secondTitleValue

    fun setSecondTitle(secondTitle: CharSequence?) {
        secondTitleValue = secondTitle
    }

    override val type: Int get() = mediaItemType

    override val cardImageUrl: String? get() = cardImageUrlValue

    fun setCardImageUrl(cardImageUrl: String?) {
        cardImageUrlValue = cardImageUrl
    }

    override val backgroundImageUrl: String? get() = backgroundImageUrlValue

    override val videoId: String? get() = videoIdValue

    fun setVideoId(videoId: String?) {
        videoIdValue = videoId
    }

    override val contentType: String? get() = contentTypeValue

    override val isLive: Boolean get() = isLiveValue

    fun setLive(isLive: Boolean) {
        isLiveValue = isLive
    }

    override val isUpcoming: Boolean get() = isUpcomingValue

    fun setUpcoming(isUpcoming: Boolean) {
        isUpcomingValue = isUpcoming
    }

    override val isShorts: Boolean get() = isShortsValue

    override val contentFlags: Int get() = contentFlagsValue

    /**
     * What the Hide content filters of its row found it to be (see YouTubeHelper.filterIfNeeded)
     */
    fun setContentFlags(flags: Int) {
        contentFlagsValue = flags
    }

    override fun hasPortraitThumbnail(): Boolean = hasPortraitThumbnailValue

    override val isDateMissing: Boolean get() = false

    override val isMovie: Boolean get() = isMovieValue

    override val isShow: Boolean get() = isShowValue

    override val membersLabel: String? get() = membersLabelValue

    override val width: Int get() = widthValue

    override val height: Int get() = heightValue

    override val audioChannelConfig: String get() = audioChannelConfigValue ?: ""

    override val purchasePrice: String get() = purchasePriceValue ?: ""

    override val rentalPrice: String get() = rentalPriceValue ?: ""

    override val ratingStyle: Int get() = ratingStyleValue

    override val ratingScore: Double get() = ratingScoreValue

    override val productionDate: String? get() = productionDateValue

    override val durationMs: Long get() = ServiceHelper.timeTextToMillis(lengthText)

    override val channelId: String? get() = channelIdValue

    fun setChannelId(channelId: String?) {
        channelIdValue = channelId
    }

    override val channelHandle: String? get() = channelHandleValue

    override val playlistId: String? get() = playlistIdValue

    fun setPlaylistId(playlistId: String?) {
        playlistIdValue = playlistId
    }

    override val params: String? get() = paramsValue

    fun setParams(params: String?) {
        if (params != null) {
            paramsValue = params
        }
    }

    override val percentWatched: Int get() = percentWatchedValue

    fun setPercentWatched(percentWatched: Int) {
        percentWatchedValue = percentWatched
    }

    override val startTimeSeconds: Int get() = startTimeSecondsValue

    override val author: String? get() = authorValue

    fun setAuthor(author: String?) {
        authorValue = author
    }

    override val badgeText: String? get() = badgeTextValue

    fun setBadgeText(badgeText: String?) {
        badgeTextValue = badgeText
    }

    override fun hasNewContent(): Boolean = hasNewContentValue

    override val videoPreviewUrl: String? get() = videoPreviewUrlValue

    fun setVideoPreviewUrl(videoPreviewUrl: String?) {
        videoPreviewUrlValue = videoPreviewUrl
    }

    override val playlistIndex: Int get() = playlistIndexValue

    override val feedbackToken: String? get() = feedbackTokenValue

    override val feedbackToken2: String? get() = null

    override val feedbackEndpoint: FeedbackEndpoint? get() = null

    override fun hasUploads(): Boolean = reloadPageKeyValue != null

    override val clickTrackingParams: String? get() = clickTrackingParamsValue

    override val searchQuery: String? get() = null

    fun sync(metadata: MediaItemMetadata?) {
        if (metadata == null) {
            return
        }

        titleValue = metadata.title
        secondTitleValue = metadata.secondTitle
        channelIdValue = metadata.channelId
        paramsValue = metadata.params
    }

    override val reloadPageKey: String? get() = reloadPageKeyValue

    fun setReloadPageKey(reloadPageKey: String?) {
        reloadPageKeyValue = reloadPageKey
    }

    override fun toString(): String = String.format(
        "%s&mi;%s&mi;%s&mi;%s&mi;%s&mi;%s&mi;%s&mi;%s", reloadPageKeyValue, titleValue, secondTitleValue, cardImageUrlValue, videoIdValue,
        playlistIdValue, channelIdValue, mediaItemType
    )

    override fun equals(obj: Any?): Boolean {
        if (obj is YouTubeMediaItem) {
            val videoId = videoIdValue
            if (videoId != null) {
                return videoId == obj.videoIdValue
            }

            val playlistId = playlistIdValue
            if (playlistId != null) {
                return playlistId == obj.playlistIdValue
            }

            val channelId = channelIdValue
            if (channelId != null) {
                return channelId == obj.channelIdValue
            }

            val reloadPageKey = reloadPageKeyValue
            if (reloadPageKey != null) {
                return reloadPageKey == obj.reloadPageKeyValue
            }
        }

        return false
    }

    override fun hashCode(): Int {
        // return Helpers.hashCode(mVideoId, mPlaylistId, mChannelId, mReloadPageKey);
        val hashCodeAny = YouTubeHelper.hashCodeAny(this)
        return if (hashCodeAny != -1) hashCodeAny else super.hashCode()
    }

    override val publishedDate: Long get() = publishedDateValue

    fun setPublishedDate(publishedDate: Long) {
        publishedDateValue = publishedDate
    }

    fun getUpdatedDate(): Long = updatedDateValue

    fun setUpdatedDate(updatedDate: Long) {
        updatedDateValue = updatedDate
    }

    fun getDescription(): String? = descriptionValue

    fun setDescription(description: String?) {
        descriptionValue = description
    }

    fun getViewCount(): Int = viewCountValue

    fun setViewCount(views: Int) {
        viewCountValue = views
    }

    companion object {
        fun from(item: ItemWrapper, position: Int): YouTubeMediaItem? {
            val mediaItem = from(item)

            // In case can't find a position of item inside browse playlist query. So using position inside group instead.
            if (mediaItem != null && mediaItem.playlistIndexValue == -1 && mediaItem.playlistIdValue != null) {
                mediaItem.playlistIndexValue = position
            }

            return mediaItem
        }

        fun from(item: ItemWrapper): YouTubeMediaItem? {
            if (item.getVideoItem() != null) {
                return from(item.getVideoItem()!!)
            } else if (item.getMusicItem() != null) {
                return from(item.getMusicItem()!!)
            } else if (item.getChannelItem() != null) {
                return from(item.getChannelItem()!!)
            } else if (item.getPlaylistItem() != null) {
                return from(item.getPlaylistItem()!!)
            } else if (item.getRadioItem() != null) {
                return from(item.getRadioItem()!!)
            } else if (item.getTileItem() != null) {
                return from(item.getTileItem()!!)
            }

            return null
        }

        fun from(item: TileItem): YouTubeMediaItem {
            val video = YouTubeMediaItem()

            when (item.getContentType() ?: "") {
                TileItem.CONTENT_TYPE_PLAYLIST -> video.mediaItemType = MediaItem.TYPE_PLAYLIST
                TileItem.CONTENT_TYPE_CHANNEL -> video.mediaItemType = MediaItem.TYPE_CHANNEL
                TileItem.CONTENT_TYPE_VIDEO -> video.mediaItemType = MediaItem.TYPE_VIDEO
                else -> video.mediaItemType = MediaItem.TYPE_UNDEFINED
            }

            video.titleValue = item.getTitle()
            video.secondTitleValue = YouTubeHelper.createInfo(
                item.getDescBadgeText(), // Mostly it's a 4K label
                item.getUserName(),
                item.getPublishedTime(),
                item.getViewCountText(),
                item.getUpcomingEventText()
            )
            video.cardImageUrlValue = YouTubeHelper.findOptimalResThumbnailUrl(item.getThumbnails())
            video.backgroundImageUrlValue = YouTubeHelper.findHighResThumbnailUrl(item.getThumbnails())
            video.productionDateValue = item.getPublishedTime()
            video.videoIdValue = item.getVideoId()
            video.playlistIdValue = item.getPlaylistId()
            video.paramsValue = item.getPlaylistParams()
            video.playlistIndexValue = item.getPlaylistIndex()
            video.channelIdValue = item.getChannelId()
            // TODO: time conversion doesn't take into account locale's specific delimiters
            video.lengthText = item.getBadgeText()
            video.badgeTextValue = item.getBadgeText()
            video.percentWatchedValue = item.getPercentWatched()
            video.startTimeSecondsValue = item.getStartTimeSeconds()
            video.authorValue = item.getUserName()
            video.videoPreviewUrlValue = item.getRichThumbnailUrl()
            video.isLiveValue = item.isLive()
            video.isShortsValue = item.isShorts()
            video.hasPortraitThumbnailValue = YouTubeHelper.isPortrait(item.getThumbnails())
            video.isUpcomingValue = item.isUpcoming()
            video.feedbackTokenValue = item.getFeedbackToken()
            video.clickTrackingParamsValue = item.getClickTrackingParams()
            video.isMovieValue = item.isMovie()
            video.isShowValue = item.isShow()
            video.membersLabelValue = item.getMembersLabel()

            addCommonProps(video)

            return video
        }

        fun from(item: VideoItem): YouTubeMediaItem {
            val video = YouTubeMediaItem()

            video.mediaItemType = MediaItem.TYPE_VIDEO
            video.titleValue = item.getTitle()
            video.secondTitleValue = YouTubeHelper.createInfo(
                item.getDescBadgeText(), // Mostly it's a 4K label
                item.getUserName(),
                item.getPublishedDate(),
                item.getShortViewCountText() ?: item.getViewCountText(),
                item.getUpcomingEventText()
            )
            video.cardImageUrlValue = YouTubeHelper.findOptimalResThumbnailUrl(item.getThumbnails())
            video.backgroundImageUrlValue = YouTubeHelper.findHighResThumbnailUrl(item.getThumbnails())
            video.productionDateValue = item.getPublishedDate()
            video.videoIdValue = item.getVideoId()
            video.playlistIdValue = item.getPlaylistId()
            video.playlistIndexValue = item.getPlaylistIndex()
            video.channelIdValue = item.getChannelId()
            video.channelHandleValue = ServiceHelper.extractChannelHandle(item.getCanonicalChannelUrl())
            // TODO: time conversion doesn't take into account locale specific delimiters
            video.lengthText = item.getLengthText() ?: item.getBadgeText()
            video.badgeTextValue = item.getBadgeText() ?: item.getLengthText()
            video.percentWatchedValue = item.getPercentWatched()
            video.startTimeSecondsValue = item.getStartTimeSeconds()
            video.authorValue = Helpers.toString(item.getUserName())
            video.videoPreviewUrlValue = item.getRichThumbnailUrl()
            video.isLiveValue = item.isLive()
            video.hasPortraitThumbnailValue = YouTubeHelper.isPortrait(item.getThumbnails())
            video.isUpcomingValue = item.isUpcoming()
            video.feedbackTokenValue = item.getFeedbackToken()
            video.clickTrackingParamsValue = item.getClickTrackingParams()
            video.membersLabelValue = item.getMembersLabel()

            addCommonProps(video)

            return video
        }

        fun from(item: MusicItem): YouTubeMediaItem {
            val video = YouTubeMediaItem()

            video.mediaItemType = MediaItem.TYPE_MUSIC
            video.titleValue = item.getTitle()
            video.secondTitleValue = YouTubeHelper.createInfo(
                item.getUserName(),
                item.getViewsAndPublished()
            )
            video.cardImageUrlValue = YouTubeHelper.findOptimalResThumbnailUrl(item.getThumbnails())
            video.backgroundImageUrlValue = YouTubeHelper.findHighResThumbnailUrl(item.getThumbnails())
            video.productionDateValue = item.getViewsAndPublished()
            video.videoIdValue = item.getVideoId()
            video.playlistIdValue = item.getPlaylistId()
            video.playlistIndexValue = item.getPlaylistIndex()
            video.channelIdValue = item.getChannelId()
            // TODO: time conversion doesn't take into account locale specific delimiters
            video.lengthText = item.getLengthText()
            video.badgeTextValue = item.getLengthText()
            video.percentWatchedValue = item.getPercentWatched()
            video.authorValue = item.getUserName()
            video.videoPreviewUrlValue = item.getRichThumbnailUrl()

            addCommonProps(video)

            return video
        }

        fun from(item: ChannelItem): YouTubeMediaItem {
            val video = YouTubeMediaItem()

            video.mediaItemType = MediaItem.TYPE_CHANNEL
            video.titleValue = item.getTitle()
            video.secondTitleValue = YouTubeHelper.createInfo(item.getSubscriberCountText())
            video.cardImageUrlValue = YouTubeHelper.findOptimalResThumbnailUrl(item.getThumbnails())
            video.backgroundImageUrlValue = YouTubeHelper.findHighResThumbnailUrl(item.getThumbnails())
            video.channelIdValue = item.getChannelId()

            addCommonProps(video)

            return video
        }

        fun from(item: RadioItem): YouTubeMediaItem {
            val video = YouTubeMediaItem()

            video.mediaItemType = MediaItem.TYPE_PLAYLIST
            video.titleValue = item.getTitle()
            video.secondTitleValue = YouTubeHelper.createInfo(item.getVideoCountText())
            video.cardImageUrlValue = YouTubeHelper.findOptimalResThumbnailUrl(item.getThumbnails())
            video.backgroundImageUrlValue = YouTubeHelper.findHighResThumbnailUrl(item.getThumbnails())
            video.playlistIdValue = item.getPlaylistId()
            video.videoIdValue = item.getVideoId()

            addCommonProps(video)

            return video
        }

        fun from(item: PlaylistItem): YouTubeMediaItem {
            val video = YouTubeMediaItem()

            video.mediaItemType = MediaItem.TYPE_PLAYLIST
            video.titleValue = item.getTitle()
            video.secondTitleValue = YouTubeHelper.createInfo(item.getVideoCountText())
            video.cardImageUrlValue = YouTubeHelper.findOptimalResThumbnailUrl(item.getThumbnails())
            video.backgroundImageUrlValue = YouTubeHelper.findHighResThumbnailUrl(item.getThumbnails())
            video.playlistIdValue = item.getPlaylistId()
            video.videoIdValue = item.getVideoId()

            addCommonProps(video)

            return video
        }

        private fun addCommonProps(video: YouTubeMediaItem) {
            // video.mId = createId(video);
            video.contentTypeValue = "video/mp4"
            video.widthValue = 1280
            video.heightValue = 720
            video.audioChannelConfigValue = "2.0"
            video.purchasePriceValue = "\$5.99"
            video.rentalPriceValue = "\$4.99"
            video.ratingStyleValue = 5
            video.ratingScoreValue = 4.0
        }

        fun fromString(spec: String?): MediaItem? {
            if (spec == null) {
                return null
            }

            var split: Array<String> = spec.split("&mi;").toTypedArray()

            // 'mMediaItemType' backward compatibility
            if (split.size == 7) {
                split = split + arrayOf("-1")
            }

            if (split.size != 8) {
                return null
            }

            val mediaItem = YouTubeMediaItem()

            mediaItem.reloadPageKeyValue = Helpers.parseStr(split[0])
            mediaItem.titleValue = Helpers.parseStr(split[1])
            mediaItem.secondTitleValue = Helpers.parseStr(split[2])
            mediaItem.cardImageUrlValue = Helpers.parseStr(split[3])
            mediaItem.videoIdValue = Helpers.parseStr(split[4])
            mediaItem.playlistIdValue = Helpers.parseStr(split[5])
            mediaItem.channelIdValue = Helpers.parseStr(split[6])
            mediaItem.mediaItemType = Helpers.parseInt(split[7])

            return mediaItem
        }

        fun serializeMediaItem(mediaItem: MediaItem?): String? {
            if (mediaItem == null) {
                return null
            }

            return mediaItem.toString()
        }

        fun deserializeMediaItem(itemSpec: String?): MediaItem? {
            if (itemSpec == null) {
                return null
            }

            return fromString(itemSpec)
        }
    }
}
