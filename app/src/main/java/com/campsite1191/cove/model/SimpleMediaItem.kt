package com.campsite1191.cove.model

import com.campsite1191.cove.media.mediaserviceinterfaces.data.FeedbackEndpoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata

class SimpleMediaItem private constructor(
    override val id: Int = 0,
    override val title: String? = null,
    override val secondTitle: CharSequence? = null,
    override val videoId: String? = null,
    override val contentType: String? = null,
    override val type: Int = 0,
    override val channelId: String? = null,
    override val cardImageUrl: String? = null,
    override val backgroundImageUrl: String? = null,
    override val params: String? = null,
    override val reloadPageKey: String? = null,
    override val author: String? = null,
    override val percentWatched: Int = 0,
    override val startTimeSeconds: Int = 0,
    override val badgeText: String? = null,
    override val videoPreviewUrl: String? = null,
    override val playlistId: String? = null,
    override val playlistIndex: Int = 0,
    override val isLive: Boolean = false,
    override val isUpcoming: Boolean = false,
    override val isMovie: Boolean = false,
    override val isShow: Boolean = false,
    override val membersLabel: String? = null,
    override val searchQuery: String? = null,
    override val clickTrackingParams: String? = null,
    override val feedbackToken: String? = null,
    override val feedbackToken2: String? = null,
    override val feedbackEndpoint: FeedbackEndpoint? = null,
    private val newContent: Boolean = false
) : MediaItem {
    override val isShorts: Boolean get() = false

    override val isDateMissing: Boolean get() = false

    override val durationMs: Long get() = 0

    override val productionDate: String? get() = null

    override val publishedDate: Long get() = 0

    override val width: Int get() = 0

    override val height: Int get() = 0

    override val channelHandle: String? get() = null

    override val audioChannelConfig: String get() = ""

    override val purchasePrice: String get() = ""

    override val rentalPrice: String get() = ""

    override val ratingStyle: Int get() = 0

    override val ratingScore: Double get() = 0.0

    override fun hasNewContent(): Boolean = newContent

    override fun hasUploads(): Boolean = false

    companion object {
        fun from(metadata: MediaItemMetadata): MediaItem {
            val playlistInfo = metadata.playlistInfo
            val nextVideo = metadata.nextVideo

            return SimpleMediaItem(
                title = metadata.title,
                secondTitle = metadata.secondTitle,
                videoId = metadata.videoId,
                playlistId = if (playlistInfo != null) playlistInfo.playlistId else nextVideo?.playlistId,
                params = metadata.params,
                channelId = metadata.channelId
            )
        }

        fun from(video: Video): MediaItem {
            val videoMediaItem = video.mediaItem

            return SimpleMediaItem(
                id = video.id,
                title = video.displayTitle(),
                secondTitle = video.secondTitle,
                contentType = video.category,
                type = video.itemType,
                videoId = video.videoId,
                channelId = video.channelId,
                backgroundImageUrl = video.bgImageUrl,
                cardImageUrl = video.cardImageUrl,
                author = video.author,
                percentWatched = video.percentWatched.toInt(),
                startTimeSeconds = video.startTimeSeconds,
                badgeText = video.badge,
                newContent = video.hasNewContent,
                videoPreviewUrl = video.previewUrl,
                playlistId = video.playlistId,
                playlistIndex = video.playlistIndex,
                params = video.playlistParams,
                reloadPageKey = video.reloadPageKey,
                isLive = video.isLive,
                isUpcoming = video.isUpcoming,
                isMovie = video.isMovie,
                isShow = video.isShow,
                membersLabel = video.membersLabel,
                searchQuery = video.searchQuery,
                clickTrackingParams = video.clickTrackingParams,
                feedbackToken = videoMediaItem?.feedbackToken,
                feedbackToken2 = videoMediaItem?.feedbackToken2,
                feedbackEndpoint = videoMediaItem?.feedbackEndpoint
            )
        }
    }
}
