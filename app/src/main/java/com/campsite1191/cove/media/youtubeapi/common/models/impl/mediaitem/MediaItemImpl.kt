package com.campsite1191.cove.media.youtubeapi.common.models.impl.mediaitem

import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.FeedbackEndpoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.youtubeapi.browse.gen.*
import com.campsite1191.cove.media.youtubeapi.browse.gen.GuideItem
import com.campsite1191.cove.media.youtubeapi.browse.gen.ReelResult
import com.campsite1191.cove.media.youtubeapi.browse.gen.ReelWatchEndpoint
import com.campsite1191.cove.media.youtubeapi.browse.gen.TabRenderer
import com.campsite1191.cove.media.youtubeapi.browse.gen.browseId
import com.campsite1191.cove.media.youtubeapi.browse.gen.feedbackTokenProp
import com.campsite1191.cove.media.youtubeapi.browse.gen.feedbackTokens
import com.campsite1191.cove.media.youtubeapi.browse.gen.paramsProp
import com.campsite1191.cove.media.youtubeapi.browse.gen.reloadToken
import com.campsite1191.cove.media.youtubeapi.browse.gen.subscribedChannelId
import com.campsite1191.cove.media.youtubeapi.browse.gen.subtitle
import com.campsite1191.cove.media.youtubeapi.browse.gen.thumbnailsProp
import com.campsite1191.cove.media.youtubeapi.browse.gen.titleProp
import com.campsite1191.cove.media.youtubeapi.browse.gen.videoIdProp
import com.campsite1191.cove.media.youtubeapi.browse.gen.hasNewContent
import com.campsite1191.cove.media.youtubeapi.browse.gen.isLive
import com.campsite1191.cove.media.youtubeapi.common.models.gen.*
import com.campsite1191.cove.media.youtubeapi.common.models.gen.ItemWrapper
import com.campsite1191.cove.media.youtubeapi.common.models.gen.NavigationEndpointItem
import com.campsite1191.cove.media.youtubeapi.common.models.gen.badgeText
import com.campsite1191.cove.media.youtubeapi.common.models.gen.browseId
import com.campsite1191.cove.media.youtubeapi.common.models.gen.channelHandle
import com.campsite1191.cove.media.youtubeapi.common.models.gen.channelIdProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.channelParams
import com.campsite1191.cove.media.youtubeapi.common.models.gen.channelTab
import com.campsite1191.cove.media.youtubeapi.common.models.gen.descriptionText
import com.campsite1191.cove.media.youtubeapi.common.models.gen.feedbackEndpointValue
import com.campsite1191.cove.media.youtubeapi.common.models.gen.feedbackTokenProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.feedbackToken2
import com.campsite1191.cove.media.youtubeapi.common.models.gen.feedbackTokens
import com.campsite1191.cove.media.youtubeapi.common.models.gen.highResThumbnailUrl
import com.campsite1191.cove.media.youtubeapi.common.models.gen.lengthTextProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.membersLabelValue
import com.campsite1191.cove.media.youtubeapi.common.models.gen.movingThumbnails
import com.campsite1191.cove.media.youtubeapi.common.models.gen.notificationToken
import com.campsite1191.cove.media.youtubeapi.common.models.gen.optimalResThumbnailUrl
import com.campsite1191.cove.media.youtubeapi.common.models.gen.paramsProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.percentWatched
import com.campsite1191.cove.media.youtubeapi.common.models.gen.playlistIdProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.playlistIndex
import com.campsite1191.cove.media.youtubeapi.common.models.gen.publishedTime
import com.campsite1191.cove.media.youtubeapi.common.models.gen.query
import com.campsite1191.cove.media.youtubeapi.common.models.gen.startTimeSecondsProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.subTitle
import com.campsite1191.cove.media.youtubeapi.common.models.gen.subtitle
import com.campsite1191.cove.media.youtubeapi.common.models.gen.thumbnailsProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.titleProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.typeValue
import com.campsite1191.cove.media.youtubeapi.common.models.gen.upcomingEventTextProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.userName
import com.campsite1191.cove.media.youtubeapi.common.models.gen.videoIdProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.viewCountTextProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.isDateMissing
import com.campsite1191.cove.media.youtubeapi.common.models.gen.isLive
import com.campsite1191.cove.media.youtubeapi.common.models.gen.isMovie
import com.campsite1191.cove.media.youtubeapi.common.models.gen.isPortrait
import com.campsite1191.cove.media.youtubeapi.common.models.gen.isShorts
import com.campsite1191.cove.media.youtubeapi.common.models.gen.isShow
import com.campsite1191.cove.media.youtubeapi.common.models.gen.isUpcoming
import com.campsite1191.cove.media.youtubeapi.next.gen.*
import com.campsite1191.cove.media.youtubeapi.next.gen.NextVideoItem
import com.campsite1191.cove.media.youtubeapi.next.gen.authorProp
import com.campsite1191.cove.media.youtubeapi.next.gen.browseId
import com.campsite1191.cove.media.youtubeapi.next.gen.channelHandle
import com.campsite1191.cove.media.youtubeapi.next.gen.channelIdProp
import com.campsite1191.cove.media.youtubeapi.next.gen.descriptionText
import com.campsite1191.cove.media.youtubeapi.next.gen.membersLabelValue
import com.campsite1191.cove.media.youtubeapi.next.gen.paramsProp
import com.campsite1191.cove.media.youtubeapi.next.gen.percentWatched
import com.campsite1191.cove.media.youtubeapi.next.gen.playlistIdProp
import com.campsite1191.cove.media.youtubeapi.next.gen.playlistIndex
import com.campsite1191.cove.media.youtubeapi.next.gen.publishedTimeProp
import com.campsite1191.cove.media.youtubeapi.next.gen.thumbnailsProp
import com.campsite1191.cove.media.youtubeapi.next.gen.titleProp
import com.campsite1191.cove.media.youtubeapi.next.gen.videoIdProp
import com.campsite1191.cove.media.youtubeapi.next.gen.viewCountTextProp
import com.campsite1191.cove.media.youtubeapi.next.gen.isLive
import com.campsite1191.cove.media.youtubeapi.next.gen.isUpcoming
import com.campsite1191.cove.media.youtubeapi.notifications.gen.*
import com.campsite1191.cove.media.youtubeapi.notifications.gen.NotificationItem
import com.campsite1191.cove.media.youtubeapi.notifications.gen.notificationToken
import com.campsite1191.cove.media.youtubeapi.notifications.gen.publishedTime
import com.campsite1191.cove.media.youtubeapi.notifications.gen.thumbnailsProp
import com.campsite1191.cove.media.youtubeapi.notifications.gen.titleProp
import com.campsite1191.cove.media.youtubeapi.notifications.gen.userName
import com.campsite1191.cove.media.youtubeapi.notifications.gen.videoIdProp
import com.campsite1191.cove.media.youtubeapi.panel.PanelService
import com.campsite1191.cove.util.helpers.Helpers

/**
 * @param itemWrapper as it came (e.g. to be kept between the runs, see BaseMediaGroup.getKeptItemWrappers)
 */
internal open class WrapperMediaItem(internal val itemWrapper: ItemWrapper) : BaseMediaItem() {
    override val typeItem by lazy { itemWrapper.typeValue }
    override val videoIdItem by lazy { itemWrapper.videoIdProp }
    override val titleItem by lazy { itemWrapper.titleProp }
    override val secondTitleItem by lazy {
        val videoInfo = arrayOf(userName, viewCountText, publishedTime, upcomingEventText)
        val hasVideoInfo = !listOf(*videoInfo).all { it == null }
        if (hasVideoInfo) {
            YouTubeHelper.createInfo(*videoInfo)
        } else {
            YouTubeHelper.createInfo(subTitle)
        }
    }
    override val subTitle by lazy { itemWrapper.subTitle } // quality tag (e.g. 4K, LIVE) or full second title
    override val userName by lazy { itemWrapper.userName }
    override val publishedTime by lazy { itemWrapper.publishedTime }
    override val viewCountText by lazy { itemWrapper.viewCountTextProp }
    override val upcomingEventText by lazy { itemWrapper.upcomingEventTextProp }
    override val cardThumbImageUrl by lazy { itemWrapper.thumbnailsProp?.optimalResThumbnailUrl }
    override val backgroundThumbImageUrl by lazy { itemWrapper.thumbnailsProp?.highResThumbnailUrl }
    override val previewUrl: String? by lazy { itemWrapper.movingThumbnails?.optimalResThumbnailUrl }
    override val playlistIdItem by lazy { itemWrapper.playlistIdProp }
    override val playlistIndexItem by lazy { itemWrapper.playlistIndex }
    override val badgeTextItem by lazy { itemWrapper.badgeText }
    override val lengthText by lazy { itemWrapper.lengthTextProp }
    override val channelIdItem by lazy { itemWrapper.channelIdProp }
    override val channelHandleItem by lazy { itemWrapper.channelHandle }
    override val playlistParamsItem by lazy { itemWrapper.channelParams }
    override val isLiveItem by lazy { itemWrapper.isLive() }
    override val isUpcomingItem by lazy { itemWrapper.isUpcoming() }
    override val isShortsItem by lazy { itemWrapper.isShorts() }
    override val hasPortraitThumbnailItem by lazy { itemWrapper.thumbnailsProp?.isPortrait() }
    override val isDateMissingItem by lazy { itemWrapper.isDateMissing() }
    override val isMovieItem by lazy { itemWrapper.isMovie() }
    override val isShowItem by lazy { itemWrapper.isShow() }
    override val membersLabelItem by lazy { itemWrapper.membersLabelValue }
    override val channelTabItem by lazy { itemWrapper.channelTab }
    override val feedbackTokenItem by lazy { itemWrapper.feedbackTokenProp }
    override val feedbackTokenItem2 by lazy { itemWrapper.feedbackToken2 }
    override val feedbackEndpointItem by lazy {
        itemWrapper.feedbackEndpointValue?.let {
            // Ignore endpoint on channels. It mainly contains only channel id (useless)
            if (videoId == null) {
                return@let null
            }

            val (tag, params) = it
            object : FeedbackEndpoint {
                override val panelId: String get() = tag
                override val params: String get() = params
            }
        }
    }
    override val percentWatchedItem by lazy { itemWrapper.percentWatched }
    override val startTimeSecondsItem by lazy { itemWrapper.startTimeSecondsProp }
    override val searchQueryItem by lazy { itemWrapper.query }

    // override val playlistParamsItem by lazy { itemWrapper.getParams() }
    val descriptionText by lazy { itemWrapper.descriptionText }
}

/**
 * A video whose tile has no feedback of its own (e.g. of Kids): the one of its Home context menu ("Not interested"), which
 * YouTube gives for any video (see PanelService.getHomeFeedbackEndpoint). Not a playlist: its video id is the first video's.
 */
internal class HomeFeedbackMediaItem(itemWrapper: ItemWrapper) : WrapperMediaItem(itemWrapper) {
    override val feedbackEndpointItem by lazy { videoId?.takeIf { type == MediaItem.TYPE_VIDEO }?.let { PanelService.getHomeFeedbackEndpoint(it) } }
}

internal class NextMediaItem(private val nextVideoItem: NextVideoItem) : BaseMediaItem() {
    override val videoIdItem by lazy { nextVideoItem.videoIdProp }
    override val channelIdItem: String? = null
    override val titleItem by lazy { nextVideoItem.titleProp }
    override val secondTitleItem by lazy { YouTubeHelper.createInfo(nextVideoItem.authorProp) }
    override val cardThumbImageUrl by lazy { nextVideoItem.thumbnailsProp?.optimalResThumbnailUrl }
    override val backgroundThumbImageUrl by lazy { nextVideoItem.thumbnailsProp?.highResThumbnailUrl }
    override val playlistIdItem by lazy { nextVideoItem.playlistIdProp }
    override val playlistIndexItem by lazy { nextVideoItem.playlistIndex }
    override val playlistParamsItem by lazy { nextVideoItem.paramsProp }
}

internal class ShuffleMediaItem(private val navigationEndpointItem: NavigationEndpointItem) : BaseMediaItem() {
    override val videoIdItem by lazy { navigationEndpointItem.videoIdProp }
    override val channelIdItem: String? = null
    override val titleItem by lazy { navigationEndpointItem.titleProp }
    override val playlistIdItem by lazy { navigationEndpointItem.playlistIdProp }
    override val playlistParamsItem by lazy { navigationEndpointItem.paramsProp }
}

internal class GuideMediaItem(private val guideItem: GuideItem) : BaseMediaItem() {
    override val titleItem by lazy { guideItem.titleProp }
    override val channelIdItem by lazy { guideItem.browseId }
    override val cardThumbImageUrl by lazy { guideItem.thumbnailsProp?.optimalResThumbnailUrl }
    override val backgroundThumbImageUrl by lazy { guideItem.thumbnailsProp?.highResThumbnailUrl }
    override val hasNewContentItem by lazy { guideItem.hasNewContent() }
    override val hasUploadsItem = true
}

/**
 * @param withChannelId with the id of the channel the tab filters the Subscriptions by. Not for the Channels section: its cards open
 * the tab (the reload page key), and a channel id would make them channels.
 */
internal class TabMediaItem(private val tabItem: TabRenderer, private val groupType: Int, private val withChannelId: Boolean = false) : BaseMediaItem() {
    override val titleItem by lazy { tabItem.titleProp }
    override val reloadPageKeyItem by lazy { tabItem.reloadToken }

    // override val channelIdItem by lazy { tabItem.getBrowseId() }
    override val channelIdItem by lazy { if (withChannelId) tabItem.subscribedChannelId else null }

    // override val playlistParamsItem by lazy { tabItem.getBrowseParams() }
    override val cardThumbImageUrl by lazy { tabItem.thumbnailsProp?.optimalResThumbnailUrl }
    override val backgroundThumbImageUrl by lazy { tabItem.thumbnailsProp?.highResThumbnailUrl }
    override val hasNewContentItem by lazy { tabItem.hasNewContent() }
    override val hasUploadsItem = true
    override val typeItem = groupType
}

internal class ShortsMediaItem(private val reel: ReelWatchEndpoint?, private val reelDetails: ReelResult) : BaseMediaItem() {
    override val videoIdItem by lazy { reel?.videoIdProp ?: reelDetails.videoIdProp }
    override val cardThumbImageUrl by lazy { thumbnailsProp?.optimalResThumbnailUrl }
    override val backgroundThumbImageUrl by lazy { thumbnailsProp?.highResThumbnailUrl }
    override val titleItem by lazy { reelDetails.titleProp }
    override val secondTitleItem by lazy { reelDetails.subtitle }
    override val channelIdItem by lazy { reelDetails.browseId }
    override val isShortsItem by lazy { true }
    override val feedbackTokenItem by lazy { reelDetails.feedbackTokens?.getOrNull(0) }
    override val feedbackTokenItem2 by lazy { reelDetails.feedbackTokens?.getOrNull(1) }
    private val thumbnailsProp get() = reel?.thumbnailsProp ?: reelDetails.thumbnailsProp
}

internal class NotificationMediaItem(private val item: NotificationItem) : BaseMediaItem() {
    override val videoIdItem by lazy { item.videoIdProp }
    override val cardThumbImageUrl by lazy { item.thumbnailsProp?.optimalResThumbnailUrl }
    override val backgroundThumbImageUrl by lazy { item.thumbnailsProp?.highResThumbnailUrl }
    override val titleItem by lazy { item.titleProp }
    override val secondTitleItem by lazy { YouTubeHelper.createInfo(item.userName, item.publishedTime) }
    val hideNotificationToken: String? by lazy { item.notificationToken }
}
