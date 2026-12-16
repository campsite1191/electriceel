package com.liskovsoft.smartyoutubetv2.tv.service

import android.app.Application
import android.os.Bundle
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

/**
 * The service's player and callback hand-off: a player or a callback set before the service (or
 * before the fragment) exists still reaches the session, and the session is kept across engine
 * restarts.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
class PlaybackMediaSessionServiceTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val controllers = mutableListOf<MediaController>()
    private val players = mutableListOf<FakePlayer>()
    private var serviceController: ServiceController<PlaybackMediaSessionService>? = null

    @Before
    fun setUp() {
        PlaybackMediaSessionService.resetForTests()
    }

    @After
    fun tearDown() {
        controllers.forEach { it.release() }
        controllers.clear()
        PlaybackMediaSessionService.resetForTests()
        serviceController?.destroy()
        serviceController = null
        players.forEach { it.release() }
        players.clear()
    }

    @Test
    fun `a pending player starts the session when the service is created`() {
        val player = player()
        PlaybackMediaSessionService.setPlayer(player)

        assertNull(PlaybackMediaSessionService.getSessionInstance())

        createService()

        val session = PlaybackMediaSessionService.getSessionInstance()
        assertNotNull(session)
        assertSame(player, session!!.player)
    }

    @Test
    fun `a player set after the service is created starts the session`() {
        createService()
        val player = player()

        PlaybackMediaSessionService.setPlayer(player)

        val session = PlaybackMediaSessionService.getSessionInstance()
        assertNotNull(session)
        assertSame(player, session!!.player)
    }

    @Test
    fun `the service keeps the session across players`() {
        createService()
        PlaybackMediaSessionService.setPlayer(player())
        val session = PlaybackMediaSessionService.getSessionInstance()
        val second = player()

        PlaybackMediaSessionService.setPlayer(second)

        assertSame(session, PlaybackMediaSessionService.getSessionInstance())
        assertSame(second, session!!.player)
    }

    @Test
    fun `destroying the service releases the session`() {
        createService()
        PlaybackMediaSessionService.setPlayer(player())

        serviceController!!.destroy()
        serviceController = null

        assertNull(PlaybackMediaSessionService.getSessionInstance())
    }

    @Test
    fun `a pending callback gets the session's commands`() {
        val callback = RecordingCallback()
        PlaybackMediaSessionService.setCallback(callback)
        PlaybackMediaSessionService.setPlayer(player())

        createService()

        val controller = connect(PlaybackMediaSessionService.getSessionInstance()!!)
        val result = await(controller.sendCustomCommand(PlaybackMediaSessionService.COMMAND_NEXT, Bundle.EMPTY))

        assertEquals(1, callback.connectCount)
        assertEquals(PlaybackMediaSessionService.COMMAND_NEXT, callback.lastCommand)
        assertEquals(SessionResult.RESULT_SUCCESS, result.resultCode)
    }

    @Test
    fun `a callback set after the service is created gets the session's commands`() {
        createService()
        val callback = RecordingCallback()
        PlaybackMediaSessionService.setCallback(callback)
        PlaybackMediaSessionService.setPlayer(player())

        val controller = connect(PlaybackMediaSessionService.getSessionInstance()!!)
        val result = await(controller.sendCustomCommand(PlaybackMediaSessionService.COMMAND_PREVIOUS, Bundle.EMPTY))

        assertEquals(1, callback.connectCount)
        assertEquals(PlaybackMediaSessionService.COMMAND_PREVIOUS, callback.lastCommand)
        assertEquals(SessionResult.RESULT_SUCCESS, result.resultCode)
    }

    @Test
    fun `clearing the callback after the service is created restores the defaults`() {
        createService()
        val callback = RecordingCallback()
        PlaybackMediaSessionService.setCallback(callback)
        PlaybackMediaSessionService.clearCallback(callback)
        PlaybackMediaSessionService.setPlayer(player())

        val controller = connect(PlaybackMediaSessionService.getSessionInstance()!!)
        val result = await(controller.sendCustomCommand(PlaybackMediaSessionService.COMMAND_NEXT, Bundle.EMPTY))

        assertEquals(0, callback.connectCount)
        assertNull(callback.lastCommand)
        assertEquals(SessionResult.RESULT_ERROR_NOT_SUPPORTED, result.resultCode)
    }

    @Test
    fun `clearing a pending callback restores the defaults`() {
        val callback = RecordingCallback()
        PlaybackMediaSessionService.setCallback(callback)
        PlaybackMediaSessionService.clearCallback(callback)
        PlaybackMediaSessionService.setPlayer(player())

        createService()

        val controller = connect(PlaybackMediaSessionService.getSessionInstance()!!)
        val result = await(controller.sendCustomCommand(PlaybackMediaSessionService.COMMAND_NEXT, Bundle.EMPTY))

        assertEquals(0, callback.connectCount)
        assertEquals(SessionResult.RESULT_ERROR_NOT_SUPPORTED, result.resultCode)
    }

    @Test
    fun `clearing another pending callback keeps the set one`() {
        val kept = RecordingCallback()
        PlaybackMediaSessionService.setCallback(kept)
        PlaybackMediaSessionService.clearCallback(RecordingCallback())
        PlaybackMediaSessionService.setPlayer(player())

        createService()

        val controller = connect(PlaybackMediaSessionService.getSessionInstance()!!)
        await(controller.sendCustomCommand(PlaybackMediaSessionService.COMMAND_NEXT, Bundle.EMPTY))

        assertEquals(PlaybackMediaSessionService.COMMAND_NEXT, kept.lastCommand)
    }

    @Test
    fun `clearing another callback keeps the set one`() {
        createService()
        val kept = RecordingCallback()
        PlaybackMediaSessionService.setCallback(kept)
        PlaybackMediaSessionService.clearCallback(RecordingCallback())
        PlaybackMediaSessionService.setPlayer(player())

        val controller = connect(PlaybackMediaSessionService.getSessionInstance()!!)
        await(controller.sendCustomCommand(PlaybackMediaSessionService.COMMAND_NEXT, Bundle.EMPTY))

        assertEquals(PlaybackMediaSessionService.COMMAND_NEXT, kept.lastCommand)
    }

    @Test
    fun `the session offers the queue's buttons`() {
        createService()
        PlaybackMediaSessionService.setPlayer(player())

        val controller = connect(PlaybackMediaSessionService.getSessionInstance()!!)

        assertEquals(
            listOf(PlaybackMediaSessionService.ACTION_PREVIOUS, PlaybackMediaSessionService.ACTION_NEXT),
            controller.customLayout.map { it.sessionCommand?.customAction }
        )
        assertEquals(
            listOf(PlaybackMediaSessionService.ACTION_PREVIOUS, PlaybackMediaSessionService.ACTION_NEXT),
            controller.mediaButtonPreferences.map { it.sessionCommand?.customAction }
        )
    }

    private fun createService(): PlaybackMediaSessionService {
        serviceController = Robolectric.buildService(PlaybackMediaSessionService::class.java).create()
        return serviceController!!.get()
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

        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            connectCount++
            return super.onConnect(session, controller)
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            command: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            lastCommand = command
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }
}
