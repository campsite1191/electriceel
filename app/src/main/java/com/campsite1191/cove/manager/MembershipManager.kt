package com.campsite1191.cove.manager

import android.content.Context
import android.util.Log
import androidx.annotation.VisibleForTesting
import com.campsite1191.cove.config.prefs.MembersData
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.di.MediaServiceEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.util.coroutines.Coroutines.cacheIn
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Reads the channels the signed-in account is a member of, for the Member videos setting: any membership shows the members' videos and
 * sets the setting to Show (see MembersData.onMembershipsRead).<br></br>
 * Read once per account in a run, while the setting hides them, before the first cards with one are shown (see HiddenVideoResolver),
 * for [MAX_HOLD_MS] at most. A read that failed changes nothing: the cards are shown as the setting is, and it's read again for
 * later ones after [RETRY_PERIOD_MS].
 */
@Singleton
class MembershipManager @Inject constructor(
    @ApplicationContext private val mContext: Context,
    // Lazy: the app preferences reach the media service manager, which needs this manager's consumer, HiddenVideoResolver,
    // and the members' data reads the app preferences
    private val mMembersData: Lazy<MembersData>,
) {
    private var mLoader: Loader = Loader {
        YouTubeServiceManager.instance().getContentService().getMembershipChannelIdsObserve()
    }
    private var mAccountSource: AccountSource = AccountSource {
        // An entry point: MediaServiceManager holds this manager's consumer, HiddenVideoResolver, so injecting it would cycle
        WatchLaterManager.getAccountKey(MediaServiceEntryPoint.from(mContext).getSelectedAccount())
    }
    private val mReadAccounts: MutableSet<String> = ConcurrentHashMap.newKeySet<String>()
    private val mRunningReads = ConcurrentHashMap<String, Flow<Boolean>>() // by account
    private val mScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mReadStartTimes = ConcurrentHashMap<String, Long>() // by account
    private var mFailedAccount: String? = null
    private var mFailedTimeMs: Long = 0

    fun interface Loader {
        /**
         * @return the ids of the channels the account is a member of, empty for none, an error when they can't be read
         */
        fun getChannelIds(): Flow<List<String>>
    }

    fun interface AccountSource {
        /**
         * @return the signed-in account or null
         */
        fun getAccount(): String?
    }

    private fun getData(): MembersData {
        return mMembersData.get()
    }

    /**
     * The cards of the groups wait for the read (see [resolve]): one only the channel's members watch is among them, and the
     * setting hides them
     */
    fun isNeededFor(mediaGroups: List<MediaGroup?>): Boolean {
        return hasMembersVideo(mediaGroups) && getData().getMode() == SectionFilterData.MODE_HIDE
    }

    private fun hasMembersVideo(mediaGroups: List<MediaGroup?>): Boolean {
        for (mediaGroup in mediaGroups) {
            val items = mediaGroup?.mediaItems ?: continue

            for (item in items) {
                if (item != null && item.membersLabel != null) {
                    return true
                }
            }
        }

        return false
    }

    /**
     * Reads the memberships of the signed-in account, once in a run, before the cards are shown (see HiddenVideoResolver).
     * Completes once they're known, can't be read, or [MAX_HOLD_MS] after the read started: the read goes on, and applies to the
     * cards after.
     */
    fun resolve(): Flow<Boolean> {
        val account = mAccountSource.getAccount()
        val now = System.currentTimeMillis()

        // Signed out: a member of nothing. Shown already, or not hidden: nothing to change.
        if (account == null || mReadAccounts.contains(account) || getData().getMode() != SectionFilterData.MODE_HIDE) {
            return flowOf(true)
        }

        // Show the cards rather than wait again for a read that just failed
        if (account == mFailedAccount && now - mFailedTimeMs < RETRY_PERIOD_MS) {
            return flowOf(true)
        }

        val read = read(account)
        val startTimeMs = mReadStartTimes[account]
        // Not now: a read started just above started after it
        val leftMs = if (startTimeMs != null) MAX_HOLD_MS - (System.currentTimeMillis() - startTimeMs) else MAX_HOLD_MS

        if (leftMs <= 0) {
            return flowOf(true)
        }

        return flow {
            // The same end for every group that waits; the read goes on (see read)
            emit(withTimeoutOrNull(leftMs) { read.first() } ?: true)
        }
    }

    /**
     * One read per account at a time, shared by the groups that wait for it. It ends even when nobody waits for it anymore (cache).
     */
    private fun read(account: String): Flow<Boolean> {
        return mRunningReads.computeIfAbsent(account) {
            mReadStartTimes[account] = System.currentTimeMillis()

            mLoader.getChannelIds()
                .map { channelIds ->
                    apply(account, channelIds)
                    true
                }
                .catch { error ->
                    Log.e(TAG, String.format("Can't read the memberships: %s", error.message))
                    mFailedAccount = account
                    mFailedTimeMs = System.currentTimeMillis()
                    emit(true)
                }
                .onCompletion {
                    mRunningReads.remove(account)
                    mReadStartTimes.remove(account)
                }
                .cacheIn(mScope)
        }
    }

    private fun apply(account: String, channelIds: List<String>) {
        // Another account was picked while they were read: the setting is that one's now
        if (account != mAccountSource.getAccount()) {
            return
        }

        mReadAccounts.add(account)

        if (getData().onMembershipsRead(channelIds)) {
            Log.d(TAG, String.format("A member of %s channels: member videos are shown", channelIds.size))
        }
    }

    /**
     * Reads with the given ones from now on, and forgets what was read
     */
    @VisibleForTesting
    fun resetForTesting(loader: Loader, accountSource: AccountSource) {
        mLoader = loader
        mAccountSource = accountSource
        mReadAccounts.clear()
        mRunningReads.clear()
        mReadStartTimes.clear()
        mFailedAccount = null
        mFailedTimeMs = 0
    }

    @VisibleForTesting
    fun setFailedTimeForTesting(agoMs: Long) {
        mFailedTimeMs = System.currentTimeMillis() - agoMs
    }

    companion object {
        private val TAG = MembershipManager::class.java.simpleName
        private const val RETRY_PERIOD_MS = 60 * 1_000L

        // A single request (the TV guide): the cards aren't held longer than a slow one takes
        private const val MAX_HOLD_MS = 5_000L
    }
}
