package com.campsite1191.cove.manager

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log

import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.helpers.MessageHelpers
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.util.LoadingManager
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager

import java.util.Collections
import java.util.HashSet

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.map
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe

/**
 * Keeps Child mode to the channels the account is subscribed to: another channel doesn't open (e.g. from the featured
 * channels of a channel page or with the channel button of the player), and its card is hidden on a channel page (see VideoGroup).<br/>
 * The subscriptions are read again when a channel opens and they're [REFRESH_PERIOD_MS] old,
 * or [RETRY_PERIOD_MS] old when the channel isn't one of them (it might have just been subscribed to).<br/>
 * When they can't be read, only the channels known to be subscribed to open (see ContentService.getSubscribedChannelIdsObserve).
 */
class ChildModeManager private constructor(private val mContext: Context) {
    private var mLoader: Loader = Loader {
        YouTubeServiceManager.instance().getContentService().getSubscribedChannelIdsObserve()
    }
    private var mAccountSource: AccountSource = AccountSource {
        WatchLaterManager.getAccountKey(MediaServiceManager.instance().getSelectedAccount())
    }
    @Volatile
    private var mSnapshot: Snapshot? = null // null while no list is known
    private var mCheckAction: Job? = null

    fun interface Loader {
        /**
         * @return the ids of the subscribed channels, an error when they can't be read
         */
        fun getChannelIds(): Flow<List<String>>
    }

    fun interface AccountSource {
        /**
         * @return the signed-in account or null
         */
        fun getAccount(): String?
    }

    /**
     * The subscriptions of one account (null when signed out)
     */
    private class Snapshot(val account: String?, val channelIds: Set<String>, val loadedTimeMs: Long)

    /**
     * The card of the channel isn't shown: Child mode is on and the channel isn't known to be subscribed to
     */
    fun isHidden(channelId: String?): Boolean = isChecked(channelId) && !contains(channelId)

    /**
     * Runs the action when the channel may be opened. Otherwise tells it isn't available.<br/>
     * Without the id there's nothing to check: it's checked once it's known (see ChannelPresenter.openChannel).
     * A new check drops the one still waiting for the subscriptions.
     */
    fun checkChannel(context: Context?, channelId: String?, onAllowed: Runnable) {
        Coroutines.disposeActions(mCheckAction)

        if (!isChecked(channelId)) {
            onAllowed.run()
            return
        }

        val account = mAccountSource.getAccount()
        val snapshot = getSnapshot(account)
        val isKnown = snapshot != null && channelId != null && snapshot.channelIds.contains(channelId)
        val ageMs = if (snapshot != null) System.currentTimeMillis() - snapshot.loadedTimeMs else Long.MAX_VALUE

        if (ageMs < (if (isKnown) REFRESH_PERIOD_MS else RETRY_PERIOD_MS)) {
            apply(context, isKnown, onAllowed)
            return
        }

        LoadingManager.showLoading(context, true)

        mCheckAction = load(account)
            .onCompletion { LoadingManager.showLoading(context, false) }
            .subscribe(
                { _ ->
                    // Before the action: it might show a loading of its own (e.g. of the channel rows)
                    LoadingManager.showLoading(context, false)
                    apply(context, contains(channelId), onAllowed)
                },
                { error -> Log.e(TAG, String.format("checkChannel error: %s", error.message)) }
            )
    }

    private fun isChecked(channelId: String?): Boolean =
        channelId != null && (channelId.startsWith(CHANNEL_ID_PREFIX) || channelId.startsWith(HANDLE_PREFIX))
                && GeneralData.instance(mContext).isChildModeEnabled

    private fun contains(channelId: String?): Boolean {
        val snapshot = getSnapshot(mAccountSource.getAccount())

        return snapshot != null && channelId != null && snapshot.channelIds.contains(channelId)
    }

    /**
     * The known subscriptions of the account
     */
    private fun getSnapshot(account: String?): Snapshot? {
        val snapshot = mSnapshot

        return if (snapshot != null && Helpers.equals(snapshot.account, account)) snapshot else null
    }

    /**
     * Completes with whether they were read. When they weren't, the ones known before stay.
     */
    private fun load(account: String?): Flow<Boolean> =
        mLoader.getChannelIds()
            .map { channelIds ->
                // Another account was picked while it loaded
                if (Helpers.equals(account, mAccountSource.getAccount())) {
                    mSnapshot = Snapshot(account, Collections.unmodifiableSet(HashSet(channelIds)), System.currentTimeMillis())
                }

                true
            }
            .catch { error ->
                Log.e(TAG, String.format("Can't read the subscriptions: %s", error.message))
                emit(false)
            }

    /**
     * Reads with the given ones from now on and forgets the subscriptions
     */
    fun resetForTesting(loader: Loader, accountSource: AccountSource) {
        Coroutines.disposeActions(mCheckAction)
        mLoader = loader
        mAccountSource = accountSource
        mSnapshot = null
    }

    /**
     * Makes the subscriptions look read the given time ago
     */
    fun setLoadedTimeForTesting(agoMs: Long) {
        val snapshot = mSnapshot ?: return

        mSnapshot = Snapshot(snapshot.account, snapshot.channelIds, System.currentTimeMillis() - agoMs)
    }

    companion object {
        private const val TAG = "ChildModeManager"
        private const val REFRESH_PERIOD_MS = 5 * 60 * 1_000L
        private const val RETRY_PERIOD_MS = 30 * 1_000L
        // A channel id, or a handle from a link (see IntentExtractor.extractChannelId). Not a playlist opened as a channel ("VL" + its id).
        private const val CHANNEL_ID_PREFIX = "UC"
        private const val HANDLE_PREFIX = "@"

        @field:SuppressLint("StaticFieldLeak")
        private var sInstance: ChildModeManager? = null

        @JvmStatic
        fun instance(context: Context?): ChildModeManager =
            sInstance ?: ChildModeManager(context!!.applicationContext).also { sInstance = it }

        private fun apply(context: Context?, isAllowed: Boolean, onAllowed: Runnable) {
            if (isAllowed) {
                onAllowed.run()
            } else {
                MessageHelpers.showMessage(context, R.string.child_mode_channel_unavailable)
            }
        }
    }
}
