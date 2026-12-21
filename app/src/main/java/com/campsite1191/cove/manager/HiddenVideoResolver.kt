package com.campsite1191.cove.manager

import android.content.Context
import android.util.Log
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.model.BrowseSection
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.config.prefs.ChannelGroupFilterData
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.config.prefs.MembersData
import com.campsite1191.cove.di.AiSListEntryPoint
import com.campsite1191.cove.di.SubscriptionsEntryPoint
import com.campsite1191.cove.di.VideoCategoryEntryPoint
import com.campsite1191.cove.di.WatchLaterEntryPoint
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
import com.campsite1191.cove.util.coroutines.Coroutines.concatMapEager
import java.util.IdentityHashMap

/**
 * Holds each emission until what hides its videos after a lookup is known: the channel handles of AiSList,
 * the collaborations and Watch later, in the sections they apply to. The groups are then built without those videos (see VideoGroup),
 * so a hidden video never appears first and vanishes after. The categories of Home are held the same way (see VideoCategoryManager).<br></br>
 * The dates of shorts are held too (see ShortsDateManager): the card never gets its date after it's shown, and Hide old videos reads it.
 * So are the live streams that ended in History (see StreamedManager): its cards come without the date that tells them.
 * So are the channels of the cards that have their name alone, everywhere, while a channel is blocked with its id (see BlockedChannelManager).<br></br>
 * So are the cards with a members' video while Member videos hides them, until the account's memberships are read (see MembershipManager).<br></br>
 * So are the cards of a section that hides the subscribed channels or the channels of the subscription groups, until the subscriptions
 * are known (see SubscriptionsManager): a card with the name alone is told by them.<br></br>
 * A failed lookup doesn't hold the group back: its videos are shown.
 */
class HiddenVideoResolver {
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

        /**
         * @param section the sidebar section of the groups built from the emission or null (e.g. search, a channel)
         */
        @JvmStatic
        fun resolveGroups(
            context: Context?,
            groups: Flow<List<MediaGroup>>,
            section: BrowseSection?
        ): Flow<List<MediaGroup>> {
            return groups.concatMapEager(MAX_RESOLVING_EMISSIONS) { mediaGroups ->
                resolve(context, mediaGroups, section).map { mediaGroups }
            }
        }

        /**
         * @param section the sidebar section of the group built from the emission or null (e.g. search, a channel)
         */
        @JvmStatic
        fun resolveGroup(
            context: Context?,
            group: Flow<MediaGroup>,
            section: BrowseSection?
        ): Flow<MediaGroup> {
            return group.flatMapConcat { mediaGroup -> resolve(context, listOf(mediaGroup), section).map { mediaGroup } }
        }

        /**
         * One value once all of them got one, as the old zip: an error of one stops the others.
         */
        private fun waitAll(vararg sources: Flow<*>): Flow<Boolean> {
            return flow {
                coroutineScope {
                    sources.map { source -> async { source.first() } }.awaitAll()
                }

                emit(true)
            }
        }

        private fun resolve(context: Context?, mediaGroups: List<MediaGroup>?, section: BrowseSection?): Flow<Boolean> {
            // No context before the app is initialized (GlobalPreferences)
            if (context == null || mediaGroups == null) {
                return flowOf(true)
            }

            val aiSListManager = AiSListEntryPoint.from(context)
            val collaborationManager = CollaborationManager.instance(context)
            val watchLaterManager = WatchLaterEntryPoint.from(context)
            val streamedManager = StreamedManager.instance(context)
            val blockedChannelManager = BlockedChannelManager.instance(context)
            // Blocked channels are hidden from every group
            val isBlockedChannelLookedUp = blockedChannelManager.isEnabled()
            val videoIdByKey = LinkedHashMap<String, String>()
            val authors = LinkedHashSet<String>()
            val streamedIds = LinkedHashSet<String>()
            val blockedCandidates = ArrayList<Video>()
            var isAiSListUsed = false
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

                isAiSListUsed = isAiSListUsed || isAiSListEnabled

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
                    }

                    if ((isAiSListEnabled && video.channelHandle == null) || isBlockedCandidate) {
                        val key = AiSListManager.getLookupKey(video)

                        if (key != null && !videoIdByKey.containsKey(key)) {
                            videoIdByKey[key] = videoId
                        }
                    }

                    val author = if (isCollaborationEnabled) video.getAuthor() else null

                    if (author != null && CollaborationManager.isCandidate(author)) {
                        authors.add(author)
                    }

                    if (isStreamedLookedUp && StreamedManager.isCandidate(video)) {
                        streamedIds.add(videoId)
                    }
                }
            }

            val shortsDates = ShortsDateManager.instance(context).resolve(mediaGroups)
            val streamed = streamedManager.resolve(streamedIds)
            val membershipManager = MembershipManager.instance(context)
            // Hidden members' videos appear when the account is a member (see MembersData.onMembershipsRead)
            val memberships =
                if (membershipManager.isNeededFor(mediaGroups)) membershipManager.resolve() else flowOf(true)
            val subscriptions = if (isSubscriptionsNeeded(context, section)) {
                SubscriptionsEntryPoint.from(context).resolve()
            } else {
                flowOf(true)
            }

            if (!isAiSListUsed && authors.isEmpty() && !isWatchLaterEnabled && blockedCandidates.isEmpty()) {
                return waitAll(shortsDates, streamed, memberships, subscriptions)
            }

            return waitAll(
                // Known handles are checked against the lists too, e.g. at the first start
                if (isAiSListUsed) aiSListManager.awaitLists() else flowOf(true),
                // The cards that might be of a blocked channel are told once the ids of their names are known
                aiSListManager.resolveHandles(videoIdByKey).flatMapConcat { blockedChannelManager.resolve(blockedCandidates) },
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
         * The lookups the filters of now need for the group's videos (see resolve), LOOKUP_* bits. A group made before a filter was turned
         * on didn't have its videos looked up for it: they are when the filters are applied again (see resolveShown).
         */
        @JvmStatic
        fun getLookups(context: Context?, group: VideoGroup): Int {
            // No context before the app is initialized (GlobalPreferences): as in Java, a group is only looked up with one
            val appContext = context!!
            val aiSListSection = group.getAiSListSection()
            val filterSectionId = group.getFilterSectionId()
            var lookups = 0

            if (AiSListEntryPoint.from(appContext).isSectionEnabled(aiSListSection)) {
                lookups = lookups or LOOKUP_AISLIST
            }

            if (filterSectionId != -1 && CollaborationManager.instance(appContext).isEnabled(filterSectionId)) {
                lookups = lookups or LOOKUP_COLLABORATIONS
            }

            if (filterSectionId != -1 && WatchLaterEntryPoint.from(appContext).isEnabled(filterSectionId)) {
                lookups = lookups or LOOKUP_WATCH_LATER
            }

            if (filterSectionId != -1 && StreamedManager.instance(appContext).isLookedUp(filterSectionId)) {
                lookups = lookups or LOOKUP_STREAMED
            }

            if (BlockedChannelManager.instance(appContext).isEnabled()) {
                lookups = lookups or LOOKUP_BLOCKED_CHANNELS
            }

            if (isSubscriptionsNeeded(appContext, group.getSection())) {
                lookups = lookups or LOOKUP_SUBSCRIPTIONS
            }

            if (MembersData.instance(appContext).getMode() == SectionFilterData.MODE_HIDE) {
                lookups = lookups or LOOKUP_MEMBERSHIPS
            }

            if (MainUIData.instance(appContext).isShortsDateEnabled()) {
                lookups = lookups or LOOKUP_SHORTS_DATES
            }

            if (VideoCategoryEntryPoint.from(appContext).isGroupEnabled(group.getType())) {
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
        @JvmStatic
        fun resolveShown(context: Context?, groups: List<VideoGroup>): Flow<Unit> {
            // No context before the app is initialized (GlobalPreferences): as in Java, the shown cards are only looked up with one
            val appContext = context!!
            // By the sidebar section of the groups (null: e.g. search, a channel), as they're resolved when they're made
            val bySection = IdentityHashMap<BrowseSection?, MutableList<MediaGroup>>()

            for (group in groups) {
                val mediaGroups = bySection[group.getSection()]
                    ?: ArrayList<MediaGroup>().also { bySection[group.getSection()] = it }

                mediaGroups.add(ShownGroup(group))
            }

            return flow {
                // Started off the main thread, as the lookups of a load are
                withContext(Dispatchers.IO) {
                    coroutineScope {
                        for ((section, mediaGroups) in bySection.entries) {
                            // Not null for a group: the manager only gives none for no groups
                            val categorized = VideoCategoryEntryPoint.from(appContext)
                                .resolveGroups(flowOf(mediaGroups))!!

                            async {
                                try {
                                    resolveGroups(appContext, categorized, section).collect { }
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
            private val mPage: MediaGroup? = group.getMediaGroup()
            private val mItems = ArrayList<MediaItem>()
            private val mType: Int

            init {
                mType = mPage?.type ?: group.getType()

                for (video in group.videos) {
                    val mediaItem = video.mediaItem

                    if (mediaItem != null) {
                        mItems.add(mediaItem)
                    }
                }
            }

            override val type: Int
                get() = mType

            override val mediaItems: List<MediaItem?>?
                get() = mItems

            override val title: String?
                get() = mPage?.title

            override val channelId: String?
                get() = mPage?.channelId

            override val params: String?
                get() = mPage?.params

            override val reloadPageKey: String?
                get() = null

            override val nextPageKey: String?
                get() = null

            override val channelUrl: String?
                get() = mPage?.channelUrl

            override fun isEmpty(): Boolean {
                return mItems.isEmpty()
            }

            override val topic: Int
                get() = mPage?.topic ?: MediaGroup.TOPIC_NONE

            override val isChannelRow: Boolean
                get() = mPage?.isChannelRow == true

            override val isSearchTopicRow: Boolean
                get() = mPage?.isSearchTopicRow == true

            override val rowKind: Int
                get() = mPage?.rowKind ?: MediaGroup.ROW_KIND_NONE

            override val filteredVideoCount: Int
                get() = 0
        }

        /**
         * The section hides the subscribed channels, or the channels of the subscription groups: a card with the name alone is of a group's
         * channel by the id of the subscribed channel of the name (see ChannelGroupServiceWrapper.containsChannel)
         */
        private fun isSubscriptionsNeeded(context: Context, section: BrowseSection?): Boolean {
            if (section == null) {
                return false
            }

            val data = ChannelGroupFilterData.instance(context)
            val sectionId = section.id

            return data.isSubscribedHidden(sectionId) || data.isHidden(sectionId) ||
                (sectionId == MediaGroup.TYPE_HOME && data.isHidden(ChannelGroupFilterData.AREA_HOME_SUBSCRIPTIONS_ROW))
        }
    }
}
