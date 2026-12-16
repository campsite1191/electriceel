package com.liskovsoft.smartyoutubetv2.tv.service

import android.app.Application
import android.content.Intent
import android.os.Bundle
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import androidx.media3.test.utils.FakePlayer
import androidx.test.core.app.ApplicationProvider
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

/**
 * The session's buttons, the player swaps and the callback forwarding, as the fragment and the
 * system controllers use them.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
class PlaybackSessionTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val controllers = mutableListOf<MediaController>()
    private val players = mutableListOf<FakePlayer>()
    private lateinit var playbackSession: PlaybackSession

    @Before
    fun setUp() {
        playbackSession = PlaybackSession(context, playbackButtons())
    }

    @After
    fun tearDown() {
        controllers.forEach { it.release() }
        controllers.clear()
        playbackSession.release()
        players.forEach { it.release() }
        players.clear()
    }

    @Test
    fun `there is no session before a player`() {
        assertNull(playbackSession.session)
    }

    @Test
    fun `the first player builds the session`() {
        val player = player()

        playbackSession.setPlayer(player)

        assertNotNull(playbackSession.session)
        assertSame(player, playbackSession.session!!.player)
    }

    @Test
    fun `a new player swaps the player of the same session`() {
        val first = player()
        val second = player()
        playbackSession.setPlayer(first)
        val session = playbackSession.session

        playbackSession.setPlayer(second)

        assertSame(session, playbackSession.session)
        assertSame(second, playbackSession.session!!.player)
        assertFalse(first.released)
    }

    @Test
    fun `a released session is built again by the next player`() {
        playbackSession.setPlayer(player())
        val released = playbackSession.session

        playbackSession.release()
        assertNull(playbackSession.session)

        playbackSession.setPlayer(player())

        assertNotNull(playbackSession.session)
        assertFalse(released === playbackSession.session)
    }

    @Test
    fun `the buttons are previous and next in the layout and the preferences`() {
        playbackSession.setPlayer(player())
        val controller = connect(playbackSession.session!!)

        for (buttons in listOf(controller.customLayout, controller.mediaButtonPreferences)) {
            assertEquals(
                listOf(PlaybackMediaSessionService.ACTION_PREVIOUS, PlaybackMediaSessionService.ACTION_NEXT),
                buttons.map { it.sessionCommand?.customAction }
            )
            assertEquals(listOf("Previous", "Next"), buttons.map { it.displayName.toString() })
            assertTrue(buttons.joinToString { "${it.displayName}:${it.isEnabled}:${it.iconResId}" }, buttons.all { it.isEnabled })
        }
    }

    @Test
    fun `the buttons keep their commands when the player is swapped`() {
        playbackSession.setPlayer(player())
        val controller = connect(playbackSession.session!!)

        playbackSession.setPlayer(player())

        assertEquals(
            listOf(PlaybackMediaSessionService.ACTION_PREVIOUS, PlaybackMediaSessionService.ACTION_NEXT),
            controller.customLayout.map { it.sessionCommand?.customAction }
        )
    }

    @Test
    fun `a callback set before the session gets its connection and commands`() {
        val callback = RecordingCallback()
        playbackSession.setPlayer(player())
        playbackSession.callback = callback
        val controller = connect(playbackSession.session!!)

        val result = await(controller.sendCustomCommand(PlaybackMediaSessionService.COMMAND_NEXT, Bundle.EMPTY))

        assertEquals(1, callback.connectCount)
        assertEquals(PlaybackMediaSessionService.COMMAND_NEXT, callback.lastCommand)
        assertEquals(SessionResult.RESULT_SUCCESS, result.resultCode)
    }

    @Test
    fun `a callback set after the session still gets its commands`() {
        playbackSession.setPlayer(player())
        val controller = connect(playbackSession.session!!)
        val callback = RecordingCallback()

        playbackSession.callback = callback
        val result = await(controller.sendCustomCommand(PlaybackMediaSessionService.COMMAND_PREVIOUS, Bundle.EMPTY))

        assertEquals(PlaybackMediaSessionService.COMMAND_PREVIOUS, callback.lastCommand)
        assertEquals(SessionResult.RESULT_SUCCESS, result.resultCode)
    }

    @Test
    fun `a cleared callback leaves the default commands`() {
        val callback = RecordingCallback()
        playbackSession.setPlayer(player())
        playbackSession.callback = callback
        val controller = connect(playbackSession.session!!)

        playbackSession.callback = null
        val result = await(controller.sendCustomCommand(PlaybackMediaSessionService.COMMAND_NEXT, Bundle.EMPTY))

        assertNull(callback.lastCommand)
        assertEquals(SessionResult.RESULT_ERROR_NOT_SUPPORTED, result.resultCode)
    }

    @Test
    fun `the forwarder falls back to the session defaults`() {
        val forwarder = SessionCallbackForwarder(listOf(PlaybackMediaSessionService.COMMAND_NEXT, PlaybackMediaSessionService.COMMAND_PREVIOUS))
        val player = player()
        val session = MediaSession.Builder(context, player).setCallback(forwarder).build()
        val controller = connect(session)
        val info = session.connectedControllers.first()

        assertEquals(
            SessionResult.RESULT_SUCCESS,
            forwarder.onPlayerCommandRequest(session, info, Player.COMMAND_PLAY_PAUSE)
        )
        assertFalse(forwarder.onMediaButtonEvent(session, info, Intent(Intent.ACTION_MEDIA_BUTTON)))
        assertEquals(
            SessionResult.RESULT_ERROR_NOT_SUPPORTED,
            await(forwarder.onCustomCommand(session, info, PlaybackMediaSessionService.COMMAND_NEXT, Bundle.EMPTY)).resultCode
        )
        val connection = forwarder.onConnect(session, info)
        assertTrue(connection.isAccepted)
        assertTrue(connection.availableSessionCommands.contains(PlaybackMediaSessionService.COMMAND_NEXT))
        assertTrue(connection.availableSessionCommands.contains(PlaybackMediaSessionService.COMMAND_PREVIOUS))

        controller.release()
        session.release()
    }

    @Test
    fun `the forwarder hands the events to its delegate`() {
        val forwarder = SessionCallbackForwarder(listOf(PlaybackMediaSessionService.COMMAND_NEXT, PlaybackMediaSessionService.COMMAND_PREVIOUS))
        val player = player()
        val session = MediaSession.Builder(context, player).setCallback(forwarder).build()
        val controller = connect(session)
        val info = session.connectedControllers.first()
        val callback = RecordingCallback().apply {
            playerCommandResult = Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM
            mediaButtonResult = true
            commandResult = SessionResult(SessionResult.RESULT_INFO_SKIPPED)
            connectionResult = MediaSession.ConnectionResult.reject()
        }

        forwarder.delegate = callback

        assertEquals(
            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
            forwarder.onPlayerCommandRequest(session, info, Player.COMMAND_PLAY_PAUSE)
        )
        assertTrue(forwarder.onMediaButtonEvent(session, info, Intent(Intent.ACTION_MEDIA_BUTTON)))
        assertEquals(
            SessionResult.RESULT_INFO_SKIPPED,
            await(forwarder.onCustomCommand(session, info, PlaybackMediaSessionService.COMMAND_NEXT, Bundle.EMPTY)).resultCode
        )
        assertFalse(forwarder.onConnect(session, info).isAccepted)

        controller.release()
        session.release()
    }

    private fun player(): FakePlayer {
        return FakePlayer().also { players.add(it) }
    }

    private fun connect(session: MediaSession): MediaController {
        val controller = MediaController.Builder(context, session.token).buildAsync().get(5, TimeUnit.SECONDS)
        controllers.add(controller)
        return controller
    }

    private fun await(future: ListenableFuture<SessionResult>): SessionResult {
        repeat(100) {
            ShadowLooper.idleMainLooper(10, TimeUnit.MILLISECONDS)
            if (future.isDone) {
                return future.get()
            }
        }

        return future.get()
    }

    private class RecordingCallback : MediaSession.Callback {
        var connectCount = 0
        var lastCommand: SessionCommand? = null
        var playerCommandResult = Player.COMMAND_PLAY_PAUSE
        var mediaButtonResult = false
        var commandResult = SessionResult(SessionResult.RESULT_SUCCESS)
        var connectionResult: MediaSession.ConnectionResult? = null

        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            connectCount++
            return connectionResult ?: super.onConnect(session, controller)
        }

        override fun onPlayerCommandRequest(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            command: Int
        ): Int {
            return playerCommandResult
        }

        override fun onMediaButtonEvent(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaButtonIntent: Intent
        ): Boolean {
            return mediaButtonResult
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            command: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            lastCommand = command
            return Futures.immediateFuture(commandResult)
        }
    }
}
