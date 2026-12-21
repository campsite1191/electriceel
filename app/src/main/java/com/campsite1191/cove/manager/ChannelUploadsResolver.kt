package com.campsite1191.cove.manager

import android.content.Context
import android.util.Log
import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.di.ChannelUploadsEntryPoint
import com.campsite1191.cove.di.SubscriptionsEntryPoint
import com.campsite1191.cove.util.LoadingManager
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.Job
import java.util.ArrayList
import java.util.HashSet
import java.util.LinkedHashMap
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe

/**
 * The channel of a card of the Channels section (see Video.belongsToChannelUploads), for its Open channel and Unsubscribe. The card
 * has the channel's name alone, and its row of uploads has the collaborations the channel is in, uploaded by the other channel: "World
 * of Drives Europe and World of Drives" is in the row of "World of Drives" (#147). The channel is the subscription of the name, else
 * the uploader of a video of the channel alone, else the channel of the name among the channels of a collaboration. When none of
 * them is called that, the collaboration's channels are picked from, as in the menu of a video (see VideoMenuPresenter.blockChannel).
 * Unsubscribe picks from the channels of the collaborations the channel is in whenever its uploads have one, as the player's
 * Collaborators panel does (see CollaboratorsPresenter).
 */
class ChannelUploadsResolver private constructor() {
    interface Callback {
        fun onChannelId(channelId: String?)

        /**
         * Channels of collaborations: one is picked (see CollaboratorsPresenter.pickChannel)
         */
        fun onCollaborators(collaborators: List<Video>)
    }

    /**
     * The channel, or the channels to pick it from
     */
    @VisibleForTesting
    class Result private constructor(
        @JvmField val channelId: String?,
        @JvmField val collaborators: List<Video>
    ) {
        companion object {
            @JvmStatic
            fun of(channelId: String?): Result {
                return Result(channelId, emptyList())
            }

            @JvmStatic
            fun pick(collaborators: List<Video>): Result {
                return Result(null, collaborators)
            }
        }
    }

    companion object {
        private val TAG = ChannelUploadsResolver::class.java.simpleName

        // The collaborations whose channels are read (a request each), of the first of the uploads
        private const val MAX_COLLABORATIONS = 5
        private var sResolveAction: Job? = null

        /**
         * Once the subscriptions are known (see SubscriptionsManager.resolve). A newer call takes the place of a running one.
         *
         * @param context the shown one: the loading is shown in its view (see LoadingManager)
         */
        @JvmStatic
        fun resolve(context: Context?, card: Video?, callback: Callback) {
            if (card == null) {
                return
            }

            val cardItem = card

            Coroutines.disposeActions(sResolveAction)

            if (cardItem.channelId != null) {
                callback.onChannelId(cardItem.channelId)
                return
            }

            val name = getName(cardItem)
            LoadingManager.showLoading(context, true)

            sResolveAction = SubscriptionsEntryPoint.from(context).resolve()
                .take(1)
                .flatMapConcat {
                    val channelId = findSubscribedId(SubscriptionsEntryPoint.from(context).getChannelIds(name))

                    if (channelId != null) flowOf(Result.of(channelId)) else resolveByUploads(context, cardItem, name)
                }
                .take(1)
                .onCompletion { LoadingManager.showLoading(context, false) }
                .subscribe(
                    { result -> deliver(result, callback) },
                    { error -> Log.e(TAG, String.format("Can't resolve the channel of %s: %s", name, error.message)) }
                )
        }

        /**
         * For Unsubscribe: the channels of the collaborations the card's channel is in among its uploads, it first, to pick from; the
         * channel alone (as [resolve]) when its uploads have none. Once the subscriptions are known, in place of a running call.
         *
         * @param context the shown one: the loading is shown in its view (see LoadingManager)
         */
        @JvmStatic
        fun resolveChannels(context: Context?, card: Video?, callback: Callback) {
            if (card == null) {
                return
            }

            val cardItem = card

            Coroutines.disposeActions(sResolveAction)

            val name = getName(cardItem)
            LoadingManager.showLoading(context, true)

            sResolveAction = SubscriptionsEntryPoint.from(context).resolve()
                .take(1)
                .flatMapConcat {
                    val uploads = ChannelUploadsEntryPoint.from(context!!).obtainUploadsObservable(cardItem)

                    if (uploads != null) uploads.take(1) else emptyFlow<MediaGroup>()
                }
                .flatMapConcat { group -> resolveChannels(context, group, cardItem, name) }
                .take(1)
                .onCompletion { LoadingManager.showLoading(context, false) }
                .subscribe(
                    { result -> deliver(result, callback) },
                    { error -> Log.e(TAG, String.format("Can't resolve the channels of %s: %s", name, error.message)) }
                )
        }

        private fun resolveChannels(context: Context?, group: MediaGroup, card: Video, name: String?): Flow<Result> {
            val collaborations = findCollaborations(group.mediaItems, name)
            val alone = flow { emitAll(resolveAlone(context, group, card, name)) }

            if (collaborations.isEmpty()) {
                return alone
            }

            // Read at once, kept in their order
            return flow {
                val found = coroutineScope {
                    collaborations.map { video ->
                        async {
                            YouTubeServiceManager.instance().getMediaItemService().getMetadataObserve(video)
                                .map { metadata -> listOf(Video.fromCollaborators(metadata.collaborators)) }
                                // One that can't be read leaves its channels out
                                .catch { emit(emptyList()) }
                                .toList()
                                .flatten()
                        }
                    }.awaitAll().flatten()
                }
                val channels = mergeChannels(found, name)

                if (channels.size > 1) emit(Result.pick(channels)) else emitAll(alone)
            }
        }

        /**
         * The channel alone: its own id, its subscription, else as its uploads tell it
         */
        private fun resolveAlone(context: Context?, group: MediaGroup, card: Video, name: String?): Flow<Result> {
            if (card.channelId != null) {
                return flowOf(Result.of(card.channelId))
            }

            val channelId = findSubscribedId(SubscriptionsEntryPoint.from(context).getChannelIds(name))

            return if (channelId != null) flowOf(Result.of(channelId)) else resolveByGroup(group, card, name)
        }

        private fun deliver(result: Result, callback: Callback) {
            if (result.channelId != null) {
                callback.onChannelId(result.channelId)
            } else if (result.collaborators.isNotEmpty()) {
                callback.onCollaborators(result.collaborators)
            }
        }

        /**
         * The card of the channel among the cards of the Channels section the given one is in, null when it isn't one of them
         */
        @JvmStatic
        fun findCard(card: Video?, channel: Video?): Video? {
            if (card == null || channel == null) {
                return null
            }

            if (isCardOf(card, channel)) {
                return card
            }

            val group = card.getGroup()
            val cards = group?.videos

            if (cards != null) {
                for (other in cards) {
                    if (other != null && other.belongsToChannelUploads() && isCardOf(other, channel)) {
                        return other
                    }
                }
            }

            return null
        }

        private fun isCardOf(card: Video, channel: Video): Boolean {
            return if (card.channelId != null) card.channelId == channel.channelId else CollaborationManager.isSameName(getName(card), channel.getAuthor())
        }

        /**
         * The channel's own id when the row of uploads has it, else as a video of the row tells it
         */
        private fun resolveByUploads(context: Context?, card: Video, name: String?): Flow<Result> {
            val uploads = ChannelUploadsEntryPoint.from(context!!).obtainUploadsObservable(card)

            if (uploads == null) {
                return emptyFlow()
            }

            return uploads.flatMapConcat { group -> resolveByGroup(group, card, name) }
        }

        private fun resolveByGroup(group: MediaGroup, card: Video, name: String?): Flow<Result> {
            val groupChannelId = group.channelId

            if (groupChannelId != null) {
                // Kept on the card, as before: the channel's page has it (e.g. the menu of its Subscribe). Only then: the id is a part
                // of the card's identity (see Video.hashCode).
                card.channelId = groupChannelId
                return flowOf(Result.of(groupChannelId))
            }

            val video = findVideo(group.mediaItems, name) ?: return emptyFlow()

            // A video of the channel alone: its uploader
            if (video.channelId != null && CollaborationManager.isSameName(video.author, name)) {
                return flowOf(Result.of(video.channelId))
            }

            return YouTubeServiceManager.instance().getMediaItemService().getMetadataObserve(video)
                .map { metadata -> toResult(metadata, name) }
        }

        private fun toResult(metadata: MediaItemMetadata, name: String?): Result {
            return toResult(Video.fromCollaborators(metadata.collaborators), metadata.channelId, name)
        }

        /**
         * The uploader of a video of one channel, else the channel of the name among a collaboration's, else its channels to pick from
         */
        @VisibleForTesting
        @JvmStatic
        fun toResult(collaborators: List<Video>, uploaderId: String?, name: String?): Result {
            // One channel's, e.g. a "Dan and Phil" one
            if (collaborators.isEmpty()) {
                return Result.of(uploaderId)
            }

            for (collaborator in collaborators) {
                if (CollaborationManager.isSameName(collaborator.getAuthor(), name)) {
                    return Result.of(collaborator.channelId)
                }
            }

            return Result.pick(collaborators)
        }

        /**
         * The video whose metadata tells the channel: one of the channel alone, else a collaboration the channel is in, else the first
         */
        @VisibleForTesting
        @JvmStatic
        fun findVideo(videos: List<MediaItem?>?, name: String?): MediaItem? {
            if (videos == null) {
                return null
            }

            var first: MediaItem? = null
            var collaboration: MediaItem? = null

            for (video in videos) {
                if (video == null) {
                    continue
                }

                if (CollaborationManager.isSameName(video.author, name)) {
                    return video
                }

                if (first == null) {
                    first = video
                }

                if (collaboration == null && name != null && CollaborationManager.containsName(CollaborationManager.getChannelNames(video.author), name)) {
                    collaboration = video
                }
            }

            return collaboration ?: first
        }

        /**
         * The collaborations the channel is in (its name a side of "X and Y"), one of each pair of channels, the first
         * [MAX_COLLABORATIONS] of them
         */
        @VisibleForTesting
        @JvmStatic
        fun findCollaborations(videos: List<MediaItem?>?, name: String?): List<MediaItem> {
            val collaborations = ArrayList<MediaItem>()

            if (videos == null || name == null) {
                return collaborations
            }

            val authors = HashSet<String?>()

            for (video in videos) {
                if (collaborations.size == MAX_COLLABORATIONS) {
                    break
                }

                if (video == null) {
                    continue
                }

                val author = video.author

                if (CollaborationManager.containsName(CollaborationManager.getChannelNames(author), name) && authors.add(CollaborationManager.getKey(author))) {
                    collaborations.add(video)
                }
            }

            return collaborations
        }

        /**
         * The channels of the collaborations, each once: the channel of the name first, then the others as they were found
         */
        @VisibleForTesting
        @JvmStatic
        fun mergeChannels(found: List<List<Video>>, name: String?): List<Video> {
            var channels: LinkedHashMap<String?, Video> = LinkedHashMap()

            for (collaborators in found) {
                for (channel in collaborators) {
                    if (CollaborationManager.isSameName(channel.getAuthor(), name) && !channels.containsKey(channel.channelId)) {
                        val first = LinkedHashMap<String?, Video>()
                        first[channel.channelId] = channel
                        first.putAll(channels)
                        channels = first
                    } else if (!channels.containsKey(channel.channelId)) {
                        channels[channel.channelId] = channel
                    }
                }
            }

            return ArrayList(channels.values)
        }

        /**
         * The one subscribed channel of the name: two of one name tell neither
         */
        @VisibleForTesting
        @JvmStatic
        fun findSubscribedId(channelIds: Collection<String>): String? {
            return if (channelIds.size == 1) channelIds.iterator().next() else null
        }

        private fun getName(card: Video): String? {
            return Helpers.firstNonNull(card.getAuthor(), card.getTitle())
        }
    }
}
