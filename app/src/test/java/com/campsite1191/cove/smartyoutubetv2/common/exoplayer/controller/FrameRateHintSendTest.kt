package com.campsite1191.cove.playback.exoplayer.controller

import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import com.campsite1191.cove.playback.autoframerate.VideoFrameRateHint
import com.campsite1191.cove.playback.exoplayer.renderer.DebugInfoMediaCodecVideoRenderer
import com.campsite1191.cove.playback.models.listener.PlayerEventListener
import java.lang.reflect.Proxy
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The surface's frame rate hint is sent to the playback thread once a change: the same hint again (e.g. the AFR applied again) isn't
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class FrameRateHintSendTest {
    private val mHints = AtomicInteger()
    private val mSynced = CountDownLatch(1)
    private var mPlayer: ExoPlayer? = null

    @After
    fun tearDown() {
        mPlayer?.release()
    }

    @Test(timeout = 10_000L)
    fun theSameHintAgainIsntSent() {
        val controller = ExoPlayerController(RuntimeEnvironment.getApplication(), listener())
        val player = ExoPlayer.Builder(RuntimeEnvironment.getApplication()).build()
        mPlayer = player
        controller.updatePlayer(player)
        val renderer = CountingRenderer()
        controller.updateVideoRenderer(renderer)

        controller.updateVideoFrameRateHint(VideoFrameRateHint.ofRate(24f, SEAMLESS))
        controller.updateVideoFrameRateHint(VideoFrameRateHint.ofRate(24f, SEAMLESS))
        controller.updateVideoFrameRateHint(VideoFrameRateHint.ofRate(25f, SEAMLESS))

        // Told to the renderer at once now (Media3 has no renderer message for the hint), so no wait is needed
        assertEquals(2, mHints.get())
    }

    private fun listener(): PlayerEventListener = Proxy.newProxyInstance(
        PlayerEventListener::class.java.classLoader,
        arrayOf<Class<*>>(PlayerEventListener::class.java)
    ) { _, method, _ ->
        when (method.returnType) {
            Boolean::class.javaPrimitiveType -> false
            Int::class.javaPrimitiveType -> 0
            Long::class.javaPrimitiveType -> 0L
            Float::class.javaPrimitiveType -> 0f
            else -> null
        }
    } as PlayerEventListener

    private inner class CountingRenderer :
        DebugInfoMediaCodecVideoRenderer(
            RuntimeEnvironment.getApplication(),
            MediaCodecSelector.DEFAULT,
            0L,
            false,
            null,
            null,
            0
        ) {
        override fun setSurfaceFrameRateHint(hint: VideoFrameRateHint?, failed: Boolean) {
            super.setSurfaceFrameRateHint(hint, failed)
            mHints.incrementAndGet()
        }
    }

    companion object {
        private const val SEAMLESS = VideoFrameRateHint.CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS
    }
}
