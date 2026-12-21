package com.campsite1191.cove.manager

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.cacheIn
import com.campsite1191.cove.di.AiSListEntryPoint
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.config.prefs.BlockedChannelData
import com.campsite1191.cove.util.ErrorMessages
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import java.util.ArrayList
import java.util.LinkedHashMap
import java.util.LinkedHashSet
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * Finds the channel of the cards that come with its name alone (most of Home's), so that a channel blocked with its id is matched
 * by it there too (see BlockedChannelData).<br></br>
 * Their names are looked up as AiSList's are, whether its lists are on or not (see AiSListManager.resolveHandles): the cards of a
 * renamed channel are found by the id their new name has. A name can be two channels', so a card that would be hidden is then
 * looked up by its video (a watch-next request), before it's shown (see HiddenVideoResolver). Only while a channel is blocked
 * with its id.<br></br>
 * A failed lookup hides the card by its name, as before the ids.<br></br>
 * A collaboration ("X and Y") goes when any of its channels is blocked (e.g. from the Collaborators panel, see CollaboratorsPresenter):
 * by the ids its video was found to have, otherwise by the ones its name was.
 */
class BlockedChannelManager private constructor(context: Context) {
    // The app context: the singleton outlives one in the tests, which make a new application per test
    private var mContext: Context = context

    // The service's map may hold null channel ids, which the Java-visible Map<String, String> allows: the types are erased
    @Suppress("UNCHECKED_CAST")
    private var mLookup: AiSListManager.HandleLookup = AiSListManager.HandleLookup { videoId ->
        YouTubeServiceManager.instance().getMediaItemService().getChannelHandlesObserve(videoId) as Flow<Map<String, String>>
    }

    // Video id -> its channels' ids or nulls, the uploader's first: one per channel of a collaboration. Access order, so the least
    // recently seen video goes first.
    private val mChannelIdsByVideoId: LinkedHashMap<String, List<String>> =
        object : LinkedHashMap<String, List<String>>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<String>>?): Boolean {
                return size > MAX_VIDEOS
            }
        }
    private val mRunningLookups = ConcurrentHashMap<String, Flow<Map<String, String>>>() // see lookUp
    private val mScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /**
     * The cards without a channel id are looked up: a channel is blocked with its id
     */
    fun isEnabled(): Boolean {
        return getData().hasChannelIds()
    }

    /**
     * Holds until the cards that would be hidden are known by their video (see HiddenVideoResolver), once the channel ids
     * of their names are (see AiSListManager.resolveHandles). Completes once every lookup is done, the failed ones too.
     */
    fun resolve(videos: Collection<Video>): Flow<Boolean> {
        val data = getData()
        val videoIds = LinkedHashSet<String>()

        for (video in videos) {
            if (isCandidate(video) || isCollaborationCandidate(video)) {
                val videoId = video.videoId

                if (videoId != null && !isFound(videoId) && mayBeBlocked(data, video)) {
                    videoIds.add(videoId)
                }
            }
        }

        if (videoIds.isEmpty()) {
            return flowOf(true)
        }

        return flow {
            videoIds.asFlow()
                .flatMapMerge(MAX_PARALLEL_LOOKUPS) { videoId -> lookUp(videoId) }
                .collect { }

            emit(true)
        }
    }

    /**
     * By the channel id of the card or the one its video was found to have (see resolve), otherwise by its name.
     * Without either id, also by the id its name was found to have: the channel was renamed since it was blocked.
     */
    fun isBlocked(video: Video?): Boolean {
        val data = getData()

        if (video == null || data.isEmpty) {
            return false
        }

        val channelId = getChannelId(video)

        if (data.containsChannel(channelId, video.getAuthor())) {
            return true
        }

        if (!BlockedChannelData.isChannelId(channelId) && isCandidate(video) && data.containsChannel(getNameChannelId(video), null)) {
            return true
        }

        for (collaboratorId in getCollaboratorIds(video)) {
            if (data.containsChannel(collaboratorId, null)) {
                return true
            }
        }

        return false
    }

    /**
     * By its id when it's known. A card without it (e.g. of Home) is blocked by the name right away, then gets the id
     * once its video is looked up: again later when the lookup fails, then by the name (see BlockedChannelResolver), as the card
     * of a playlist or a show does.
     */
    fun block(video: Video) {
        val channelName = video.getAuthor()
        val channelId = getChannelId(video)

        // Before the list changes, which starts the resolver
        BlockedChannelResolver.instance(mContext).onBlocked(video, channelId)
        getData().addChannel(channelId, channelName)

        if (BlockedChannelData.isChannelId(channelId) || !isCandidate(video)) {
            return
        }

        val videoId = video.videoId

        if (videoId != null) {
            Coroutines.execute(lookUp(videoId), { getData().setChannelId(channelName, getChannelId(video)) },
                { error -> Log.e(TAG, String.format("Can't block %s by its id: %s", channelName, ErrorMessages.describe(error))) })
        }
    }

    /**
     * The uploader of the video, as the cards without the id are looked up (shared with them)
     * @return its channel id, empty when it isn't found (the video is gone, or the lookup failed)
     */
    fun lookUpChannelId(videoId: String): Flow<String> {
        return lookUp(videoId).map { handles ->
            // The uploader's first
            val channelIds = handles.values.iterator()
            val channelId = if (channelIds.hasNext()) channelIds.next() else null

            if (channelId != null && BlockedChannelData.isChannelId(channelId)) channelId else ""
        }
    }

    /**
     * Every channel that blocks the card goes (see isBlocked)
     */
    fun unblock(video: Video) {
        val channelId = getChannelId(video)

        getData().removeChannel(channelId, video.getAuthor())

        if (!BlockedChannelData.isChannelId(channelId) && isCandidate(video)) {
            getData().removeChannel(getNameChannelId(video), null)
        }

        for (collaboratorId in getCollaboratorIds(video)) {
            getData().removeChannel(collaboratorId, null)
        }
    }

    /**
     * The card's channel id, or the one its video was found to have (see resolve), otherwise what the card has: none,
     * or a playlist page's ("VL...")
     */
    fun getChannelId(video: Video): String? {
        if (BlockedChannelData.isChannelId(video.channelId) || !isCandidate(video)) {
            return video.channelId
        }

        val videoId = video.videoId
        val found: List<String>? = if (videoId != null) {
            synchronized(mChannelIdsByVideoId) { mChannelIdsByVideoId[videoId] }
        } else {
            null
        }

        // The uploader's
        val channelId = if (found != null && found.isNotEmpty()) found[0] else null

        return if (BlockedChannelData.isChannelId(channelId)) channelId else video.channelId
    }

    /**
     * The ids of a collaboration's channels (a card of "X and Y"): the ones its video was found to have (see resolve), otherwise
     * the ones its name was (see AiSListManager.resolveHandles). Empty for any other card.
     */
    private fun getCollaboratorIds(video: Video): List<String> {
        if (!isCollaborationCandidate(video)) {
            return emptyList()
        }

        val videoId = video.videoId
        val found: List<String>? = if (videoId != null) {
            synchronized(mChannelIdsByVideoId) { mChannelIdsByVideoId[videoId] }
        } else {
            null
        }

        val result = ArrayList<String>()

        // Its lookup failed: by the name, as a card of one channel is
        for (channelId in if (found != null && found.isNotEmpty()) found else getNameChannelIds(video)) {
            if (BlockedChannelData.isChannelId(channelId)) {
                result.add(channelId)
            }
        }

        return result
    }

    /**
     * A channel blocked with its id that the card might be of: by its name or the id found for it (see BlockedChannelData.mayContainChannel),
     * or a collaboration's by the id found for any of its channels. Its video tells.
     */
    private fun mayBeBlocked(data: BlockedChannelData, video: Video): Boolean {
        if (data.mayContainChannel(getNameChannelId(video), video.getAuthor())) {
            return true
        }

        if (!CollaborationManager.isCandidate(video.getAuthor())) {
            return false
        }

        for (channelId in getNameChannelIds(video)) {
            if (data.mayContainChannel(channelId, null)) {
                return true
            }
        }

        return false
    }

    /**
     * The id found for the card's channel name (see AiSListManager.resolveHandles), maybe another channel's of the same name
     */
    private fun getNameChannelId(video: Video): String? {
        return AiSListEntryPoint.from(mContext).getCachedChannelId(AiSListManager.getLookupKey(video))
    }

    /**
     * The ids found for the card's channel name: one per channel of a collaboration (see AiSListManager.resolveHandles)
     */
    private fun getNameChannelIds(video: Video): List<String> {
        return AiSListEntryPoint.from(mContext).getCachedChannelIds(AiSListManager.getLookupKey(video))
    }

    private fun isFound(videoId: String): Boolean {
        synchronized(mChannelIdsByVideoId) {
            return mChannelIdsByVideoId.containsKey(videoId)
        }
    }

    /**
     * One lookup per video at a time, shared by the groups and the block that need it
     */
    private fun lookUp(videoId: String): Flow<Map<String, String>> {
        return mRunningLookups.computeIfAbsent(videoId) {
            mLookup.getChannelHandles(videoId)
                .catch { error ->
                    Log.e(TAG, String.format("Can't find the channel of %s: %s", videoId, error.message))
                    emit(NO_HANDLES)
                }
                .onEach { handles ->
                    // The uploader first. Not found either: not looked up again for the rows (see resolve).
                    synchronized(mChannelIdsByVideoId) {
                        mChannelIdsByVideoId[videoId] = ArrayList(handles.values)
                    }
                }
                .onCompletion { mRunningLookups.remove(videoId) }
                .cacheIn(mScope)
        }
    }

    private fun getData(): BlockedChannelData {
        return BlockedChannelData.instance(mContext)
    }

    /**
     * Looks up with the given one from now on and forgets the videos
     */
    fun resetForTesting(lookup: AiSListManager.HandleLookup) {
        mLookup = lookup
        mRunningLookups.clear()

        synchronized(mChannelIdsByVideoId) {
            mChannelIdsByVideoId.clear()
        }
    }

    companion object {
        private val TAG = BlockedChannelManager::class.java.simpleName
        private const val MAX_VIDEOS = 1_000
        private const val MAX_PARALLEL_LOOKUPS = 4
        private val NO_HANDLES: Map<String, String> = emptyMap()

        @SuppressLint("StaticFieldLeak")
        private var sInstance: BlockedChannelManager? = null

        /**
         * Synchronized: the groups are resolved off the main thread (see HiddenVideoResolver) and built on it (see VideoGroup)
         */
        @JvmStatic
        @Synchronized
        fun instance(context: Context?): BlockedChannelManager {
            if (sInstance == null) {
                sInstance = BlockedChannelManager(context!!.applicationContext)
            } else if (context != null) {
                // Keeps the singleton on the current application: its Hilt graph (AiSList) is per application
                sInstance!!.mContext = context.applicationContext
            }

            return sInstance!!
        }

        /**
         * A video card without its channel's id. Not a playlist (its video id is the first video's), a show, a channel or a chapter.
         */
        @JvmStatic
        fun isCandidate(video: Video?): Boolean {
            if (video == null) {
                return false
            }

            return VideoGroup.isHideableCard(video) && video.getAuthor() != null && !BlockedChannelData.isChannelId(video.channelId)
        }

        /**
         * A video card that might be a collaboration's ("X and Y"), with its uploader's id or without (search has it, Home doesn't):
         * its other channels are found by its video too
         */
        @JvmStatic
        fun isCollaborationCandidate(video: Video?): Boolean {
            if (video == null) {
                return false
            }

            return VideoGroup.isHideableCard(video) && CollaborationManager.isCandidate(video.getAuthor())
        }
    }
}
