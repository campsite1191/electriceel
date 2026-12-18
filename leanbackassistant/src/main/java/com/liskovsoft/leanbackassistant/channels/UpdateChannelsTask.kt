package com.liskovsoft.leanbackassistant.channels

import android.content.Context
import android.util.Log
import androidx.annotation.RequiresApi
import com.liskovsoft.leanbackassistant.media.AccountChannels
import com.liskovsoft.leanbackassistant.media.ClipService
import com.liskovsoft.leanbackassistant.media.Playlist
import com.liskovsoft.leanbackassistant.recommendations.RecommendationsProvider
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.sharedutils.prefs.GlobalPreferences

@RequiresApi(21)
class UpdateChannelsTask(context: Context) {
    private val mContext: Context = context
    private val mPrefs: GlobalPreferences
    private val mService: ClipService

    init {
        Log.d(TAG, "Creating GlobalPreferences...")
        mPrefs = GlobalPreferences.instance(context)
        mService = ClipService.instance(context)
    }

    /**
     * One run at a time: rescheduling (see UpdateChannelsWorker.schedule) starts a run while the last one is still going,
     * and two runs would both publish a new channel
     */
    fun run() {
        synchronized(RUN_LOCK) {
            updateChannels()
            updateRecommendations()
        }
    }

    /**
     * The channels every account chose, each with the videos of its account. The rest are deleted: the ones not chosen
     * anymore, and the ones of an account signed out of.
     */
    private fun updateChannels() {
        if (!Helpers.isATVChannelsSupported(mContext)) {
            return
        }

        val accounts = mService.accountChannels

        if (accounts == null) { // not known yet: left as they are
            return
        }

        val providerIds = HashSet<String>()

        for (account in accounts) {
            for (playlist in mService.getChannels(account)) {
                // Kept even when it can't be updated now (e.g. offline)
                providerIds.add(playlist.playlistId)

                try {
                    mService.call<Any?>(account) {
                        updateOrPublishChannel(playlist)
                        null
                    }
                } catch (e: Exception) { // the next channel is updated anyway
                    Log.e(TAG, e.message ?: e.toString())
                    e.printStackTrace()
                }
            }
        }

        try {
            ChannelsProvider.deleteChannelsExcept(mContext, providerIds)
        } catch (e: Exception) {
            Log.e(TAG, e.message ?: e.toString())
            e.printStackTrace()
        }
    }

    private fun updateRecommendations() {
        if (Helpers.isATVRecommendationsSupported(mContext)) {
            try {
                updateOrPublishRecommendations(getSinglePreferredPlaylist())
            } catch (e: Exception) {
                Log.e(TAG, e.message ?: e.toString())
                e.printStackTrace()
            }
        }
    }

    private fun getSinglePreferredPlaylist(): Playlist? {
        return when (mPrefs.recommendedPlaylistType) {
            GlobalPreferences.PLAYLIST_TYPE_RECOMMENDATIONS -> mService.recommendedPlaylist
            GlobalPreferences.PLAYLIST_TYPE_SUBSCRIPTIONS -> mService.subscriptionsPlaylist
            GlobalPreferences.PLAYLIST_TYPE_HISTORY -> mService.historyPlaylist
            else -> null
        }
    }

    private fun updateOrPublishRecommendations(playlist: Playlist?) {
        Log.d(TAG, "Syncing recommended: ${playlist?.name}")
        RecommendationsProvider.createOrUpdateRecommendations(mContext, playlist)
    }

    private fun updateOrPublishChannel(playlist: Playlist) {
        Log.d(TAG, "Syncing channel: ${playlist.name}")
        ChannelsProvider.createOrUpdateChannel(mContext, playlist)
    }

    companion object {
        private const val TAG = "UpdateChannelsTask"
        private val RUN_LOCK = Any()
    }
}
