package com.campsite1191.cove.manager

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.util.helpers.FileHelpers
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.di.BlockedChannelManagerEntryPoint
import com.campsite1191.cove.config.prefs.BlockedChannelData
import com.campsite1191.cove.util.ErrorMessages
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import com.campsite1191.cove.util.coroutines.Coroutines
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * Gives every blocked channel its id and its avatar (see BlockedChannelData).<br></br>
 * A channel blocked by its name alone matches only that exact name: once the channel is renamed it isn't blocked any more, and the
 * Blocked channels section can't show its avatar or open it. That's a channel blocked from a card without the id (e.g. of Home)
 * whose lookup failed, from the card of a playlist (its page's "VL..." id), by a version before the ids, or synced from one.<br></br>
 * In the background, from the start of the app and whenever the list changes: by the video it was blocked from (see
 * BlockedChannelManager.block) while that lookup hasn't answered, otherwise by a signed-out channel search for its name, when
 * exactly one channel found has that name. A name no channel has now was mostly renamed: the top channel found takes its place,
 * under its new name, when that name is the old one but for a letter added or left out (e.g. "SundeePlus" renamed "SSundeePlus")
 * and no other channel found is that close (see findRenamed). Not one that merely looks alike: that would block another channel.
 * A name no channel has (e.g. deleted since) or several do stays blocked by the name, is marked so (see getStatus), and is
 * searched again a week later.<br></br>
 * The avatars come from the same search: the one of the channel of the blocked id among the channels found. Only once the section
 * was shown: a channel's avatar is searched for nowhere else.<br></br>
 * A few lookups at a time, the next ones a minute later: a long list (e.g. of a version before the ids) isn't a burst of searches.<br></br>
 * What's found is kept on the device, not synced: the ids reach the other devices with the list, which find the avatars themselves.
 * Used on the main thread.
 */
class BlockedChannelResolver private constructor(context: Context) {
    private val mContext: Context = context
    private val mScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mFileDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val mLookupsFile: File = File(FileHelpers.getFilesDir(context), LOOKUPS_FILE)
    private var mChannelSearch: ChannelSearch =
        YouTubeServiceManager.instance().getContentService().let { contentService ->
            ChannelSearch { name -> contentService.getChannelsByNameObserve(name) }
        }
    private var mVideoLookup: VideoLookup =
        VideoLookup { videoId -> BlockedChannelManagerEntryPoint.from(mContext).lookUpChannelId(videoId) }
    // Channel id -> its avatar (its url null when the search didn't find the channel)
    private val mAvatars = HashMap<String, Avatar>()
    // The name (see toKey) of a channel blocked without its id -> the video it was blocked from
    private val mPendingVideoIds = HashMap<String?, String?>()
    // The name (see toKey) of a channel blocked without its id -> what the last search for it found
    private val mChecks = HashMap<String?, Check>()
    // The videos looked up since the start: again at the next one, the name is searched meanwhile
    private val mTriedVideoIds = HashSet<String?>()
    private val mListeners = ArrayList<Runnable>()
    // Re-blocked by the name before the file was read: its status of before isn't restored
    private val mClearedKeys = HashSet<String>()
    private val mResolve = Runnable { resolve() }
    private val mSave = Runnable { save() }
    private var mIsRestored = false
    private var mResolveWhenRestored = false
    // Giving a channel its id: the list's change is its own (read by the list's listener, maybe on the storage sync's thread)
    @Volatile
    private var mIsApplying = false
    // The Blocked channels section was shown: the avatars are looked up too
    private var mWantsAvatars = false
    private var mIsResolving = false
    private var mResolveAgain = false
    // Of the pass running: more lookups wait for the next one, and a request was answered (the network works)
    private var mHasMore = false
    private var mIsAnswered = false

    init {
        restoreAsync()
        // Blocked, unblocked, another account's list or synced: after the change (e.g. block's own lookup), on the main thread.
        // Not an id it gave itself: the next lookups would start at once, not a minute later.
        getData().addListener {
            if (!mIsApplying) {
                Utils.postDelayed(mResolve, RESOLVE_DELAY_MS)
            }
        }
    }

    fun interface ChannelSearch {
        /**
         * @return the channels a channel search for the name finds, an error when the search failed
         */
        fun getChannels(name: String?): Flow<List<MediaItem>>
    }

    fun interface VideoLookup {
        /**
         * @return the channel id of the video's uploader, empty when it isn't found
         */
        fun getChannelId(videoId: String): Flow<String>
    }

    private class Avatar(val url: String?, val checkedMs: Long)

    private class Check(val status: Int, val checkedMs: Long)

    /**
     * Called on the main thread once ids, avatars or statuses were found
     */
    fun addListener(listener: Runnable) {
        if (!mListeners.contains(listener)) {
            mListeners.add(listener)
        }
    }

    fun removeListener(listener: Runnable) {
        mListeners.remove(listener)
    }

    /**
     * @return the avatar of the blocked channel, null while it isn't known
     */
    fun getAvatarUrl(channelId: String?): String? {
        val avatar = if (channelId != null) mAvatars[channelId] else null
        return avatar?.url
    }

    /**
     * Of a channel blocked by its name alone: what the last search for the name found, one of STATUS_*
     */
    fun getStatus(channelName: String?): Int {
        val key = toKey(channelName)
        val check = if (key != null) mChecks[key] else null
        return check?.status ?: STATUS_NONE
    }

    /**
     * Before the channel of the card is added to the list (see BlockedChannelManager.block): its avatar when the card is the
     * channel's own, or the video its id is looked up by when the card hasn't the id. Not searched by its name of before.
     */
    fun onBlocked(video: Video?, channelId: String?) {
        if (video == null) {
            return
        }

        if (BlockedChannelData.isChannelId(channelId)) {
            val cardImageUrl = video.cardImageUrl
            if (video.isChannel() && cardImageUrl != null) {
                putAvatar(channelId!!, cardImageUrl, System.currentTimeMillis())
            }

            return
        }

        val key = toKey(video.getAuthor()) ?: return

        mChecks.remove(key)

        if (!mIsRestored) {
            mClearedKeys.add(key)
        }

        if (BlockedChannelManager.isCandidate(video)) {
            mPendingVideoIds[key] = video.videoId
            mTriedVideoIds.remove(video.videoId)
        }

        scheduleSave()
    }

    /**
     * The Blocked channels section is shown: its avatars are looked up from now on, with the ids
     */
    fun onSectionShown() {
        mWantsAvatars = true
        resolve()
    }

    /**
     * Looks up the blocked channels without an id (and the avatars not known yet, see onSectionShown), in the background. Once more
     * after the lookups running, when asked meanwhile (e.g. the list changed).
     */
    fun resolve() {
        Utils.removeCallbacks(mResolve)

        if (!mIsRestored) {
            mResolveWhenRestored = true
            return
        }

        if (mIsResolving) {
            mResolveAgain = true
            return
        }

        mHasMore = false
        mIsAnswered = false
        val lookups = getLookups()

        if (lookups.isEmpty()) {
            return
        }

        mIsResolving = true
        mResolveAgain = false

        // Each lookup tells its own failure as no change
        Coroutines.execute(
            flow { emit(lookups.asFlow().flatMapMerge(MAX_PARALLEL_LOOKUPS) { lookup -> lookup }.toList()) },
            { changes -> onResolved(changes!!.contains(true)) },
            { error ->
                Log.e(TAG, String.format("Can't look up the blocked channels: %s", ErrorMessages.describe(error)))
                onResolved(false)
            }
        )
    }

    private fun getLookups(): List<Flow<Boolean>> {
        val now = System.currentTimeMillis()
        // A name is searched once, for the entries that have it
        val searched = HashSet<String>()
        val lookups = ArrayList<Flow<Boolean>>()

        for (channel in getData().getChannelIdsWithNames()) {
            val channelId = channel.first
            val name = channel.second
            val key = toKey(name)

            // Without its name (none is blocked so): nothing to search by
            if (key == null) {
                continue
            }

            if (searched.contains(key)) {
                continue
            }

            val hasId = BlockedChannelData.isChannelId(channelId)
            val videoId = if (hasId) null else mPendingVideoIds[key]
            val byVideo = videoId != null && !mTriedVideoIds.contains(videoId)
            val byName = if (hasId) mWantsAvatars && needsAvatar(channelId!!, now) else !byVideo && needsSearch(key, now)

            if (!byVideo && !byName) {
                continue
            }

            // Before the lookup is made: a video looked up is marked tried
            if (lookups.size >= MAX_LOOKUPS_PER_PASS) {
                mHasMore = true
                break
            }

            searched.add(key)
            lookups.add(if (byVideo) lookUpVideo(name!!, videoId!!) else search(name!!))
        }

        return lookups
    }

    private fun onResolved(changed: Boolean) {
        mIsResolving = false

        if (changed) {
            notifyListeners()
        }

        if (mResolveAgain) {
            mResolveAgain = false
            resolve()
        } else if (mHasMore && mIsAnswered) {
            // Not while no request is answered (e.g. offline): the next start, change or showing of the section tries again
            Utils.postDelayed(mResolve, NEXT_PASS_DELAY_MS)
        }
    }

    private fun notifyListeners() {
        for (listener in ArrayList(mListeners)) {
            listener.run()
        }
    }

    /**
     * By the video the channel was blocked from, then by its name when the video tells nothing (it's gone, or the lookup failed)
     * @return the section shows something new
     */
    private fun lookUpVideo(name: String, videoId: String): Flow<Boolean> {
        mTriedVideoIds.add(videoId)

        return mVideoLookup.getChannelId(videoId)
            .catch { emit("") }
            .flatMapConcat { channelId ->
                val now = System.currentTimeMillis()

                if (BlockedChannelData.isChannelId(channelId)) {
                    mIsAnswered = true
                    setChannelId(name, channelId)
                    // Its avatar: the search finds the channel by the id
                    if (mWantsAvatars && needsAvatar(channelId!!, now)) search(name).map { true } else flowOf(true)
                } else {
                    if (needsSearch(toKey(name), now)) search(name) else flowOf(false)
                }
            }
    }

    /**
     * @return the section shows something new
     */
    private fun search(name: String): Flow<Boolean> {
        return mChannelSearch.getChannels(name)
            .catch { error ->
                // Searched again next time
                Log.e(TAG, String.format("Can't search for the blocked channel %s: %s", name, ErrorMessages.describe(error)))
                emit(SEARCH_FAILED)
            }
            .map { channels -> channels !== SEARCH_FAILED && applySearch(name, channels) }
    }

    /**
     * The avatars of the blocked channels found, and the id of the channel blocked by this name alone when exactly one channel found
     * has the name
     * @return the section shows something new
     */
    private fun applySearch(name: String, channels: List<MediaItem>): Boolean {
        val data = getData()
        val now = System.currentTimeMillis()
        var changed = false
        mIsAnswered = true
        val foundIds = HashSet<String>()
        val named = ArrayList<MediaItem>()

        for (channel in channels) {
            val channelId = channel.channelId ?: continue

            if (!BlockedChannelData.isChannelId(channelId)) {
                continue
            }

            foundIds.add(channelId)

            if (isSameName(channel.title, name)) {
                named.add(channel)
            }

            // Whatever its name now
            if (data.containsChannel(channelId, null)) {
                changed = putAvatar(channelId, channel.cardImageUrl, now) or changed
            }
        }

        // Blocked with the id under this name, not found by it (renamed since): searched again later, the avatar it had kept
        for (entry in data.getChannelIdsWithNames()) {
            val entryId = entry.first ?: continue
            if (BlockedChannelData.isChannelId(entryId) && isSameName(entry.second, name) && !foundIds.contains(entryId)) {
                putAvatar(entryId, null, now)
            }
        }

        if (!data.containsNameOnlyChannel(name)) {
            return changed
        }

        // The channel of the name, or the one it was renamed to
        val found = when {
            named.size == 1 -> named[0]
            named.isEmpty() -> findRenamed(name, channels)
            else -> null
        }

        if (found != null) {
            val foundId = found.channelId!!
            setChannelId(name, foundId, found.title)
            putAvatar(foundId, found.cardImageUrl, now)
            return true
        }

        val status = if (named.isEmpty()) STATUS_NOT_FOUND else STATUS_SEVERAL
        val old = mChecks.put(toKey(name), Check(status, now))
        scheduleSave()

        return changed || old == null || old.status != status
    }

    private fun setChannelId(name: String, channelId: String) {
        setChannelId(name, channelId, name)
    }

    /**
     * @param currentName the channel's name now: it's shown and kept from now on
     */
    private fun setChannelId(name: String, channelId: String, currentName: String?) {
        val key = toKey(name)
        // The list notifies its listeners before it returns
        mIsApplying = true

        try {
            getData().setChannelId(name, channelId, currentName)
        } finally {
            mIsApplying = false
        }

        mPendingVideoIds.remove(key)
        mChecks.remove(key)
        scheduleSave()
    }

    /**
     * @param url null when the search didn't find the channel: the one it had stays
     * @return the avatar changed
     */
    private fun putAvatar(channelId: String, url: String?, now: Long): Boolean {
        val old = mAvatars[channelId]
        val newUrl = url ?: old?.url
        mAvatars[channelId] = Avatar(newUrl, now)
        scheduleSave()

        return !Helpers.equals(old?.url, newUrl)
    }

    private fun needsAvatar(channelId: String, now: Long): Boolean {
        val avatar = mAvatars[channelId]
        return avatar == null ||
            isDue(avatar.checkedMs, if (avatar.url != null) AVATAR_REFRESH_MS else RECHECK_MS, now)
    }

    private fun needsSearch(key: String?, now: Long): Boolean {
        val check = if (key != null) mChecks[key] else null
        return check == null || isDue(check.checkedMs, RECHECK_MS, now)
    }

    private fun getData(): BlockedChannelData = BlockedChannelData.instance(mContext)

    private fun scheduleSave() {
        Utils.postDelayed(mSave, SAVE_DELAY_MS)
    }

    /**
     * Read once, at the start, off the main thread (the app starts with it): before the saves, on their thread
     */
    private fun restoreAsync() {
        val file = mLookupsFile

        mScope.launch {
            try {
                val content = withContext(mFileDispatcher) { FileHelpers.getFileContents(file) ?: "" }
                onRestored(content)
            } catch (e: CancellationException) {
                throw e
            } catch (error: Throwable) {
                Log.e(TAG, String.format("Can't read the blocked channels' lookups: %s", error.message))
                onRestored("")
            }
        }
    }

    /**
     * What was found meanwhile is newer: it stays
     */
    private fun onRestored(content: String) {
        var restored = false

        for (line in content.split("\n")) {
            val fields = line.split("\t")

            if (fields.size == 4 && AVATAR_LINE == fields[0] && fields[1].isNotEmpty() && !mAvatars.containsKey(fields[1])) {
                mAvatars[fields[1]] = Avatar(if (fields[3].isEmpty()) null else fields[3], Helpers.parseLong(fields[2]))
                restored = true
            } else if (fields.size == 3 && PENDING_LINE == fields[0] && fields[1].isNotEmpty() && fields[2].isNotEmpty()) {
                restored = (mPendingVideoIds.putIfAbsent(fields[1], fields[2]) == null) or restored
            } else if (fields.size == 4 && STATUS_LINE == fields[0] && fields[1].isNotEmpty() && !mClearedKeys.contains(fields[1]) &&
                !mChecks.containsKey(fields[1])
            ) {
                mChecks[fields[1]] = Check(Helpers.parseInt(fields[2]), Helpers.parseLong(fields[3]))
                restored = true
            }
        }

        mIsRestored = true
        mClearedKeys.clear()

        // The section may be shown already, without the avatars and statuses read
        if (restored) {
            notifyListeners()
        }

        if (mResolveWhenRestored) {
            mResolveWhenRestored = false
            resolve()
        }
    }

    /**
     * Written in the background, one save at a time, in the order they're made. Not before the file is read: it would lose it.
     */
    private fun save() {
        if (!mIsRestored) {
            scheduleSave()
            return
        }

        val content = StringBuilder()

        for ((channelId, avatar) in mAvatars) {
            appendLine(content, AVATAR_LINE, channelId, avatar.checkedMs.toString(), avatar.url ?: "")
        }

        for ((key, videoId) in mPendingVideoIds) {
            appendLine(content, PENDING_LINE, key, videoId)
        }

        for ((key, check) in mChecks) {
            appendLine(content, STATUS_LINE, key, check.status.toString(), check.checkedMs.toString())
        }

        val text = content.toString()
        val file = mLookupsFile

        mScope.launch(mFileDispatcher) {
            try {
                val parent = file.parentFile

                if (parent != null && (parent.exists() || parent.mkdirs())) {
                    FileHelpers.stringToFile(text, file)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (error: Throwable) {
                Log.e(TAG, String.format("Can't save the blocked channels' lookups: %s", error.message))
            }
        }
    }

    /**
     * Searches and looks up with the given ones from now on
     */
    fun resetForTesting(channelSearch: ChannelSearch, videoLookup: VideoLookup) {
        mChannelSearch = channelSearch
        mVideoLookup = videoLookup
    }

    companion object {
        private val TAG = BlockedChannelResolver::class.java.simpleName

        /**
         * Has its id, or hasn't been searched yet
         */
        const val STATUS_NONE = 0

        /**
         * No channel found has the name
         */
        const val STATUS_NOT_FOUND = 1

        /**
         * Several channels found have the name
         */
        const val STATUS_SEVERAL = 2
        private const val LOOKUPS_FILE = "blocked_channels/lookups.tsv"
        private const val AVATAR_LINE = "avatar"
        private const val PENDING_LINE = "pending"
        // The statuses of the searches before the renamed channels were found ("status" lines) are dropped: searched again at once
        private const val STATUS_LINE = "check"
        private const val DAY_MS = 24 * 60 * 60 * 1_000L
        private const val RECHECK_MS = 7 * DAY_MS
        private const val AVATAR_REFRESH_MS = 30 * DAY_MS
        private const val RESOLVE_DELAY_MS = 1_000L
        private const val NEXT_PASS_DELAY_MS = 60_000L
        private const val SAVE_DELAY_MS = 2_000L
        private const val MAX_PARALLEL_LOOKUPS = 2
        private const val MAX_LOOKUPS_PER_PASS = 20
        // Of a name a renamed channel had (see isCloseName): a shorter one with a letter more or less is another word
        private const val MIN_RENAMED_LENGTH = 5

        // The search failed: neither found nor not found
        private val SEARCH_FAILED: List<MediaItem> = ArrayList()

        @SuppressLint("StaticFieldLeak")
        private var sInstance: BlockedChannelResolver? = null

        @JvmStatic
        fun instance(context: Context?): BlockedChannelResolver {
            return sInstance ?: BlockedChannelResolver(context!!.applicationContext).also { sInstance = it }
        }

        /**
         * The channel a name no channel has now was renamed to: the top channel found, when its name is that name but for a letter
         * added or left out (e.g. "SundeePlus" renamed "SSundeePlus", see isCloseName), and no other channel found is that close
         * (e.g. "Ssundee plus clips" isn't). Null otherwise.
         */
        private fun findRenamed(name: String, channels: List<MediaItem>): MediaItem? {
            var top: MediaItem? = null
            var close = 0

            for (channel in channels) {
                if (!BlockedChannelData.isChannelId(channel.channelId)) {
                    continue
                }

                val isClose = isCloseName(name, channel.title)

                // The search ranks it first too
                if (top == null) {
                    if (!isClose) {
                        return null
                    }

                    top = channel
                }

                if (isClose) {
                    close++
                }
            }

            return if (close == 1) top else null
        }

        /**
         * The same name but for the case, spaces and punctuation, or for one letter added or left out (not changed: a short name with
         * another letter is another word). Not a name of fewer than [MIN_RENAMED_LENGTH] letters.
         */
        private fun isCloseName(name1: String?, name2: String?): Boolean {
            val first = toLettersAndDigits(name1)
            val second = toLettersAndDigits(name2)

            if (first.isEmpty() || second.isEmpty()) {
                return false
            }

            if (first == second) {
                return true
            }

            if (abs(first.length - second.length) != 1) {
                return false
            }

            val shorter = if (first.length < second.length) first else second
            val longer = if (first.length < second.length) second else first

            if (shorter.length < MIN_RENAMED_LENGTH) {
                return false
            }

            // The longer one without its first letter that differs is the shorter one
            var i = 0

            while (i < shorter.length && shorter[i] == longer[i]) {
                i++
            }

            return shorter.regionMatches(i, longer, i + 1, shorter.length - i)
        }

        private fun toLettersAndDigits(name: String?): String {
            if (name == null) {
                return ""
            }

            val result = StringBuilder()
            val lowerCase = name.lowercase(Locale.ROOT)

            for (c in lowerCase) {
                if (c.isLetterOrDigit()) {
                    result.append(c)
                }
            }

            return result.toString()
        }

        /**
         * Also when the clock was set back
         */
        private fun isDue(checkedMs: Long, periodMs: Long, now: Long): Boolean {
            return now - checkedMs >= periodMs || now < checkedMs
        }

        private fun isSameName(name1: String?, name2: String?): Boolean {
            return name1 != null && name2 != null && name1.trim { it <= ' ' }.equals(name2.trim { it <= ' ' }, ignoreCase = true)
        }

        /**
         * The names are matched ignoring case (see BlockedChannelData)
         */
        private fun toKey(name: String?): String? {
            if (name == null) {
                return null
            }

            val key = name.trim { it <= ' ' }.lowercase(Locale.ROOT)

            return if (key.isEmpty()) null else key
        }

        /**
         * Not a field with a tab or a line break in it (a channel name can have one)
         */
        private fun appendLine(content: StringBuilder, vararg fields: String?) {
            for (field in fields) {
                if (field == null || field.contains("\t") || field.contains("\n")) {
                    return
                }
            }

            content.append(fields.joinToString("\t")).append('\n')
        }
    }
}
