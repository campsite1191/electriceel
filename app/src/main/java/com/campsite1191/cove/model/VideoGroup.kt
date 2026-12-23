package com.campsite1191.cove.model

import android.content.Context
import android.util.Log
import androidx.annotation.Nullable
import com.campsite1191.cove.config.prefs.AiSListFilterData
import com.campsite1191.cove.config.prefs.ChannelGroupFilterData
import com.campsite1191.cove.config.prefs.FilterExclusionData
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.config.prefs.HiddenVideosData
import com.campsite1191.cove.config.prefs.HomeRowsData.Row
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.di.AiSListEntryPoint
import com.campsite1191.cove.di.BlockedChannelDataEntryPoint
import com.campsite1191.cove.di.BlockedChannelManagerEntryPoint
import com.campsite1191.cove.di.ChannelGroupFilterDataEntryPoint
import com.campsite1191.cove.di.ChannelGroupFilterEntryPoint
import com.campsite1191.cove.di.ChildModeEntryPoint
import com.campsite1191.cove.di.CollaborationManagerEntryPoint
import com.campsite1191.cove.di.ExploreTopicsDataEntryPoint
import com.campsite1191.cove.di.FilterExclusionDataEntryPoint
import com.campsite1191.cove.di.GeneralDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.HiddenVideoResolverEntryPoint
import com.campsite1191.cove.di.HiddenVideosEntryPoint
import com.campsite1191.cove.di.KeywordFilterDataEntryPoint
import com.campsite1191.cove.di.MembersDataEntryPoint
import com.campsite1191.cove.di.NotInterestedManagerEntryPoint
import com.campsite1191.cove.di.OpenedVideosDataEntryPoint
import com.campsite1191.cove.di.ShortsDateManagerEntryPoint
import com.campsite1191.cove.di.ShowsDataEntryPoint
import com.campsite1191.cove.di.StreamedDataEntryPoint
import com.campsite1191.cove.di.StreamedManagerEntryPoint
import com.campsite1191.cove.di.TopChannelsDataEntryPoint
import com.campsite1191.cove.di.VideoCategoryEntryPoint
import com.campsite1191.cove.di.VideoStateServiceEntryPoint
import com.campsite1191.cove.di.WatchLaterEntryPoint
import com.campsite1191.cove.manager.AiSListManager
import com.campsite1191.cove.manager.CollaborationManager
import com.campsite1191.cove.manager.DuplicateFilter
import com.campsite1191.cove.manager.KeywordFilter
import com.campsite1191.cove.manager.MembersVideos
import com.campsite1191.cove.manager.OldVideoFilter
import com.campsite1191.cove.manager.WatchLaterManager
import com.campsite1191.cove.media.mediaserviceinterfaces.data.ChapterItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.youtubeapi.service.internal.ContentFilter
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.playback.models.service.VideoStateService
import com.campsite1191.cove.playback.models.service.VideoStateService.State
import com.campsite1191.cove.util.CompactInfo
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.prefs.GlobalPreferences
import java.util.Collections
import java.util.ConcurrentModificationException
import java.util.IdentityHashMap

class VideoGroup {
    @JvmField
    var id = 0

    @JvmField
    var title: String? = null

    @JvmField
    var position = -1

    @JvmField
    var action = ACTION_APPEND

    @JvmField
    var isQueue = false

    private var mVideos: MutableList<Video>? = null

    /**
     * Every video given to the group, in its order, the hidden ones too (see refilter): a change of the filters shows or hides them
     * without a reload. Null for a group made of a list of cards, which no filter looks at.
     */
    private var mAllVideos: MutableList<Video>? = null

    // Only the videos of one kind (see setKind): its shorts (true), its other videos (false), or both (null)
    @Nullable
    private var mKind: Boolean? = null

    // Left out as a video of a row above (see DuplicateFilter): decided once, when it's added
    private val mDuplicates: MutableSet<Video> = Collections.newSetFromMap(IdentityHashMap())

    // The videos the service left out of the pages that didn't give them (see MediaGroup.getAllMediaItems)
    private var mServiceHiddenCount = 0

    // The lookups the filters had when the group was made (see HiddenVideoResolver.getLookups), -1 when unknown
    private var mLookups = -1

    // The first row of the section's load: VideoCategoryManager keeps its single video (see isCategoryRowHidden)
    private var mIsTopRow = false

    // What the whole row is about (see MediaGroup.getTopic), from its first page
    private var mTopic = MediaGroup.TOPIC_NONE

    // VideoCategoryManager hides the whole row (see hideCategoryRowIfNeeded)
    private var mIsCategoryRowHidden = false

    // The last refilter showed hidden cards again (see isShownAgain)
    private var mIsShownAgain = false
    private var mMediaGroup: MediaGroup? = null
    private var mSection: BrowseSection? = null
    private var mType = -1
    private var mHiddenVideoCount = 0
    private var mDuplicateCount = 0
    private var mDuplicateFilter: DuplicateFilter? = null // the videos of the rows above, also for the pages added later
    private var mIsChannelRow = false // every item is a channel (see MediaGroup.isChannelRow), kept by the pages added later
    private var mIsSearchTopicRow = false // every item is a topic that opens a search (see MediaGroup.isSearchTopicRow), kept by the pages added later
    private var mAddedHomeRowType = -1 // a row added to Home (see HomeRowsData.Row.type), kept by the pages added later
    private var mRowKind = MediaGroup.ROW_KIND_NONE // which of the rows YouTube shows on every load (see MediaGroup.getRowKind), kept by the pages added later

    val videos: List<Video>
        // NOTE: Don't make the collection read only
        // The collection will be filtered inside VideoGroupObjectAdapter
        get() = Collections.unmodifiableList(mVideos)

    // The title is converted to unique row id.
    fun getTitle(): String? = title

    fun setTitle(title: String?) {
        this.title = title

        // if (!TextUtils.isEmpty(title) && (mId == 0 || mId == hashCode())) {
        //    mId = title.hashCode();
        // }
    }

    fun getId(): Int = id

    fun setId(id: Int) {
        this.id = id
    }

    fun getMediaGroup(): MediaGroup? = mMediaGroup

    fun getSection(): BrowseSection? = mSection

    /**
     * By its videos shown, or the hidden ones when it shows none: a row of shorts hidden as it's made (e.g. the shorts of Home with Hide
     * Shorts) shows as one when the filters change (see refilter)
     */
    fun isShorts(): Boolean {
        val videos = if (!isEmpty()) mVideos else mAllVideos

        if (videos == null || videos.isEmpty()) {
            return false
        }

        for (i in 0 until Math.min(8, videos.size)) {
            if (!videos[i].isShorts)
                return false
        }

        return true
    }

    fun isChapters(): Boolean = !isEmpty() && mVideos!![0].isChapter

    /**
     * Group position in multi-grid fragments<br/>
     * It isn't used on other types of fragments.
     */
    fun getPosition(): Int = position

    fun setPosition(position: Int) {
        this.position = position
    }

    fun getAction(): Int = action

    fun setAction(action: Int) {
        this.action = action

        if (action == ACTION_PREPEND) {
            position = 0
        }
    }

    fun getType(): Int = if (mType != -1) mType else if (mMediaGroup != null) mMediaGroup!!.type else if (mSection != null) mSection!!.id else -1

    fun setType(type: Int) {
        mType = type
    }

    fun getReloadPageKey(): String? {
        val mediaGroup = mMediaGroup // read once: the history is written off the main thread
        return mediaGroup?.reloadPageKey
    }

    fun getNextPageKey(): String? = mMediaGroup?.nextPageKey

    /**
     * Lightweight copy (without nested videos)
     */
    fun copy(): VideoGroup {
        val videoGroup = VideoGroup()
        videoGroup.id = id
        videoGroup.title = title
        videoGroup.position = position

        return videoGroup
    }

    fun removeAllBefore(video: Video?) {
        val videos = mVideos ?: return

        removeAllBefore(videos.indexOf(video))
    }

    @Synchronized
    fun removeAllBefore(index: Int) {
        val videos = mVideos ?: return

        if (index <= 0 || index >= videos.size) {
            return
        }

        // The hidden ones before it too: they don't show again when the filters change (see refilter)
        val allVideos = mAllVideos
        if (allVideos != null) {
            val allIndex = indexOfReference(allVideos, videos[index])

            if (allIndex > 0) {
                mAllVideos = ArrayList(allVideos.subList(allIndex, allVideos.size))
            }
        }

        mVideos = videos.subList(index, videos.size)
    }

    /**
     * Remove playlist id from all videos
     */
    @Synchronized
    fun stripPlaylistInfo() {
        val videos = mVideos ?: return

        // The hidden ones too: they can show again (see refilter)
        for (video in mAllVideos ?: videos) {
            video.playlistId = null
            video.remotePlaylistId = null
        }
    }

    fun findVideoById(videoId: String?): Video? {
        val videos = mVideos ?: return null

        var result: Video? = null

        for (video in videos) {
            if (Helpers.equals(videoId, video.videoId)) {
                result = video
                break
            }
        }

        return result
    }

    @Synchronized
    fun clear() {
        val allVideos = mAllVideos
        if (allVideos != null) {
            allVideos.clear()
            mDuplicates.clear()
        }

        val videos = mVideos ?: return

        videos.clear()
    }

    fun contains(video: Video?): Boolean {
        val videos = mVideos ?: return false

        return videos.contains(video)
    }

    fun getSize(): Int {
        val videos = mVideos ?: return -1

        return videos.size
    }

    fun indexOf(video: Video?): Int {
        val videos = mVideos ?: return -1

        return videos.indexOf(video)
    }

    fun get(idx: Int): Video? {
        val videos = mVideos ?: return null

        return videos[idx]
    }

    /**
     * Taken out for good (e.g. removed from a playlist): a change of the filters doesn't show it again (see refilter)
     */
    @Synchronized
    fun remove(video: Video?) {
        if (video == null) {
            return
        }

        val videos = mVideos ?: return

        try {
            // ConcurrentModificationException fix?
            val index = videos.indexOf(video)
            val removed: Video? = if (index != -1) videos.removeAt(index) else null

            val allVideos = mAllVideos
            if (allVideos != null) {
                // The card itself, not another one of the same video
                val allIndex = if (removed != null) indexOfReference(allVideos, removed) else allVideos.indexOf(video)

                if (allIndex != -1) {
                    allVideos.removeAt(allIndex)
                }
            }
        } catch (e: UnsupportedOperationException) { // read only collection
            e.printStackTrace()
        } catch (e: ConcurrentModificationException) {
            e.printStackTrace()
        }
    }

    /**
     * The videos left out because the rows above, or this one, have them (see DuplicateFilter). Also counted as hidden.
     */
    fun getDuplicateCount(): Int = mDuplicateCount

    /**
     * Some of its videos were hidden, here or by the service (see MediaGroup.getFilteredVideoCount)
     */
    fun hasHiddenVideos(): Boolean = mHiddenVideoCount > 0

    /**
     * Every video was hidden, here or by the service (see MediaGroup.getFilteredVideoCount), and only cards without a video are left
     * (e.g. "More music" of a music row, or of "Listen again" with Hide watched videos from Home)
     */
    fun hasOnlyHiddenVideos(): Boolean {
        // Not isEmpty(): a row left with the continuation button only is one of these, dropped rather than continued (see BrowsePresenter)
        val videos = mVideos
        if (mHiddenVideoCount == 0 || videos == null || videos.isEmpty()) {
            return false
        }

        for (video in videos) {
            if (video.videoId != null) {
                return false
            }
        }

        return true
    }

    /**
     * Applies the filters of now again to every video of the group, the hidden ones too, after a change of the filters or of what they
     * read (e.g. a video watched, a channel blocked, a setting changed): the cards shown are the ones no filter hides, in their order,
     * and their marks follow the filters too. A duplicate stays hidden (see isDuplicate).
     * @param kept a video left as it is (e.g. the one the player still plays, see PlaybackPresenter): it neither shows nor goes
     * @return the cards shown before and now whose marks changed, or that got their date (see addShortsDate), or null when no filter
     * looks at the group (made of a list of cards)
     */
    @Synchronized
    fun refilter(@Nullable kept: Video?): Set<Video>? {
        val allVideos = mAllVideos ?: return null
        val videos = mVideos ?: return null

        val shown: MutableSet<Video> = Collections.newSetFromMap(IdentityHashMap())
        shown.addAll(videos)
        val marksChanged: MutableSet<Video> = Collections.newSetFromMap(IdentityHashMap())
        val result = ArrayList<Video>()
        var hiddenCount = mServiceHiddenCount

        for (video in allVideos) {
            val isShown: Boolean

            if (mDuplicates.contains(video)) {
                isShown = false
            } else if (kept != null && kept == video) {
                isShown = shown.contains(video)
            } else {
                val marks = getMarks(video)
                val isDateAdded = video.isDateAdded
                // Looked up since the card was added (e.g. Shorts date turned on, see HiddenVideoResolver.resolveShown)
                addShortsDate(video)
                clearMarks(video)
                isShown = !isFiltered(video)

                if (isShown && shown.contains(video) && (getMarks(video) != marks || video.isDateAdded != isDateAdded)) {
                    marksChanged.add(video)
                }
            }

            if (isShown) {
                result.add(video)
            } else if (video.videoId != null) {
                hiddenCount++
            }
        }

        mVideos = result
        mHiddenVideoCount = hiddenCount
        hideCategoryRowIfNeeded()

        // After the row: a row the categories hide shows none of them
        mIsShownAgain = false

        for (video in result) {
            if (!shown.contains(video)) {
                mIsShownAgain = true
                break
            }
        }

        return marksChanged
    }

    /**
     * Every mark a filter puts on a card (see isFiltered), to tell when they change
     */
    private fun getMarks(video: Video): Long {
        val flags: Int = (if (video.isCollaboration) 1 else 0) or (if (video.isInWatchLater) 1 shl 1 else 0) or (if (video.isShowMarked) 1 shl 2 else 0) or
                (if (video.isMembersMarked) 1 shl 3 else 0) or (if (video.isStreamedMarked) 1 shl 4 else 0) or (if (video.isLiveMarked) 1 shl 5 else 0) or
                (if (video.isTopChannelMarked) 1 shl 6 else 0) or (if (video.isExploreTopicMarked) 1 shl 7 else 0)

        return (video.categoryMarks.toLong() shl 32) or ((video.aiMarkList and 0xFFFFFF).toLong() shl 8) or flags.toLong()
    }

    /**
     * Takes off every mark a filter puts on a card: the filters put back the ones of now (see refilter)
     */
    private fun clearMarks(video: Video) {
        video.aiMarkList = -1
        video.isCollaboration = false
        video.isInWatchLater = false
        video.isShowMarked = false
        video.isMembersMarked = false
        video.isStreamedMarked = false
        video.isLiveMarked = false
        video.isTopChannelMarked = false
        video.isExploreTopicMarked = false
        video.categoryMarks = 0
    }

    /**
     * The whole row goes when VideoCategoryManager hides it (see isCategoryRowHidden): its cards are hidden ones then.
     * Applied again with the filters (see refilter).
     */
    @Synchronized
    fun hideCategoryRowIfNeeded() {
        mIsCategoryRowHidden = isCategoryRowHidden()

        val videos = mVideos
        if (videos == null || videos.isEmpty() || !mIsCategoryRowHidden) {
            return
        }

        for (video in videos) {
            if (video.videoId != null) {
                mHiddenVideoCount++
            }
        }

        mVideos = ArrayList()
    }

    /**
     * The row is about a topic the categories hide, or they left it a single video or none (see VideoCategoryManager.isRowHidden).
     * Its videos are the ones the service didn't leave out, as when the row is made.
     */
    private fun isCategoryRowHidden(): Boolean {
        val allVideos = mAllVideos ?: return false
        // No context before the app is initialized (GlobalPreferences)
        val context = GlobalPreferencesEntryPoint.context() ?: return false

        val manager = VideoCategoryEntryPoint.from(context)

        if (!manager.isGroupEnabled(getType())) {
            return false
        }

        val videoIds = ArrayList<String>()

        for (video in allVideos) {
            val videoId = video.videoId
            if (videoId != null && !isServiceHidden(video)) {
                videoIds.add(videoId)
            }
        }

        return manager.isRowHidden(getType(), mTopic, videoIds, mIsTopRow)
    }

    /**
     * A filter of now hides the card (see isFiltered): it goes with the filters, not for good, and shows again when they change
     * (see refilter). Not when no filter looks at the group (made of a list of cards).
     */
    @Synchronized
    fun isHiddenNow(video: Video?): Boolean =
        mAllVideos != null && video != null && !mDuplicates.contains(video) && isFiltered(video)

    /**
     * Some of its cards are hidden, of videos or not (e.g. the channels of Top channels you watch hidden with their row): they may
     * show when the filters change (see refilter)
     */
    @Synchronized
    fun hasHiddenCards(): Boolean =
        mAllVideos != null && mAllVideos!!.size > (mVideos?.size ?: 0)

    /**
     * The row shows no video: its videos are hidden, by the filters or with the whole row (see isHiddenRow). It's kept, so it shows
     * again when the filters change (see refilter).
     */
    fun showsNoVideo(): Boolean = isEmpty() || hasOnlyHiddenVideos() || isHiddenRow()

    /**
     * The last refilter showed hidden cards again: the ones the service hid weren't looked up when the group was made (see
     * HiddenVideoResolver.resolveShown)
     */
    fun isShownAgain(): Boolean = mIsShownAgain

    private fun initLookups() {
        // No context before the app is initialized (GlobalPreferences)
        val context = GlobalPreferencesEntryPoint.context()
        if (context != null) {
            mLookups = HiddenVideoResolverEntryPoint.from(context).getLookups(this)
        }
    }

    /**
     * The lookups the filters had when the group was made (see HiddenVideoResolver.getLookups), -1 when unknown
     */
    fun getLookups(): Int = mLookups

    fun setLookups(lookups: Int) {
        mLookups = lookups
    }

    /**
     * The first row of the section's load, which VideoCategoryManager lets keep a single video (see isCategoryRowHidden).
     * Set before its videos.
     */
    fun setTopRow(isTopRow: Boolean) {
        mIsTopRow = isTopRow
    }

    /**
     * A row with nothing but the continuation button at its end is empty too: it isn't shown (see MultipleRowsFragment#update)
     */
    fun isEmpty(): Boolean {
        try {
            val videos = mVideos
            return videos == null || videos.isEmpty() || (videos.size == 1 && videos[0].isContinuation())
        } catch (e: ConcurrentModificationException) {
            e.printStackTrace()
        }

        return true
    }

    @get:JvmName("isEmptyValue")
    val isEmpty: Boolean
        get() = isEmpty()

    @Synchronized
    fun add(video: Video?) {
        if (video == null) {
            return
        }

        // TODO: remove the hack someday.
        // Dirty hack for avoiding group duplication.
        // Duplicated items suddenly appeared in Home, Subscriptions and History.
        // See: VideoGroupObjectAdapter.mVideoItems
        // A hidden one too: it's kept (see mAllVideos)
        val allVideos = mAllVideos
        if (contains(video) || (allVideos != null && allVideos.contains(video))) {
            return
        }

        val size = getSize()
        add(if (size != -1) size else 0, video)
    }

    @Synchronized
    fun add(idx: Int, video: Video?) {
        if (video == null || video.isEmpty()) {
            return
        }

        addShortsDate(video)

        // Group position in multi-grid fragments
        video.groupPosition = position
        // A hidden one too: it's asked again when the filters change (see refilter)
        video.setGroup(this)

        // Before the filters, which read it: e.g. a card played to the end in the app that YouTube gives without its progress is a
        // watched one, the same when the filters are applied again (see isWatchedSuggestion)
        syncWithApp(video)

        val videos = mVideos ?: ArrayList<Video>().also { mVideos = it }

        val allVideos = mAllVideos
        if (allVideos != null) {
            // In its place among the hidden ones: before the card it's added before
            val allIdx = if (idx < videos.size) indexOfReference(allVideos, videos[idx]) else -1
            allVideos.add(if (allIdx != -1) allIdx else allVideos.size, video)
        }

        val filtered = isFiltered(video)
        // Not a hidden one: a row below may show it
        val duplicate = !filtered && isDuplicate(video)

        if (filtered || duplicate) {
            if (video.videoId != null) {
                mHiddenVideoCount++
            }

            if (duplicate) {
                mDuplicates.add(video)
            }

            return
        }

        videos.add(idx, video)
    }

    /**
     * Keep remote completion when an older local playback position exists.
     */
    private fun syncWithApp(video: Video) {
        // No context before the app is initialized (GlobalPreferences)
        val context = GlobalPreferencesEntryPoint.context() ?: return

        if (video.percentWatched == -1f) {
            val state = VideoStateServiceEntryPoint.from(context).getByVideoId(video.videoId)
            video.sync(state)
        }
    }

    /**
     * Hidden by a filter of now. Not a duplicate: that's decided once, when it's added (see isDuplicate).
     * Also marks the video, by the filters that mark instead of hiding.
     */
    private fun isFiltered(video: Video): Boolean =
        isServiceHidden(video) || isChannelBlocked(video) || isNotInterested(video) || isHiddenWithMenu(video) || isAiListed(video)
                || isHiddenCategory(video) || isOld(video) || isHiddenCollaboration(video)
                || isHiddenWatchLater(video) || isHiddenShow(video) || isHiddenMembers(video) || isHiddenStreamed(video) || isHiddenTopChannel(video)
                || isHiddenExploreTopic(video)
                || hasHiddenKeyword(video) || isWatchedSuggestion(video) || isUnsubscribedChannel(video) || isHiddenChannelGroupChannel(video)
                || isWatchedInChannelGroup(video) || isWatchedInAppHidden(video) || isHiddenOpened(video) || isOtherKind(video)

    /**
     * Only its shorts (true), only its other videos (false), or both (null, as at first), e.g. the Videos/Shorts toggle of a playlist
     * (see ChannelUploadsPresenter.toggleKind). The ones of the other kind are hidden as by a filter, and show again when it changes:
     * the group is to be filtered again then (see refilter). Told apart as everything tells them (see Video.isShorts,
     * YouTubeHelper.isShort).
     * @return it changed
     */
    @Synchronized
    fun setKind(isShorts: Boolean?): Boolean {
        if (Helpers.equals(mKind, isShorts)) {
            return false
        }

        mKind = isShorts

        return true
    }

    /**
     * Not of the kind the group shows (see setKind). A card without a video is of none: it stays.
     */
    private fun isOtherKind(video: Video): Boolean = mKind != null && video.videoId != null && video.isShorts != mKind

    /**
     * Left out by the service's Hide content filters of now (e.g. Hide Shorts from Home), by what its row found it to be when it was
     * made (see MediaItem.getContentFlags). The service left it out of the row already when it was made with the filter on: it's among
     * the items kept for a change of the filters then (see MediaGroup.getAllMediaItems).
     */
    private fun isServiceHidden(video: Video): Boolean {
        val mediaItem = video.mediaItem ?: return false
        // No context before the app is initialized (GlobalPreferences)
        if (mediaItem.contentFlags == 0 || GlobalPreferencesEntryPoint.context() == null) {
            return false
        }

        return ContentFilter.isHidden(mediaItem, mMediaGroup?.type ?: getType())
    }

    /**
     * The index of the object in the list, not of one that equals it
     */
    private fun indexOfReference(videos: List<Video>, video: Video): Int {
        for (i in videos.indices) {
            if (videos[i] === video) {
                return i
            }
        }

        return -1
    }

    private fun isChannelBlocked(video: Video): Boolean {
        // No context before the app is initialized (GlobalPreferences)
        val context = GlobalPreferencesEntryPoint.context()
        if (video.isChapter || context == null) {
            return false
        }

        if (BlockedChannelDataEntryPoint.from(context).isEmpty) {
            return false
        }

        // A card that has the channel name alone (e.g. of Home) by the channel looked up before the group is created (see HiddenVideoResolver)
        return BlockedChannelManagerEntryPoint.from(context).isBlocked(video)
    }

    /**
     * Marked "Not interested", or its channel "Don't recommend channel", in the app (see NotInterestedManager).
     * In the sections that offer them and in the player's suggestions, but not in the playlist that plays there.
     * In all of Kids: YouTube doesn't always take a video out of its Recommended, and keeps it in the other sections.
     */
    fun isNotInterested(video: Video): Boolean {
        val type = getType()

        if (!Video.isHomeLikeType(type) && type != MediaGroup.TYPE_SHORTS && type != MediaGroup.TYPE_SUGGESTIONS
            && type != MediaGroup.TYPE_KIDS_HOME
        ) {
            return false
        }

        if (type == MediaGroup.TYPE_SUGGESTIONS && video.playlistId != null) {
            return false
        }

        return NotInterestedManagerEntryPoint.from(GlobalPreferencesEntryPoint.context()).isHidden(video)
    }

    /**
     * Hidden with the Hide (local) of the context menu, from whichever section (see HiddenVideosData)
     */
    private fun isHiddenWithMenu(video: Video): Boolean {
        // No context before the app is initialized (GlobalPreferences)
        val context = GlobalPreferencesEntryPoint.context()
        if (!isHideableCard(video) || context == null) {
            return false
        }

        val data = HiddenVideosEntryPoint.from(context)

        return !data.isEmpty && data.isHidden(getHiddenVideosSection(video), video.videoId)
    }

    /**
     * The section a video is hidden in with the context menu, its row of the Unhide section (see HiddenVideosData): the sidebar
     * section, all the subscription groups as one (their sections and their rows of Home), Subscriptions for its row of Home too,
     * then search or the player's suggestions. MediaGroup.TYPE_UNDEFINED elsewhere (e.g. a playlist page, a pinned playlist, a
     * channel page), where nothing is hidden: the playlists keep the hidden videos, as SmartTube's Hide of Subscriptions left them,
     * and so does a channel page (#178). A channel pinned to the sidebar and the Channels section are sections: they hide them.
     */
    fun getHiddenVideosSection(): Int {
        if (isChannelGroup()) {
            return SectionFilterData.SECTION_CHANNEL_GROUPS
        }

        if (mAddedHomeRowType == Row.TYPE_SUBSCRIPTIONS) {
            return MediaGroup.TYPE_SUBSCRIPTIONS
        }

        val section = getSection()
        if (section != null) {
            return if (section.isPlaylist()) MediaGroup.TYPE_UNDEFINED else section.id
        }

        val sectionId = getFilterSectionId()

        // Search or the player's suggestions, otherwise none. A channel page shows all of the channel's videos, as SmartTube's Hide
        // of Subscriptions left them there.
        return if (sectionId == MediaGroup.TYPE_CHANNEL) MediaGroup.TYPE_UNDEFINED else sectionId
    }

    /**
     * The group's (see getHiddenVideosSection()), but none (MediaGroup.TYPE_UNDEFINED) for a video of the playlist playing in the
     * player's suggestions (e.g. its playlist, its mix): left alone as on a playlist page, as the other filters leave it
     * (see getFilterSectionId(Video))
     */
    fun getHiddenVideosSection(video: Video?): Int {
        val sectionId = getHiddenVideosSection()

        return if (sectionId == MediaGroup.TYPE_SUGGESTIONS && video != null && video.playlistId != null) MediaGroup.TYPE_UNDEFINED else sectionId
    }

    /**
     * Also marks the video when the marking is enabled instead of hiding. A channel card is only marked.
     */
    private fun isAiListed(video: Video): Boolean {
        val isChannel = isChannelCard(video)

        // Chapters aren't filtered, nor the cards of neither a video nor a channel (e.g. a playlist)
        if (video.isChapter || (video.videoId == null && !isChannel)) {
            return false
        }

        val section = getAiSListSection()
        val manager = AiSListEntryPoint.from(GlobalPreferencesEntryPoint.context())

        if (!manager.isSectionEnabled(section)) {
            return false
        }

        if (video.channelHandle == null) {
            // Most TV cards have only the channel name, a collaboration the names of its channels. The handles are looked up
            // by a video before the group is created (see HiddenVideoResolver). A channel card has no video: its name was seen on one.
            video.channelHandle = manager.getCachedHandle(AiSListManager.getLookupKey(video), section)
        }

        val channelHandle = video.channelHandle ?: return false

        if (isChannel) {
            video.aiMarkList = manager.getChannelMarkedList(channelHandle, section)
            return false
        }

        if (manager.isHidden(channelHandle, section)) {
            manager.onHidden(video)
            return true
        }

        video.aiMarkList = manager.getMarkedList(channelHandle, section)

        return false
    }

    /**
     * A card that opens a channel (e.g. in Top channels you watch, a channel search result or the channels of the Channels section).
     * Not a show or a playlist, which open like a channel.
     */
    private fun isChannelCard(video: Video): Boolean =
        video.videoId == null && !video.isShow && !video.isPlaylistAsChannel() && (video.isChannel() || video.hasNestedItems())

    /**
     * The categories are looked up before the group is created (see VideoCategoryManager).
     * Also marks the video with the categories set to mark instead of hiding.
     */
    private fun isHiddenCategory(video: Video): Boolean {
        val videoId = video.videoId
        // No context before the app is initialized (GlobalPreferences)
        if (video.isChapter || videoId == null || GlobalPreferencesEntryPoint.context() == null) {
            return false
        }

        val manager = VideoCategoryEntryPoint.from(GlobalPreferencesEntryPoint.context())

        if (!manager.isGroupEnabled(getType())) {
            return false
        }

        if (manager.isVideoHidden(videoId, getType())) {
            return true
        }

        video.categoryMarks = manager.getMarks(videoId, getType())

        return false
    }

    /**
     * The date of a short that comes without it, looked up before the group is created (see ShortsDateManager).
     * Before the filters: Hide old videos reads it too.
     */
    private fun addShortsDate(video: Video) {
        val videoId = video.videoId
        // No context before the app is initialized (GlobalPreferences)
        if (video.isChapter || videoId == null || GlobalPreferencesEntryPoint.context() == null) {
            return
        }

        ShortsDateManagerEntryPoint.from(GlobalPreferencesEntryPoint.context()).addDate(video)
    }

    /**
     * A channel in a subscription group, in the areas picked for them, or a subscribed channel, in the areas picked for every
     * subscribed channel (see ChannelGroupFilter). A channel card is left alone.
     */
    private fun isHiddenChannelGroupChannel(video: Video): Boolean {
        val area = getChannelGroupFilterArea()
        val subscribedArea = getSubscribedFilterArea()
        val context = GlobalPreferencesEntryPoint.context()

        // No context before the app is initialized (GlobalPreferences)
        if (video.isChapter || video.videoId == null || (area == -1 && subscribedArea == -1) || context == null) {
            return false
        }

        return (area != -1 && ChannelGroupFilterEntryPoint.from(context).isHidden(area, video.channelId, video.getAuthor()))
                || (subscribedArea != -1 && ChannelGroupFilterEntryPoint.from(context).isSubscribedHidden(subscribedArea, video.channelId, video.getAuthor()))
    }

    /**
     * Where the group is for the subscribed channels of ChannelGroupFilterData: the section, and of Home the rows YouTube recommends alone.
     * None for Recently uploaded (the subscriptions' videos), Continue watching and Watch later (the user's own), for the rows added to
     * Home, or out of the sections.
     */
    private fun getSubscribedFilterArea(): Int {
        if (mAddedHomeRowType != -1) {
            return -1
        }

        val section = getSection() ?: return -1

        val sectionId = section.id

        if (sectionId == MediaGroup.TYPE_HOME && (mRowKind == MediaGroup.ROW_KIND_RECENTLY_UPLOADED
                    || mRowKind == MediaGroup.ROW_KIND_CONTINUE_WATCHING || mRowKind == MediaGroup.ROW_KIND_WATCH_LATER)
        ) {
            return -1
        }

        return sectionId
    }

    /**
     * Where the group is for ChannelGroupFilterData: the Subscriptions row added to Home, otherwise the section.
     * None for the other rows added to Home (e.g. the row of a group would hide its own channels) or out of the sections.
     */
    private fun getChannelGroupFilterArea(): Int {
        if (mAddedHomeRowType == Row.TYPE_SUBSCRIPTIONS) {
            return ChannelGroupFilterData.AREA_HOME_SUBSCRIPTIONS_ROW
        }

        if (mAddedHomeRowType != -1) {
            return -1
        }

        return getSection()?.id ?: -1
    }

    /**
     * Watched, in the section of a subscription group or its row of Home, while the watched videos are hidden from the groups
     * (and the watched quick toggle isn't off). Watched as YouTube's card has it or as the app played it (see VideoStateService).
     * A live stream is left alone.
     */
    private fun isWatchedInChannelGroup(video: Video): Boolean {
        val context = GlobalPreferencesEntryPoint.context()
        // No context before the app is initialized (GlobalPreferences)
        if (video.isChapter || video.videoId == null || video.isLive || !isChannelGroup() || context == null
            || !ChannelGroupFilterDataEntryPoint.from(context).isWatchedHidden()
            || MediaServiceData.instance().isWatchedQuickToggleShowing()
        ) {
            return false
        }

        return video.percentWatched > WATCHED_PERCENT || getPercentWatchedInApp(video) > WATCHED_PERCENT
    }

    /**
     * Watched as the app played it (see VideoStateService), in Home or Subscriptions while Hide watched is on for it. YouTube's
     * progress is filtered before (see MediaGroupOptions of MediaServiceCore), but YouTube may still have a video played to the
     * end in the app as barely watched, or not have it at all (e.g. incognito, or history paused). A live stream is left alone.
     */
    private fun isWatchedInAppHidden(video: Video): Boolean {
        if (video.isChapter || video.videoId == null || video.isLive || !isWatchedHidden()) {
            return false
        }

        return getPercentWatchedInApp(video) > WATCHED_PERCENT
    }

    /**
     * Hide watched from Home or Subscriptions is on for the group, as MediaServiceCore applies it (see MediaGroupOptions): by the
     * group's type, so the Subscriptions row added to Home goes by Subscriptions'. Not while the watched quick toggle is off
     * (see MediaServiceData.isContentHidden).
     */
    private fun isWatchedHidden(): Boolean = when (getType()) {
        MediaGroup.TYPE_HOME -> MediaServiceData.instance().isContentHidden(MediaServiceData.CONTENT_WATCHED_HOME)
        MediaGroup.TYPE_SUBSCRIPTIONS -> MediaServiceData.instance().isContentHidden(MediaServiceData.CONTENT_WATCHED_SUBSCRIPTIONS)
        else -> false
    }

    /**
     * Has progress on it, however little, as YouTube's card has it or as the app played it (see VideoStateService), while the
     * opened videos are hidden (see OpenedVideosData) and the watched quick toggle isn't off. Only in the feeds
     * (see isOpenedVideoSection). A live stream is left alone.
     */
    private fun isHiddenOpened(video: Video): Boolean {
        val context = GlobalPreferencesEntryPoint.context()
        // No context before the app is initialized (GlobalPreferences)
        if (video.isChapter || video.videoId == null || video.isLive || context == null
            || !OpenedVideosDataEntryPoint.from(context).isHidden || !isOpenedVideoSection()
            || MediaServiceData.instance().isWatchedQuickToggleShowing()
        ) {
            return false
        }

        val state = getStateInApp(video)

        return video.percentWatched > 0 || (state != null && state.positionMs > 0)
    }

    private fun isOpenedVideoSection(): Boolean = isOpenedVideoSection(getAiSListSection(), getType())

    /**
     * The section of a subscription group (see BrowseSection.isChannelGroup) or its row added to Home
     */
    fun isChannelGroup(): Boolean =
        mAddedHomeRowType == Row.TYPE_CHANNEL_GROUP || (getSection()?.isChannelGroup() == true)

    /**
     * As the card gets it below (see Video.sync), or -1 when the app hasn't played it
     */
    private fun getPercentWatchedInApp(video: Video): Float {
        val state = getStateInApp(video) ?: return -1f

        val durationMs = if (state.durationMs != -1L) state.durationMs else video.getDurationMs()

        return if (durationMs > 0) state.positionMs / (durationMs / 100f) else -1f
    }

    /**
     * Where the app left the video when it played it, or null
     */
    private fun getStateInApp(video: Video): State? {
        // No context before the app is initialized (GlobalPreferences)
        val context = GlobalPreferencesEntryPoint.context() ?: return null

        return VideoStateServiceEntryPoint.from(context).getByVideoId(video.videoId)
    }

    /**
     * Older than the period of the Hide content setting, only in the sections picked there. A row added to Home goes by the section
     * it comes from, and the subscription groups are one (see getFilterSectionId).
     */
    private fun isOld(video: Video): Boolean {
        // No context before the app is initialized (GlobalPreferences)
        val context = GlobalPreferencesEntryPoint.context()
        if (video.isChapter || video.videoId == null || getSection() == null || context == null) {
            return false
        }

        return OldVideoFilter.isHidden(context, getFilterSectionId(), video.getSecondTitle())
    }

    /**
     * In Child mode, the card of a channel the account isn't subscribed to on a channel page (e.g. its featured channels).
     * It wouldn't open (see ChildModeManager).
     */
    private fun isUnsubscribedChannel(video: Video): Boolean {
        val isChannelCard = video.isChannel() || (video.videoId == null && video.itemType == MediaItem.TYPE_CHANNEL)

        // No context before the app is initialized (GlobalPreferences)
        val context = GlobalPreferencesEntryPoint.context()
        if (getType() != MediaGroup.TYPE_CHANNEL || !isChannelCard || context == null) {
            return false
        }

        // Child mode off: no channel is hidden, so the manager isn't needed (it isn't in the graph of every caller)
        if (!GeneralDataEntryPoint.from(context).isChildModeEnabled) {
            return false
        }

        return ChildModeEntryPoint.from(context).isHidden(video.channelId)
    }

    /**
     * A collaboration, only in the sections picked in the Collaborations setting.
     * Also marks the video when the setting marks instead of hiding, or a channel of it is excluded from the hiding. The names are looked up before the group is created (see HiddenVideoResolver).
     */
    private fun isHiddenCollaboration(video: Video): Boolean {
        val sectionId = getFilterSectionId(video)

        // No context before the app is initialized (GlobalPreferences)
        val context = GlobalPreferencesEntryPoint.context()
        if (video.isChapter || video.videoId == null || sectionId == -1 || context == null) {
            return false
        }

        val author = video.getAuthor() ?: return false

        if (!CollaborationManager.isCandidate(author)) {
            return false
        }

        val manager = CollaborationManagerEntryPoint.from(context)

        if (!manager.isEnabled(sectionId) || manager.getCachedResult(author) != true) {
            return false
        }

        if (manager.isHidden(sectionId) && !isExcludedCollaboration(video, author)) {
            return true
        }

        video.isCollaboration = true

        return false
    }

    /**
     * In the account's Watch later, only in the sections picked in the Watch later setting.
     * Also marks the video when the setting marks instead of hiding, or its channel is excluded from the hiding. The list is read before the group is created (see HiddenVideoResolver).
     * The card follows the changes made after (see refilter and WatchLaterManager.OnChanged).
     */
    private fun isHiddenWatchLater(video: Video): Boolean {
        if (!isWatchLaterCard(video) || !WatchLaterEntryPoint.from(GlobalPreferencesEntryPoint.context()).contains(video.videoId)) {
            return false
        }

        if (isHiddenInWatchLater(video)) {
            return true
        }

        video.isInWatchLater = true

        return false
    }

    /**
     * Watch later marks or hides the card: a video, in a section picked in the Watch later setting, not in the playlist itself.
     * Not a playlist card (e.g. a mix), whose video id is its first video's (see isHideableCard).
     */
    private fun isWatchLaterCard(video: Video): Boolean {
        val sectionId = getFilterSectionId(video)

        // No context before the app is initialized (GlobalPreferences)
        if (!isHideableCard(video) || sectionId == -1 || GlobalPreferencesEntryPoint.context() == null) {
            return false
        }

        if (WatchLaterManager.isWatchLaterPlaylist(this, video)) {
            return false
        }

        return WatchLaterEntryPoint.from(GlobalPreferencesEntryPoint.context()).isEnabled(sectionId)
    }

    /**
     * Hidden rather than marked, when it's in Watch later
     */
    private fun isHiddenInWatchLater(video: Video): Boolean =
        WatchLaterEntryPoint.from(GlobalPreferencesEntryPoint.context()).isHidden(getFilterSectionId(video))
                && !isExcludedChannel(FilterExclusionData.FILTER_WATCH_LATER, video)

    /**
     * A show (podcast), only in the sections picked in the Shows setting. Also marks the show when the setting marks instead of hiding.
     */
    private fun isHiddenShow(video: Video): Boolean {
        val sectionId = getFilterSectionId(video)

        // No context before the app is initialized (GlobalPreferences)
        if (!video.isShow || sectionId == -1 || GlobalPreferencesEntryPoint.context() == null) {
            return false
        }

        val data = ShowsDataEntryPoint.from(GlobalPreferencesEntryPoint.context())

        if (!data.isEnabled(sectionId)) {
            return false
        }

        if (data.isHidingEnabled(sectionId)) {
            return true
        }

        video.isShowMarked = true

        return false
    }

    /**
     * A video only the channel's members watch (see Video.membersLabel), hidden by default. Unlike the other filters, also where no
     * section is (-1, e.g. a playlist page) and in all of the player's suggestions, whatever the sections picked: a hidden one is never
     * played next (see MembersData.isHidingEnabledIn).
     * Also marks the video when the setting marks instead of hiding. Each one is remembered, hidden or not, for the next video of
     * autoplay, whose card doesn't say it (see MembersVideos).
     */
    private fun isHiddenMembers(video: Video): Boolean {
        // No context before the app is initialized (GlobalPreferences)
        if (video.isChapter || video.membersLabel == null || GlobalPreferencesEntryPoint.context() == null) {
            return false
        }

        MembersVideos.add(video.videoId)
        val sectionId = getFilterSectionId()
        val data = MembersDataEntryPoint.from(GlobalPreferencesEntryPoint.context())

        if (data.isHidingEnabledIn(sectionId)) {
            return true
        }

        video.isMembersMarked = data.isMarkingEnabledIn(sectionId)

        return false
    }

    /**
     * A live stream that ended ("Streamed 5 hours ago") or one that's live now, only in the sections picked in the Streamed or Live setting.
     * Also marks the video when the setting marks instead of hiding, or its channel is excluded from the hiding. Only the English date
     * of a stream that ended is known (see CompactInfo.isStreamed). History cards come without the date: it's looked up before the group
     * is created (see StreamedManager). A stream to come is left alone.
     */
    private fun isHiddenStreamed(video: Video): Boolean {
        val sectionId = getFilterSectionId(video)

        // No context before the app is initialized (GlobalPreferences)
        if (video.isChapter || video.videoId == null || video.isUpcoming || sectionId == -1 || GlobalPreferencesEntryPoint.context() == null) {
            return false
        }

        val data = StreamedDataEntryPoint.from(GlobalPreferencesEntryPoint.context())

        if (!data.isEnabled(sectionId) || (!video.isLive && !isStreamed(video))) {
            return false
        }

        if (data.isHidingEnabled(sectionId) && !isExcludedChannel(FilterExclusionData.FILTER_STREAMED, video)) {
            return true
        }

        if (video.isLive) {
            video.isLiveMarked = true
        } else {
            video.isStreamedMarked = true
        }

        return false
    }

    /**
     * The date on the card says it, or a lookup found it (see StreamedManager)
     */
    private fun isStreamed(video: Video): Boolean =
        CompactInfo.isStreamed(video.getSecondTitle()) || StreamedManagerEntryPoint.from(GlobalPreferencesEntryPoint.context()).isStreamed(video.videoId)

    /**
     * The channel of the video is excluded from the hiding of the filter (see FilterExclusionData): the video is marked instead
     * @param filter one of FilterExclusionData.FILTER_*
     */
    private fun isExcludedChannel(filter: Int, video: Video): Boolean =
        FilterExclusionDataEntryPoint.from(GlobalPreferencesEntryPoint.context()).isExcluded(filter, video.channelId, video.getAuthor())

    /**
     * Excluded as a whole or by one of its channels: the card only has "X and Y" (see CollaborationManager.getChannelNames)
     */
    private fun isExcludedCollaboration(video: Video, author: String): Boolean {
        if (isExcludedChannel(FilterExclusionData.FILTER_COLLABORATIONS, video)) {
            return true
        }

        val data = FilterExclusionDataEntryPoint.from(GlobalPreferencesEntryPoint.context())

        for (name in CollaborationManager.getChannelNames(author)) {
            if (data.isExcluded(FilterExclusionData.FILTER_COLLABORATIONS, null, name)) {
                return true
            }
        }

        return false
    }

    /**
     * A row of channels (e.g. Top channels you watch) or of topics (e.g. Explore more topics) that its setting hides, or a row the
     * categories hide (see hideCategoryRowIfNeeded). It isn't shown or continued.
     */
    fun isHiddenRow(): Boolean =
        getTopChannelsMode() == SectionFilterData.MODE_HIDE || getExploreTopicsMode() == SectionFilterData.MODE_HIDE || mIsCategoryRowHidden

    /**
     * A channel of a row of channels, hidden with its row. Also marks the channel when the setting marks instead of hiding.
     */
    private fun isHiddenTopChannel(video: Video): Boolean {
        val mode = getTopChannelsMode()

        if (mode == SectionFilterData.MODE_MARK) {
            video.isTopChannelMarked = true
        }

        return mode == SectionFilterData.MODE_HIDE
    }

    /**
     * The mode of the Top channels you watch setting for the row: the one picked for its section. Shown unless it's a row of channels.
     */
    private fun getTopChannelsMode(): Int {
        // No context before the app is initialized (GlobalPreferences)
        val section = getSection()
        if (!mIsChannelRow || section == null || GlobalPreferencesEntryPoint.context() == null) {
            return SectionFilterData.MODE_SHOW
        }

        return TopChannelsDataEntryPoint.from(GlobalPreferencesEntryPoint.context()).getMode(section.id)
    }

    /**
     * A topic of a row of topics, hidden with its row. Also marks the topic when the setting marks instead of hiding.
     */
    private fun isHiddenExploreTopic(video: Video): Boolean {
        val mode = getExploreTopicsMode()

        if (mode == SectionFilterData.MODE_MARK) {
            video.isExploreTopicMarked = true
        }

        return mode == SectionFilterData.MODE_HIDE
    }

    /**
     * The mode of the Explore more topics setting for the row: the one picked for its section. Shown unless it's a row of topics.
     */
    private fun getExploreTopicsMode(): Int {
        // No context before the app is initialized (GlobalPreferences)
        val section = getSection()
        if (!mIsSearchTopicRow || section == null || GlobalPreferencesEntryPoint.context() == null) {
            return SectionFilterData.MODE_SHOW
        }

        return ExploreTopicsDataEntryPoint.from(GlobalPreferencesEntryPoint.context()).getMode(section.id)
    }

    /**
     * The title has a keyword of the Hide content setting. Not in the lists the user made (e.g. history).
     */
    fun hasHiddenKeyword(video: Video): Boolean {
        // No context before the app is initialized (GlobalPreferences)
        if (video.isChapter || video.videoId == null || GlobalPreferencesEntryPoint.context() == null) {
            return false
        }

        val data = KeywordFilterDataEntryPoint.from(GlobalPreferencesEntryPoint.context())

        if (data.isEmpty || !KeywordFilter.isSupportedSection(getAiSListSection())) {
            return false
        }

        // DeArrow or Unlocalized titles might have replaced the title already
        return data.isHidden(video.title) || data.isHidden(video.deArrowTitle) || data.isHidden(video.unlocalizedTitle)
    }

    fun getAiSListSection(): Int = getAiSListSection(getType(), getSection(), mMediaGroup?.channelId)

    /**
     * The section id the Collaborations, Watch later, Shows, Members and Streamed settings know the group by
     * (see getFilterSectionId(BrowseSection, int))
     */
    fun getFilterSectionId(): Int = getFilterSectionId(getSection(), getAiSListSection())

    /**
     * The section id of the card for the Collaborations, Watch later, Shows and Streamed settings: the group's
     * (see getFilterSectionId()), but none (-1) for a video of the playlist playing in the player's suggestions (e.g. its playlist,
     * its mix), left alone as on a playlist page and as Not interested leaves it (see isNotInterested)
     */
    private fun getFilterSectionId(video: Video): Int {
        val sectionId = getFilterSectionId()

        return if (sectionId == MediaGroup.TYPE_SUGGESTIONS && video.playlistId != null && isHideableCard(video)) -1 else sectionId
    }

    /**
     * Last of the filters: a video another one hides isn't counted as shown, so a row below may show it
     */
    private fun isDuplicate(video: Video): Boolean {
        val duplicateFilter = mDuplicateFilter ?: return false
        if (!duplicateFilter.isDuplicate(video)) {
            return false
        }

        mDuplicateCount++

        return true
    }

    private fun isWatchedSuggestion(video: Video?): Boolean {
        if (video == null) {
            return false
        }

        val type = getType()

        if (type != MediaGroup.TYPE_HOME && type != MediaGroup.TYPE_SUGGESTIONS) {
            return false
        }

        if (type == MediaGroup.TYPE_HOME && getPosition() > 0) {
            return false
        }

        return video.percentWatched > 95 || video.percentWatched == Video.MIN_WATCHED_PERCENT
    }

    private fun addPage(mediaGroup: MediaGroup): Boolean {
        val allItems = if (mAllVideos != null) mediaGroup.allMediaItems else null
        val items = allItems ?: mediaGroup.mediaItems

        if (allItems == null) {
            val filteredCount = mediaGroup.filteredVideoCount
            mHiddenVideoCount += filteredCount
            mServiceHiddenCount += filteredCount
        }

        if (items == null) {
            Log.e(TAG, "MediaGroup doesn't contain media items. Title: " + mediaGroup.title)
            return false
        }

        for (item in items) {
            val video = Video.from(item)

            add(video)
        }

        return true
    }

    private fun isEmptyList(): Boolean = mVideos == null || mVideos!!.isEmpty()

    companion object {
        /**
         * Add at the end of the existing group
         */
        const val ACTION_APPEND = 0

        /**
         * Clear whole fragment and then add this group
         */
        const val ACTION_REPLACE = 1
        const val ACTION_REMOVE = 2
        const val ACTION_REMOVE_AUTHOR = 3
        const val ACTION_SYNC = 4

        /**
         * Add at the begin of the existing group
         */
        const val ACTION_PREPEND = 5
        private val TAG = VideoGroup::class.java.simpleName
        private const val WATCHED_PERCENT = 80f // as Hide watched videos from Subscriptions (see MediaGroupOptions of MediaServiceCore)

        @JvmStatic
        fun from(section: BrowseSection?): VideoGroup = from(null as MediaGroup?, section)

        @JvmStatic
        fun from(mediaGroup: MediaGroup?): VideoGroup = from(mediaGroup, null as BrowseSection?)

        @JvmStatic
        fun from(section: BrowseSection?, groupPosition: Int): VideoGroup = from(null as MediaGroup?, section, groupPosition)

        @JvmStatic
        fun from(mediaGroup: MediaGroup?, section: BrowseSection?): VideoGroup = from(mediaGroup, section, -1)

        @JvmStatic
        fun from(item: Video): VideoGroup = from(item, extractGroupPosition(item))

        @JvmStatic
        fun from(item: Video, groupPosition: Int): VideoGroup =
            from(ArrayList(Collections.singletonList(item)), null, groupPosition)

        @JvmStatic
        fun from(items: List<Video>): VideoGroup = from(items, null)

        @JvmStatic
        fun from(items: List<Video>, section: BrowseSection?): VideoGroup = from(items, section, extractGroupPosition(items))

        @JvmStatic
        fun from(items: List<Video>, section: BrowseSection?, groupPosition: Int): VideoGroup {
            val videoGroup = VideoGroup()
            // Getting topmost element. Could help when syncing multi rows fragments.
            val topItem = findTopmostItemWithGroup(items)
            val topGroup = topItem?.getGroup()
            if (topGroup != null) {
                videoGroup.id = topGroup.getId()
                videoGroup.title = topGroup.getTitle()
            }
            videoGroup.mVideos = items as MutableList<Video>
            videoGroup.position = groupPosition
            videoGroup.mSection = section

            for (item in items) {
                // Section as playlist fix. Don't change the root.
                if (item.getGroup() == null || section != null) {
                    item.setGroup(videoGroup)
                }
            }

            return videoGroup
        }

        @JvmStatic
        fun from(mediaGroup: MediaGroup?, section: BrowseSection?, groupPosition: Int): VideoGroup =
            from(mediaGroup, section, groupPosition, null)

        /**
         * @param duplicateFilter the videos of the rows above, left out of the row and of its next pages, or null to keep them
         */
        @JvmStatic
        fun from(
            mediaGroup: MediaGroup?,
            section: BrowseSection?,
            groupPosition: Int,
            duplicateFilter: DuplicateFilter?
        ): VideoGroup = from(mediaGroup, section, groupPosition, duplicateFilter, null)

        /**
         * @param duplicateFilter the videos of the rows above, left out of the row and of its next pages, or null to keep them
         * @param addedHomeRow the row of Home it is when it's one added to Home (see HomeRowsData), or null
         */
        @JvmStatic
        fun from(
            mediaGroup: MediaGroup?,
            section: BrowseSection?,
            groupPosition: Int,
            duplicateFilter: DuplicateFilter?,
            addedHomeRow: Row?
        ): VideoGroup {
            val videoGroup = VideoGroup()
            videoGroup.mSection = section
            videoGroup.position = groupPosition
            videoGroup.mVideos = ArrayList()
            videoGroup.mAllVideos = ArrayList()
            videoGroup.mMediaGroup = mediaGroup
            videoGroup.title = mediaGroup?.title ?: section?.getTitle()
            // Fix duplicated rows e.g. Shorts
            // videoGroup.mId = !TextUtils.isEmpty(videoGroup.mTitle) ? videoGroup.mTitle.hashCode() : videoGroup.hashCode();
            videoGroup.id = videoGroup.hashCode()
            videoGroup.mDuplicateFilter = duplicateFilter

            if (mediaGroup == null) {
                return videoGroup
            }

            // As the pages were looked up before the group is made (see HiddenVideoResolver)
            videoGroup.initLookups()

            // Before the items: they're marked or hidden by it
            videoGroup.mIsChannelRow = mediaGroup.isChannelRow
            videoGroup.mIsSearchTopicRow = mediaGroup.isSearchTopicRow
            videoGroup.mAddedHomeRowType = addedHomeRow?.type ?: -1
            videoGroup.mRowKind = mediaGroup.rowKind
            videoGroup.mTopic = mediaGroup.topic

            videoGroup.addPage(mediaGroup)

            return videoGroup
        }

        @JvmStatic
        fun from(baseGroup: VideoGroup, mediaGroup: MediaGroup?): VideoGroup {
            baseGroup.mMediaGroup = mediaGroup

            if (mediaGroup == null) {
                return baseGroup
            }

            // A base group made of a section alone (e.g. of a grid): its first page was looked up as it's added now
            if (baseGroup.mLookups == -1) {
                baseGroup.initLookups()
            }

            // A base group made of a section alone (e.g. of a grid) keeps its hidden videos from its first page on
            if (baseGroup.mAllVideos == null && baseGroup.isEmptyList()) {
                baseGroup.mAllVideos = ArrayList()
            }

            if (!baseGroup.addPage(mediaGroup)) {
                return baseGroup
            }

            baseGroup.action = ACTION_APPEND

            return baseGroup
        }

        @JvmStatic
        fun from(baseGroup: VideoGroup, newGroup: VideoGroup): VideoGroup {
            baseGroup.mMediaGroup = newGroup.mMediaGroup

            if (newGroup.mMediaGroup == null) {
                return baseGroup
            }

            if (newGroup.mVideos == null) {
                Log.e(TAG, "MediaGroup doesn't contain media items. Title: " + newGroup.getTitle())
                return baseGroup
            }

            for (video in newGroup.videos) {
                baseGroup.add(video)
            }

            baseGroup.action = ACTION_APPEND

            return baseGroup
        }

        @JvmStatic
        fun fromChapters(chapters: List<ChapterItem>, title: String?): VideoGroup {
            val videoGroup = VideoGroup()
            videoGroup.title = title
            videoGroup.mVideos = ArrayList()

            for (chapter in chapters) {
                val video = Video.from(chapter)

                videoGroup.add(video)
            }

            return videoGroup
        }

        /**
         * Getting topmost element. Could help when syncing multi rows fragments.
         */
        private fun findTopmostItemWithGroup(items: List<Video>): Video? {
            if (items.isEmpty()) {
                return null
            }

            for (i in items.size - 1 downTo 0) {
                val video = items[i]
                if (video.getGroup() != null) {
                    return video
                }
            }

            return items[items.size - 1] // No group. Fallback to last item then.
        }

        private fun extractGroupPosition(items: List<Video>?): Int {
            if (items == null || items.isEmpty()) {
                return -1
            }

            return extractGroupPosition(findTopmostItemWithGroup(items))
        }

        private fun extractGroupPosition(item: Video?): Int {
            var groupPosition = -1

            if (item != null) {
                groupPosition = item.groupPosition
            }

            return groupPosition
        }

        /**
         * A card the Hide of the context menu hides: a video. Not a playlist (its video id is the first video's), a show, a channel
         * or a chapter.
         */
        @JvmStatic
        fun isHideableCard(video: Video?): Boolean =
            video != null && video.videoId != null && !video.isChapter && !video.isShow && !video.isPlaylistAsChannel()
                    && video.itemType != MediaItem.TYPE_PLAYLIST && video.itemType != MediaItem.TYPE_CHANNEL

        /**
         * The feeds: Home and the sections like it, Subscriptions, the subscription groups and Notifications. Not search, Channels,
         * the channel pages, History, Watch later, the playlists, My videos or the player's suggestions.
         * @param aiSListSection the section AiSListManager knows the group by (see getAiSListSection)
         */
        @JvmStatic
        fun isOpenedVideoSection(aiSListSection: Int, groupType: Int): Boolean = when (aiSListSection) {
            AiSListFilterData.SECTION_HOME, AiSListFilterData.SECTION_SUBSCRIPTIONS, AiSListFilterData.SECTION_CHANNEL_GROUPS -> true
            else -> groupType == MediaGroup.TYPE_NOTIFICATIONS
        }

        /**
         * The section AiSListManager knows a group by. A row added to Home (see HomeRowsData) goes by the section it comes from, as
         * that section's own feed does: the Subscriptions row by its type, Subscriptions. The feed of a subscription group has no type:
         * in its own section and as a row of Home, it's the subscription groups'. (A channel's row has the type of its uploads.)
         * @param section the sidebar section of the group or null (e.g. search, a channel)
         */
        @JvmStatic
        fun getAiSListSection(groupType: Int, section: BrowseSection?, groupChannelId: String?): Int {
            if (section != null && section.isChannelGroup()) {
                return AiSListFilterData.SECTION_CHANNEL_GROUPS
            }

            if (groupType == MediaGroup.TYPE_UNDEFINED && section != null && section.id == MediaGroup.TYPE_HOME) {
                return AiSListFilterData.SECTION_CHANNEL_GROUPS
            }

            return AiSListManager.getSection(groupType, section != null, groupChannelId)
        }

        /**
         * The section id the Collaborations, Watch later, Shows, Members and Streamed settings know a group by (see SectionFilterData):
         * its sidebar section (SectionFilterData.SECTION_CHANNEL_GROUPS for the one of a subscription group), MediaGroup.TYPE_SEARCH
         * in search, MediaGroup.TYPE_CHANNEL on a channel page or MediaGroup.TYPE_SUGGESTIONS in the player's suggestions, otherwise -1
         * (e.g. a playlist page). A row added to Home goes by the section it comes from, as AiSList finds it (see getAiSListSection):
         * the Subscriptions row by Subscriptions, the row of a subscription group by the subscription groups.
         * @param aiSListSection the section AiSListManager finds for the group
         */
        @JvmStatic
        fun getFilterSectionId(section: BrowseSection?, aiSListSection: Int): Int {
            if (section != null && !section.isChannelGroup() && section.id == MediaGroup.TYPE_HOME) {
                if (aiSListSection == AiSListFilterData.SECTION_SUBSCRIPTIONS) {
                    return MediaGroup.TYPE_SUBSCRIPTIONS
                }

                if (aiSListSection == AiSListFilterData.SECTION_CHANNEL_GROUPS) {
                    return SectionFilterData.SECTION_CHANNEL_GROUPS
                }
            }

            if (section != null) {
                return if (section.isChannelGroup()) SectionFilterData.SECTION_CHANNEL_GROUPS else section.id
            }

            return when (aiSListSection) {
                AiSListFilterData.SECTION_SEARCH -> MediaGroup.TYPE_SEARCH
                AiSListManager.SECTION_CHANNEL_PAGE -> MediaGroup.TYPE_CHANNEL
                AiSListFilterData.SECTION_SUGGESTIONS -> MediaGroup.TYPE_SUGGESTIONS
                else -> -1
            }
        }
    }
}
