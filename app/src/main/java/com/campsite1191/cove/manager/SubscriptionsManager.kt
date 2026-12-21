package com.campsite1191.cove.manager

import com.campsite1191.cove.di.MediaServiceEntryPoint
import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.util.helpers.FileHelpers
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.cacheIn
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Collections
import java.util.HashMap
import java.util.HashSet
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.flow

/**
 * Knows the channels the signed-in account is subscribed to, by id and by name, for the filters of the channels (see ChannelGroupFilter):
 * every subscribed channel, hidden from the areas picked for them, and a channel of a subscription group by the name it has now, when the
 * card has its name alone (see ChannelGroupServiceWrapper.containsChannel).<br></br>
 * The list (a single request) is read before the first cards that need it are shown (see HiddenVideoResolver), for [MAX_HOLD_MS]
 * at most. It's kept on disk, so a start doesn't wait for it, and read again in the background once it's [REFRESH_PERIOD_MS] old.
 * A channel subscribed to or unsubscribed from in the app counts right away (see [onSubscriptionChanged]).<br></br>
 * Signed out, nothing is known: the channels kept on the device aren't read.
 */
class SubscriptionsManager private constructor(context: Context) {
    private var mLoader: Loader = Loader {
        YouTubeServiceManager.instance().getContentService().getSubscribedChannelsWithIdsObserve()
            .map { toChannels(it) }
    }
    private var mAccountSource: AccountSource = AccountSource {
        WatchLaterManager.getAccountKey(MediaServiceEntryPoint.from(context).getSelectedAccount())
    }
    private val mChannelsFile: File = File(FileHelpers.getFilesDir(context), CHANNELS_FILE)

    @Volatile
    private var mSnapshot: Snapshot? = null // null while no list is known
    private val mRunningLoads = ConcurrentHashMap<String, Flow<Boolean>>() // by account
    private val mLoadStartTimes = ConcurrentHashMap<String, Long>() // by account
    private var mFailedAccount: String? = null
    private var mFailedTimeMs: Long = 0

    // The list saved on disk is known
    private val mRestored = MutableSharedFlow<Boolean>(replay = 1)
    private val mScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mSaveChannels = Runnable { Coroutines.runAsync { saveChannels() } }

    init {
        Coroutines.runAsync { restoreChannels() }
    }

    fun interface Loader {
        /**
         * @return the name of each subscribed channel (or null) by its id, an error when they can't be read
         */
        fun getChannels(): Flow<Map<String, String?>>
    }

    fun interface AccountSource {
        /**
         * @return the signed-in account or null
         */
        fun getAccount(): String?
    }

    /**
     * The subscriptions of one account
     */
    private class Snapshot(account: String, namesById: Map<String, String?>, val loadedTimeMs: Long) {
        val account: String = account
        val namesById: Map<String, String?> = Collections.unmodifiableMap(namesById)
        val idsByName: Map<String, Set<String>> // two channels may have one name

        init {
            val idsByName = HashMap<String, MutableSet<String>>()

            for ((id, name) in namesById) {
                if (name != null) {
                    var ids = idsByName[name]

                    if (ids == null) {
                        ids = HashSet()
                        idsByName[name] = ids
                    }

                    ids.add(id)
                }
            }

            this.idsByName = idsByName
        }
    }

    /**
     * The signed-in account is subscribed to the channel, as far as it's known: by the id when the card has one, otherwise by the name
     */
    fun contains(channelId: String?, name: String?): Boolean {
        val snapshot = getSnapshot() ?: return false

        return if (channelId != null) snapshot.namesById.containsKey(channelId) else name != null && snapshot.idsByName.containsKey(name)
    }

    /**
     * The name of the subscribed channel, null when it isn't known
     */
    fun getName(channelId: String?): String? {
        val snapshot = getSnapshot()

        return if (snapshot != null && channelId != null) snapshot.namesById[channelId] else null
    }

    /**
     * The ids of the subscribed channels of the name, as far as they're known
     */
    fun getChannelIds(name: String?): Collection<String> {
        val snapshot = getSnapshot()
        val ids = if (snapshot != null && name != null) snapshot.idsByName[name] else null

        return ids ?: emptySet()
    }

    /**
     * The list of the signed-in account
     */
    private fun getSnapshot(): Snapshot? {
        val snapshot = mSnapshot

        return if (snapshot != null && snapshot.account == mAccountSource.getAccount()) snapshot else null
    }

    /**
     * Reads the list of the signed-in account before the cards are shown (see HiddenVideoResolver).
     * A known list is used as it is and read again in the background once it's old.
     * Completes once the list is known, can't be read, or [MAX_HOLD_MS] after the read started: the read goes on, and applies
     * to the cards after.
     */
    fun resolve(): Flow<Boolean> {
        return mRestored.take(1).flatMapConcat { resolveNow() }
    }

    private fun resolveNow(): Flow<Boolean> {
        val account = mAccountSource.getAccount()

        // Signed out: subscribed to nothing
        if (account == null) {
            return flowOf(true)
        }

        val snapshot = mSnapshot
        val now = System.currentTimeMillis()

        if (snapshot != null && account == snapshot.account) {
            if (now - snapshot.loadedTimeMs >= REFRESH_PERIOD_MS && !isRetryPending(account, now)) {
                Coroutines.execute(load(account))
            }

            return flowOf(true)
        }

        // Show the cards rather than wait again for a list that just failed
        if (isRetryPending(account, now)) {
            return flowOf(true)
        }

        val loadObservable = load(account)
        val startTimeMs = mLoadStartTimes[account]
        // The same end for every group that waits
        val leftMs = if (startTimeMs != null) MAX_HOLD_MS - (System.currentTimeMillis() - startTimeMs) else MAX_HOLD_MS

        if (leftMs <= 0) {
            return flowOf(true)
        }

        // The load goes on after the wait ends (see load)
        return flow {
            // The same end for every group that waits; the load goes on (see load)
            emit(withTimeoutOrNull(leftMs) { loadObservable.first() } ?: true)
        }
    }

    private fun isRetryPending(account: String, now: Long): Boolean {
        return account == mFailedAccount && now - mFailedTimeMs < RETRY_PERIOD_MS
    }

    /**
     * One load per account at a time, shared by the groups that need it. It ends even when nobody waits for it anymore (cache).
     */
    private fun load(account: String): Flow<Boolean> {
        return mRunningLoads.computeIfAbsent(account) {
            mLoadStartTimes[account] = System.currentTimeMillis()

            mLoader.getChannels()
                .map { channels ->
                    apply(account, channels)
                    true
                }
                .catch { error ->
                    Log.e(TAG, String.format("Can't read the subscriptions: %s", error.message))
                    mFailedAccount = account
                    mFailedTimeMs = System.currentTimeMillis()
                    emit(true)
                }
                .onCompletion {
                    mRunningLoads.remove(account)
                    mLoadStartTimes.remove(account)
                }
                .cacheIn(mScope)
        }
    }

    private fun apply(account: String, channels: Map<String, String?>) {
        // Another account was picked while it loaded
        if (account != mAccountSource.getAccount()) {
            return
        }

        mSnapshot = Snapshot(account, HashMap(channels), System.currentTimeMillis())
        mFailedAccount = null
        Utils.postDelayed(mSaveChannels, SAVE_DELAY_MS)
    }

    /**
     * The signed-in account subscribed to the channel in the app, or unsubscribed from it
     *
     * @param name the channel's name or null. A collaboration's "X and Y" isn't one (see CollaborationManager).
     */
    fun onSubscriptionChanged(channelId: String?, name: String?, isSubscribed: Boolean) {
        val snapshot = getSnapshot()
        var channelName = name

        if (CollaborationManager.isCandidate(channelName)) {
            channelName = null
        }

        if (channelId == null || snapshot == null) {
            return
        }

        val isKnown = snapshot.namesById.containsKey(channelId)
        // The name it has now, when the card knows it
        val isRenamed = channelName != null && channelName != snapshot.namesById[channelId]

        if (if (isSubscribed) isKnown && !isRenamed else !isKnown) {
            return
        }

        val channels = HashMap(snapshot.namesById)

        if (isSubscribed) {
            channels[channelId] = channelName ?: channels[channelId]
        } else {
            channels.remove(channelId)
        }

        mSnapshot = Snapshot(snapshot.account, channels, snapshot.loadedTimeMs)
        Utils.postDelayed(mSaveChannels, SAVE_DELAY_MS)
    }

    /**
     * Reads with the given ones from now on and forgets the list
     */
    @VisibleForTesting
    fun resetForTesting(loader: Loader, accountSource: AccountSource) {
        mLoader = loader
        mAccountSource = accountSource
        mSnapshot = null
        mRunningLoads.clear()
        mLoadStartTimes.clear()
        mFailedAccount = null
        mFailedTimeMs = 0
        mRestored.tryEmit(true)
    }

    /**
     * Makes the list look read the given time ago
     */
    @VisibleForTesting
    fun setLoadedTimeForTesting(agoMs: Long) {
        val snapshot = mSnapshot

        if (snapshot != null) {
            mSnapshot = Snapshot(snapshot.account, HashMap(snapshot.namesById), System.currentTimeMillis() - agoMs)
        }
    }

    @VisibleForTesting
    fun setFailedTimeForTesting(agoMs: Long) {
        mFailedTimeMs = System.currentTimeMillis() - agoMs
    }

    /**
     * Forgets the list in memory and reads the one on disk again, as a start of the app does
     */
    @VisibleForTesting
    fun restoreForTesting() {
        Utils.sHandler.removeCallbacks(mSaveChannels)
        saveChannels()
        mSnapshot = null
        restoreChannels()
    }

    private fun restoreChannels() {
        var restored: Snapshot? = null

        try {
            restored = readChannels()
        } catch (e: RuntimeException) {
            Log.e(TAG, String.format("Can't read %s: %s", mChannelsFile, e.message))
        }

        val result = restored

        // Changed on the main thread only. Always emitted: the cards wait for it.
        Utils.post {
            // A list read from the network meanwhile is newer
            if (mSnapshot == null && result != null) {
                mSnapshot = result
            }

            mRestored.tryEmit(true)
        }
    }

    /**
     * The file: the account, the time the list was read, then a channel per line: its id, a tab and its name (none when unknown)
     */
    private fun readChannels(): Snapshot? {
        val content = FileHelpers.getFileContents(mChannelsFile)
        val lines = content?.split("\n")?.dropLastWhile { it.isEmpty() } ?: emptyList()

        if (lines.size < 2 || lines[0].isEmpty()) {
            return null
        }

        val channels = HashMap<String, String?>()

        for (i in 2 until lines.size) {
            val tab = lines[i].indexOf('\t')

            if (tab > 0) {
                val name = lines[i].substring(tab + 1)
                channels[lines[i].substring(0, tab)] = if (name.isEmpty()) null else name
            }
        }

        // An unreadable time makes it old: it's read again at the first use
        return Snapshot(lines[0], channels, Helpers.parseLong(lines[1], 0L))
    }

    private fun saveChannels() {
        val snapshot = mSnapshot

        if (snapshot == null || snapshot.account.contains("\n")) {
            return
        }

        val content = StringBuilder()
            .append(snapshot.account).append('\n')
            .append(snapshot.loadedTimeMs).append('\n')

        for ((id, name) in snapshot.namesById) {
            // A name on two lines is left out: the id still tells the channel
            content.append(id).append('\t').append(if (name != null && name.indexOf('\n') == -1) name else "").append('\n')
        }

        val parent = mChannelsFile.parentFile

        if (parent != null && (parent.exists() || parent.mkdirs())) {
            FileHelpers.stringToFile(content.toString(), mChannelsFile)
        }
    }

    companion object {
        private val TAG = SubscriptionsManager::class.java.simpleName
        private const val CHANNELS_FILE = "subscriptions/channels.txt"
        private const val REFRESH_PERIOD_MS = 30L * 60 * 1_000
        private const val RETRY_PERIOD_MS = 60L * 1_000
        private const val SAVE_DELAY_MS = 10_000L

        // A single request: the cards aren't held longer than a slow one takes
        private const val MAX_HOLD_MS = 5_000L

        @SuppressLint("StaticFieldLeak")
        private var sInstance: SubscriptionsManager? = null

        /**
         * Also off the main thread: the cards are filtered there too (see ChannelGroupServiceWrapper.containsChannel)
         */
        @JvmStatic
        @Synchronized
        fun instance(context: Context?): SubscriptionsManager {
            if (sInstance == null) {
                sInstance = SubscriptionsManager(context!!.applicationContext)
            }

            return sInstance!!
        }

        private fun toChannels(group: MediaGroup): Map<String, String?> {
            val channels = HashMap<String, String?>()
            val items = group.mediaItems

            if (items != null) {
                for (item in items) {
                    if (item != null) {
                        val channelId = item.channelId

                        if (channelId != null) {
                            channels[channelId] = item.title
                        }
                    }
                }
            }

            return channels
        }
    }
}
