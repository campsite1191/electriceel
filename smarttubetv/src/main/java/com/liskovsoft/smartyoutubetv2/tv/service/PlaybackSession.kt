package com.liskovsoft.smartyoutubetv2.tv.service

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.media3.common.Player
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.ListenableFuture

/**
 * The service's media session: built when the fragment's player first arrives and then kept across
 * the player's restarts (the session's controls stay connected while the engine is remade).
 *
 * The session outlives a player: [setPlayer] swaps the player of the session built for the first
 * one. The buttons are the app's Next/Previous commands, offered both as the custom layout and as
 * the media button preferences (see [playbackButtons]).
 *
 * The fragment's callback is forwarded as is: the session is the service's, the queue and the
 * dialogs are the fragment's (see [SessionCallbackForwarder]).
 */
class PlaybackSession(private val context: Context, buttons: List<CommandButton>) {
    private val forwarder = SessionCallbackForwarder(buttons.mapNotNull { it.sessionCommand })
    private val buttons = buttons.toList()

    /**
     * The session, null until the first player arrives (or after [release]).
     */
    var session: MediaSession? = null
        private set

    /**
     * The fragment's callback, if any. Read live: a callback set after the session is built still
     * receives the session's events.
     */
    var callback: MediaSession.Callback?
        get() = forwarder.delegate
        set(value) {
            forwarder.delegate = value
        }

    /**
     * Builds the session for the first player, then swaps the player of the kept one.
     */
    fun setPlayer(player: Player) {
        val current = session

        if (current == null) {
            session = MediaSession.Builder(context, player)
                .setCallback(forwarder)
                .setCustomLayout(buttons)
                .setMediaButtonPreferences(buttons)
                .build()
        } else {
            current.player = player
        }
    }

    fun release() {
        session?.release()
        session = null
    }
}

/**
 * Forwards the session's events to the callback the fragment sets, or to Media3's defaults when
 * there is none (e.g. while the fragment is being recreated).
 */
internal class SessionCallbackForwarder(
    private val commands: List<SessionCommand>
) : MediaSession.Callback {
    @Volatile
    var delegate: MediaSession.Callback? = null

    /**
     * Forwards the connection, adding the app's commands to the ones the controller may send: the
     * session's custom layout is only offered to controllers if the commands are available (see
     * [playbackButtons]).
     */
    override fun onConnect(
        session: MediaSession,
        controller: MediaSession.ControllerInfo
    ): MediaSession.ConnectionResult {
        val result = delegate?.onConnect(session, controller) ?: super.onConnect(session, controller)

        if (!result.isAccepted) {
            return result
        }

        val builder = MediaSession.ConnectionResult.AcceptedResultBuilder(session)
            .setAvailableSessionCommands(
                result.availableSessionCommands.buildUpon()
                    .addSessionCommands(commands)
                    .build()
            )
            .setAvailablePlayerCommands(result.availablePlayerCommands)
            .setCustomLayout(result.customLayout)
            .setMediaButtonPreferences(result.mediaButtonPreferences)

        result.sessionActivity?.let { builder.setSessionActivity(it) }

        // The extras are not copied: Media3's default connection result uses them to mark a
        // callback that only implements onConnect (CALLBACK_NOT_IMPLEMENTED), and the session then
        // replaces the result with the default onConnectAsync one, dropping the commands above.
        return builder.build()
    }

    override fun onPlayerCommandRequest(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        command: Int
    ): Int {
        return delegate?.onPlayerCommandRequest(session, controller, command)
            ?: super.onPlayerCommandRequest(session, controller, command)
    }

    override fun onMediaButtonEvent(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        mediaButtonIntent: Intent
    ): Boolean {
        return delegate?.onMediaButtonEvent(session, controller, mediaButtonIntent)
            ?: super.onMediaButtonEvent(session, controller, mediaButtonIntent)
    }

    override fun onCustomCommand(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        command: SessionCommand,
        args: Bundle
    ): ListenableFuture<SessionResult> {
        return delegate?.onCustomCommand(session, controller, command, args)
            ?: super.onCustomCommand(session, controller, command, args)
    }
}
