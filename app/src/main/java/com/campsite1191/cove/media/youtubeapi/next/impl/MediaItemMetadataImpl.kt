package com.campsite1191.cove.media.youtubeapi.next.impl

import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.*
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ChapterItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.Collaborator
import com.campsite1191.cove.media.mediaserviceinterfaces.data.DislikeData
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.media.mediaserviceinterfaces.data.NotificationState
import com.campsite1191.cove.media.mediaserviceinterfaces.data.PlaylistInfo
import com.campsite1191.cove.media.youtubeapi.actions.ActionsServiceWrapper
import com.campsite1191.cove.media.youtubeapi.browse.gen.shelfItems
import com.campsite1191.cove.media.youtubeapi.common.models.gen.*
import com.campsite1191.cove.media.youtubeapi.common.models.gen.browseId
import com.campsite1191.cove.media.youtubeapi.common.models.gen.channelHandle
import com.campsite1191.cove.media.youtubeapi.common.models.gen.channelIdProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.currentStateId
import com.campsite1191.cove.media.youtubeapi.common.models.gen.currentStateIndex
import com.campsite1191.cove.media.youtubeapi.common.models.gen.descriptionText
import com.campsite1191.cove.media.youtubeapi.common.models.gen.items
import com.campsite1191.cove.media.youtubeapi.common.models.gen.lengthTextProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.membersLabelValue
import com.campsite1191.cove.media.youtubeapi.common.models.gen.optimalResThumbnailUrl
import com.campsite1191.cove.media.youtubeapi.common.models.gen.paramsProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.percentWatched
import com.campsite1191.cove.media.youtubeapi.common.models.gen.publishedTime
import com.campsite1191.cove.media.youtubeapi.common.models.gen.publishedTimeTextProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.startTimeMsValue
import com.campsite1191.cove.media.youtubeapi.common.models.gen.textValue
import com.campsite1191.cove.media.youtubeapi.common.models.gen.thumbnailsProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.titleProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.userName
import com.campsite1191.cove.media.youtubeapi.common.models.gen.viewCountTextProp
import com.campsite1191.cove.media.youtubeapi.common.models.gen.isLive
import com.campsite1191.cove.media.youtubeapi.common.models.gen.isSubscribed
import com.campsite1191.cove.media.youtubeapi.common.models.gen.isUpcoming
import com.campsite1191.cove.media.youtubeapi.common.models.impl.NotificationStateImpl
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.SuggestionsGroup
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediaitem.NextMediaItem
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediaitem.ShuffleMediaItem
import com.campsite1191.cove.media.youtubeapi.next.gen.*
import com.campsite1191.cove.media.youtubeapi.next.gen.WatchNextResult
import com.campsite1191.cove.media.youtubeapi.next.gen.albumName
import com.campsite1191.cove.media.youtubeapi.next.gen.browseId
import com.campsite1191.cove.media.youtubeapi.next.gen.buttonStateItem
import com.campsite1191.cove.media.youtubeapi.next.gen.channelHandle
import com.campsite1191.cove.media.youtubeapi.next.gen.channelIdProp
import com.campsite1191.cove.media.youtubeapi.next.gen.channelOwner
import com.campsite1191.cove.media.youtubeapi.next.gen.chapters
import com.campsite1191.cove.media.youtubeapi.next.gen.chipItems
import com.campsite1191.cove.media.youtubeapi.next.gen.collaboratorChannelId
import com.campsite1191.cove.media.youtubeapi.next.gen.collaboratorPanel
import com.campsite1191.cove.media.youtubeapi.next.gen.collaboratorPanels
import com.campsite1191.cove.media.youtubeapi.next.gen.commentCount
import com.campsite1191.cove.media.youtubeapi.next.gen.commentPanel
import com.campsite1191.cove.media.youtubeapi.next.gen.dateText
import com.campsite1191.cove.media.youtubeapi.next.gen.descriptionPanel
import com.campsite1191.cove.media.youtubeapi.next.gen.descriptionText
import com.campsite1191.cove.media.youtubeapi.next.gen.itemWrappers
import com.campsite1191.cove.media.youtubeapi.next.gen.items
import com.campsite1191.cove.media.youtubeapi.next.gen.likeCount
import com.campsite1191.cove.media.youtubeapi.next.gen.likeCountInt
import com.campsite1191.cove.media.youtubeapi.next.gen.likeStatus
import com.campsite1191.cove.media.youtubeapi.next.gen.liveChatToken
import com.campsite1191.cove.media.youtubeapi.next.gen.longViewCountText
import com.campsite1191.cove.media.youtubeapi.next.gen.membersLabelValue
import com.campsite1191.cove.media.youtubeapi.next.gen.nextVideoItem
import com.campsite1191.cove.media.youtubeapi.next.gen.notificationPreference
import com.campsite1191.cove.media.youtubeapi.next.gen.paramsProp
import com.campsite1191.cove.media.youtubeapi.next.gen.percentWatched
import com.campsite1191.cove.media.youtubeapi.next.gen.playlistInfo
import com.campsite1191.cove.media.youtubeapi.next.gen.publishDate
import com.campsite1191.cove.media.youtubeapi.next.gen.publishedTimeProp
import com.campsite1191.cove.media.youtubeapi.next.gen.replayItemWrapper
import com.campsite1191.cove.media.youtubeapi.next.gen.shuffleVideoItem
import com.campsite1191.cove.media.youtubeapi.next.gen.startTimeMsValue
import com.campsite1191.cove.media.youtubeapi.next.gen.subscriberCount
import com.campsite1191.cove.media.youtubeapi.next.gen.subscribersCount
import com.campsite1191.cove.media.youtubeapi.next.gen.suggestedSections
import com.campsite1191.cove.media.youtubeapi.next.gen.thumbnailUrl
import com.campsite1191.cove.media.youtubeapi.next.gen.thumbnailsProp
import com.campsite1191.cove.media.youtubeapi.next.gen.titleProp
import com.campsite1191.cove.media.youtubeapi.next.gen.topCommentsToken
import com.campsite1191.cove.media.youtubeapi.next.gen.videoDetailsProp
import com.campsite1191.cove.media.youtubeapi.next.gen.videoMetadata
import com.campsite1191.cove.media.youtubeapi.next.gen.videoOwner
import com.campsite1191.cove.media.youtubeapi.next.gen.viewCountTextProp
import com.campsite1191.cove.media.youtubeapi.next.gen.hasVerifiedBadge
import com.campsite1191.cove.media.youtubeapi.next.gen.isDislikeToggled
import com.campsite1191.cove.media.youtubeapi.next.gen.isLikeToggled
import com.campsite1191.cove.media.youtubeapi.next.gen.isLive
import com.campsite1191.cove.media.youtubeapi.next.gen.isSubscribeToggled
import com.campsite1191.cove.media.youtubeapi.next.gen.isSubscribed
import com.campsite1191.cove.media.youtubeapi.next.gen.isUpcoming

internal data class MediaItemMetadataImpl(
    private val watchNextResult: WatchNextResult,
    private val suggestionsResult: WatchNextResult? = null
) : MediaItemMetadata {
    private val channelIdItem by lazy {
        videoDetails?.channelIdProp ?: videoOwner?.channelIdProp ?: channelOwner?.channelIdProp
    }
    private val percentWatchedItem by lazy {
        videoMetadata?.percentWatched ?: 0
    }
    private val suggestedSections by lazy {
        (suggestionsResult ?: watchNextResult).suggestedSections
    }
    private val videoMetadata by lazy {
        watchNextResult.videoMetadata
    }
    private val commentsPanel by lazy {
        watchNextResult.commentPanel
    }
    private val descriptionPanel by lazy {
        watchNextResult.descriptionPanel
    }
    private val collaboratorPanel by lazy {
        watchNextResult.collaboratorPanel
    }

    /**
     * One per channel of a collaboration, in the order of the byline. The video of one channel has no such panel.
     */
    val collaboratorList: List<CollaboratorImpl> by lazy {
        watchNextResult.collaboratorPanels
            ?.mapNotNull { panel -> panel?.collaboratorChannelId?.let { CollaboratorImpl(panel, it) } }
            ?.takeIf { it.size > 1 }
            ?: emptyList()
    }
    private val liveChatKeyItem by lazy {
        watchNextResult.liveChatToken
    }
    private val commentsKeyItem: String? by lazy {
        commentsPanel?.topCommentsToken
    }
    private val commentCountItem: String? by lazy {
        commentsPanel?.commentCount
    }
    private val videoOwner by lazy {
        videoMetadata?.videoOwner
    }
    val channelHandle: String? by lazy {
        videoOwner?.navigationEndpoint?.channelHandle
    }

    /**
     * The owner's handle or, for a collaboration, whose owner links to no channel, each collaborator's
     */
    val channelHandles: Map<String, String?> by lazy {
        channelHandle?.let { mapOf(it to videoOwner?.navigationEndpoint?.browseId) }
            ?: watchNextResult.collaboratorPanels?.mapNotNull { panel -> panel?.channelHandle?.let { it to panel.collaboratorChannelId } }?.toMap()
            ?: emptyMap()
    }
    private val channelOwner by lazy {
        buttonStateItem?.channelOwner
    }
    private val notificationPreference by lazy {
        videoOwner?.notificationPreference
    }

    /**
     * The bell of the channel on the account, among All, Personalized and None. Null when unknown, e.g. not subscribed.
     */
    val notificationStateIndex by lazy {
        notificationPreference?.currentStateIndex
    }
    private val videoDetails by lazy {
        watchNextResult.videoDetailsProp
    }
    private val nextMediaItem by lazy {
        watchNextResult.nextVideoItem?.let { NextMediaItem(it) }
    }
    private val shuffleMediaItem by lazy {
        watchNextResult.shuffleVideoItem?.let { ShuffleMediaItem(it) }
    }
    var isSubscribedOverrideItem: Boolean? = null
    private val isSubscribedItem by lazy {
        buttonStateItem?.isSubscribeToggled() ?: videoOwner?.isSubscribed() ?: channelOwner?.isSubscribed() ?: false
    }
    private val paramsItem by lazy {
        videoOwner?.paramsProp ?: channelOwner?.paramsProp
    }
    private val replayItemWrapper by lazy {
        watchNextResult.replayItemWrapper
    }
    private val buttonStateItem by lazy {
        watchNextResult.buttonStateItem
    }
    private val videoTitle by lazy {
        videoDetails?.titleProp ?: videoMetadata?.titleProp
    }
    private val isUpcomingItem by lazy {
        videoMetadata?.isUpcoming() ?: false
    }
    private val likeStatusItem by lazy {
        when (videoMetadata?.likeStatus ?: buttonStateItem?.likeStatus) {
            LIKE_STATUS_LIKE -> MediaItemMetadata.LIKE_STATUS_LIKE

            LIKE_STATUS_DISLIKE -> MediaItemMetadata.LIKE_STATUS_DISLIKE

            LIKE_STATUS_INDIFFERENT -> MediaItemMetadata.LIKE_STATUS_INDIFFERENT

            else -> {
                when {
                    buttonStateItem?.isLikeToggled() == true -> MediaItemMetadata.LIKE_STATUS_LIKE
                    buttonStateItem?.isDislikeToggled() == true -> MediaItemMetadata.LIKE_STATUS_DISLIKE
                    else -> MediaItemMetadata.LIKE_STATUS_INDIFFERENT
                }
            }
        }
    }
    private val videoDescription by lazy {
        descriptionPanel?.descriptionText
            ?: videoMetadata?.description?.textValue
            ?: // Scroll to the end till we find description tile
            suggestionList?.lastOrNull()?.shelf?.itemWrappers?.firstOrNull()?.descriptionText
    }
    private val videoSecondTitle by lazy {
        YouTubeHelper.createInfo(
            collaborationByline ?: videoAuthor,
            albumName,
            viewCountText,
            publishedTime
        )
    }

    /**
     * A collaboration's channels, as the byline shows them (e.g. "X and Y"). The author is the uploader alone.
     */
    private val collaborationByline by lazy {
        if (collaboratorList.isNotEmpty()) videoOwner?.title?.textValue?.takeIf { it.isNotBlank() } else null
    }
    private val videoAuthor by lazy { videoDetails?.userName }
    private val subscriberCountItem by lazy { videoOwner?.subscriberCount ?: collaboratorPanel?.subscribersCount }
    private val videoAuthorImageUrl by lazy {
        (videoOwner?.thumbnailsProp ?: channelOwner?.thumbnailsProp ?: collaboratorPanel?.thumbnailsProp)?.optimalResThumbnailUrl
    }
    private val suggestionList by lazy {
        // NOTE: the result also contains unnamed sections (new suggestions type)
        val list = suggestedSections
            ?.filter { it.itemWrappers != null }
            ?.mapIndexed { idx, it ->
                SuggestionsGroup(it).apply {
                    // Replace "Up Next" with real playlist name
                    if (idx == 0 && playlistInfo?.title != null) {
                        updateTitle(playlistInfo?.title)
                    }
                    // Unnamed sections have space in names " ". Remove spaces to improve further parsing
                    updateTitle(title?.trim())
                }
            }
        if (list?.isNotEmpty() == true) {
            list
        } else {
            // In rare cases first chip item contains all shelfs
            suggestedSections?.firstOrNull()?.chipItems?.firstOrNull()?.run {
                val chipTitle = title // shelfs inside a chip aren't have a titles
                shelfItems?.map { it?.let { SuggestionsGroup(it).apply { updateTitle(title ?: chipTitle) } } }
            }
        }
    }

    private val albumName by lazy { videoMetadata?.albumName }

    private val viewCountText by lazy {
        videoMetadata?.viewCountTextProp ?: videoMetadata?.longViewCountText
    }

    private val publishedTime by lazy {
        // absolute date (e.g 1 september 2019)
        videoMetadata?.publishedTimeProp ?: descriptionPanel?.publishDate
    }

    private val publishedDateText by lazy {
        // relative date (e.g. 1 hour ago)
        videoMetadata?.dateText ?: videoDetails?.publishedTimeText
    }

    private val videoIdItem by lazy {
        videoMetadata?.videoId ?: videoDetails?.videoId
    }

    private val isLiveStream by lazy {
        videoMetadata?.isLive() ?: (liveChatKeyItem != null)
    }

    private val playlistInfoItem by lazy {
        watchNextResult.playlistInfo?.let {
            object : PlaylistInfo {
                override val title: String? get() = it.title
                override val playlistId: String? get() = it.playlistId
                override val isSelected: Boolean get() = false
                override val size: Int get() = it.totalVideos ?: -1
                override val currentIndex: Int get() = it.currentIndex ?: -1
            }
        }
    }

    private val chapterList by lazy {
        watchNextResult.chapters?.map {
            object : ChapterItem {
                override val title: String? get() = it?.titleProp
                override val startTimeMs: Long get() = it?.startTimeMsValue ?: -1
                override val cardImageUrl: String? get() = it?.thumbnailUrl
            }
        }
    }

    private val notificationStateList by lazy {
        val currentId = notificationPreference?.currentStateId
        val result = notificationPreference?.items?.mapNotNull {
            it?.let { NotificationStateImpl(it, currentId, channelId, params, isSubscribed) }
        }

        result?.forEach { it.allStates = result }

        result
    }

    private val likeCountItem by lazy {
        videoMetadata?.likeCountInt?.let { ServiceHelper.prettyCount(it) } ?: descriptionPanel?.likeCount
    }

    override val dislikeCount: String? get() {
        // Only Return YouTube Dislike has the real count (see Video#sync(DislikeData)): YouTube stopped exposing it
        return null
    }

    private val durationMsItem by lazy { ServiceHelper.timeTextToMillis(videoDetails?.lengthTextProp) }

    private val badgeTextItem by lazy { videoDetails?.lengthTextProp }

    override val title: String? get() {
        return videoTitle
    }

    override val secondTitle: CharSequence? get() {
        return videoSecondTitle
    }

    override val description: String? get() {
        return videoDescription
    }

    override val author: String? get() {
        return videoAuthor
    }

    override val isAuthorVerified: Boolean get() {
        return videoOwner?.badges.hasVerifiedBadge()
    }

    override val authorImageUrl: String? get() {
        return videoAuthorImageUrl
    }

    override val viewCount: String? get() {
        return viewCountText
    }

    override val publishedDate: String? get() {
        return publishedTime
    }

    override val videoId: String? get() {
        return videoIdItem
    }

    override val nextVideo: MediaItem? get() {
        return nextMediaItem
    }

    override val shuffleVideo: MediaItem? get() {
        return shuffleMediaItem
    }

    override val isSubscribed: Boolean get() {
        return isSubscribedOverrideItem ?: isSubscribedItem
    }

    override val params: String? get() {
        return paramsItem
    }

    override val isLive: Boolean get() {
        return isLiveStream
    }

    override val liveChatKey: String? get() {
        return liveChatKeyItem
    }

    override val commentsKey: String? get() {
        return commentsKeyItem
    }

    override val commentCount: String? get() {
        return commentCountItem
    }

    override val membersLabel: String? get() {
        return videoMetadata?.membersLabelValue
    }

    override val isUpcoming: Boolean get() {
        return isUpcomingItem
    }

    override val channelId: String? get() {
        return channelIdItem
    }

    override val percentWatched: Int get() {
        return percentWatchedItem
    }

    override val likeStatus: Int get() {
        // YouTube tells about the rating given in the app only a while after it's saved
        return ActionsServiceWrapper.getRecentLikeStatus(videoIdItem) ?: likeStatusItem
    }

    override val likeCount: String? get() {
        return likeCountItem
    }

    override val subscriberCount: String? get() {
        return subscriberCountItem
    }

    override val collaborators: List<Collaborator> get() {
        return collaboratorList
    }

    override val suggestions: List<MediaGroup?>? get() {
        return suggestionList
    }

    override val playlistInfo: PlaylistInfo? get() {
        return playlistInfoItem
    }

    override val chapters: List<ChapterItem>? get() {
        return chapterList
    }

    override val notificationStates: List<NotificationState?>? get() {
        return notificationStateList
    }

    override val durationMs: Long get() {
        return durationMsItem
    }

    override val badgeText: String? get() {
        return badgeTextItem
    }
}
