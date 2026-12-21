package com.campsite1191.cove.manager

import com.campsite1191.cove.di.MediaServiceEntryPoint
import com.campsite1191.cove.util.prefs.GlobalPreferences
import android.content.Context
import android.util.Log
import com.campsite1191.cove.util.coroutines.OnError
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.media.youtubeapi.service.YouTubeMediaItemService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onCompletion
import java.util.concurrent.ConcurrentHashMap

/**
 * Sends YouTube the order picked for a playlist in the Playlist order menu (see AppDialogUtil.showPlaylistOrderDialog) again:
 * before the playlist is read, and after a video is added to it in the app. YouTube doesn't keep it: a Watch later set to newest
 * added first on 2026-11-22 was back to oldest added first on 2026-12-07, with the videos added since at the bottom.<br></br>
 * The order is a sort that YouTube applies whenever the playlist is read, so sending it again puts every video in place, also the
 * ones added while it was lost.<br></br>
 * At most once per [RESEND_PERIOD_MS] for each account and playlist, so reopening or refreshing a playlist costs nothing.
 */
class PlaylistOrderKeeper private constructor() {
    fun interface Sender {
        fun send(playlistId: String, playlistOrder: Int): Flow<Unit>
    }

    fun interface AccountSource {
        /**
         * @return the signed-in account or null
         */
        fun getAccount(): String?
    }

    companion object {
        private val TAG = PlaylistOrderKeeper::class.java.simpleName
        const val RESEND_PERIOD_MS = 10 * 60 * 1_000L

        // When the order was last sent, or is being sent, by account and playlist (see getKey)
        private val sSentTimes = ConcurrentHashMap<String, Long>()
        private var sSender: Sender = Sender { playlistId, playlistOrder ->
            YouTubeMediaItemService.instance().setPlaylistOrderObserve(playlistId, playlistOrder)
        }
        private var sAccountSource: AccountSource = AccountSource {
            WatchLaterManager.getAccountKey(MediaServiceEntryPoint.from(GlobalPreferences.context()).getSelectedAccount())
        }

        /**
         * @param playlistId the playlist the load reads (e.g. Video.findPlaylistId), or null when it's none
         * @return the load, after the saved order of the playlist is sent again when it's due. The load runs also when that fails.
         */
        @JvmStatic
        fun <T> beforeLoad(context: Context?, playlistId: String?, load: Flow<T>): Flow<T> {
            // The load is kept by presenters that outlive an activity (e.g. BrowsePresenter's sections)
            val appContext = context?.applicationContext

            return flow<T> {
                val send = sendIfDue(appContext, playlistId)

                if (send != null) {
                    try {
                        send.collect { }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        // The load runs also when that fails
                    }
                }

                emitAll(load)
            }
        }

        /**
         * A video was added to the playlist (true) or removed from it in the app. Only an add sends the order, in the background.
         */
        @JvmStatic
        fun onPlaylistEdited(context: Context?, playlistId: String?, isAdded: Boolean) {
            if (!isAdded) {
                return
            }

            val send = sendIfDue(context, playlistId)

            if (send != null) {
                // The error is logged in sendIfDue
                Coroutines.execute(send, onError = OnError { })
            }
        }

        private fun sendIfDue(context: Context?, playlistId: String?): Flow<Unit>? {
            // No context before the app is initialized (GlobalPreferences)
            if (context == null || playlistId == null) {
                return null
            }

            val playlistOrder = GeneralData.instance(context).getPlaylistOrder(playlistId)
            val account = sAccountSource.getAccount()

            if (playlistOrder == -1 || account == null) {
                return null
            }

            val key = getKey(account, playlistId)
            val now = System.currentTimeMillis()
            val sentTime = sSentTimes[key]

            if (sentTime != null && now - sentTime < RESEND_PERIOD_MS) {
                return null
            }

            // Also while it's sent: loads at the same time send it once
            sSentTimes[key] = now
            Log.d(TAG, String.format("Sending the order %s of the playlist %s again", playlistOrder, playlistId))

            // Not sent, so sent again by the next load or add
            return sSender.send(playlistId, playlistOrder)
                .catch { error ->
                    sSentTimes.remove(key, now)
                    Log.e(TAG, String.format("The order of the playlist %s wasn't sent: %s", playlistId, error.message))
                    throw error
                }
                // e.g. the section was left: disposing cancels the request
                .onCompletion { cause -> if (cause is CancellationException) sSentTimes.remove(key, now) }
        }

        private fun getKey(account: String, playlistId: String): String {
            return account + "\n" + playlistId
        }

        @JvmStatic
        fun setForTesting(sender: Sender, accountSource: AccountSource) {
            sSender = sender
            sAccountSource = accountSource
            sSentTimes.clear()
        }

        @JvmStatic
        fun setSentTimeForTesting(account: String, playlistId: String, agoMs: Long) {
            sSentTimes[getKey(account, playlistId)] = System.currentTimeMillis() - agoMs
        }
    }
}
