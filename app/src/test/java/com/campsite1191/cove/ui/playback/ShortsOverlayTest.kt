package com.campsite1191.cove.ui.playback

import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import com.campsite1191.cove.R
import com.campsite1191.cove.model.Video
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
class ShortsOverlayTest {

    @Test
    fun shortsOverlay_navigationAndActionsAndPanelExit() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setTheme(R.style.Theme_Cove)

        val actions = mutableListOf<Int>()
        var nextCount = 0
        var prevCount = 0
        var toggleCount = 0
        var moreCount = 0

        val overlay = ShortsOverlay(activity).apply {
            updateListener(object : ShortsOverlay.Listener {
                override fun onShortsAction(actionId: Int) {
                    actions.add(actionId)
                }
                override fun onShortsNext() {
                    nextCount++
                }
                override fun onShortsPrevious() {
                    prevCount++
                }
                override fun onShortsTogglePlayback() {
                    toggleCount++
                }
                override fun onShortsMore() {
                    moreCount++
                }
                override fun isShortsActionActive(actionId: Int): Boolean = false
                override val shortsPositionMs: Long = 1000L
                override val shortsDurationMs: Long = 15000L
                override fun isShortsPlaying(): Boolean = true
            })
        }
        activity.setContentView(overlay, ViewGroup.LayoutParams(960, 540))
        overlay.visibility = View.VISIBLE
        overlay.setVideoRect(80, 40, 380, 500)
        overlay.bind(Video().apply {
            title = "Short Title"
            author = "Creator"
        })
        shadowOf(Looper.getMainLooper()).idle()

        assertFalse(overlay.isPanelFocused())
        assertTrue(overlay.onVideoKey(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN)))
        assertEquals(1, nextCount)
        assertTrue(overlay.onVideoKey(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP)))
        assertEquals(1, prevCount)
        assertTrue(overlay.onVideoKey(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)))
        assertEquals(1, toggleCount)

        // Move into panel
        assertTrue(overlay.onVideoKey(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)))
        assertTrue(overlay.isPanelFocused())

        // 0 = channel -> 1 = subscribe -> 2 = like -> 3 = dislike -> 4 = comments -> 5 = more
        assertTrue(overlay.onPanelKey(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)))
        assertEquals(listOf(R.id.action_channel), actions)

        assertTrue(overlay.onPanelKey(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN)))
        assertTrue(overlay.onPanelKey(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN)))
        assertTrue(overlay.onPanelKey(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT))) // 3 (dislike)
        assertTrue(overlay.onPanelKey(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT))) // 4 (comments)
        assertTrue(overlay.onPanelKey(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT))) // 5 (more)
        assertTrue(overlay.onPanelKey(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)))
        assertEquals(1, moreCount)

        // Back exits panel
        assertTrue(overlay.onPanelKey(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK)))
        assertFalse(overlay.isPanelFocused())
    }
}
