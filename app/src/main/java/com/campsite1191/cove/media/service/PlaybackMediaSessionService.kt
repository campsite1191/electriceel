package com.campsite1191.cove.media.service

import android.os.Bundle
import androidx.annotation.VisibleForTesting
import androidx.media3.common.Player
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import com.campsite1191.cove.R
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * The player's media session, held by a service instead of the playback fragment: system media
 * controls, Bluetooth/CEC controllers and the media notification connect to the service's session
 * even while the fragment is stopped, and the service promotes itself to a foreground media
 * playback service while playing (see MediaSessionService). The fragment owns the player and the
 * callback (its queue, its dialogs): it tells them here when its player is (re)made, and the
 * session is kept across engine restarts, its player swapped (see [PlaybackSession]).
 */
class PlaybackMediaSessionService : MediaSessionService() {
    private val sessionHolder by lazy { PlaybackSession(this, playbackButtons()) }

    override fun onCreate() {
        super.onCreate()

        (LOCK).withLock {
            instance = this
            sessionHolder.callback = pendingCallback
            pendingCallback = null

            pendingPlayer?.let { player ->
                updatePlayerInternal(player)
                pendingPlayer = null
            }
        }
    }

    override fun onDestroy() {
        (LOCK).withLock {
            if (instance === this) {
                instance = null
            }
        }

        sessionHolder.release()

        super.onDestroy()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = sessionHolder.session

    internal val session: MediaSession?
        get() = sessionHolder.session

    private fun updatePlayerInternal(player: Player) {
        sessionHolder.updatePlayer(player)
    }

    companion object {
        const val ACTION_NEXT = "com.campsite1191.cove.ACTION_NEXT"
        const val ACTION_PREVIOUS = "com.campsite1191.cove.ACTION_PREVIOUS"

        val COMMAND_NEXT = SessionCommand(ACTION_NEXT, Bundle.EMPTY)

        val COMMAND_PREVIOUS = SessionCommand(ACTION_PREVIOUS, Bundle.EMPTY)

        private val LOCK = ReentrantLock()

        private var instance: PlaybackMediaSessionService? = null
        private var pendingCallback: MediaSession.Callback? = null
        private var pendingPlayer: Player? = null

        val sessionInstance: MediaSession? get() = (LOCK).withLock { instance?.session }

        fun updateCallback(callback: MediaSession.Callback?) {
            (LOCK).withLock {
                val service = instance

                if (service != null) {
                    service.sessionHolder.callback = callback
                } else {
                    pendingCallback = callback
                }
            }
        }

        fun clearCallback(callback: MediaSession.Callback?) {
            (LOCK).withLock {
                if (pendingCallback === callback) {
                    pendingCallback = null
                }

                val service = instance

                if (service != null && service.sessionHolder.callback === callback) {
                    service.sessionHolder.callback = null
                }
            }
        }

        fun updatePlayer(player: Player) {
            (LOCK).withLock {
                val service = instance

                if (service != null) {
                    service.updatePlayerInternal(player)
                } else {
                    pendingPlayer = player
                }
            }
        }

        /**
         * Drops the service, the pending player and the pending callback between tests (the
         * process keeps the statics otherwise).
         */
        @VisibleForTesting
        internal fun resetForTests() {
            (LOCK).withLock {
                instance?.sessionHolder?.release()
                instance = null
                pendingPlayer = null
                pendingCallback = null
            }
        }
    }
}

/**
 * The app's session buttons: the previous and next videos of the queue, as the custom layout and
 * the media button preferences (see [PlaybackMediaSessionService]).
 */
internal fun playbackButtons(): List<CommandButton> = listOf(
    CommandButton.Builder()
        .setSessionCommand(PlaybackMediaSessionService.COMMAND_PREVIOUS)
        .setDisplayName("Previous")
        .setIconResId(R.drawable.ic_skip_previous_filled)
        .setEnabled(true)
        .build(),
    CommandButton.Builder()
        .setSessionCommand(PlaybackMediaSessionService.COMMAND_NEXT)
        .setDisplayName("Next")
        .setIconResId(R.drawable.ic_skip_next_filled)
        .setEnabled(true)
        .build()
)
