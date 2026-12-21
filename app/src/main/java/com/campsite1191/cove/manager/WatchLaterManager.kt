package com.campsite1191.cove.manager

import com.campsite1191.cove.di.MediaServiceEntryPoint
import android.annotation.SuppressLint
import android.content.Context
import android.util.Log

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.util.helpers.FileHelpers
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.cacheIn
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.config.prefs.WatchLaterData
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager

import java.io.File
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.flow

/**
 * Knows the videos in the signed-in account's Watch later, to mark or hide them in the sections picked in the
 * Watch later setting (see VideoGroup).<br></br>
 * The whole playlist is read (15 videos a request) before the first cards that need it are shown (see HiddenVideoResolver),
 * for [MAX_HOLD_MS] at most.
 * It's kept on disk, so a start doesn't wait for it, and read again in the background once it's [REFRESH_PERIOD_MS] old.<br></br>
 * Videos added or removed in the app count right away (see [onPlaylistEdited]), and it's read again at once
 * when YouTube changed it (see [reload]).<br></br>
 * The cards already shown follow each change, in every row and on every screen that has the video (see [OnChanged]).
 */
class WatchLaterManager private constructor(private val mContext: Context) {
    private val mIdsFile: File
    private var mLoader: Loader
    private var mAccountSource: AccountSource
    @Volatile
    private var mSnapshot: Snapshot? = null // null while no list is known
    private val mRunningLoads = ConcurrentHashMap<String, Flow<Boolean>>() // by account
    private val mLoadStartTimes: MutableMap<String, Long> = ConcurrentHashMap() // by account
    // Added (true) or removed while a load runs: the list it reads might be older
    private val mPendingEdits: MutableMap<String, Boolean> = ConcurrentHashMap()
    // The accounts whose running load might read the list as it was before YouTube changed it (see reload)
    private val mStaleLoads: MutableSet<String> = ConcurrentHashMap.newKeySet<String>()
    private var mFailedAccount: String? = null
    private var mFailedTimeMs: Long = 0
    // The list saved on disk is known
    private val mRestored = MutableSharedFlow<Boolean>(replay = 1)
    private val mScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mSaveIds: Runnable = Runnable { Coroutines.runAsync(Runnable { saveIds() }) }

    init {
        mLoader = Loader { YouTubeServiceManager.instance().getContentService().getWatchLaterVideoIdsObserve() }
        mAccountSource = AccountSource {
            getAccountKey(MediaServiceEntryPoint.from(mContext).getSelectedAccount())
        }
        mIdsFile = File(FileHelpers.getFilesDir(mContext), IDS_FILE)
        Coroutines.runAsync(Runnable { restoreIds() })
    }

    fun interface Loader {
        /**
         * @return every video id in Watch later, an error when it can't be read
         */
        fun getVideoIds(): Flow<List<String>>
    }

    fun interface OnChanged {
        /**
         * Videos went in Watch later or out of it: edited in the app, or found when the list is read again (e.g. edited on
         * another device). On the main thread.
         *
         * @param changes by video id: it's in Watch later now (true) or not (false)
         */
        fun onChanged(changes: Map<String, Boolean>)
    }

    fun interface AccountSource {
        /**
         * @return the signed-in account or null
         */
        fun getAccount(): String?
    }

    /**
     * The list of one account
     */
    private class Snapshot(val account: String, val videoIds: Set<String>, val loadedTimeMs: Long)

    /**
     * Watch later videos are looked for in the section (MediaGroup.TYPE_*)
     */
    fun isEnabled(sectionId: Int): Boolean {
        return getData().isEnabled(sectionId)
    }

    fun isHidden(sectionId: Int): Boolean {
        return getData().isHidingEnabled(sectionId)
    }

    /**
     * Not kept, like in OldVideoFilter: after WatchLaterData.resetInstanceForTesting a kept one would be stale
     */
    private fun getData(): WatchLaterData {
        return WatchLaterData.instance(mContext)
    }

    /**
     * The video is in the signed-in account's Watch later, as far as it's known
     */
    fun contains(videoId: String?): Boolean {
        val snapshot = mSnapshot

        return videoId != null && snapshot != null && snapshot.videoIds.contains(videoId) &&
                snapshot.account == mAccountSource.getAccount()
    }

    /**
     * For the menus: like [contains], but only while the setting marks or hides them, since the list is kept fresh only then
     */
    fun isInWatchLater(videoId: String?): Boolean {
        return isListKnown() && contains(videoId)
    }

    /**
     * For the menus: the signed-in account's list is known and kept fresh (see [isInWatchLater]), so a video it doesn't
     * have isn't in Watch later
     */
    fun isListKnown(): Boolean {
        val snapshot = mSnapshot

        return getData().getMode() != SectionFilterData.MODE_SHOW && snapshot != null &&
                snapshot.account == mAccountSource.getAccount()
    }

    /**
     * Reads the list of the signed-in account before the cards are shown (see HiddenVideoResolver).
     * A known list is used as it is and read again in the background once it's old.
     * Completes once the list is known or can't be read.
     */
    fun resolve(): Flow<Boolean> {
        return mRestored.take(1).flatMapConcat { resolveNow() }
    }

    private fun resolveNow(): Flow<Boolean> {
        val account = mAccountSource.getAccount()

        // Signed out: there's no Watch later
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

        return hold(account)
    }

    /**
     * Waits for the list for [MAX_HOLD_MS] after its load started, the same end for every group that waits.
     * The cards are then shown, and the list applies to the next ones once it's read.
     */
    private fun hold(account: String): Flow<Boolean> {
        val loadObservable = load(account)
        val startTimeMs = mLoadStartTimes[account]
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
        return mRunningLoads.computeIfAbsent(account) { _ ->
            mPendingEdits.clear()
            mStaleLoads.remove(account)
            mLoadStartTimes[account] = System.currentTimeMillis()

            mLoader.getVideoIds()
                .map { videoIds ->
                    // Read again once it ends (see doFinally)
                    if (!mStaleLoads.contains(account)) {
                        apply(account, videoIds)
                    }

                    true
                }
                .catch { error ->
                    Log.e(TAG, String.format("Can't read Watch later: %s", error.message))
                    mFailedAccount = account
                    mFailedTimeMs = System.currentTimeMillis()
                    emit(true)
                }
                .onCompletion {
                    mRunningLoads.remove(account)
                    mLoadStartTimes.remove(account)

                    // Not for an account left meanwhile: the list read would be the one picked now's (see apply)
                    if (mStaleLoads.contains(account) && account == mAccountSource.getAccount()) {
                        Coroutines.execute(load(account))
                    }
                }
                .cacheIn(mScope)
        }
    }

    /**
     * YouTube changed Watch later in a way the app can't follow video by video (e.g. it removed the watched videos):
     * it's read again now, or at its next use while the setting shows them.
     * A load already running might read it as it was, so what that one reads is dropped and it's read again after.
     */
    fun reload() {
        val account = mAccountSource.getAccount() ?: return

        // Nothing needs it while the setting shows them: it's read again at its next use (see resolveNow)
        if (getData().getMode() == SectionFilterData.MODE_SHOW) {
            val snapshot = mSnapshot

            if (snapshot != null) {
                mSnapshot = Snapshot(snapshot.account, snapshot.videoIds, 0)
                Utils.postDelayed(mSaveIds, SAVE_DELAY_MS)
            }

            return
        }

        mStaleLoads.add(account)
        Coroutines.execute(load(account))
    }

    private fun apply(account: String, videoIds: List<String>) {
        // Another account was picked while it loaded
        if (account != mAccountSource.getAccount()) {
            return
        }

        val result = HashSet(videoIds)

        for ((videoId, isAdded) in mPendingEdits.entries) {
            if (isAdded) {
                result.add(videoId)
            } else {
                result.remove(videoId)
            }
        }

        mPendingEdits.clear()
        val previous = mSnapshot
        mSnapshot = Snapshot(account, Collections.unmodifiableSet(result), System.currentTimeMillis())
        mFailedAccount = null
        Utils.postDelayed(mSaveIds, SAVE_DELAY_MS)
        // The cards shown meanwhile were marked by the list before
        notifyChanged(getChanges(previous, account, result))
    }

    private fun onWatchLaterEdited(videoId: String, isAdded: Boolean) {
        if (mRunningLoads.isNotEmpty()) {
            mPendingEdits[videoId] = isAdded
        }

        val snapshot = mSnapshot

        if (snapshot == null || snapshot.account != mAccountSource.getAccount() ||
            snapshot.videoIds.contains(videoId) == isAdded) {
            return
        }

        val videoIds = HashSet(snapshot.videoIds)

        if (isAdded) {
            videoIds.add(videoId)
        } else {
            videoIds.remove(videoId)
        }

        mSnapshot = Snapshot(snapshot.account, Collections.unmodifiableSet(videoIds), snapshot.loadedTimeMs)
        Utils.postDelayed(mSaveIds, SAVE_DELAY_MS)
    }

    /**
     * Reads with the given ones from now on and forgets the list
     */
    fun resetForTesting(loader: Loader, accountSource: AccountSource) {
        mLoader = loader
        mAccountSource = accountSource
        mSnapshot = null
        mRunningLoads.clear()
        mLoadStartTimes.clear()
        mPendingEdits.clear()
        mStaleLoads.clear()
        mFailedAccount = null
        mRestored.tryEmit(true)
    }

    /**
     * Makes the list look read the given time ago
     */
    fun setLoadedTimeForTesting(agoMs: Long) {
        val snapshot = mSnapshot ?: return

        mSnapshot = Snapshot(snapshot.account, snapshot.videoIds, System.currentTimeMillis() - agoMs)
    }

    private fun restoreIds() {
        val result = try {
            readIds()
        } catch (e: RuntimeException) {
            Log.e(TAG, String.format("Can't read %s: %s", mIdsFile, e.message))
            null
        }

        // Changed on the main thread only. Always emitted: the cards wait for it.
        Utils.post(Runnable {
            // A list read from the network meanwhile is newer
            if (mSnapshot == null && result != null) {
                mSnapshot = result
            }

            mRestored.tryEmit(true)
        })
    }

    /**
     * The file: the account, the time the list was read, then a video id per line
     */
    private fun readIds(): Snapshot? {
        val content = FileHelpers.getFileContents(mIdsFile)
        // As String.split: the last newline doesn't add an empty line
        val lines: List<String> = content?.split("\n")?.dropLastWhile { it.isEmpty() } ?: emptyList()

        if (lines.size < 2 || lines[0].isEmpty()) {
            return null
        }

        val videoIds = HashSet<String>()

        for (i in 2 until lines.size) {
            if (lines[i].isNotEmpty()) {
                videoIds.add(lines[i])
            }
        }

        // An unreadable time makes it old: it's read again at the first use
        return Snapshot(lines[0], Collections.unmodifiableSet(videoIds), Helpers.parseLong(lines[1], 0L))
    }

    private fun saveIds() {
        val snapshot = mSnapshot ?: return

        if (snapshot.account.contains("\n")) {
            return
        }

        val content = StringBuilder()
            .append(snapshot.account).append('\n')
            .append(snapshot.loadedTimeMs).append('\n')

        for (videoId in snapshot.videoIds) {
            content.append(videoId).append('\n')
        }

        val parent = mIdsFile.parentFile

        if (parent != null && (parent.exists() || parent.mkdirs())) {
            FileHelpers.stringToFile(content.toString(), mIdsFile)
        }
    }

    companion object {
        private val TAG = WatchLaterManager::class.java.simpleName
        const val WATCH_LATER_PLAYLIST_ID = "WL"
        const val WATCH_LATER_CHANNEL_ID = "VLWL" // the playlist opened as a channel
        private const val IDS_FILE = "watchlater/video_ids.txt"
        private const val REFRESH_PERIOD_MS = 15 * 60 * 1_000L
        private const val RETRY_PERIOD_MS = 60 * 1_000L
        private const val SAVE_DELAY_MS = 10_000L
        // A long list (5000 videos at most) takes a minute to read. The cards aren't held that long.
        private const val MAX_HOLD_MS = 10_000L

        @SuppressLint("StaticFieldLeak")
        private var sInstance: WatchLaterManager? = null
        private var sOnChanged: OnChanged? = null

        @JvmStatic
        fun instance(context: Context?): WatchLaterManager {
            if (sInstance == null) {
                sInstance = WatchLaterManager(context!!.applicationContext)
            }

            return sInstance!!
        }

        /**
         * The cards show the Watch later playlist itself, where every video is in it (e.g. its row in Playlists or in Home)
         */
        @JvmStatic
        fun isWatchLaterPlaylist(group: VideoGroup?, video: Video): Boolean {
            val mediaGroup = group?.getMediaGroup()

            // A playlist is opened as the channel "VL" + its id. Its cards play in it.
            return (mediaGroup != null && WATCH_LATER_CHANNEL_ID == mediaGroup.channelId) ||
                    WATCH_LATER_PLAYLIST_ID == video.playlistId
        }

        /**
         * The key the list is kept by: the email or, when there's none, the name
         */
        @JvmStatic
        fun getAccountKey(account: Account?): String? {
            if (account == null) {
                return null
            }

            return account.email ?: account.name
        }

        /**
         * Told about each change of Watch later, to show it on the cards at once. Called when the app starts.
         */
        @JvmStatic
        fun setOnChanged(listener: OnChanged?) {
            sOnChanged = listener
        }

        /**
         * A video was added to a playlist or removed from it in the app, and the change was saved
         */
        @JvmStatic
        fun onPlaylistEdited(context: Context?, playlistId: String?, video: Video?, isAdded: Boolean) {
            // No context before the app is initialized (GlobalPreferences)
            val videoId = video?.videoId

            if (context == null || WATCH_LATER_PLAYLIST_ID != playlistId || videoId == null) {
                return
            }

            val manager = instance(context)
            manager.onWatchLaterEdited(videoId, isAdded)
            // Also when the list had it already: a card shown before the list was read again doesn't
            notifyChanged(Collections.singletonMap(videoId, isAdded))
        }

        private fun notifyChanged(changes: Map<String, Boolean>) {
            val listener = sOnChanged

            if (listener != null && changes.isNotEmpty()) {
                listener.onChanged(changes)
            }
        }

        /**
         * What the list read changes for the cards already shown: the videos added and removed since the list before.
         * Without a list of the account before, each of its videos: the cards shown before it was read (e.g. while it was read
         * for longer than they were held, or when another account was picked) know none of them.
         */
        private fun getChanges(previous: Snapshot?, account: String, videoIds: Set<String>): Map<String, Boolean> {
            val changes: MutableMap<String, Boolean> = HashMap()

            if (previous == null || previous.account != account) {
                for (videoId in videoIds) {
                    changes[videoId] = true
                }

                return changes
            }

            for (videoId in videoIds) {
                if (!previous.videoIds.contains(videoId)) {
                    changes[videoId] = true
                }
            }

            for (videoId in previous.videoIds) {
                if (!videoIds.contains(videoId)) {
                    changes[videoId] = false
                }
            }

            return changes
        }
    }
}
