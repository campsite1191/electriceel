package com.liskovsoft.smartyoutubetv2.tv.ui.modern.search

import android.app.Application
import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Looper
import android.widget.ImageView
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import java.time.Duration

/**
 * The mic of the voice search: in the accent and throbbing while it listens, at exactly its size when it stops
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], application = Application::class)
// The app's Conscrypt has no native library here, and no TLS is used
@ConscryptMode(ConscryptMode.Mode.OFF)
class ModernVoiceMicTest {
    private lateinit var context: Context
    private lateinit var mic: ImageView
    private lateinit var voiceMic: ModernVoiceMic

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        mic = ImageView(context)
        voiceMic = ModernVoiceMic(mic)
    }

    @Test
    fun throbsWhileListening() {
        // The largest scale it took: Robolectric repeats an endless animation only once and moves its clock with the frames,
        // so the scale at a given time says nothing
        val largest = floatArrayOf(0f, 0f)
        val animatedMic = object : ImageView(context) {
            override fun setScaleX(scaleX: Float) {
                super.setScaleX(scaleX)
                largest[0] = Math.max(largest[0], scaleX)
            }

            override fun setScaleY(scaleY: Float) {
                super.setScaleY(scaleY)
                largest[1] = Math.max(largest[1], scaleY)
            }
        }
        val animatedVoiceMic = ModernVoiceMic(animatedMic)

        animatedVoiceMic.setListening(true)
        idle(ModernVoiceMic.THROB_MS)

        assertTrue(animatedMic.isActivated)
        assertTrue("largest scale " + largest[0], largest[0] > 1f)
        assertTrue("largest scale " + largest[0], largest[0] <= ModernVoiceMic.SCALE_MAX)
        assertEquals(largest[0], largest[1], 0f)
    }

    @Test
    fun stopsAtExactlyItsSize() {
        voiceMic.setListening(true)
        idle(ModernVoiceMic.THROB_MS / 3)
        voiceMic.setListening(false)

        assertFalse(mic.isActivated)
        assertEquals(1f, mic.scaleX, 0f)
        assertEquals(1f, mic.scaleY, 0f)

        // No throb left running
        idle(ModernVoiceMic.THROB_MS)
        assertEquals(1f, mic.scaleX, 0f)
        assertEquals(1f, mic.scaleY, 0f)
    }

    @Test
    fun throbStartsAndEndsAtItsSize() {
        // Also where the system animations off leave it: the end of a throb
        assertEquals(1f, ModernVoiceMic.scaleAt(0f), 0f)
        assertEquals(1f, ModernVoiceMic.scaleAt(1f), 0f)
        assertEquals(ModernVoiceMic.SCALE_MAX, ModernVoiceMic.scaleAt(0.5f), 1e-6f)
    }

    @Test
    fun listeningShowsTheAccentWhileFocused() {
        val background = mic.background

        background.state = intArrayOf(android.R.attr.state_focused, android.R.attr.state_activated)
        assertEquals(ModernColorScheme.accent(context), colorOf(background.current))

        background.state = intArrayOf(android.R.attr.state_focused)
        assertEquals(ModernColorScheme.focusedPill(context), colorOf(background.current))
    }

    @Test
    fun filtersShowTheFocusWhileOn() {
        val background = ModernColorScheme.toggleBackground(context)

        background.state = intArrayOf(android.R.attr.state_focused, android.R.attr.state_activated)
        assertEquals(ModernColorScheme.focusedPill(context), colorOf(background.current))

        background.state = intArrayOf(android.R.attr.state_activated)
        assertEquals(ModernColorScheme.accent(context), colorOf(background.current))
    }

    companion object {
        private fun idle(ms: Long) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
        }

        private fun colorOf(drawable: Drawable): Int {
            return (drawable as GradientDrawable).color!!.defaultColor
        }
    }
}
