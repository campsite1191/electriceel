package com.campsite1191.cove.media.youtubeapi.next.impl

import androidx.core.view.isNotEmpty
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
import com.campsite1191.cove.media.youtubeapi.browse.gen.getShelfItems
import com.campsite1191.cove.media.youtubeapi.common.models.gen.*
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getBrowseId
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getChannelHandle
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getChannelId
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getCurrentStateId
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getCurrentStateIndex
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getDescriptionText
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getItems
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getLengthText
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getMembersLabel
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getOptimalResThumbnailUrl
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getParams
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getPercentWatched
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getPublishedTime
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getPublishedTimeText
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getStartTimeMs
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getText
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getThumbnails
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getTitle
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getUserName
import com.campsite1191.cove.media.youtubeapi.common.models.gen.getViewCountText
import com.campsite1191.cove.media.youtubeapi.common.models.gen.isLive
import com.campsite1191.cove.media.youtubeapi.common.models.gen.isSubscribed
import com.campsite1191.cove.media.youtubeapi.common.models.gen.isUpcoming
import com.campsite1191.cove.media.youtubeapi.common.models.impl.NotificationStateImpl
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.SuggestionsGroup
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediaitem.NextMediaItem
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediaitem.ShuffleMediaItem
import com.campsite1191.cove.media.youtubeapi.next.gen.*
import com.campsite1191.cove.media.youtubeapi.next.gen.WatchNextResult
import com.campsite1191.cove.media.youtubeapi.next.gen.getAlbumName
import com.campsite1191.cove.media.youtubeapi.next.gen.getBrowseId
import com.campsite1191.cove.media.youtubeapi.next.gen.getButtonStateItem
import com.campsite1191.cove.media.youtubeapi.next.gen.getChannelHandle
import com.campsite1191.cove.media.youtubeapi.next.gen.getChannelId
import com.campsite1191.cove.media.youtubeapi.next.gen.getChannelOwner
import com.campsite1191.cove.media.youtubeapi.next.gen.getChapters
import com.campsite1191.cove.media.youtubeapi.next.gen.getChipItems
import com.campsite1191.cove.media.youtubeapi.next.gen.getCollaboratorChannelId
import com.campsite1191.cove.media.youtubeapi.next.gen.getCollaboratorPanel
import com.campsite1191.cove.media.youtubeapi.next.gen.getCollaboratorPanels
import com.campsite1191.cove.media.youtubeapi.next.gen.getCommentCount
import com.campsite1191.cove.media.youtubeapi.next.gen.getCommentPanel
import com.campsite1191.cove.media.youtubeapi.next.gen.getDateText
import com.campsite1191.cove.media.youtubeapi.next.gen.getDescriptionPanel
import com.campsite1191.cove.media.youtubeapi.next.gen.getDescriptionText
import com.campsite1191.cove.media.youtubeapi.next.gen.getItemWrappers
import com.campsite1191.cove.media.youtubeapi.next.gen.getItems
import com.campsite1191.cove.media.youtubeapi.next.gen.getLikeCount
import com.campsite1191.cove.media.youtubeapi.next.gen.getLikeCountInt
import com.campsite1191.cove.media.youtubeapi.next.gen.getLikeStatus
import com.campsite1191.cove.media.youtubeapi.next.gen.getLiveChatToken
import com.campsite1191.cove.media.youtubeapi.next.gen.getLongViewCountText
import com.campsite1191.cove.media.youtubeapi.next.gen.getMembersLabel
import com.campsite1191.cove.media.youtubeapi.next.gen.getNextVideoItem
import com.campsite1191.cove.media.youtubeapi.next.gen.getNotificationPreference
import com.campsite1191.cove.media.youtubeapi.next.gen.getParams
import com.campsite1191.cove.media.youtubeapi.next.gen.getPercentWatched
import com.campsite1191.cove.media.youtubeapi.next.gen.getPlaylistInfo
import com.campsite1191.cove.media.youtubeapi.next.gen.getPublishDate
import com.campsite1191.cove.media.youtubeapi.next.gen.getPublishedTime
import com.campsite1191.cove.media.youtubeapi.next.gen.getReplayItemWrapper
import com.campsite1191.cove.media.youtubeapi.next.gen.getShuffleVideoItem
import com.campsite1191.cove.media.youtubeapi.next.gen.getStartTimeMs
import com.campsite1191.cove.media.youtubeapi.next.gen.getSubscriberCount
import com.campsite1191.cove.media.youtubeapi.next.gen.getSubscribersCount
import com.campsite1191.cove.media.youtubeapi.next.gen.getSuggestedSections
import com.campsite1191.cove.media.youtubeapi.next.gen.getThumbnailUrl
import com.campsite1191.cove.media.youtubeapi.next.gen.getThumbnails
import com.campsite1191.cove.media.youtubeapi.next.gen.getTitle
import com.campsite1191.cove.media.youtubeapi.next.gen.getTopCommentsToken
import com.campsite1191.cove.media.youtubeapi.next.gen.getVideoDetails
import com.campsite1191.cove.media.youtubeapi.next.gen.getVideoMetadata
import com.campsite1191.cove.media.youtubeapi.next.gen.getVideoOwner
import com.campsite1191.cove.media.youtubeapi.next.gen.getViewCountText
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
        videoDetails?.getChannelId() ?: videoOwner?.getChannelId() ?: channelOwner?.getChannelId()
    }
    private val percentWatchedItem by lazy {
        videoMetadata?.getPercentWatched() ?: 0
    }
    private val suggestedSections by lazy {
        (suggestionsResult ?: watchNextResult).getSuggestedSections()
    }
    private val videoMetadata by lazy {
        watchNextResult.getVideoMetadata()
    }
    private val commentsPanel by lazy {
        watchNextResult.getCommentPanel()
    }
    private val descriptionPanel by lazy {
        watchNextResult.getDescriptionPanel()
    }
    private val collaboratorPanel by lazy {
        watchNextResult.getCollaboratorPanel()
    }

    /**
     * One per channel of a collaboration, in the order of the byline. The video of one channel has no such panel.
     */
    val collaboratorList: List<CollaboratorImpl> by lazy {
        watchNextResult.getCollaboratorPanels()
            ?.mapNotNull { panel -> panel?.getCollaboratorChannelId()?.let { CollaboratorImpl(panel, it) } }
            ?.takeIf { it.size > 1 }
            ?: emptyList()
    }
    private val liveChatKeyItem by lazy {
        watchNextResult.getLiveChatToken()
    }
    private val commentsKeyItem: String? by lazy {
        commentsPanel?.getTopCommentsToken()
    }
    private val commentCountItem: String? by lazy {
        commentsPanel?.getCommentCount()
    }
    private val videoOwner by lazy {
        videoMetadata?.getVideoOwner()
    }
    val channelHandle: String? by lazy {
        videoOwner?.navigationEndpoint?.getChannelHandle()
    }

    /**
     * The owner's handle or, for a collaboration, whose owner links to no channel, each collaborator's
     */
    val channelHandles: Map<String, String?> by lazy {
        channelHandle?.let { mapOf(it to videoOwner?.navigationEndpoint?.getBrowseId()) }
            ?: watchNextResult.getCollaboratorPanels()?.mapNotNull { panel -> panel?.getChannelHandle()?.let { it to panel.getCollaboratorChannelId() } }?.toMap()
            ?: emptyMap()
    }
    private val channelOwner by lazy {
        buttonStateItem?.getChannelOwner()
    }
    private val notificationPreference by lazy {
        videoOwner?.getNotificationPreference()
    }

    /**
     * The bell of the channel on the account, among All, Personalized and None. Null when unknown, e.g. not subscribed.
     */
    val notificationStateIndex by lazy {
        notificationPreference?.getCurrentStateIndex()
    }
    private val videoDetails by lazy {
        watchNextResult.getVideoDetails()
    }
    private val nextMediaItem by lazy {
        watchNextResult.getNextVideoItem()?.let { NextMediaItem(it) }
    }
    private val shuffleMediaItem by lazy {
        watchNextResult.getShuffleVideoItem()?.let { ShuffleMediaItem(it) }
    }
    var isSubscribedOverrideItem: Boolean? = null
    private val isSubscribedItem by lazy {
        buttonStateItem?.isSubscribeToggled() ?: videoOwner?.isSubscribed() ?: channelOwner?.isSubscribed() ?: false
    }
    private val paramsItem by lazy {
        videoOwner?.getParams() ?: channelOwner?.getParams()
    }
    private val replayItemWrapper by lazy {
        watchNextResult.getReplayItemWrapper()
    }
    private val buttonStateItem by lazy {
        watchNextResult.getButtonStateItem()
    }
    private val videoTitle by lazy {
        videoDetails?.getTitle() ?: videoMetadata?.getTitle()
    }
    private val isUpcomingItem by lazy {
        videoMetadata?.isUpcoming() ?: false
    }
    private val likeStatusItem by lazy {
        when (videoMetadata?.getLikeStatus() ?: buttonStateItem?.getLikeStatus()) {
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
        descriptionPanel?.getDescriptionText()
            ?: videoMetadata?.description?.getText()
            ?: // Scroll to the end till we find description tile
            suggestionList?.lastOrNull()?.shelf?.getItemWrappers()?.firstOrNull()?.getDescriptionText()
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
        if (collaboratorList.isNotEmpty()) videoOwner?.title?.getText()?.takeIf { it.isNotBlank() } else null
    }
    private val videoAuthor by lazy { videoDetails?.getUserName() }
    private val subscriberCountItem by lazy { videoOwner?.getSubscriberCount() ?: collaboratorPanel?.getSubscribersCount() }
    private val videoAuthorImageUrl by lazy {
        (videoOwner?.getThumbnails() ?: channelOwner?.getThumbnails() ?: collaboratorPanel?.getThumbnails())?.getOptimalResThumbnailUrl()
    }
    private val suggestionList by lazy {
        // NOTE: the result also contains unnamed sections (new suggestions type)
        val list = suggestedSections
            ?.filter { it.getItemWrappers() != null }
            ?.mapIndexed { idx, it ->
                SuggestionsGroup(it).apply {
                    // Replace "Up Next" with real playlist name
                    if (idx == 0 && playlistInfo?.title != null) {
                        setTitle(playlistInfo?.title)
                    }
                    // Unnamed sections have space in names " ". Remove spaces to improve further parsing
                    setTitle(title?.trim())
                }
            }
        if (list?.isNotEmpty() == true) {
            list
        } else {
            // In rare cases first chip item contains all shelfs
            suggestedSections?.firstOrNull()?.getChipItems()?.firstOrNull()?.run {
                val chipTitle = title // shelfs inside a chip aren't have a titles
                getShelfItems()?.map { it?.let { SuggestionsGroup(it).apply { setTitle(title ?: chipTitle) } } }
            }
        }
    }

    private val albumName by lazy { videoMetadata?.getAlbumName() }

    private val viewCountText by lazy {
        videoMetadata?.getViewCountText() ?: videoMetadata?.getLongViewCountText()
    }

    private val publishedTime by lazy {
        // absolute date (e.g 1 september 2019)
        videoMetadata?.getPublishedTime() ?: descriptionPanel?.getPublishDate()
    }

    private val publishedDateText by lazy {
        // relative date (e.g. 1 hour ago)
        videoMetadata?.getDateText() ?: videoDetails?.getPublishedTimeText()
    }

    private val videoIdItem by lazy {
        videoMetadata?.videoId ?: videoDetails?.videoId
    }

    private val isLiveStream by lazy {
        videoMetadata?.isLive() ?: (liveChatKeyItem != null)
    }

    private val playlistInfoItem by lazy {
        watchNextResult.getPlaylistInfo()?.let {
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
        watchNextResult.getChapters()?.map {
            object : ChapterItem {
                override val title: String? get() = it?.getTitle()
                override val startTimeMs: Long get() = it?.getStartTimeMs() ?: -1
                override val cardImageUrl: String? get() = it?.getThumbnailUrl()
            }
        }
    }

    private val notificationStateList by lazy {
        val currentId = notificationPreference?.getCurrentStateId()
        val result = notificationPreference?.getItems()?.mapNotNull {
            it?.let { NotificationStateImpl(it, currentId, channelId, params, isSubscribed) }
        }

        result?.forEach { it.allStates = result }

        result
    }

    private val likeCountItem by lazy {
        videoMetadata?.getLikeCountInt()?.let { ServiceHelper.prettyCount(it) } ?: descriptionPanel?.getLikeCount()
    }

    override val dislikeCount: String? get() {
        // Only Return YouTube Dislike has the real count (see Video#sync(DislikeData)): YouTube stopped exposing it
        return null
    }

    private val durationMsItem by lazy { ServiceHelper.timeTextToMillis(videoDetails?.getLengthText()) }

    private val badgeTextItem by lazy { videoDetails?.getLengthText() }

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
        return videoMetadata?.getMembersLabel()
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
