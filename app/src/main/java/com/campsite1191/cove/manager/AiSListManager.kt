package com.campsite1191.cove.manager

import com.campsite1191.cove.util.coroutines.singleThreadExecutor
import android.content.Context
import android.util.Log
import com.campsite1191.cove.config.prefs.AiSListFilterData
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.AiSListData
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.VideoChannel
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.cacheIn
import com.campsite1191.cove.util.helpers.FileHelpers
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Marks videos from channels listed by AiSList (https://github.com/Override92/AiSList).<br></br>
 * Lists are matched by channel handle. They're downloaded at start even while every section is off,
 * so the settings show them ready.<br></br>
 * Most TV Home cards carry only the channel name, so its handle is looked up after the card appears (see HiddenVideoResolver).
 * Handles are cached on disk by channel name.
 * A collaboration ("X and Y") gets the handle of each of its channels.
 * With the user's own Data API key, the channels of a row batch are looked up together instead (see [startBatchLookup]).
 * The names are looked up for the blocked channels too, with every list off (see BlockedChannelManager).<br></br>
 * A channel card is never hidden, only marked (see [getChannelMarkedList]).<br></br>
 * The channels reported to AiSList from this device are kept on disk, so none is sent twice (see AiSListReportPresenter).
 */
@Singleton
class AiSListManager @Inject constructor(
    @ApplicationContext context: Context,
    private val filterData: AiSListFilterData
) {
    private val itemService: MediaItemService
    private var handleLookup: HandleLookup
    private var batchHandleLookup: BatchHandleLookup?
    private val handlesFile: File
    private val reportedFile: File

    // Lowercase handles of the channels reported from this device, the most recent last
    private val reportedChannels: MutableSet<String> = LinkedHashSet()
    private val reportedChannelsLock = ReentrantLock()
    private val handlesLock = ReentrantLock()

    // Channel name -> the handles of its channels (one, or one per channel of a collaboration) -> their channel ids or null
    private val handlesByAuthor: ConcurrentHashMap<String, Map<String, String>> = ConcurrentHashMap()

    // see resolveHandles
    private val runningLookups: ConcurrentHashMap<String, Flow<Map<String, String>>> = ConcurrentHashMap()

    private val saveHandles: Runnable = { Coroutines.runAsync({ saveHandles() }) }

    @Volatile
    private var blocklist: Set<String> = emptySet()

    @Volatile
    private var warnlist: Set<String> = emptySet()

    private var updatedTimeMs: Long = 0

    private var lastCheckMs: Long = 0

    private var loadAction: Job? = null

    // The first download ended, well or not: the lists the cards are checked against are known
    private val firstLoadEnded = MutableSharedFlow<Boolean>(replay = 1)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // The file is read before it's written: both run on one thread, in the order they're asked
    private val fileDispatcher = FILE_DISPATCHER


    fun interface HandleLookup {
        /**
         * @return the handles of the video's owners (one per channel of a collaboration) -> their channel ids or null,
         * an error when none is found
         */
        fun getChannelHandles(videoId: String?): Flow<Map<String, String>>
    }

    fun interface BatchHandleLookup {
        /**
         * @return video id -> the channel that uploaded it. The videos it doesn't find are left out,
         * all of them without the user's Data API key.
         */
        fun getVideoChannels(videoIds: List<String>): Flow<Map<String, VideoChannel>>
    }

    init {
        itemService = YouTubeServiceManager.instance.mediaItemService

        // The service's map may hold null channel ids, which the Java-visible Map<String, String> allows: the types are erased
        @Suppress("UNCHECKED_CAST")
        val handleLookup = HandleLookup { videoId ->
            itemService.getChannelHandlesObserve(videoId) as Flow<Map<String, String>>
        }

        this.handleLookup = handleLookup
        batchHandleLookup = BatchHandleLookup { videoIds -> itemService.getVideoChannelsObserve(videoIds) }
        handlesFile = File(FileHelpers.getFilesDir(context), HANDLES_FILE)
        reportedFile = File(FileHelpers.getFilesDir(context), REPORTED_FILE)
        Coroutines.runAsync({ restoreHandles() })
        runInOrder({ restoreReported() })
    }

    /**
     * The list the video is marked for (the blocklist wins when the channel is on both)
     * @param handle channel handle with the leading "@"
     * @param section one of AiSListFilterData.SECTION_* or -1
     * @return AiSListFilterData.LIST_* or -1 when not marked
     */
    fun getMarkedList(handle: String?, section: Int): Int = getListedIn(handle, section)

    /**
     * Whether a listed channel should be marked in this section
     */
    fun isMarked(handle: String?, section: Int): Boolean = getMarkedList(handle, section) != -1

    /**
     * The channel is on the blocklist, whatever the sections the list applies to
     * @param handle channel handle with the leading "@"
     */
    fun isBlocklisted(handle: String?): Boolean {
        loadIfNeeded()

        return handle != null && blocklist.contains(handle.lowercase(Locale.ROOT))
    }

    /**
     * The channel was reported from this device (one of the last [MAX_REPORTED_CHANNELS])
     * @param handle channel handle with the leading "@"
     */
    fun isReported(handle: String?): Boolean {
        if (handle == null) {
            return false
        }

        (reportedChannelsLock).withLock {
            return reportedChannels.contains(handle.lowercase(Locale.ROOT))
        }
    }

    /**
     * Remember a channel AiSList took the report of, so it isn't sent again
     * @param handle channel handle with the leading "@"
     */
    fun onReported(handle: String?) {
        if (!isHandle(handle)) {
            return
        }

        (reportedChannelsLock).withLock {
            addReported(requireNotNull(handle).lowercase(Locale.ROOT))
        }

        runInOrder({ saveReported() })
    }

    /**
     * The handles of the video's channels (one per channel of a collaboration) -> their channel ids or null.
     * Looked up when not known yet. Empty when none is found.
     */
    fun getChannelHandles(video: Video): Flow<Map<String, String>> {
        val key = getLookupKey(video)
        val handles = if (key != null) handlesByAuthor[key] else null

        // The card of a collaboration has the handle of one of its channels at most
        if (handles != null && handles.isNotEmpty() && (handles.size > 1 || video.channelHandle == null)) {
            return flowOf(handles)
        }

        val channelHandle = video.channelHandle
        val cardHandles: Map<String, String> = if (channelHandle != null) {
            mapOf(channelHandle to video.channelId).asHandles()
        } else {
            NO_HANDLES
        }
        // Not looked up yet, the name might be a collaboration's: only the lookup finds its other channels
        val mayBeCollaboration = handles == null && CollaborationManager.isCandidate(video.displayAuthor())

        if ((cardHandles.isNotEmpty() && !mayBeCollaboration) || video.videoId == null) {
            return flowOf(cardHandles)
        }

        val lookup: Flow<Map<String, String>> = if (key != null) {
            getHandleLookup(key, video.videoId)
        } else {
            handleLookup.getChannelHandles(video.videoId) // nothing to keep it by
                .map { found -> copyHandles(found) }
                .catch { emit(NO_HANDLES) }
        }

        return lookup.map { found -> if (found.isEmpty()) cardHandles else found }
    }

    /**
     * Any list is enabled for marking in the section
     */
    fun isSectionEnabled(section: Int): Boolean = isListEnabled(AiSListFilterData.LIST_BLOCKLIST, section) || isListEnabled(AiSListFilterData.LIST_WARNLIST, section)

    /**
     * The list applies to the section
     * @param section one of AiSListFilterData.SECTION_* or -1
     */
    private fun isListEnabled(list: Int, section: Int): Boolean = section != -1 && filterData.isSectionEnabled(list, toPrefsSection(section))

    /**
     * @return the enabled list that contains the channel (the blocklist first) or -1
     */
    private fun getListedIn(handle: String?, section: Int): Int {
        if (handle == null || section == -1) {
            return -1
        }

        val checkBlocklist = isListEnabled(AiSListFilterData.LIST_BLOCKLIST, section)
        val checkWarnlist = isListEnabled(AiSListFilterData.LIST_WARNLIST, section)

        if (!checkBlocklist && !checkWarnlist) {
            return -1
        }

        loadIfNeeded()

        val key = handle.lowercase(Locale.ROOT)

        if (checkBlocklist && blocklist.contains(key)) {
            return AiSListFilterData.LIST_BLOCKLIST
        }

        return if (checkWarnlist && warnlist.contains(key)) AiSListFilterData.LIST_WARNLIST else -1
    }

    /**
     * The handle found earlier for the channel name. A collaboration has one per channel: the listed one counts
     * (the blocklist first), otherwise the uploader's.
     * @param section one of AiSListFilterData.SECTION_* or -1
     * @return null when none is known
     */
    fun getCachedHandle(author: String?, section: Int): String? {
        val handles = if (author != null) handlesByAuthor[author] else null

        if (handles == null || handles.isEmpty()) {
            return null
        }

        var uploader: String? = null
        var warnlisted: String? = null

        for (handle in handles.keys) {
            val list = getListedIn(handle, section)

            if (list == AiSListFilterData.LIST_BLOCKLIST) {
                return handle
            }

            if (list == AiSListFilterData.LIST_WARNLIST && warnlisted == null) {
                warnlisted = handle
            }

            if (uploader == null) {
                uploader = handle
            }
        }

        return warnlisted ?: uploader
    }

    /**
     * The channel id found earlier for the channel name, the uploader's for a collaboration (see BlockedChannelManager)
     * @return null when none is known
     */
    fun getCachedChannelId(author: String?): String? {
        val handles = if (author != null) handlesByAuthor[author] else null

        return if (handles != null && handles.isNotEmpty()) handles.values.iterator().next() else null
    }

    /**
     * The name of the channel of the handle, from a card of that channel alone (not of a collaboration)
     * @return null when no such card was looked up
     */
    fun getCachedChannelName(handle: String): String? {
        for ((author, handles) in handlesByAuthor) {
            if (handles.size == 1 && handles.containsKey(handle) && !author.startsWith(CHANNEL_ID_KEY_PREFIX)) {
                return author
            }
        }

        return null
    }

    /**
     * The channel ids found earlier for the channel name: one per channel of a collaboration, the uploader's first
     * (see BlockedChannelManager)
     * @return empty when none is known
     */
    fun getCachedChannelIds(author: String?): List<String> {
        val handles = if (author != null) handlesByAuthor[author] else null
        val result: MutableList<String> = ArrayList()

        if (handles != null) {
            // A channel id may be null in a handles map (see asHandles)
            val channelIds: Collection<String?> = handles.values

            for (channelId in channelIds) {
                if (channelId != null) {
                    result.add(channelId)
                }
            }
        }

        return result
    }

    /**
     * Looks up the handles of the channel names not known yet, a few at a time, before the cards are shown
     * (see HiddenVideoResolver). Completes once every lookup is done, the failed ones too.
     * @param videoIdByKey the key of the handle cache (see [getLookupKey]) -> a video of the channel
     */
    fun resolveHandles(videoIdByKey: Map<String, String>): Flow<Boolean> {
        val unknown = LinkedHashMap<String, String>()

        handlesLock.withLock {
            for ((key, videoId) in videoIdByKey) {
                if (!handlesByAuthor.containsKey(key)) {
                    unknown[key] = videoId
                }
            }
        }

        if (unknown.isEmpty()) {
            return flowOf(true)
        }

        startBatchLookup(unknown)

        val lookups: MutableList<Flow<Map<String, String>>> = ArrayList()

        for ((key, videoId) in unknown) {
            lookups.add(getHandleLookup(key, videoId))
        }

        return flow {
            lookups.asFlow()
                .flatMapMerge(MAX_PARALLEL_LOOKUPS) { lookup -> lookup }
                .collect { }

            emit(true)
        }
    }

    /**
     * With the user's own Data API key, the channel names not being looked up already get one lookup together:
     * two requests for 50 of them, rather than a watch-next request each (about a second on a Shield).
     * The ones it doesn't tell get their watch-next request after it (see [getBatchHandles]).
     * @param videoIdByKey the key of the handle cache -> a video of the channel
     */
    private fun startBatchLookup(videoIdByKey: Map<String, String>) {
        val batchLookup = batchHandleLookup ?: return

        if (!VideoCategoryManager.isAvailable()) {
            return
        }

        val batched = LinkedHashMap<String, String>()

        handlesLock.withLock {
            for ((key, videoId) in videoIdByKey) {
                if (!handlesByAuthor.containsKey(key) && !runningLookups.containsKey(key)) {
                    batched[key] = videoId
                }
            }
        }

        if (batched.isEmpty()) {
            return
        }

        val batch = batchLookup.getVideoChannels(ArrayList(batched.values))
            .catch { error ->
                Log.e(TAG, String.format("Can't find the handles of %s channels: %s", batched.size, error.message))
                emit(emptyMap())
            }
            .cacheIn(scope)

        handlesLock.withLock {
            for ((key, videoId) in batched) {
                runningLookups.computeIfAbsent(key) {
                    createLookup(
                        key,
                        batch.flatMapConcat { found ->
                            val handles = getBatchHandles(key, found[videoId])

                            if (handles != null) flowOf(handles) else handleLookup.getChannelHandles(videoId)
                        }
                    )
                }
            }
        }
    }

    /**
     * The handles of the channel name from the uploader of its video, when the card is named after the uploader
     * (e.g. "Dan and Phil", one channel). Another name is a collaboration's: of the uploader and the other side of
     * "X and Y", whose handle is known once a card with its name was looked up. In another language ("X y Y")
     * it isn't told apart.
     * @return null when the uploader doesn't tell (see [startBatchLookup])
     */
    private fun getBatchHandles(author: String, channel: VideoChannel?): Map<String, String>? {
        if (channel == null) {
            return null
        }

        val handle = channel.handle ?: return null

        if (!isHandle(handle)) {
            return null
        }

        val uploader = mapOf(handle to channel.channelId)

        if (author.startsWith(CHANNEL_ID_KEY_PREFIX) || CollaborationManager.isSameName(author, channel.title)) {
            return uploader
        }

        if (!CollaborationManager.isCandidate(author)) {
            return null
        }

        val other = CollaborationManager.getOtherChannelName(author, channel.title)
        val otherHandles = if (other != null) handlesByAuthor[other] else null

        if (otherHandles == null || otherHandles.isEmpty()) {
            return null
        }

        // The uploader first, like watch-next
        val result = LinkedHashMap(uploader)
        result.putAll(otherHandles)

        return result
    }

    /**
     * One lookup per channel name at a time, shared by the groups that need it
     */
    private fun getHandleLookup(author: String, videoId: String?): Flow<Map<String, String>> = handlesLock.withLock {
        handlesByAuthor[author]?.let { return@withLock flowOf(it) }
        runningLookups[author]?.let { return@withLock it }
        val created = createLookup(author, handleLookup.getChannelHandles(videoId))
        runningLookups[author] = created
        created
    }

    /**
     * Keeps what the lookup finds for the channel name, on disk unless it failed
     */
    private fun createLookup(author: String, lookup: Flow<Map<String, String>>): Flow<Map<String, String>> = lookup
        .map { handles -> copyHandles(handles) }
        .catch { error ->
            Log.e(TAG, String.format("Can't find the handle of %s: %s", author, error.message))
            emit(NO_HANDLES)
        }
        .onEach { handles ->
            handlesLock.withLock {
                handlesByAuthor[author] = handles
                runningLookups.remove(author)
            }

            if (handles.isNotEmpty()) {
                Utils.postDelayed(saveHandles, SAVE_DELAY_MS)
            }
        }
        .onCompletion { handlesLock.withLock { runningLookups.remove(author) } }
        .cacheIn(scope)

    private fun restoreHandles() {
        val content = FileHelpers.getFileContents(handlesFile) ?: return

        for (line in content.split("\n")) {
            // As Java's split: the trailing empty parts are dropped
            val pair = line.split("\t").dropLastWhile { it.isEmpty() }
            val handles = if (pair.size == 2 && pair[0].isNotEmpty()) parseHandles(pair[1]) else null

            if (handles != null) {
                handlesByAuthor[pair[0]] = handles
            }
        }
    }

    private fun saveHandles() {
        val content = StringBuilder()

        for ((author, handles) in handlesByAuthor) {
            if (handles.isEmpty() || author.contains("\t") || author.contains("\n")) {
                continue
            }

            content.append(author).append('\t').append(formatHandles(handles)).append('\n')
        }

        val parent = handlesFile.parentFile

        if (parent != null && (parent.exists() || parent.mkdirs())) {
            FileHelpers.stringToFile(content.toString(), handlesFile)
        }
    }

    /**
     * The file is read before it's written: both run on one thread, in the order they're asked
     */
    private fun runInOrder(task: Runnable) {
        scope.launch(fileDispatcher) {
            try {
                task.run()
            } catch (error: Throwable) {
                Log.e(TAG, String.format("Reported channels error: %s", error.message))
            }
        }
    }

    /**
     * Before the ones reported since the start
     */
    private fun restoreReported() {
        val content = FileHelpers.getFileContents(reportedFile) ?: return

        (reportedChannelsLock).withLock {
            val reportedSinceStart = ArrayList(reportedChannels)
            reportedChannels.clear()

            for (line in content.split("\n")) {
                if (isHandle(line)) {
                    addReported(line.lowercase(Locale.ROOT))
                }
            }

            for (handle in reportedSinceStart) {
                addReported(handle)
            }
        }
    }

    private fun saveReported() {
        val content = StringBuilder()

        (reportedChannelsLock).withLock {
            for (handle in reportedChannels) {
                content.append(handle).append('\n')
            }
        }

        val parent = reportedFile.parentFile

        if (parent != null && (parent.exists() || parent.mkdirs())) {
            FileHelpers.stringToFile(content.toString(), reportedFile)
        }
    }

    /**
     * As the most recent, dropping the oldest past [MAX_REPORTED_CHANNELS]. Under the lock.
     */
    private fun addReported(key: String) {
        reportedChannels.remove(key)
        reportedChannels.add(key)

        val oldest = reportedChannels.iterator()

        while (reportedChannels.size > MAX_REPORTED_CHANNELS && oldest.hasNext()) {
            oldest.next()
            oldest.remove()
        }
    }

    /**
     * The handles of a lookup, without the ones that aren't handles, in their order
     */
    private fun copyHandles(handles: Map<String, String>): Map<String, String> {
        val result = LinkedHashMap<String, String>()

        for ((handle, channelId) in handles) {
            if (isHandle(handle)) {
                result[handle] = channelId
            }
        }

        return if (result.isEmpty()) NO_HANDLES else result.toMap()
    }

    val blocklistSize: Int get() = blocklist.size

    val warnlistSize: Int get() = warnlist.size

    val updatedTimeMsValue: Long get() = updatedTimeMs

    /**
     * Downloads the lists unless they're fresh (the service caches them on disk for 4 hours)
     */
    fun loadIfNeeded() {
        if (Coroutines.isAnyActionRunning(loadAction)) {
            return
        }

        val now = System.currentTimeMillis()
        val isLoaded = blocklist.isNotEmpty() || warnlist.isNotEmpty()

        if (lastCheckMs != 0L && now - lastCheckMs < (if (isLoaded) CHECK_PERIOD_MS else RETRY_PERIOD_MS)) {
            return
        }

        lastCheckMs = now

        // In its own scope, not the app's: the download never ends, and a job rooted in the app scope would keep this manager
        // (and its application) for the life of the process. The tests make one manager per application.
        loadAction = scope.launch {
            try {
                itemService.aiSListDataObserve.collect { data ->
                    applyData(requireNotNull(data))
                    firstLoadEnded.tryEmit(true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (error: Throwable) {
                Log.e(TAG, String.format("Can't load AiSList: %s", error.message))
                firstLoadEnded.tryEmit(true)
            }
        }
    }

    /**
     * Completes once the first download ended (see HiddenVideoResolver), right away after that
     */
    fun awaitLists(): Flow<Boolean> = firstLoadEnded.take(1)

    /**
     * Looks up with the given one from now on, a video at a time (see [setBatchHandleLookupForTesting]),
     * and forgets every handle found
     */
    fun updateHandleLookupForTesting(lookup: HandleLookup) {
        handleLookup = lookup
        batchHandleLookup = null
        handlesLock.withLock {
            handlesByAuthor.clear()
            runningLookups.clear()
        }
    }

    /**
     * Looks up the channels together with the given one first (with a Data API key, see VideoCategoryManager.isAvailable)
     */
    fun updateBatchHandleLookupForTesting(lookup: BatchHandleLookup) {
        batchHandleLookup = lookup
    }

    /**
     * Replaces the lists without a download.
     */
    fun setListsForTesting(blocklistValues: Set<String>, warnlistValues: Set<String>) {
        Coroutines.disposeActions(loadAction) // the download started at creation would replace them
        blocklist = blocklistValues
        warnlist = warnlistValues
        updatedTimeMs = System.currentTimeMillis()
        lastCheckMs = updatedTimeMs
        firstLoadEnded.tryEmit(true)
    }

    private fun applyData(data: AiSListData) {
        blocklist = data.blocklist
        warnlist = data.warnlist
        updatedTimeMs = data.updatedTimeMs
    }

    companion object {
        private val TAG: String = AiSListManager::class.java.simpleName

        // the service itself refreshes the lists every 4 hours
        private const val CHECK_PERIOD_MS = 60 * 60 * 1_000L
        private const val RETRY_PERIOD_MS = 60 * 1_000L

        /**
         * A channel page uses the Channels switches.
         */
        const val SECTION_CHANNEL_PAGE = 100

        // a playlist page is opened as a channel "VL<playlist id>"
        private const val PLAYLIST_CHANNEL_ID_PREFIX = "VL"
        private const val WATCH_LATER_CHANNEL_ID = "VLWL"
        private const val HANDLES_FILE = "aislist/handles.tsv"

        // the key of a card without a channel name (see getLookupKey)
        private const val CHANNEL_ID_KEY_PREFIX = "id:"

        // the lookup failed, don't repeat it this session
        private val NO_HANDLES: Map<String, String> = emptyMap()

        private const val SAVE_DELAY_MS = 10_000L
        private const val MAX_PARALLEL_LOOKUPS = 4
        private const val REPORTED_FILE = "aislist/reported.txt"

        // as many as the AiBlock extension keeps
        private const val MAX_REPORTED_CHANNELS = 150

        // One thread for every instance: the app has one, but the tests make an app (and so an instance) per test.
        // Daemon: a save still pending when the app ends doesn't keep the process alive.
        private val FILE_DISPATCHER = singleThreadExecutor("AiSList files", isDaemon = true).asCoroutineDispatcher()

        /**
         * The key of the handle cache: the channel name or, when a card has no name, the channel id
         */
        fun getLookupKey(video: Video): String? {
            val author = video.displayAuthor()

            if (author != null) {
                return author
            }

            val channelId = video.channelId
            return if (channelId != null) CHANNEL_ID_KEY_PREFIX + channelId else null
        }

        /**
         * The saved form: "@handle:channelId", the channel id being optional, one per channel joined by ",".
         * A handle can't have either sign, nor can a channel id.
         */
        fun formatHandles(handles: Map<String, String?>): String {
            val result = StringBuilder()

            for ((handle, channelId) in handles) {
                if (result.length > 0) {
                    result.append(',')
                }

                result.append(handle)

                if (channelId != null) {
                    result.append(':').append(channelId)
                }
            }

            return result.toString()
        }

        /**
         * @return the handles of the saved form (see [formatHandles]), the older "@handle" too, or null when it isn't one
         */
        fun parseHandles(value: String): Map<String, String>? {
            val result = LinkedHashMap<String, String?>()

            // As Java's split: the trailing empty parts are dropped
            for (part in value.split(",").dropLastWhile { it.isEmpty() }) {
                val separator = part.indexOf(':')
                val handle = if (separator != -1) part.substring(0, separator) else part
                val channelId = if (separator != -1 && separator < part.length - 1) part.substring(separator + 1) else null

                if (!isHandle(handle)) {
                    return null
                }

                result[handle] = channelId
            }

            return if (result.isEmpty()) null else result.toMap().asHandles()
        }

        private fun isHandle(text: String?): Boolean = text != null && text.length > 1 && text.startsWith("@") && text.indexOf(',') == -1 && text.indexOf(':') == -1

        /**
         * Like [getSection] but also tells playlists (Watch later included) from channel pages
         */
        fun getSection(groupType: Int, hasBrowseSection: Boolean, groupChannelId: String?): Int {
            val section = getSection(groupType, hasBrowseSection)

            // Only a playlist page or a Playlists row. E.g. the Home row "From your Watch later playlist" stays Home.
            val isPlaylistGroup = section == SECTION_CHANNEL_PAGE || section == AiSListFilterData.SECTION_PLAYLISTS

            if (!isPlaylistGroup || groupChannelId == null) {
                return section
            }

            if (WATCH_LATER_CHANNEL_ID == groupChannelId) {
                return AiSListFilterData.SECTION_WATCH_LATER
            }

            return if (groupChannelId.startsWith(PLAYLIST_CHANNEL_ID_PREFIX)) AiSListFilterData.SECTION_PLAYLISTS else section
        }

        private fun toPrefsSection(section: Int): Int = if (section == SECTION_CHANNEL_PAGE) AiSListFilterData.SECTION_CHANNELS else section

        /**
         * Maps a group type to the filter section.
         * @param hasBrowseSection the group is a row of a sidebar section (as opposed to a channel page)
         * @return one of AiSListFilterData.SECTION_*, [SECTION_CHANNEL_PAGE] or -1 when the group is never filtered
         */
        fun getSection(groupType: Int, hasBrowseSection: Boolean): Int = when (groupType) {
            MediaGroup.TYPE_HOME,
            MediaGroup.TYPE_RECOMMENDED,
            MediaGroup.TYPE_MUSIC,
            MediaGroup.TYPE_NEWS,
            MediaGroup.TYPE_GAMING,
            MediaGroup.TYPE_KIDS_HOME,
            MediaGroup.TYPE_SHORTS,
            MediaGroup.TYPE_SPORTS,
            MediaGroup.TYPE_MOVIES,
            MediaGroup.TYPE_LIVE -> AiSListFilterData.SECTION_HOME

            MediaGroup.TYPE_SEARCH -> AiSListFilterData.SECTION_SEARCH

            MediaGroup.TYPE_SUBSCRIPTIONS -> AiSListFilterData.SECTION_SUBSCRIPTIONS

            MediaGroup.TYPE_SUGGESTIONS -> AiSListFilterData.SECTION_SUGGESTIONS

            // The sidebar Channels section vs a single channel page
            MediaGroup.TYPE_CHANNEL_UPLOADS -> if (hasBrowseSection) AiSListFilterData.SECTION_CHANNELS else SECTION_CHANNEL_PAGE

            MediaGroup.TYPE_CHANNEL -> SECTION_CHANNEL_PAGE

            MediaGroup.TYPE_HISTORY -> AiSListFilterData.SECTION_HISTORY

            MediaGroup.TYPE_USER_PLAYLISTS -> AiSListFilterData.SECTION_PLAYLISTS

            MediaGroup.TYPE_WATCH_LATER -> AiSListFilterData.SECTION_WATCH_LATER

            else -> -1
        }
    }
}

/**
 * The channel id may be null in a handles map, which the Java-visible Map<String, String> allows: the types are erased
 */
@Suppress("UNCHECKED_CAST")
private fun Map<String, String?>.asHandles(): Map<String, String> = this as Map<String, String>
