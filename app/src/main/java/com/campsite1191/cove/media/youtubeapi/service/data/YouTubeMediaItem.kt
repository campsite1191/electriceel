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

    fun updateTitle(title: String?) {
        titleValue = title
    }

    override val secondTitle: CharSequence? get() = secondTitleValue

    fun updateSecondTitle(secondTitle: CharSequence?) {
        secondTitleValue = secondTitle
    }

    override val type: Int get() = mediaItemType

    override val cardImageUrl: String? get() = cardImageUrlValue

    fun updateCardImageUrl(cardImageUrl: String?) {
        cardImageUrlValue = cardImageUrl
    }

    override val backgroundImageUrl: String? get() = backgroundImageUrlValue

    override val videoId: String? get() = videoIdValue

    fun updateVideoId(videoId: String?) {
        videoIdValue = videoId
    }

    override val contentType: String? get() = contentTypeValue

    override val isLive: Boolean get() = isLiveValue

    fun updateLive(isLive: Boolean) {
        isLiveValue = isLive
    }

    override val isUpcoming: Boolean get() = isUpcomingValue

    fun updateUpcoming(isUpcoming: Boolean) {
        isUpcomingValue = isUpcoming
    }

    override val isShorts: Boolean get() = isShortsValue

    override val contentFlags: Int get() = contentFlagsValue

    /**
     * What the Hide content filters of its row found it to be (see YouTubeHelper.filterIfNeeded)
     */
    fun updateContentFlags(flags: Int) {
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

    fun updateChannelId(channelId: String?) {
        channelIdValue = channelId
    }

    override val channelHandle: String? get() = channelHandleValue

    override val playlistId: String? get() = playlistIdValue

    fun updatePlaylistId(playlistId: String?) {
        playlistIdValue = playlistId
    }

    override val params: String? get() = paramsValue

    fun updateParams(params: String?) {
        if (params != null) {
            paramsValue = params
        }
    }

    override val percentWatched: Int get() = percentWatchedValue

    fun updatePercentWatched(percentWatched: Int) {
        percentWatchedValue = percentWatched
    }

    override val startTimeSeconds: Int get() = startTimeSecondsValue

    override val author: String? get() = authorValue

    fun updateAuthor(author: String?) {
        authorValue = author
    }

    override val badgeText: String? get() = badgeTextValue

    fun updateBadgeText(badgeText: String?) {
        badgeTextValue = badgeText
    }

    override fun hasNewContent(): Boolean = hasNewContentValue

    override val videoPreviewUrl: String? get() = videoPreviewUrlValue

    fun updateVideoPreviewUrl(videoPreviewUrl: String?) {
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

    fun updateReloadPageKey(reloadPageKey: String?) {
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

    fun updatePublishedDate(publishedDate: Long) {
        publishedDateValue = publishedDate
    }

    val updatedDate: Long get() = updatedDateValue

    fun updateUpdatedDate(updatedDate: Long) {
        updatedDateValue = updatedDate
    }

    val description: String? get() = descriptionValue

    fun updateDescription(description: String?) {
        descriptionValue = description
    }

    val viewCountProp: Int get() = viewCountValue

    fun updateViewCount(views: Int) {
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
            if (item.videoItem != null) {
                return from(requireNotNull(item.videoItem))
            } else if (item.musicItem != null) {
                return from(requireNotNull(item.musicItem))
            } else if (item.channelItem != null) {
                return from(requireNotNull(item.channelItem))
            } else if (item.playlistItem != null) {
                return from(requireNotNull(item.playlistItem))
            } else if (item.radioItem != null) {
                return from(requireNotNull(item.radioItem))
            } else if (item.tileItem != null) {
                return from(requireNotNull(item.tileItem))
            }

            return null
        }

        fun from(item: TileItem): YouTubeMediaItem {
            val video = YouTubeMediaItem()

            when (item.contentTypeProp ?: "") {
                TileItem.CONTENT_TYPE_PLAYLIST -> video.mediaItemType = MediaItem.TYPE_PLAYLIST
                TileItem.CONTENT_TYPE_CHANNEL -> video.mediaItemType = MediaItem.TYPE_CHANNEL
                TileItem.CONTENT_TYPE_VIDEO -> video.mediaItemType = MediaItem.TYPE_VIDEO
                else -> video.mediaItemType = MediaItem.TYPE_UNDEFINED
            }

            video.titleValue = item.titleProp
            video.secondTitleValue = YouTubeHelper.createInfo(
                item.descBadgeText, // Mostly it's a 4K label
                item.userName,
                item.publishedTime,
                item.viewCountTextProp,
                item.upcomingEventTextProp
            )
            video.cardImageUrlValue = YouTubeHelper.findOptimalResThumbnailUrl(item.thumbnailsProp)
            video.backgroundImageUrlValue = YouTubeHelper.findHighResThumbnailUrl(item.thumbnailsProp)
            video.productionDateValue = item.publishedTime
            video.videoIdValue = item.videoIdProp
            video.playlistIdValue = item.playlistIdProp
            video.paramsValue = item.playlistParams
            video.playlistIndexValue = item.playlistIndex
            video.channelIdValue = item.channelIdProp
            // TODO: time conversion doesn't take into account locale's specific delimiters
            video.lengthText = item.badgeText
            video.badgeTextValue = item.badgeText
            video.percentWatchedValue = item.percentWatched
            video.startTimeSecondsValue = item.startTimeSecondsProp
            video.authorValue = item.userName
            video.videoPreviewUrlValue = item.richThumbnailUrl
            video.isLiveValue = item.isLive()
            video.isShortsValue = item.isShorts()
            video.hasPortraitThumbnailValue = YouTubeHelper.isPortrait(item.thumbnailsProp)
            video.isUpcomingValue = item.isUpcoming()
            video.feedbackTokenValue = item.feedbackTokenProp
            video.clickTrackingParamsValue = item.clickTrackingParamsProp
            video.isMovieValue = item.isMovie()
            video.isShowValue = item.isShow()
            video.membersLabelValue = item.membersLabelValue

            addCommonProps(video)

            return video
        }

        fun from(item: VideoItem): YouTubeMediaItem {
            val video = YouTubeMediaItem()

            video.mediaItemType = MediaItem.TYPE_VIDEO
            video.titleValue = item.titleProp
            video.secondTitleValue = YouTubeHelper.createInfo(
                item.descBadgeText, // Mostly it's a 4K label
                item.userName,
                item.publishedDate,
                item.shortViewCountTextProp ?: item.viewCountTextProp,
                item.upcomingEventTextProp
            )
            video.cardImageUrlValue = YouTubeHelper.findOptimalResThumbnailUrl(item.thumbnailsProp)
            video.backgroundImageUrlValue = YouTubeHelper.findHighResThumbnailUrl(item.thumbnailsProp)
            video.productionDateValue = item.publishedDate
            video.videoIdValue = item.videoIdProp
            video.playlistIdValue = item.playlistIdProp
            video.playlistIndexValue = item.playlistIndex
            video.channelIdValue = item.channelIdProp
            video.channelHandleValue = ServiceHelper.extractChannelHandle(item.canonicalChannelUrl)
            // TODO: time conversion doesn't take into account locale specific delimiters
            video.lengthText = item.lengthTextProp ?: item.badgeText
            video.badgeTextValue = item.badgeText ?: item.lengthTextProp
            video.percentWatchedValue = item.percentWatched
            video.startTimeSecondsValue = item.startTimeSecondsProp
            video.authorValue = Helpers.toString(item.userName)
            video.videoPreviewUrlValue = item.richThumbnailUrl
            video.isLiveValue = item.isLive()
            video.hasPortraitThumbnailValue = YouTubeHelper.isPortrait(item.thumbnailsProp)
            video.isUpcomingValue = item.isUpcoming()
            video.feedbackTokenValue = item.feedbackTokenProp
            video.clickTrackingParamsValue = item.clickTrackingParamsProp
            video.membersLabelValue = item.membersLabelValue

            addCommonProps(video)

            return video
        }

        fun from(item: MusicItem): YouTubeMediaItem {
            val video = YouTubeMediaItem()

            video.mediaItemType = MediaItem.TYPE_MUSIC
            video.titleValue = item.titleProp
            video.secondTitleValue = YouTubeHelper.createInfo(
                item.userName,
                item.viewsAndPublishedProp
            )
            video.cardImageUrlValue = YouTubeHelper.findOptimalResThumbnailUrl(item.thumbnailsProp)
            video.backgroundImageUrlValue = YouTubeHelper.findHighResThumbnailUrl(item.thumbnailsProp)
            video.productionDateValue = item.viewsAndPublishedProp
            video.videoIdValue = item.videoIdProp
            video.playlistIdValue = item.playlistIdProp
            video.playlistIndexValue = item.playlistIndex
            video.channelIdValue = item.channelIdProp
            // TODO: time conversion doesn't take into account locale specific delimiters
            video.lengthText = item.lengthTextProp
            video.badgeTextValue = item.lengthTextProp
            video.percentWatchedValue = item.percentWatched
            video.authorValue = item.userName
            video.videoPreviewUrlValue = item.richThumbnailUrl

            addCommonProps(video)

            return video
        }

        fun from(item: ChannelItem): YouTubeMediaItem {
            val video = YouTubeMediaItem()

            video.mediaItemType = MediaItem.TYPE_CHANNEL
            video.titleValue = item.titleProp
            video.secondTitleValue = YouTubeHelper.createInfo(item.subscriberCountTextProp)
            video.cardImageUrlValue = YouTubeHelper.findOptimalResThumbnailUrl(item.thumbnailsProp)
            video.backgroundImageUrlValue = YouTubeHelper.findHighResThumbnailUrl(item.thumbnailsProp)
            video.channelIdValue = item.channelIdProp

            addCommonProps(video)

            return video
        }

        fun from(item: RadioItem): YouTubeMediaItem {
            val video = YouTubeMediaItem()

            video.mediaItemType = MediaItem.TYPE_PLAYLIST
            video.titleValue = item.titleProp
            video.secondTitleValue = YouTubeHelper.createInfo(item.videoCountTextProp)
            video.cardImageUrlValue = YouTubeHelper.findOptimalResThumbnailUrl(item.thumbnailsProp)
            video.backgroundImageUrlValue = YouTubeHelper.findHighResThumbnailUrl(item.thumbnailsProp)
            video.playlistIdValue = item.playlistIdProp
            video.videoIdValue = item.videoIdProp

            addCommonProps(video)

            return video
        }

        fun from(item: PlaylistItem): YouTubeMediaItem {
            val video = YouTubeMediaItem()

            video.mediaItemType = MediaItem.TYPE_PLAYLIST
            video.titleValue = item.titleProp
            video.secondTitleValue = YouTubeHelper.createInfo(item.videoCountTextProp)
            video.cardImageUrlValue = YouTubeHelper.findOptimalResThumbnailUrl(item.thumbnailsProp)
            video.backgroundImageUrlValue = YouTubeHelper.findHighResThumbnailUrl(item.thumbnailsProp)
            video.playlistIdValue = item.playlistIdProp
            video.videoIdValue = item.videoIdProp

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
