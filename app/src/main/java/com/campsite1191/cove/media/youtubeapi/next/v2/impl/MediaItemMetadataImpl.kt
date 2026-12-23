package com.campsite1191.cove.media.youtubeapi.next.v2.impl

import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.data.*
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ChapterItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.NotificationState
import com.campsite1191.cove.media.mediaserviceinterfaces.data.PlaylistInfo
import com.campsite1191.cove.media.youtubeapi.actions.ActionsServiceWrapper
import com.campsite1191.cove.media.youtubeapi.browse.v2.gen.getShelfItems
import com.campsite1191.cove.media.youtubeapi.common.models.gen.*
import com.campsite1191.cove.media.youtubeapi.common.models.impl.NotificationStateImpl
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediagroup.SuggestionsGroup
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediaitem.NextMediaItem
import com.campsite1191.cove.media.youtubeapi.common.models.impl.mediaitem.ShuffleMediaItem
import com.campsite1191.cove.media.youtubeapi.next.v2.gen.*
import com.campsite1191.cove.media.youtubeapi.next.v2.gen.WatchNextResult

internal data class MediaItemMetadataImpl(private val watchNextResult: WatchNextResult,
                                 private val suggestionsResult: WatchNextResult? = null) : MediaItemMetadata {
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
        descriptionPanel?.getDescriptionText() ?:
        videoMetadata?.description?.getText() ?:
        // Scroll to the end till we find description tile
        suggestionList?.lastOrNull()?.shelf?.getItemWrappers()?.firstOrNull()?.getDescriptionText()
    }
    private val videoSecondTitle by lazy {
        YouTubeHelper.createInfo(
            collaborationByline ?: videoAuthor, albumName, viewCountText, publishedTime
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
            ?.mapIndexed { idx, it -> SuggestionsGroup(it).apply {
                // Replace "Up Next" with real playlist name
                if (idx == 0 && playlistInfo?.title != null) {
                    setTitle(playlistInfo?.title)
                }
                // Unnamed sections have space in names " ". Remove spaces to improve further parsing
                setTitle(title?.trim())
            } }
        if (list?.isNotEmpty() == true)
            list
        else
            // In rare cases first chip item contains all shelfs
            suggestedSections?.firstOrNull()?.getChipItems()?.firstOrNull()?.run {
                val chipTitle = title // shelfs inside a chip aren't have a titles
                getShelfItems()?.map { it?.let { SuggestionsGroup(it).apply { setTitle(title ?: chipTitle) } } }
            }
    }

    private val albumName by lazy { videoMetadata?.getAlbumName() }

    private val viewCountText by lazy {
        videoMetadata?.getViewCountText() ?: videoMetadata?.getLongViewCountText()
    }

    private val publishedTime by lazy { // absolute date (e.g 1 september 2019)
        videoMetadata?.getPublishedTime() ?: descriptionPanel?.getPublishDate()
    }

    private val publishedDateText by lazy { // relative date (e.g. 1 hour ago)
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
