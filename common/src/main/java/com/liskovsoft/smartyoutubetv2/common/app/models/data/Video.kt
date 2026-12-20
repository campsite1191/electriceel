package com.liskovsoft.smartyoutubetv2.common.app.models.data

import android.content.Context
import android.text.TextUtils
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import com.liskovsoft.googlecommon.common.helpers.ServiceHelper
import com.liskovsoft.googlecommon.common.helpers.YouTubeHelper
import com.liskovsoft.mediaserviceinterfaces.data.ChapterItem
import com.liskovsoft.mediaserviceinterfaces.data.Collaborator
import com.liskovsoft.mediaserviceinterfaces.data.DislikeData
import com.liskovsoft.mediaserviceinterfaces.data.ItemGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import com.liskovsoft.mediaserviceinterfaces.data.NotificationState
import com.liskovsoft.mediaserviceinterfaces.data.PlaylistInfo
import com.liskovsoft.sharedutils.helpers.DateHelper
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.sharedutils.helpers.MessageHelpers
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.service.VideoStateService
import com.liskovsoft.smartyoutubetv2.common.misc.AiSListManager
import com.liskovsoft.smartyoutubetv2.common.misc.BlockedChannelManager
import com.liskovsoft.smartyoutubetv2.common.prefs.AiSListFilterData
import com.liskovsoft.smartyoutubetv2.common.prefs.BlockedChannelData
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData
import java.lang.ref.WeakReference
import java.util.ArrayList
import java.util.function.Function

/**
 * Video is an object that holds the various metadata associated with a single video.
 */
class Video {
    @JvmField
    var id = 0

    @JvmField
    var title: String? = null

    @JvmField
    var deArrowTitle: String? = null

    /**
     * The title as its channel wrote it, untranslated (see UnlocalizedTitleProcessor). DeArrow's title goes before it.
     */
    @JvmField
    var unlocalizedTitle: String? = null

    @JvmField
    var secondTitle: CharSequence? = null

    private var mMetadataTitle: String? = null
    private var mMetadataSecondTitle: CharSequence? = null

    @JvmField
    var description: String? = null

    @JvmField
    var category: String? = null

    @JvmField
    var itemType = -1

    @JvmField
    var channelId: String? = null

    @JvmField
    var channelHandle: String? = null

    @JvmField
    var aiMarkList = -1 // AiSListFilterData.LIST_* the channel is marked for, or -1

    @JvmField
    var isCollaboration = false // marked as a collaboration (see CollaborationManager)

    @JvmField
    var isInWatchLater = false // marked as in Watch later (see WatchLaterManager)

    @JvmField
    var isShowMarked = false // marked as a show (see ShowsData)

    @JvmField
    var isMembersMarked = false // marked as a video only the channel's members watch (see MembersData)

    @JvmField
    var isStreamedMarked = false // marked as a live stream that ended (see StreamedData)

    @JvmField
    var isLiveMarked = false // marked as a stream that's live now (see StreamedData)

    @JvmField
    var isTopChannelMarked = false // marked as a channel of a row of channels (see TopChannelsData)

    @JvmField
    var isExploreTopicMarked = false // marked as a topic of a row of topics (see ExploreTopicsData)

    @JvmField
    var categoryMarks = 0 // the categories marked in Home, bits by the index of the filter (see CategoryFilterData.all)

    @JvmField
    var isDateAdded = false // the date of a short is in the second title (see ShortsDateManager)

    @JvmField
    var videoId: String? = null

    @JvmField
    var playlistId: String? = null

    @JvmField
    var remotePlaylistId: String? = null

    @JvmField
    var playlistIndex = -1

    @JvmField
    var playlistParams: String? = null

    @JvmField
    var reloadPageKey: String? = null

    @JvmField
    var bgImageUrl: String? = null

    @JvmField
    var cardImageUrl: String? = null

    @JvmField
    var altCardImageUrl: String? = null

    @JvmField
    var author: String? = null

    @JvmField
    var badge: String? = null

    /**
     * The channel has YouTube's verified badge (the check after its name), once the metadata is synced
     */
    @JvmField
    var isVerified = false

    @JvmField
    var previewUrl: String? = null

    @JvmField
    var percentWatched = -1f

    @JvmField
    var startTimeSeconds = 0

    @JvmField
    var mediaItem: MediaItem? = null

    @JvmField
    var nextMediaItem: MediaItem? = null

    @JvmField
    var shuffleMediaItem: MediaItem? = null

    @JvmField
    var playlistInfo: PlaylistInfo? = null

    @JvmField
    var hasNewContent = false

    @JvmField
    var isLive = false

    @JvmField
    var isUpcoming = false

    @JvmField
    var isUnplayable = false

    @JvmField
    var isShorts = false

    @JvmField
    var isChapter = false

    @JvmField
    var isMovie = false

    @JvmField
    var isShow = false // a show (podcast) of episodes, see MediaItem.isShow()

    /**
     * Only the channel's members watch it: the label of its badge ("Members only", "Members first", translated), empty without one, null
     * for any other video (see MediaItem.getMembersLabel)
     */
    @JvmField
    var membersLabel: String? = null

    /**
     * The tab of a channel's page it opens (e.g. "Videos" at the end of the page), one of MediaItem.CHANNEL_TAB_*
     * (see MediaItem.getChannelTab)
     */
    @JvmField
    var channelTab = 0

    @JvmField
    var isSubscribed = false

    @JvmField
    var isRemote = false

    @JvmField
    var groupPosition = -1 // group position in multi-grid fragments

    @JvmField
    var clickTrackingParams: String? = null

    @JvmField
    var isSynced = false

    @JvmField
    val timestamp: Long = System.currentTimeMillis()

    @JvmField
    var sectionId = -1

    @JvmField
    var channelGroupId: String? = null

    @JvmField
    var startTimeMs = 0L

    @JvmField
    var pendingPosMs = 0L

    @JvmField
    var fromQueue = false

    /**
     * Added to the playback queue (Add to queue, Play next, the phone's queue, a link's add_to_queue) and not played yet: Close and
     * Pause after each video go on with it. Not a video played before, which the queue keeps too (e.g. the next one after Previous):
     * fromQueue only says it's in the queue already.
     */
    @JvmField
    var isQueued = false

    @JvmField
    var fromCrashRestorer = false

    /**
     * Opened again by a reload (e.g. ErrorFixerController's): it stays where it was, even near its end (see VideoStateController)
     */
    @JvmField
    var fromReload = false

    @JvmField
    var isPending = false

    @JvmField
    var finishOnEnded = false

    @JvmField
    var incognito = false

    @JvmField
    var likeCount: String? = null

    @JvmField
    var dislikeCount: String? = null

    /**
     * As YouTube words it ("212", "1.1K"), null when it doesn't tell it (see MediaItemMetadata#getCommentCount)
     */
    @JvmField
    var commentCount: String? = null

    @JvmField
    var subscriberCount: String? = null

    @JvmField
    var volume = 1.0f

    @JvmField
    var deArrowProcessed = false

    /**
     * Its own, not DeArrow's flag: DeArrow goes first and marked every video, so with DeArrow on no title was looked up
     */
    @JvmField
    var unlocalizedTitleProcessed = false

    @JvmField
    var isLiveEnd = false

    @JvmField
    var isShuffled = false

    @JvmField
    var searchQuery: String? = null

    private var mStartSegmentNum = 0
    private var mLiveDurationMs = -1L
    private var mDurationMs = -1L
    private var mGroup: WeakReference<VideoGroup>? = null // Memory leak fix. Used to get next page when scrolling.

    @JvmField
    var notificationStates: List<NotificationState>? = null

    /**
     * The channels of a collaboration, the uploader's first, as channel items (see from(Collaborator)). Empty for one channel's video.
     * Once the metadata is synced.
     */
    @JvmField
    var collaborators: List<Video> = emptyList()

    /**
     * The video is a collaboration of channels (see collaborators)
     */
    fun hasCollaborators(): Boolean = collaborators.size > 1

    ///**
    // * Don't change the logic from equality by reference!<br/>
    // * Or adapters won't work properly (same video may appear twice).
    // */
    //@Override
    //public boolean equals(@Nullable Object obj) {
    //    return super.equals(obj);
    //}

    /**
     * Use with caution.<br/>
     * Old logic is equality by reference!<br/>
     * Adapters may not work properly when detecting scroll position (same video may appear twice).
     */
    override fun equals(@Nullable obj: Any?): Boolean {
        if (obj is Video) {
            return hashCode() == obj.hashCode() && isMix() == obj.isMix()
        }

        return false
    }

    /**
     * NOTE: hashCode is used generate id that should be the same if contents of items is the same
     */
    override fun hashCode(): Int {
        // NOTE: With full hash code won't jump to last known position
        val hash = Helpers.hashCodeAny(videoId, playlistId, reloadPageKey, playlistParams, channelId, sectionId, channelGroupId, mediaItem)
        return if (hash != -1) hash else super.hashCode()
    }

    fun getId(): Int {
        if (id == 0 || id == -1) {
            id = hashCode()
        }

        return id
    }

    /**
     * Brought to the id its subscription group or its playlist kept on the device has now: a group's id comes from its title, its
     * old random one is an alias (see GroupReferences)
     * @param channelGroupId the group's id now, from any id it had; null when no group has it
     * @param playlistId the same for a playlist
     * @return changed: its id, a hash, is made again
     */
    fun normalizeGroupIds(channelGroupId: Function<String, String>, playlistId: Function<String, String>): Boolean {
        var isChanged = false

        val currentChannelGroupId = this.channelGroupId
        if (currentChannelGroupId != null) {
            val newId = channelGroupId.apply(currentChannelGroupId)

            if (newId != null && newId != currentChannelGroupId) {
                this.channelGroupId = newId
                isChanged = true
            }
        }

        val currentPlaylistId = this.playlistId
        if (currentPlaylistId != null) {
            val newId = playlistId.apply(currentPlaylistId)

            if (newId != null && newId != currentPlaylistId) {
                // A playlist kept on the device has its id as the channel id too (see BrowseService2Wrapper.getCachedPlaylists)
                if (currentPlaylistId == channelId) {
                    channelId = newId
                }

                this.playlistId = newId
                isChanged = true
            }
        }

        if (isChanged) {
            id = 0
        }

        return isChanged
    }

    fun getTitle(): String? = deArrowTitle ?: unlocalizedTitle ?: title

    fun getTitleFull(): String? = deArrowTitle ?: unlocalizedTitle ?: mMetadataTitle ?: title

    fun getSecondTitle(): CharSequence? = secondTitle

    fun getSecondTitleFull(): CharSequence? =
        // Don't sync future translation because of not precise info
        if (mMetadataSecondTitle != null && !isUpcoming) mMetadataSecondTitle else secondTitle

    fun getPlaylistId(): String? = if (isRemote && remotePlaylistId != null) remotePlaylistId else playlistId

    fun getCardImageUrl(): String? = altCardImageUrl ?: cardImageUrl

    fun getAuthor(): String? {
        val authorName = author
        if (authorName != null && !Helpers.startsWith(authorName, "@")) { // not a channel handle (alias)
            return extractAuthor(authorName)
        }

        val mainTitle = mMetadataTitle ?: title
        val subtitle = mMetadataSecondTitle ?: secondTitle
        //return hasVideo() ? extractAuthor(subtitle) : Helpers.toString(YouTubeHelper.createInfo(mainTitle, subtitle)); // BAD idea
        return if (hasVideo()) extractAuthor(subtitle) else extractAuthor(YouTubeHelper.createInfo(mainTitle, subtitle))
    }

    fun getGroup(): VideoGroup? = mGroup?.get()

    fun setGroup(group: VideoGroup?) {
        mGroup = if (group != null) WeakReference(group) else null
    }

    fun getPositionInsideGroup(): Int {
        val group = getGroup() ?: return -1

        return if (!group.isEmpty()) group.videos.indexOf(this) else -1
    }

    private fun extractAuthor(secondTitle: CharSequence?): String? =
        extractAuthor(Helpers.toString(secondTitle))

    private fun extractAuthor(secondTitle: String?): String? {
        var title = secondTitle
        var result: String? = null

        if (title != null) {
            title = title.replace(TERTIARY_TEXT_DELIM + " LIVE", "") // remove special marks
            val split = title.split(TERTIARY_TEXT_DELIM)

            if (split.size <= 1) {
                result = title
            } else {
                // First part may be a special label (4K, Stream, New etc)
                // Two cases to detect label: 1) Description is long (4 items); 2) First item of info is too short (2 letters)
                //result = split.length < 4 && split[0].trim().length() > 2 ? split[0] : split[1];
                result = if (split.size < 4) split[0] else split[1]
            }
        }

        // Skip subtitles starting with number of views (e.g. 1.4M views). Usually found in channel uploads.
        return if (!TextUtils.isEmpty(result) && (!belongsToChannelUploads() || !Helpers.isNumeric(result!!.substring(0, 1))))
            result!!.trim() else null
    }

    fun describeContents(): Int = 0

    override fun toString(): String = Helpers.mergeObj(
        id, category, title, videoId, null, playlistId, channelId, bgImageUrl, cardImageUrl,
        null, playlistParams, sectionId, getReloadPageKey(), itemType, secondTitle, previewUrl, percentWatched,
        mMetadataTitle, mMetadataSecondTitle, badge, isLive, channelGroupId, searchQuery, isVerified
    )

    fun hasVideo(): Boolean = videoId != null

    fun hasChannel(): Boolean = channelId != null

    /**
     * NOTE: Channels section uses <em>playlistParams</em> instead of <em>playlistId</em>
     */
    fun hasPlaylist(): Boolean = playlistId != null

    //public boolean hasPlaylist() {
    //    return playlistId != null || (playlistParams != null && !Helpers.containsAny(playlistParams, sNotPlaylistParams));
    //}

    /**
     * Also of a playlist opened as a channel, e.g. a card of the Playlists section
     */
    fun findPlaylistId(): String? {
        val playlistId = getPlaylistId()

        if (playlistId != null) {
            return playlistId
        }

        return if (channelId != null && channelId!!.length > PLAYLIST_CHANNEL_ID_PREFIX.length && channelId!!.startsWith(PLAYLIST_CHANNEL_ID_PREFIX))
            channelId!!.substring(PLAYLIST_CHANNEL_ID_PREFIX.length) else null
    }

    fun hasNextPlaylist(): Boolean {
        val playlistId = getPlaylistId()
        return hasNextItem() && playlistId != null && playlistId == nextMediaItem?.getPlaylistId()
    }

    /**
     * Persist on Channels and User playlists sections
     */
    fun hasReloadPageKey(): Boolean = getReloadPageKey() != null

    fun hasNextPageKey(): Boolean = getNextPageKey() != null

    fun hasNextItem(): Boolean = nextMediaItem != null

    fun hasNestedItems(): Boolean = mediaItem != null && mediaItem!!.hasUploads()

    fun hasPlaylistIndex(): Boolean = playlistIndex > 0

    fun isChannel(): Boolean = videoId == null && playlistId == null && channelId != null

    /**
     * The button at the end of the rows of Home (and of the sections loaded by the same API): a channel without an image
     */
    fun isContinuation(): Boolean = isChannel() && cardImageUrl == null && belongsToHomeLikeSection()

    /**
     * Special type of channels that work as playlist
     */
    fun isPlaylistAsChannel(): Boolean = videoId == null && channelId != null && itemType == MediaItem.TYPE_PLAYLIST

    /**
     * A single playlist item inside a channel. Usually has a badge (e.g. 20 videos)
     */
    fun isBadgePlaylistInChannel(): Boolean = belongsToChannel() && hasPlaylist() && !belongsToSamePlaylistGroup()

    fun isMix(): Boolean =
        // NOTE: don't check for 'mediaItem != null'. some objects are lightweight
        !isLive && !isLiveEnd && Helpers.hasWords(badge) &&
                (mDurationMs <= 0 || isSynced) && (hasPlaylist() || hasChannel() || hasNestedItems())

    fun isFullLive(): Boolean = isLive && mStartSegmentNum == 0

    fun isEmpty(): Boolean {
        if (isChapter) {
            return false
        }

        // NOTE: Movies labeled as "Free with Ads" not supported yet
        return Helpers.allNulls(videoId, playlistId, reloadPageKey, playlistParams, channelId, searchQuery) || isMovie || isMembersOnly()
    }

    /**
     * Members only videos appears as videos with a length badge but has only a channel id
     */
    private fun isMembersOnly(): Boolean = videoId == null && mDurationMs > 0

    fun getGroupTitle(): String? = getGroup()?.getTitle()

    /**
     * Persist on Channels and User playlists sections
     */
    fun getReloadPageKey(): String? {
        val group = getGroup() // read once: a weak reference, and the history is written off the main thread
        return reloadPageKey ?: group?.getReloadPageKey()
    }

    fun getNextPageKey(): String? = getGroup()?.getNextPageKey()

    fun getBackgroundUrl(): String = bgImageUrl ?: BLACK_PLACEHOLDER_URL

    fun belongsToSameAuthorGroup(): Boolean {
        val group = getGroup() ?: return false
        if (group.getSize() < 2) {
            return false
        }

        val first = group.get(0)!!
        val last = group.get(group.getSize() - 1)!!

        val author1 = extractAuthor(first.getSecondTitle())
        val author2 = extractAuthor(last.getSecondTitle())

        return author1 != null && author2 != null && Helpers.equals(author1, author2)
    }

    fun belongsToSamePlaylistGroup(): Boolean {
        val group = getGroup() ?: return false
        if (group.getSize() < 2) {
            return false
        }

        // Some items may not have a playlistId (e.g. movies)
        val filtered = Helpers.filter(group.videos, { item -> item.getPlaylistId() != null || item.playlistParams != null }, 2)

        if (filtered == null || filtered.size < 2) {
            return false
        }

        val first = filtered[0]
        val second = filtered[1]

        val playlist1 = first.getPlaylistId() ?: first.playlistParams
        val playlist2 = second.getPlaylistId() ?: second.playlistParams

        return playlist1 != null && playlist2 != null && Helpers.equals(playlist1, playlist2)
    }

    private fun checkAllVideosHasPlaylist(): Boolean {
        val group = getGroup() ?: return false
        if (group.getSize() < 2) {
            return false
        }

        return playlistId != null && group.get(0)!!.playlistId != null && group.get(1)!!.playlistId != null && group.get(group.getSize() - 1)!!.playlistId != null
    }

    fun belongsToHome(): Boolean = belongsToGroup(MediaGroup.TYPE_HOME)

    /**
     * Home and the sections loaded by the same API, which get the Home feedback ("Not interested", "Don't recommend channel")
     */
    fun belongsToHomeLikeSection(): Boolean {
        val group = getGroup() ?: return false
        return isHomeLikeType(group.getType())
    }

    fun belongsToChannel(): Boolean = belongsToGroup(MediaGroup.TYPE_CHANNEL)

    fun belongsToChannelUploads(): Boolean = belongsToGroup(MediaGroup.TYPE_CHANNEL_UPLOADS)

    fun belongsToSubscriptions(): Boolean = belongsToGroup(MediaGroup.TYPE_SUBSCRIPTIONS)

    /**
     * A card of a subscription group: of its section or of its row of Home (see VideoGroup.isChannelGroup)
     */
    fun belongsToSubscriptionGroup(): Boolean {
        val group = getGroup() // read once: a weak reference

        return group != null && group.isChannelGroup()
    }

    fun belongsToHistory(): Boolean = belongsToGroup(MediaGroup.TYPE_HISTORY)

    fun belongsToMusic(): Boolean = belongsToGroup(MediaGroup.TYPE_MUSIC)

    fun belongsToShorts(): Boolean = belongsToGroup(MediaGroup.TYPE_SHORTS)

    fun belongsToKids(): Boolean = belongsToGroup(MediaGroup.TYPE_KIDS_HOME)

    fun belongsToShortsGroup(): Boolean = isShorts && (belongsToShorts() || belongsToHome())

    fun belongsToSearch(): Boolean = belongsToGroup(MediaGroup.TYPE_SEARCH)

    fun belongsToNotifications(): Boolean = belongsToGroup(MediaGroup.TYPE_NOTIFICATIONS)

    fun belongsToPlaybackQueue(): Boolean = belongsToGroup(MediaGroup.TYPE_PLAYBACK_QUEUE)

    fun belongsToSuggestions(): Boolean = belongsToGroup(MediaGroup.TYPE_SUGGESTIONS)

    fun belongsToUserPlaylists(): Boolean = belongsToGroup(MediaGroup.TYPE_USER_PLAYLISTS)

    fun belongsToUndefined(): Boolean = belongsToGroup(MediaGroup.TYPE_UNDEFINED)

    fun belongsToBlockedChannels(): Boolean = belongsToGroup(MediaGroup.TYPE_BLOCKED_CHANNELS)

    /**
     * A card of the Unhide section (see HiddenVideosData)
     */
    fun belongsToHiddenVideos(): Boolean = belongsToGroup(MediaGroup.TYPE_HIDDEN_VIDEOS)

    /**
     * Get the appropriate channel ID for blocking.
     * Tries channelId first, then falls back to author name.
     *
     * @return The channel ID to use for blocking, or null if not available
     */
    fun getChannelIdOrName(): String? {
        val currentChannelId = channelId
        if (currentChannelId != null && currentChannelId.isNotEmpty()) {
            return currentChannelId
        }

        // Fallback: use author name if no ID available (less reliable but better than
        // nothing)
        val authorName = getAuthor()
        return if (authorName != null && authorName.isNotEmpty()) authorName else null
    }

    private fun belongsToGroup(groupId: Int): Boolean {
        val group = getGroup() ?: return false
        return group.getType() == groupId
    }

    fun belongsToSection(): Boolean = getGroup()?.getSection() != null

    fun sync(video: Video?) {
        if (video == null) {
            return
        }

        percentWatched = video.percentWatched
    }

    fun sync(metadata: MediaItemMetadata?) {
        if (metadata == null) {
            return
        }

        if (isLive && !metadata.isLive()) {
            isLiveEnd = true
        }

        // NOTE: Skip unplayable to preserve the error message (the playability reason, see sync(MediaItemFormatInfo))
        // NOTE: Skip upcoming (no media) because default title more informative (e.g. has scheduled time).
        // NOTE: Upcoming videos metadata wrongly reported as live
        val keepExistingTitle = mMetadataTitle != null && (isUnplayable || isUpcoming)
        if (!keepExistingTitle) {
            mMetadataTitle = metadata.getTitle()
        }
        mMetadataSecondTitle = metadata.getSecondTitle()
        // A video opened by its id alone (e.g. a link, a cast, the launcher's channels) has no card: else it's kept in the history
        // played here without a title (see VideoStateService). The image comes from the id (see CardImageUrls).
        if (title == null) {
            title = metadata.getTitle()
        }
        if (secondTitle == null) {
            secondTitle = metadata.getSecondTitle()
        }
        // NOTE: Upcoming videos metadata wrongly reported as live (live == true, upcoming == false)
        //isLive = metadata.isLive();
        //isUpcoming = metadata.isUpcoming();

        // No checks. This data wasn't existed before sync.
        if (metadata.getDescription() != null) {
            description = metadata.getDescription()
        }
        channelId = metadata.getChannelId()
        nextMediaItem = findNextVideo(metadata)
        shuffleMediaItem = metadata.getShuffleVideo()
        playlistInfo = metadata.getPlaylistInfo()
        isSubscribed = metadata.isSubscribed()
        likeCount = metadata.getLikeCount()
        commentCount = metadata.getCommentCount()
        subscriberCount = metadata.getSubscriberCount()
        notificationStates = metadata.getNotificationStates()?.filterNotNull()
        author = metadata.getAuthor()
        isVerified = metadata.isAuthorVerified()
        collaborators = fromCollaborators(metadata.getCollaborators())
        mDurationMs = metadata.getDurationMs()
        // A card may not say it (e.g. the next video of autoplay, a link): the video's own badge does
        if (metadata.getMembersLabel() != null) {
            membersLabel = metadata.getMembersLabel()
        }
        mediaItem = toMediaItem() // Fix subscribe during playback (see PlayerUIController.callMediaItemObservable)
        isSynced = true
    }

    /**
     * No client gave its formats, each one said why (see ErrorFixerController): as with formats that say so (see
     * sync(MediaItemFormatInfo)), the reason stays the title once its metadata comes
     */
    fun syncUnplayable(@Nullable reason: String?) {
        if (reason != null) {
            mMetadataTitle = reason
        }

        isUnplayable = true
    }

    fun sync(formatInfo: MediaItemFormatInfo?) {
        if (formatInfo == null) {
            return
        }

        mMetadataTitle = formatInfo.getPlayabilityReason() // null if has media formats

        isLive = formatInfo.isLive()
        if (isLive) {
            isUpcoming = false
        }

        if (description == null) {
            description = formatInfo.getDescription()
        }

        // Published time used on live videos only
        if (formatInfo.isLive()) {
            startTimeMs = if (formatInfo.getStartTimeMs() > 0) formatInfo.getStartTimeMs() else DateHelper.toUnixTimeMs(formatInfo.getStartTimestamp())
            mStartSegmentNum = formatInfo.getStartSegmentNum()
        }

        volume = formatInfo.getVolumeLevel()
        isUnplayable = formatInfo.isUnplayable()
    }

    fun sync(dislikeData: DislikeData?) {
        if (dislikeData == null) {
            return
        }

        val likeCountNew = dislikeData.getLikeCount()
        val dislikeCountNew = dislikeData.getDislikeCount()
        if (likeCountNew != null) {
            likeCount = likeCountNew
        }
        if (dislikeCountNew != null) {
            dislikeCount = dislikeCountNew
        }
    }

    /**
     * Creating lightweight copy of origin.
     */
    fun copy(): Video {
        val video = Video()
        video.videoId = videoId
        video.playlistId = playlistId
        video.playlistIndex = playlistIndex
        video.channelId = channelId
        video.title = title
        video.mMetadataTitle = mMetadataTitle
        video.secondTitle = secondTitle
        video.mMetadataSecondTitle = mMetadataSecondTitle
        video.percentWatched = percentWatched
        video.cardImageUrl = cardImageUrl
        video.fromQueue = fromQueue
        video.isQueued = isQueued
        video.bgImageUrl = bgImageUrl
        video.isLive = isLive
        video.isUpcoming = isUpcoming
        video.membersLabel = membersLabel
        video.nextMediaItem = nextMediaItem
        video.shuffleMediaItem = shuffleMediaItem
        video.mDurationMs = mDurationMs

        val group = getGroup() // read once: a weak reference

        if (group != null) {
            video.setGroup(group.copy()) // Needed for proper multi row fragments sync (row id == group id)
        }

        return video
    }

    private fun findNextVideo(metadata: MediaItemMetadata?): MediaItem? {
        if (metadata == null) {
            return null
        }

        var nextVideo = metadata.getNextVideo()

        // BUGFIX: player closed after last video from the remote queue
        if (nextVideo == null && isRemote) {
            val suggestions = metadata.getSuggestions()

            if (suggestions != null && suggestions.size > 1) {
                val mediaItems = suggestions[1]?.getMediaItems()
                val blockedChannelData = BlockedChannelData.instance(GlobalPreferences.context())
                val aiSListManager = AiSListManager.instance(GlobalPreferences.context())
                nextVideo = Helpers.findFirst(mediaItems) { item ->
                    // TV cards carry only the channel name: its handle was looked up with the suggestions (see HiddenVideoResolver)
                    val handle = item?.getChannelHandle() ?: aiSListManager.getCachedHandle(
                        AiSListManager.getLookupKey(Video.from(item)),
                        AiSListFilterData.SECTION_SUGGESTIONS
                    )

                    if (aiSListManager.isHidden(handle, AiSListFilterData.SECTION_SUGGESTIONS)) {
                        return@findFirst false
                    }

                    if (blockedChannelData.isEmpty) {
                        return@findFirst item?.getVideoId() != null
                    }

                    val video = item?.let { Video.from(it) }
                    video != null && video.videoId != null &&
                            !BlockedChannelManager.instance(GlobalPreferences.context()).isBlocked(video)
                }
            }
        }

        return nextVideo
    }

    fun markFullyViewed() {
        percentWatched = 100f
        startTimeSeconds = (getDurationMs() / 1_000).toInt()
    }

    fun markNotViewed() {
        percentWatched = 0f
        startTimeSeconds = 0
    }

    fun getLiveDurationMs(): Long {
        if (startTimeMs == 0L) {
            return 0
        }

        // Disable updates if stream ended while watching
        if (!isLive) {
            // Stream ended. We can use real duration now.
            return if (mDurationMs > 0) mDurationMs else mLiveDurationMs
        }

        // Is stream real length may exceeds calculated length???
        mLiveDurationMs = System.currentTimeMillis() - startTimeMs
        return if (mLiveDurationMs > 0) mLiveDurationMs else 0
    }

    fun getDurationMs(): Long = mDurationMs

    fun getPositionMs(): Long {
        if (startTimeSeconds > 0) {
            return startTimeSeconds * 1_000L
        }

        return getPositionFromPercentWatched()
    }

    private fun getPositionFromPercentWatched(): Long {
        // Ignore up to 10% watched because the video might be opened on phone and closed immediately.
        if (percentWatched <= MIN_WATCHED_PERCENT || percentWatched >= 100) {
            return 0
        }

        val posMs = (mDurationMs / 100f * percentWatched).toLong()
        return if (posMs > 0 && posMs < mDurationMs) posMs else 0
    }

    fun toMediaItem(): MediaItem = SimpleMediaItem.from(this)

    fun sync(state: VideoStateService.State?) {
        if (state != null) {
            val realDurationMs = if (state.durationMs != -1L) state.durationMs else getDurationMs()
            if (realDurationMs > 0) {
                percentWatched = state.positionMs / (realDurationMs / 100f)
            }
        }
    }

    ///**
    // * The section playlist intended (as a backup replacement) for cases when regular playlist not available
    // */
    //public boolean isSectionPlaylistEnabled(Context context) {
    //    return PlayerTweaksData.instance(context).isSectionPlaylistEnabled() && !belongsToSuggestions()
    //            && (!checkAllVideosHasPlaylist() || PLAYLIST_LIKED_MUSIC.equals(playlistId) || nextMediaItem == null
    //                   || (!isMix() && !belongsToSamePlaylistGroup())) // skip hidden playlists (music videos usually)
    //            && (!isRemote || remotePlaylistId == null);
    //}

    /**
     * The section playlist intended (as a backup replacement) for cases when regular playlist not available
     */
    fun isSectionPlaylistEnabled(context: Context?): Boolean =
        PlayerTweaksData.instance(context).isSectionPlaylistEnabled && !belongsToSuggestions() && !belongsToPlaybackQueue() &&
                (!checkAllVideosHasPlaylist() || nextMediaItem == null || !isMix()) // skip hidden playlists (music videos usually)
                && (!isRemote || remotePlaylistId == null)

    fun createPlaylistTitle(): String? {
        if (!hasPlaylist()) {
            return null
        }

        // Trying to properly format channel playlists, mixes etc
        val isChannelPlaylistItem = getGroupTitle() != null && belongsToSameAuthorGroup() && belongsToSamePlaylistGroup()
        val isUserPlaylistItem = getGroupTitle() != null && belongsToSamePlaylistGroup()
        val title = if (isChannelPlaylistItem) getAuthor() else if (isUserPlaylistItem) null else getTitle()
        val subtitle = if (isChannelPlaylistItem || isUserPlaylistItem || belongsToUserPlaylists()) getGroupTitle() else getAuthor()
        return if (title != null && subtitle != null) String.format("%s - %s", title, subtitle) else String.format("%s", title ?: subtitle)
    }

    fun createChannelTitle(): String? {
        if (!hasReloadPageKey() && !hasChannel()) {
            return null
        }

        // Trying to properly format channel playlists, mixes etc
        val hasChannel = hasChannel() && !isChannel()
        val isUserPlaylistItem = getGroupTitle() != null && belongsToSamePlaylistGroup()
        val title = if (hasChannel) getAuthor() else if (isUserPlaylistItem) null else getTitle()
        val subtitle = if (isUserPlaylistItem) getGroupTitle() else if (hasChannel || isChannel()) null else getAuthor()
        return if (title != null && subtitle != null) String.format("%s - %s", title, subtitle) else String.format("%s", title ?: subtitle)
    }

    companion object {
        @JvmField
        val PLAYLIST_LIKED_MUSIC = "LM"

        @JvmField
        val TERTIARY_TEXT_DELIM = "•"

        const val MAX_LIVE_DURATION_MS = 24 * 60 * 60 * 1_000L
        const val MIN_WATCHED_PERCENT = 10f // min value for immediately closed videos
        private const val MAX_AUTHOR_LENGTH_CHARS = 20
        private const val BLACK_PLACEHOLDER_URL = "https://via.placeholder.com/1280x720/000000/000000"
        private const val PLAYLIST_CHANNEL_ID_PREFIX = "VL" // a playlist page is opened as a channel "VL<playlist id>"

        @JvmStatic
        fun from(item: MediaItem?): Video? {
            if (item == null) {
                return null
            }

            val video = Video()

            video.id = item.getId()
            video.title = item.getTitle()
            video.secondTitle = item.getSecondTitle()
            video.category = item.getContentType()
            video.itemType = item.getType()
            video.videoId = item.getVideoId()
            video.channelId = item.getChannelId()
            video.channelHandle = item.getChannelHandle()
            video.bgImageUrl = item.getBackgroundImageUrl()
            video.cardImageUrl = item.getCardImageUrl()
            video.author = item.getAuthor()
            video.percentWatched = item.getPercentWatched().toFloat()
            video.startTimeSeconds = item.getStartTimeSeconds()
            video.badge = item.getBadgeText()
            video.hasNewContent = item.hasNewContent()
            video.previewUrl = item.getVideoPreviewUrl()
            video.playlistId = item.getPlaylistId()
            video.playlistIndex = item.getPlaylistIndex()
            video.playlistParams = item.getParams()
            video.reloadPageKey = item.getReloadPageKey()
            video.isLive = item.isLive()
            video.isUpcoming = item.isUpcoming()
            // As everything tells a short (see YouTubeHelper.isShort): its card, the row of shorts it makes and the player's Shorts behaviours.
            // Not with the legacy UI's guess: the service marks the shorts of its tiles (see BaseMediaGroup), the others are modern tiles.
            video.isShorts = YouTubeHelper.isShort(item, false)
            video.isMovie = item.isMovie()
            video.isShow = item.isShow()
            video.membersLabel = item.getMembersLabel()
            video.channelTab = item.getChannelTab()
            video.clickTrackingParams = item.getClickTrackingParams()
            video.mDurationMs = item.getDurationMs()
            video.searchQuery = item.getSearchQuery()
            video.mediaItem = item

            return video
        }

        @JvmStatic
        fun from(item: Video): Video {
            val video = Video()

            video.id = item.id
            video.title = item.title
            video.category = item.category
            video.itemType = item.itemType
            video.secondTitle = item.secondTitle
            video.videoId = item.videoId
            video.channelId = item.channelId
            video.channelHandle = item.channelHandle
            video.aiMarkList = item.aiMarkList
            video.isCollaboration = item.isCollaboration
            video.isInWatchLater = item.isInWatchLater
            video.isShowMarked = item.isShowMarked
            video.isMembersMarked = item.isMembersMarked
            video.isStreamedMarked = item.isStreamedMarked
            video.isLiveMarked = item.isLiveMarked
            video.isTopChannelMarked = item.isTopChannelMarked
            video.isExploreTopicMarked = item.isExploreTopicMarked
            video.categoryMarks = item.categoryMarks
            video.isDateAdded = item.isDateAdded
            video.bgImageUrl = item.bgImageUrl
            video.cardImageUrl = item.cardImageUrl
            video.author = item.author
            video.isVerified = item.isVerified
            video.percentWatched = item.percentWatched
            video.badge = item.badge
            video.hasNewContent = item.hasNewContent
            video.previewUrl = item.previewUrl
            video.playlistId = item.playlistId
            video.playlistIndex = item.playlistIndex
            video.playlistParams = item.playlistParams
            video.reloadPageKey = item.getReloadPageKey()
            video.isLive = item.isLive
            video.isUpcoming = item.isUpcoming
            video.isShow = item.isShow
            video.membersLabel = item.membersLabel
            video.channelTab = item.channelTab
            video.clickTrackingParams = item.clickTrackingParams
            video.mediaItem = item.mediaItem
            video.mGroup = item.mGroup

            return video
        }

        @JvmStatic
        fun from(videoId: String?): Video {
            val video = Video()
            video.videoId = videoId
            return video
        }

        @JvmStatic
        fun from(chapter: ChapterItem): Video {
            val video = Video()
            video.isChapter = true
            video.title = chapter.getTitle()
            video.cardImageUrl = chapter.getCardImageUrl()
            video.startTimeMs = chapter.getStartTimeMs()
            video.badge = ServiceHelper.millisToTimeText(chapter.getStartTimeMs())
            return video
        }

        @JvmStatic
        fun from(group: ItemGroup): Video {
            val video = Video()
            video.title = group.getTitle()
            video.cardImageUrl = group.getIconUrl()
            video.channelGroupId = group.getId()
            return video
        }

        @JvmStatic
        fun from(channel: ItemGroup.Item): Video {
            val video = Video()
            video.title = channel.getTitle()
            video.cardImageUrl = channel.getIconUrl()
            video.channelId = channel.getChannelId()
            return video
        }

        /**
         * A channel of a collaboration, as a channel item: blocked, subscribed to and opened as one (see CollaboratorsPresenter)
         */
        @JvmStatic
        fun from(collaborator: Collaborator): Video {
            val video = Video()
            video.channelId = collaborator.getChannelId()
            video.title = collaborator.getTitle()
            video.author = collaborator.getTitle()
            video.channelHandle = collaborator.getHandle()
            video.cardImageUrl = collaborator.getAvatarUrl()
            video.subscriberCount = collaborator.getSubscriberCount()
            video.isSubscribed = collaborator.isSubscribed()
            return video
        }

        @JvmStatic
        fun printDebugInfo(context: Context?, item: Video) {
            MessageHelpers.showLongMessage(
                context,
                String.format(
                    "videoId=%s, playlistId=%s, reloadPageKey=%s, playlistParams=%s, channelId=%s, mediaItem=%s, extra=%s",
                    item.videoId, item.playlistId, item.reloadPageKey, item.playlistParams, item.channelId, item.mediaItem, item.sectionId
                )
            )
        }

        @JvmStatic
        fun equals(video1: Video?, video2: Video?): Boolean {
            if (video1 == null) {
                return false
            }

            return video1 == video2
        }

        @JvmStatic
        fun isEmpty(video: Video?): Boolean = video == null || video.videoId == null

        @JvmStatic
        fun findVideosByAuthor(group: VideoGroup?, author: String?): List<Video> {
            val result = ArrayList<Video>()

            if (group != null) {
                for (video in group.videos) {
                    if (Helpers.equals(video.getAuthor(), author)) {
                        result.add(video)
                    }
                }
            }

            return result
        }

        @JvmStatic
        fun fromString(spec: String?): Video? {
            if (spec == null) {
                return null
            }

            val split = ArrayList<String?>()
            Helpers.splitObj(spec)?.forEach { split.add(it) }

            // 'playlistParams' backward compatibility
            if (split.size == 10) {
                split.add(null)
            }

            // 'extra' backward compatibility
            if (split.size == 11) {
                split.add("-1")
            }

            // 'reloadPageKey' backward compatibility
            if (split.size == 12) {
                split.add(null)
            }

            // 'type' backward compatibility
            if (split.size == 13) {
                split.add("-1")
            }

            if (split.size == 14) {
                split.add(null)
            }

            if (split.size == 15) {
                split.add(null)
            }

            if (split.size == 16) {
                split.add("-1")
            }

            if (split.size == 17) {
                split.add(null)
            }

            if (split.size == 18) {
                split.add(null)
            }

            if (split.size == 19) {
                split.add(null)
            }

            if (split.size == 20) {
                split.add("false")
            }

            if (split.size == 21) {
                split.add("-1")
            }

            if (split.size == 22) {
                split.add(null)
            }

            // 'isVerified' backward compatibility
            if (split.size == 23) {
                split.add("false")
            }

            if (split.size != 24) {
                return null
            }

            val result = Video()

            result.id = Helpers.parseInt(split[0])
            result.category = Helpers.parseStr(split[1])
            result.title = Helpers.parseStr(split[2])
            result.videoId = Helpers.parseStr(split[3])
            //result.videoUrl = Helpers.parseStr(split[4]);
            result.playlistId = Helpers.parseStr(split[5])
            result.channelId = Helpers.parseStr(split[6])
            result.bgImageUrl = Helpers.parseStr(split[7])
            result.cardImageUrl = Helpers.parseStr(split[8])
            //result.mediaItem = YouTubeMediaItem.deserializeMediaItem(Helpers.parseStr(split[9]));
            result.playlistParams = Helpers.parseStr(split[10])
            result.sectionId = Helpers.parseInt(split[11])
            result.reloadPageKey = Helpers.parseStr(split[12])
            result.itemType = Helpers.parseInt(split[13])
            result.secondTitle = Helpers.parseStr(split[14])
            result.previewUrl = Helpers.parseStr(split[15])
            result.percentWatched = Helpers.parseFloat(split[16])
            result.mMetadataTitle = Helpers.parseStr(split[17])
            result.mMetadataSecondTitle = Helpers.parseStr(split[18])
            result.badge = Helpers.parseStr(split[19])
            result.isLive = Helpers.parseBoolean(split[20])
            result.channelGroupId = Helpers.parseStr(split[21])
            result.searchQuery = Helpers.parseStr(split[22])
            result.isVerified = Helpers.parseBoolean(split[23])

            // Reset old type (int)
            if (Helpers.equals(result.channelGroupId, "-1")) {
                result.channelGroupId = null
            }

            return result
        }

        /**
         * As channel items (see from(Collaborator)). Empty for one channel's video.
         */
        @JvmStatic
        fun fromCollaborators(collaborators: List<Collaborator>?): List<Video> {
            if (collaborators == null || collaborators.size < 2) {
                return emptyList()
            }

            val result = ArrayList<Video>()

            for (collaborator in collaborators) {
                if (collaborator != null && collaborator.getChannelId() != null) {
                    result.add(from(collaborator))
                }
            }

            return if (result.size > 1) result else emptyList()
        }

        /**
         * The type (MediaGroup.TYPE_*) of Home or of a section loaded by the same API
         */
        @JvmStatic
        fun isHomeLikeType(type: Int): Boolean =
            type == MediaGroup.TYPE_HOME || type == MediaGroup.TYPE_GAMING || type == MediaGroup.TYPE_MUSIC ||
                    type == MediaGroup.TYPE_NEWS || type == MediaGroup.TYPE_SPORTS || type == MediaGroup.TYPE_LIVE ||
                    type == MediaGroup.TYPE_MOVIES
    }
}
