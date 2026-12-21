package com.campsite1191.cove.media.youtubeapi.service.data

import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.FeedbackEndpoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.media.youtubeapi.browse.v1.models.grid.GridTab
import com.campsite1191.cove.media.youtubeapi.common.models.V2.TileItem
import com.campsite1191.cove.media.youtubeapi.common.models.items.ChannelItem
import com.campsite1191.cove.media.youtubeapi.common.models.items.ItemWrapper
import com.campsite1191.cove.media.youtubeapi.common.models.items.MusicItem
import com.campsite1191.cove.media.youtubeapi.common.models.items.PlaylistItem
import com.campsite1191.cove.media.youtubeapi.common.models.items.RadioItem
import com.campsite1191.cove.media.youtubeapi.common.models.items.VideoItem
import com.campsite1191.cove.media.youtubeapi.next.v1.models.NextVideo

class YouTubeMediaItem : MediaItem {
    private var mId: Int = 0
    private var mTitle: String? = null
    private var mSecondTitle: CharSequence? = null
    private var mVideoId: String? = null
    private var mChannelId: String? = null
    private var mChannelHandle: String? = null
    private var mPlaylistId: String? = null
    private var mCardImageUrl: String? = null
    private var mBackgroundImageUrl: String? = null
    private var mContentType: String? = null
    private var mIsLive: Boolean = false
    private var mIsShorts: Boolean = false
    private var mHasPortraitThumbnail: Boolean = false
    private var mIsUpcoming: Boolean = false
    private var mLengthText: String? = null
    private var mBadgeText: String? = null
    private var mProductionDate: String? = null
    private var mWidth: Int = 0
    private var mHeight: Int = 0
    private var mAudioChannelConfig: String? = null
    private var mPurchasePrice: String? = null
    private var mRentalPrice: String? = null
    private var mRatingStyle: Int = 0
    private var mRatingScore: Double = 0.0
    private var mMediaItemType: Int = 0
    private var mPercentWatched: Int = -1
    private var mStartTimeSeconds: Int = 0
    private var mAuthor: String? = null
    private var mVideoPreviewUrl: String? = null
    private var mPlaylistIndex: Int = 0
    private var mReloadPageKey: String? = null
    private var mHasNewContent: Boolean = false
    private var mFeedbackToken: String? = null
    private var mParams: String? = null
    private var mClickTrackingParams: String? = null
    private var mIsMovie: Boolean = false
    private var mIsShow: Boolean = false
    private var mContentFlags: Int = 0
    private var mMembersLabel: String? = null
    private var mPublishedDate: Long = 0
    private var mUpdatedDate: Long = 0
    private var mDescription: String? = null
    private var mViewCount: Int = 0

    override val id: Int get() {
        if (mId == 0) {
            mId = hashCode()
        }

        return mId
    }

    override val title: String? get() = mTitle

    fun setTitle(title: String?) {
        mTitle = title
    }

    override val secondTitle: CharSequence? get() = mSecondTitle

    fun setSecondTitle(secondTitle: CharSequence?) {
        mSecondTitle = secondTitle
    }

    override val type: Int get() = mMediaItemType

    override val cardImageUrl: String? get() = mCardImageUrl

    fun setCardImageUrl(cardImageUrl: String?) {
        mCardImageUrl = cardImageUrl
    }

    override val backgroundImageUrl: String? get() = mBackgroundImageUrl

    override val videoId: String? get() = mVideoId

    fun setVideoId(videoId: String?) {
        mVideoId = videoId
    }

    override val contentType: String? get() = mContentType

    override val isLive: Boolean get() = mIsLive

    fun setLive(isLive: Boolean) {
        mIsLive = isLive
    }

    override val isUpcoming: Boolean get() = mIsUpcoming

    fun setUpcoming(isUpcoming: Boolean) {
        mIsUpcoming = isUpcoming
    }

    override val isShorts: Boolean get() = mIsShorts

    override val contentFlags: Int get() = mContentFlags

    /**
     * What the Hide content filters of its row found it to be (see YouTubeHelper.filterIfNeeded)
     */
    fun setContentFlags(flags: Int) {
        mContentFlags = flags
    }

    override fun hasPortraitThumbnail(): Boolean = mHasPortraitThumbnail

    override val isDateMissing: Boolean get() = false

    override val isMovie: Boolean get() = mIsMovie

    override val isShow: Boolean get() = mIsShow

    override val membersLabel: String? get() = mMembersLabel

    override val width: Int get() = mWidth

    override val height: Int get() = mHeight

    override val audioChannelConfig: String get() = mAudioChannelConfig ?: ""

    override val purchasePrice: String get() = mPurchasePrice ?: ""

    override val rentalPrice: String get() = mRentalPrice ?: ""

    override val ratingStyle: Int get() = mRatingStyle

    override val ratingScore: Double get() = mRatingScore

    override val productionDate: String? get() = mProductionDate

    override val durationMs: Long get() = ServiceHelper.timeTextToMillis(mLengthText)

    override val channelId: String? get() = mChannelId

    fun setChannelId(channelId: String?) {
        mChannelId = channelId
    }

    override val channelHandle: String? get() = mChannelHandle

    override val playlistId: String? get() = mPlaylistId

    fun setPlaylistId(playlistId: String?) {
        mPlaylistId = playlistId
    }

    override val params: String? get() = mParams

    fun setParams(params: String?) {
        if (params != null) {
            mParams = params
        }
    }

    override val percentWatched: Int get() = mPercentWatched

    fun setPercentWatched(percentWatched: Int) {
        mPercentWatched = percentWatched
    }

    override val startTimeSeconds: Int get() = mStartTimeSeconds

    override val author: String? get() = mAuthor

    fun setAuthor(author: String?) {
        mAuthor = author
    }

    override val badgeText: String? get() = mBadgeText

    fun setBadgeText(badgeText: String?) {
        mBadgeText = badgeText
    }

    override fun hasNewContent(): Boolean = mHasNewContent

    override val videoPreviewUrl: String? get() = mVideoPreviewUrl

    fun setVideoPreviewUrl(videoPreviewUrl: String?) {
        mVideoPreviewUrl = videoPreviewUrl
    }

    override val playlistIndex: Int get() = mPlaylistIndex

    override val feedbackToken: String? get() = mFeedbackToken

    override val feedbackToken2: String? get() = null

    override val feedbackEndpoint: FeedbackEndpoint? get() = null

    override fun hasUploads(): Boolean = mReloadPageKey != null

    override val clickTrackingParams: String? get() = mClickTrackingParams

    override val searchQuery: String? get() = null

    fun sync(metadata: MediaItemMetadata?) {
        if (metadata == null) {
            return
        }

        mTitle = metadata.title
        mSecondTitle = metadata.secondTitle
        mChannelId = metadata.channelId
        mParams = metadata.params
    }

    override val reloadPageKey: String? get() = mReloadPageKey

    fun setReloadPageKey(reloadPageKey: String?) {
        mReloadPageKey = reloadPageKey
    }

    override fun toString(): String {
        return String.format(
            "%s&mi;%s&mi;%s&mi;%s&mi;%s&mi;%s&mi;%s&mi;%s", mReloadPageKey, mTitle, mSecondTitle, mCardImageUrl, mVideoId,
            mPlaylistId, mChannelId, mMediaItemType
        )
    }

    override fun equals(obj: Any?): Boolean {
        if (obj is YouTubeMediaItem) {
            val videoId = mVideoId
            if (videoId != null) {
                return videoId == obj.mVideoId
            }

            val playlistId = mPlaylistId
            if (playlistId != null) {
                return playlistId == obj.mPlaylistId
            }

            val channelId = mChannelId
            if (channelId != null) {
                return channelId == obj.mChannelId
            }

            val reloadPageKey = mReloadPageKey
            if (reloadPageKey != null) {
                return reloadPageKey == obj.mReloadPageKey
            }
        }

        return false
    }

    override fun hashCode(): Int {
        //return Helpers.hashCode(mVideoId, mPlaylistId, mChannelId, mReloadPageKey);
        val hashCodeAny = YouTubeHelper.hashCodeAny(this)
        return if (hashCodeAny != -1) hashCodeAny else super.hashCode()
    }

    override val publishedDate: Long get() = mPublishedDate

    fun setPublishedDate(publishedDate: Long) {
        mPublishedDate = publishedDate
    }

    fun getUpdatedDate(): Long = mUpdatedDate

    fun setUpdatedDate(updatedDate: Long) {
        mUpdatedDate = updatedDate
    }

    fun getDescription(): String? = mDescription

    fun setDescription(description: String?) {
        mDescription = description
    }

    fun getViewCount(): Int = mViewCount

    fun setViewCount(views: Int) {
        mViewCount = views
    }

    companion object {
        @JvmStatic
        fun from(item: ItemWrapper, position: Int): YouTubeMediaItem? {
            val mediaItem = from(item)

            // In case can't find a position of item inside browse playlist query. So using position inside group instead.
            if (mediaItem != null && mediaItem.mPlaylistIndex == -1 && mediaItem.mPlaylistId != null) {
                mediaItem.mPlaylistIndex = position
            }

            return mediaItem
        }

        @JvmStatic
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

        @JvmStatic
        fun from(item: TileItem): YouTubeMediaItem {
            val video = YouTubeMediaItem()

            when (item.getContentType() ?: "") {
                TileItem.CONTENT_TYPE_PLAYLIST -> video.mMediaItemType = MediaItem.TYPE_PLAYLIST
                TileItem.CONTENT_TYPE_CHANNEL -> video.mMediaItemType = MediaItem.TYPE_CHANNEL
                TileItem.CONTENT_TYPE_VIDEO -> video.mMediaItemType = MediaItem.TYPE_VIDEO
                else -> video.mMediaItemType = MediaItem.TYPE_UNDEFINED
            }

            video.mTitle = item.getTitle()
            video.mSecondTitle = YouTubeHelper.createInfo(
                item.getDescBadgeText(), // Mostly it's a 4K label
                item.getUserName(),
                item.getPublishedTime(),
                item.getViewCountText(),
                item.getUpcomingEventText()
            )
            video.mCardImageUrl = YouTubeHelper.findOptimalResThumbnailUrl(item.getThumbnails())
            video.mBackgroundImageUrl = YouTubeHelper.findHighResThumbnailUrl(item.getThumbnails())
            video.mProductionDate = item.getPublishedTime()
            video.mVideoId = item.getVideoId()
            video.mPlaylistId = item.getPlaylistId()
            video.mParams = item.getPlaylistParams()
            video.mPlaylistIndex = item.getPlaylistIndex()
            video.mChannelId = item.getChannelId()
            // TODO: time conversion doesn't take into account locale's specific delimiters
            video.mLengthText = item.getBadgeText()
            video.mBadgeText = item.getBadgeText()
            video.mPercentWatched = item.getPercentWatched()
            video.mStartTimeSeconds = item.getStartTimeSeconds()
            video.mAuthor = item.getUserName()
            video.mVideoPreviewUrl = item.getRichThumbnailUrl()
            video.mIsLive = item.isLive()
            video.mIsShorts = item.isShorts()
            video.mHasPortraitThumbnail = YouTubeHelper.isPortrait(item.getThumbnails())
            video.mIsUpcoming = item.isUpcoming()
            video.mFeedbackToken = item.getFeedbackToken()
            video.mClickTrackingParams = item.getClickTrackingParams()
            video.mIsMovie = item.isMovie()
            video.mIsShow = item.isShow()
            video.mMembersLabel = item.getMembersLabel()

            addCommonProps(video)

            return video
        }

        @JvmStatic
        fun from(item: VideoItem): YouTubeMediaItem {
            val video = YouTubeMediaItem()

            video.mMediaItemType = MediaItem.TYPE_VIDEO
            video.mTitle = item.getTitle()
            video.mSecondTitle = YouTubeHelper.createInfo(
                item.getDescBadgeText(), // Mostly it's a 4K label
                item.getUserName(),
                item.getPublishedDate(),
                item.getShortViewCountText() ?: item.getViewCountText(),
                item.getUpcomingEventText()
            )
            video.mCardImageUrl = YouTubeHelper.findOptimalResThumbnailUrl(item.getThumbnails())
            video.mBackgroundImageUrl = YouTubeHelper.findHighResThumbnailUrl(item.getThumbnails())
            video.mProductionDate = item.getPublishedDate()
            video.mVideoId = item.getVideoId()
            video.mPlaylistId = item.getPlaylistId()
            video.mPlaylistIndex = item.getPlaylistIndex()
            video.mChannelId = item.getChannelId()
            video.mChannelHandle = ServiceHelper.extractChannelHandle(item.getCanonicalChannelUrl())
            // TODO: time conversion doesn't take into account locale specific delimiters
            video.mLengthText = item.getLengthText() ?: item.getBadgeText()
            video.mBadgeText = item.getBadgeText() ?: item.getLengthText()
            video.mPercentWatched = item.getPercentWatched()
            video.mStartTimeSeconds = item.getStartTimeSeconds()
            video.mAuthor = Helpers.toString(item.getUserName())
            video.mVideoPreviewUrl = item.getRichThumbnailUrl()
            video.mIsLive = item.isLive()
            video.mHasPortraitThumbnail = YouTubeHelper.isPortrait(item.getThumbnails())
            video.mIsUpcoming = item.isUpcoming()
            video.mFeedbackToken = item.getFeedbackToken()
            video.mClickTrackingParams = item.getClickTrackingParams()
            video.mMembersLabel = item.getMembersLabel()

            addCommonProps(video)

            return video
        }

        @JvmStatic
        fun from(item: MusicItem): YouTubeMediaItem {
            val video = YouTubeMediaItem()

            video.mMediaItemType = MediaItem.TYPE_MUSIC
            video.mTitle = item.getTitle()
            video.mSecondTitle = YouTubeHelper.createInfo(
                item.getUserName(),
                item.getViewsAndPublished()
            )
            video.mCardImageUrl = YouTubeHelper.findOptimalResThumbnailUrl(item.getThumbnails())
            video.mBackgroundImageUrl = YouTubeHelper.findHighResThumbnailUrl(item.getThumbnails())
            video.mProductionDate = item.getViewsAndPublished()
            video.mVideoId = item.getVideoId()
            video.mPlaylistId = item.getPlaylistId()
            video.mPlaylistIndex = item.getPlaylistIndex()
            video.mChannelId = item.getChannelId()
            // TODO: time conversion doesn't take into account locale specific delimiters
            video.mLengthText = item.getLengthText()
            video.mBadgeText = item.getLengthText()
            video.mPercentWatched = item.getPercentWatched()
            video.mAuthor = item.getUserName()
            video.mVideoPreviewUrl = item.getRichThumbnailUrl()

            addCommonProps(video)

            return video
        }

        @JvmStatic
        fun from(item: ChannelItem): YouTubeMediaItem {
            val video = YouTubeMediaItem()

            video.mMediaItemType = MediaItem.TYPE_CHANNEL
            video.mTitle = item.getTitle()
            video.mSecondTitle = YouTubeHelper.createInfo(item.getSubscriberCountText())
            video.mCardImageUrl = YouTubeHelper.findOptimalResThumbnailUrl(item.getThumbnails())
            video.mBackgroundImageUrl = YouTubeHelper.findHighResThumbnailUrl(item.getThumbnails())
            video.mChannelId = item.getChannelId()

            addCommonProps(video)

            return video
        }

        @JvmStatic
        fun from(item: RadioItem): YouTubeMediaItem {
            val video = YouTubeMediaItem()

            video.mMediaItemType = MediaItem.TYPE_PLAYLIST
            video.mTitle = item.getTitle()
            video.mSecondTitle = YouTubeHelper.createInfo(item.getVideoCountText())
            video.mCardImageUrl = YouTubeHelper.findOptimalResThumbnailUrl(item.getThumbnails())
            video.mBackgroundImageUrl = YouTubeHelper.findHighResThumbnailUrl(item.getThumbnails())
            video.mPlaylistId = item.getPlaylistId()
            video.mVideoId = item.getVideoId()

            addCommonProps(video)

            return video
        }

        @JvmStatic
        fun from(item: PlaylistItem): YouTubeMediaItem {
            val video = YouTubeMediaItem()

            video.mMediaItemType = MediaItem.TYPE_PLAYLIST
            video.mTitle = item.getTitle()
            video.mSecondTitle = YouTubeHelper.createInfo(item.getVideoCountText())
            video.mCardImageUrl = YouTubeHelper.findOptimalResThumbnailUrl(item.getThumbnails())
            video.mBackgroundImageUrl = YouTubeHelper.findHighResThumbnailUrl(item.getThumbnails())
            video.mPlaylistId = item.getPlaylistId()
            video.mVideoId = item.getVideoId()

            addCommonProps(video)

            return video
        }

        private fun addCommonProps(video: YouTubeMediaItem) {
            //video.mId = createId(video);
            video.mContentType = "video/mp4"
            video.mWidth = 1280
            video.mHeight = 720
            video.mAudioChannelConfig = "2.0"
            video.mPurchasePrice = "\$5.99"
            video.mRentalPrice = "\$4.99"
            video.mRatingStyle = 5
            video.mRatingScore = 4.0
        }

        @JvmStatic
        fun from(item: NextVideo?): MediaItem? {
            if (item == null) {
                return null
            }

            val video = YouTubeMediaItem()

            video.mMediaItemType = MediaItem.TYPE_VIDEO
            video.mTitle = item.getTitle()
            video.mCardImageUrl = YouTubeHelper.findOptimalResThumbnailUrl(item.getThumbnails())
            video.mBackgroundImageUrl = YouTubeHelper.findHighResThumbnailUrl(item.getThumbnails())
            video.mVideoId = item.getVideoId()
            video.mPlaylistId = item.getPlaylistId()
            video.mPlaylistIndex = item.getPlaylistItemIndex()
            addCommonProps(video)

            return video
        }

        /**
         * Special item derived from tab (e.g. user Library sections)
         */
        @JvmStatic
        fun from(tab: GridTab, type: Int): YouTubeMediaItem {
            val item = YouTubeMediaItem()

            item.mMediaItemType = type
            item.mTitle = tab.getTitle()
            item.mCardImageUrl = YouTubeHelper.findOptimalResThumbnailUrl(tab.getThumbnails())
            item.mBackgroundImageUrl = YouTubeHelper.findHighResThumbnailUrl(tab.getThumbnails())
            item.mReloadPageKey = tab.getReloadPageKey()
            item.mHasNewContent = tab.hasNewContent()
            addCommonProps(item)

            return item
        }

        @JvmStatic
        fun fromString(spec: String?): MediaItem? {
            if (spec == null) {
                return null
            }

            var split: Array<String> = spec.split("&mi;").toTypedArray()

            // 'mMediaItemType' backward compatibility
            if (split.size == 7) {
                split = Helpers.appendArray(split, arrayOf("-1"))
            }

            if (split.size != 8) {
                return null
            }

            val mediaItem = YouTubeMediaItem()

            mediaItem.mReloadPageKey = Helpers.parseStr(split[0])
            mediaItem.mTitle = Helpers.parseStr(split[1])
            mediaItem.mSecondTitle = Helpers.parseStr(split[2])
            mediaItem.mCardImageUrl = Helpers.parseStr(split[3])
            mediaItem.mVideoId = Helpers.parseStr(split[4])
            mediaItem.mPlaylistId = Helpers.parseStr(split[5])
            mediaItem.mChannelId = Helpers.parseStr(split[6])
            mediaItem.mMediaItemType = Helpers.parseInt(split[7])

            return mediaItem
        }

        @JvmStatic
        fun serializeMediaItem(mediaItem: MediaItem?): String? {
            if (mediaItem == null) {
                return null
            }

            return mediaItem.toString()
        }

        @JvmStatic
        fun deserializeMediaItem(itemSpec: String?): MediaItem? {
            if (itemSpec == null) {
                return null
            }

            return fromString(itemSpec)
        }
    }
}
