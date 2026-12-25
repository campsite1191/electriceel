package com.campsite1191.cove.manager

import android.content.Context
import android.util.Log
import com.campsite1191.cove.config.prefs.ChannelGroupFilterData
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.config.prefs.MembersData
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.di.AiSListEntryPoint
import com.campsite1191.cove.di.BlockedChannelManagerEntryPoint
import com.campsite1191.cove.di.MainUIDataEntryPoint
import com.campsite1191.cove.di.ShownVideoFilterEntryPoint
import com.campsite1191.cove.di.SubscriptionsEntryPoint
import com.campsite1191.cove.di.VideoCategoryEntryPoint
import com.campsite1191.cove.di.WatchLaterEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.model.BrowseSection
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.util.coroutines.Coroutines.concatMapEager
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.IdentityHashMap
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Holds each emission until the lookups of its hiding filters are known: AiSList channel handles where a list can hide,
 * the collaborations and Watch later, in the sections they apply to. Mark-only AiSList handles are looked up in the background and
 * their marks are applied when ready. The categories of Home are held the same way (see VideoCategoryManager).<br></br>
 * The dates of shorts are held too (see ShortsDateManager): the card never gets its date after it's shown, and Hide old videos reads it.
 * So are the live streams that ended in History (see StreamedManager): its cards come without the date that tells them.
 * So are the channels of the cards that have their name alone, everywhere, while a channel is blocked with its id (see BlockedChannelManager).<br></br>
 * So are the cards with a members' video while Member videos hides them, until the account's memberships are read (see MembershipManager).<br></br>
 * So are the cards of a section that hides the subscribed channels or the channels of the subscription groups, until the subscriptions
 * are known (see SubscriptionsManager): a card with the name alone is told by them.<br></br>
 * A failed lookup doesn't hold the group back: its videos are shown.
 */
@Singleton
class HiddenVideoResolver @Inject constructor(
    @ApplicationContext private val context: Context,
    private val streamedManager: StreamedManager,
    private val shortsDateManager: ShortsDateManager,
    private val membershipManager: MembershipManager,
    private val collaborationManager: CollaborationManager,
    // Lazy: the app preferences reach the media service manager, which needs this resolver, and the members' data reads
    // the app preferences
    private val membersData: Lazy<MembersData>,
    // Provided, not injected: the app preferences reach the media service manager, which needs this resolver, so a direct
    // dependency would cycle back to the channel group filter data.
    private val channelGroupFilterData: Provider<ChannelGroupFilterData>
) {
    companion object {
        private val TAG: String = HiddenVideoResolver::class.java.simpleName

        // The lookups of an emission start while the one before is still held, they come out in their order.
        // More at once would crowd the requests of the rows being filled (see GroupFiller).
        const val MAX_RESOLVING_EMISSIONS = 2

        // What the filters look up for a group (see getLookups)
        private const val LOOKUP_AISLIST = 1
        private const val LOOKUP_COLLABORATIONS = 1 shl 1
        private const val LOOKUP_WATCH_LATER = 1 shl 2
        private const val LOOKUP_STREAMED = 1 shl 3
        private const val LOOKUP_BLOCKED_CHANNELS = 1 shl 4
        private const val LOOKUP_SUBSCRIPTIONS = 1 shl 5
        private const val LOOKUP_MEMBERSHIPS = 1 shl 6
        private const val LOOKUP_SHORTS_DATES = 1 shl 7
        private const val LOOKUP_CATEGORIES = 1 shl 8
    }

    /**
     * @param section the sidebar section of the groups built from the emission or null (e.g. search, a channel)
     */
    fun resolveGroups(
        groups: Flow<List<MediaGroup>>,
        section: BrowseSection?
    ): Flow<List<MediaGroup>> = groups.concatMapEager(MAX_RESOLVING_EMISSIONS) { mediaGroups ->
        resolve(mediaGroups, section).map { mediaGroups }
    }

    /**
     * @param section the sidebar section of the group built from the emission or null (e.g. search, a channel)
     */
    fun resolveGroup(
        group: Flow<MediaGroup>,
        section: BrowseSection?
    ): Flow<MediaGroup> = group.flatMapConcat { mediaGroup -> resolve(listOf(mediaGroup), section).map { mediaGroup } }

    /**
     * One value once all of them got one, as the old zip: an error of one stops the others.
     */
    private fun waitAll(vararg sources: Flow<*>): Flow<Boolean> = flow {
        coroutineScope {
            sources.map { source -> async { source.first() } }.awaitAll()
        }

        emit(true)
    }

    private fun resolve(mediaGroups: List<MediaGroup>?, section: BrowseSection?): Flow<Boolean> {
        if (mediaGroups == null) {
            return flowOf(true)
        }

        val aiSListManager = AiSListEntryPoint.from(context)
        val watchLaterManager = WatchLaterEntryPoint.from(context)
        val blockedChannelManager = BlockedChannelManagerEntryPoint.from(context)
        // Blocked channels are hidden from every group
        val isBlockedChannelLookedUp = blockedChannelManager.isEnabled()
        val blockingVideoIdByKey = LinkedHashMap<String, String>()
        val markingVideoIdByKey = LinkedHashMap<String, String>()
        val authors = LinkedHashSet<String>()
        val streamedIds = LinkedHashSet<String>()
        val blockedCandidates = ArrayList<Video>()
        var isAiSListMarking = false
        var isWatchLaterEnabled = false

        for (mediaGroup in mediaGroups) {
            if (mediaGroup == null) {
                continue
            }

            val mediaItems = mediaGroup.mediaItems ?: continue

            // The sections VideoGroup finds for the group
            val aiSListSection = VideoGroup.getAiSListSection(mediaGroup.type, section, mediaGroup.channelId)
            val filterSectionId = VideoGroup.getFilterSectionId(section, aiSListSection)
            val isAiSListEnabled = aiSListManager.isSectionEnabled(aiSListSection)
            val isCollaborationEnabled = filterSectionId != -1 && collaborationManager.isEnabled(filterSectionId)
            isWatchLaterEnabled = isWatchLaterEnabled || (filterSectionId != -1 && watchLaterManager.isEnabled(filterSectionId))
            val isStreamedLookedUp = filterSectionId != -1 && streamedManager.isLookedUp(filterSectionId)

            if (!isAiSListEnabled && !isCollaborationEnabled && !isStreamedLookedUp && !isBlockedChannelLookedUp) {
                continue
            }

            isAiSListMarking = isAiSListMarking || isAiSListEnabled

            for (item in mediaItems) {
                // The card as the group sees it: the same channel name
                val video = Video.from(item) ?: continue

                // A channel card has no video to look up by: it uses the handles its name got on videos (see VideoGroup)
                val videoId = video.videoId ?: continue

                // The name is looked up for the blocked channels too, AiSList left off: it neither marks nor hides then (see VideoGroup).
                // A collaboration's too when the card has its uploader's id: any of its channels may be the blocked one.
                val isBlockedCandidate = isBlockedChannelLookedUp &&
                    (BlockedChannelManager.isCandidate(video) || BlockedChannelManager.isCollaborationCandidate(video))

                if (isBlockedCandidate) {
                    blockedCandidates.add(video)
                    val key = AiSListManager.getLookupKey(video)

                    if (key != null && !blockingVideoIdByKey.containsKey(key)) {
                        blockingVideoIdByKey[key] = videoId
                    }
                }

                if (isAiSListEnabled && video.channelHandle == null) {
                    val key = AiSListManager.getLookupKey(video)

                    if (key != null && !markingVideoIdByKey.containsKey(key)) {
                        markingVideoIdByKey[key] = videoId
                    }
                }

                val author = if (isCollaborationEnabled) video.displayAuthor() else null

                if (author != null && CollaborationManager.isCandidate(author)) {
                    authors.add(author)
                }

                if (isStreamedLookedUp && StreamedManager.isCandidate(video)) {
                    streamedIds.add(videoId)
                }
            }
        }

        val shortsDates = shortsDateManager.resolve(mediaGroups)
        val streamed = streamedManager.resolve(streamedIds)
        // Hidden members' videos appear when the account is a member (see MembersData.onMembershipsRead)
        val memberships =
            if (membershipManager.isNeededFor(mediaGroups)) membershipManager.resolve() else flowOf(true)
        val subscriptions = if (isSubscriptionsNeeded(section)) {
            SubscriptionsEntryPoint.from(context).resolve()
        } else {
            flowOf(true)
        }

        if (isAiSListMarking) {
            resolveAiSListMarks(aiSListManager, markingVideoIdByKey)
        }

        if (authors.isEmpty() && !isWatchLaterEnabled && blockedCandidates.isEmpty()) {
            return waitAll(shortsDates, streamed, memberships, subscriptions)
        }

        return waitAll(
            // The cards that might be of a blocked channel are told once the ids of their names are known
            aiSListManager.resolveHandles(blockingVideoIdByKey).flatMapConcat { blockedChannelManager.resolve(blockedCandidates) },
            collaborationManager.resolve(authors),
            if (isWatchLaterEnabled) watchLaterManager.resolve() else flowOf(true),
            shortsDates,
            streamed,
            memberships,
            subscriptions
        )
            // Show the videos rather than nothing
            .catch { error ->
                Log.e(TAG, String.format("Can't resolve the hidden videos: %s", error.message))
                emit(true)
            }
    }

    /**
     * Waits for the lists and channel handles needed to mark videos, then reapplies filters to shown cards so their markers appear.
     */
    private fun resolveAiSListMarks(aiSListManager: AiSListManager, videoIdByKey: Map<String, String>) {
        waitAll(aiSListManager.awaitLists(), aiSListManager.resolveHandles(videoIdByKey)).subscribe(
            { ShownVideoFilterEntryPoint.from(context).apply() },
            { error -> Log.e(TAG, String.format("Can't resolve AiSList marks: %s", error.message)) }
        )
    }

    /**
     * The lookups the filters of now need for the group's videos (see resolve), LOOKUP_* bits. A group made before a filter that needs a lookup was turned on didn't have its videos looked up for it: they are when the filters are applied again (see resolveShown).
     */
    fun getLookups(group: VideoGroup): Int {
        val aiSListSection = group.aiSListSection
        val filterSectionId = group.filterSectionId
        var lookups = 0

        if (AiSListEntryPoint.from(context).isSectionEnabled(aiSListSection)) {
            lookups = lookups or LOOKUP_AISLIST
        }

        if (filterSectionId != -1 && collaborationManager.isEnabled(filterSectionId)) {
            lookups = lookups or LOOKUP_COLLABORATIONS
        }

        if (filterSectionId != -1 && WatchLaterEntryPoint.from(context).isEnabled(filterSectionId)) {
            lookups = lookups or LOOKUP_WATCH_LATER
        }

        if (filterSectionId != -1 && streamedManager.isLookedUp(filterSectionId)) {
            lookups = lookups or LOOKUP_STREAMED
        }

        if (BlockedChannelManagerEntryPoint.from(context).isEnabled()) {
            lookups = lookups or LOOKUP_BLOCKED_CHANNELS
        }

        if (isSubscriptionsNeeded(group.section)) {
            lookups = lookups or LOOKUP_SUBSCRIPTIONS
        }

        if (membersData.get().mode == SectionFilterData.MODE_HIDE) {
            lookups = lookups or LOOKUP_MEMBERSHIPS
        }

        if (MainUIDataEntryPoint.from(context).isShortsDateEnabled) {
            lookups = lookups or LOOKUP_SHORTS_DATES
        }

        if (VideoCategoryEntryPoint.from(context).isGroupEnabled(group.type)) {
            lookups = lookups or LOOKUP_CATEGORIES
        }

        return lookups
    }

    /**
     * Looks up what the filters need for the cards shown of groups already made, as the pages they came in are (see resolve and
     * VideoCategoryManager.resolveGroups): e.g. after a filter that needs a lookup was turned on (see getLookups), or after hidden
     * cards showed again. A hidden card is looked up when it shows. The ones known already aren't asked again.
     * Completes on the main thread once they're known, also when a lookup fails.
     */
    fun resolveShown(groups: List<VideoGroup>): Flow<Unit> {
        // By the sidebar section of the groups (null: e.g. search, a channel), as they're resolved when they're made
        val bySection = IdentityHashMap<BrowseSection?, MutableList<MediaGroup>>()

        for (group in groups) {
            val mediaGroups = bySection[group.section]
                ?: ArrayList<MediaGroup>().also { bySection[group.section] = it }

            mediaGroups.add(ShownGroup(group))
        }

        return flow {
            // Started off the main thread, as the lookups of a load are
            withContext(Dispatchers.IO) {
                coroutineScope {
                    for ((section, mediaGroups) in bySection.entries) {
                        // Not null for a group: the manager only gives none for no groups
                        val categorized = requireNotNull(VideoCategoryEntryPoint.from(context)
                            .resolveGroups(flowOf(mediaGroups)))

                        async {
                            try {
                                resolveGroups(categorized, section).collect { }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Throwable) {
                                // Applied with what's known
                            }
                        }
                    }
                }
            }

            emit(Unit)
        }
    }

    /**
     * The cards shown of a group already made, as the page they came in (see resolveShown)
     */
    private class ShownGroup(group: VideoGroup) : MediaGroup {
        private val page: MediaGroup? = group.mediaGroup
        private val items = ArrayList<MediaItem>()
        private val groupType: Int

        init {
            groupType = page?.type ?: group.type

            for (video in group.videos) {
                val mediaItem = video.mediaItem

                if (mediaItem != null) {
                    items.add(mediaItem)
                }
            }
        }

        override val type: Int
            get() = groupType

        override val mediaItems: List<MediaItem?>?
            get() = items

        override val title: String?
            get() = page?.title

        override val channelId: String?
            get() = page?.channelId

        override val params: String?
            get() = page?.params

        override val reloadPageKey: String?
            get() = null

        override val nextPageKey: String?
            get() = null

        override val channelUrl: String?
            get() = page?.channelUrl

        override fun isEmpty(): Boolean = items.isEmpty()

        override val topic: Int
            get() = page?.topic ?: MediaGroup.TOPIC_NONE

        override val isChannelRow: Boolean
            get() = page?.isChannelRow == true

        override val isSearchTopicRow: Boolean
            get() = page?.isSearchTopicRow == true

        override val rowKind: Int
            get() = page?.rowKind ?: MediaGroup.ROW_KIND_NONE

        override val filteredVideoCount: Int
            get() = 0
    }

    /**
     * The section hides the subscribed channels, or the channels of the subscription groups: a card with the name alone is of a group's
     * channel by the id of the subscribed channel of the name (see ChannelGroupServiceWrapper.containsChannel)
     */
    private fun isSubscriptionsNeeded(section: BrowseSection?): Boolean {
        if (section == null) {
            return false
        }

        val data = channelGroupFilterData.get()
        val sectionId = section.id

        return data.isSubscribedHidden(sectionId) || data.isHidden(sectionId) ||
            (sectionId == MediaGroup.TYPE_HOME && data.isHidden(ChannelGroupFilterData.AREA_HOME_SUBSCRIPTIONS_ROW))
    }
}
