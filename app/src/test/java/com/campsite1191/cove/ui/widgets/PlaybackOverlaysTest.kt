package com.campsite1191.cove.ui.widgets

import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import com.campsite1191.cove.R
import com.campsite1191.cove.media.mediaserviceinterfaces.data.EndScreenItem
import com.campsite1191.cove.ui.widgets.endscreen.EndScreenView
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
class PlaybackOverlaysTest {

    @Test
    fun endScreenView_navigationAndClickAndExitBehavior() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setTheme(R.style.Theme_Cove)

        val clicked = mutableListOf<EndScreenItem>()
        val view = EndScreenView(activity).apply {
            updateListener { clicked.add(it) }
        }
        activity.setContentView(view, ViewGroup.LayoutParams(960, 540))
        shadowOf(Looper.getMainLooper()).idle()

        // Empty -> hasCards false
        assertFalse(view.hasCards())

        val topLeft = fakeEndScreenItem("TopLeft", left = 0.1f, top = 0.1f)
        val topRight = fakeEndScreenItem("TopRight", left = 0.6f, top = 0.1f)
        val bottom = fakeEndScreenItem("Bottom", left = 0.1f, top = 0.6f)

        view.updateItems(listOf(topRight, bottom, topLeft))
        assertTrue(view.hasCards())

        // Invisible -> hasCards false
        view.visibility = View.INVISIBLE
        assertFalse(view.hasCards())
        view.visibility = View.VISIBLE
        assertTrue(view.hasCards())

        // enter() selects top-left-most card, DPAD_RIGHT moves to topRight, DPAD_CENTER opens it and keeps VISIBLE
        assertTrue(view.enter())
        assertTrue(view.isActive())
        assertTrue(view.onActiveKeyDown(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)))
        assertTrue(view.onActiveKeyDown(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)))
        assertFalse(view.isActive())
        assertEquals(View.VISIBLE, view.visibility)
        assertEquals(listOf(topRight), clicked)

        // DPAD_DOWN from lowest card exits keeping VISIBLE; BACK exits; MEDIA_PLAY_PAUSE returns false
        assertTrue(view.enter())
        assertTrue(view.onActiveKeyDown(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN))) // moves to bottom
        assertTrue(view.isActive())
        assertTrue(view.onActiveKeyDown(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN))) // exits
        assertFalse(view.isActive())
        assertEquals(View.VISIBLE, view.visibility)

        assertTrue(view.enter())
        assertFalse(view.onActiveKeyDown(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)))
        assertTrue(view.onActiveKeyDown(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK)))
        assertFalse(view.isActive())

        // updateItems while active removing focused card moves focus to another, empty exits
        assertTrue(view.enter())
        view.updateItems(listOf(bottom))
        assertTrue(view.isActive())
        view.updateItems(emptyList())
        assertFalse(view.isActive())
    }

    private fun fakeEndScreenItem(
        title: String,
        left: Float = 0.1f,
        top: Float = 0.1f,
        width: Float = 0.25f,
        aspectRatio: Float = 16f / 9f
    ) = object : EndScreenItem {
        override val type: Int = EndScreenItem.TYPE_VIDEO
        override val title: String = title
        override val metadata: String? = null
        override val badge: String? = null
        override val imageUrl: String? = null
        override val videoId: String = "vid_$title"
        override val playlistId: String? = null
        override val channelId: String? = null
        override val url: String? = null
        override val isSubscribe: Boolean = false
        override val left: Float = left
        override val top: Float = top
        override val width: Float = width
        override val aspectRatio: Float = aspectRatio
        override val startMs: Long = 0L
        override val endMs: Long = 1000L
    }
}
