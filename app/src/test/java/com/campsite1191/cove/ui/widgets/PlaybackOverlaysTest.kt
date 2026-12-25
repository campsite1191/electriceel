package com.campsite1191.cove.ui.widgets

import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import com.campsite1191.cove.R
import com.campsite1191.cove.media.mediaserviceinterfaces.data.EndScreenItem
import com.campsite1191.cove.media.mediaserviceinterfaces.data.InfoCardItem
import com.campsite1191.cove.ui.widgets.endscreen.EndScreenView
import com.campsite1191.cove.ui.widgets.infocard.InfoCardView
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

    @Test
    fun infoCardView_deferredSwapAndKeyHandling() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setTheme(R.style.Theme_Cove)

        val clicked = mutableListOf<InfoCardItem>()
        val view = InfoCardView(activity).apply {
            updateListener { clicked.add(it) }
        }
        activity.setContentView(view, ViewGroup.LayoutParams(960, 540))
        shadowOf(Looper.getMainLooper()).idle()

        assertFalse(view.hasCard())

        val card1 = fakeInfoCardItem("Card 1")
        val card2 = fakeInfoCardItem("Card 2")

        view.updateItem(card1)
        assertTrue(view.hasCard())
        view.visibility = View.INVISIBLE
        assertFalse(view.hasCard())
        view.visibility = View.VISIBLE
        assertTrue(view.hasCard())

        // enter() activates teaser; updateItem(card2) while active defers swap
        assertTrue(view.enter())
        assertTrue(view.isActive())
        view.updateItem(card2)

        // DPAD_UP/LEFT/RIGHT stay active, MEDIA_PLAY_PAUSE returns false
        assertTrue(view.onActiveKeyDown(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP)))
        assertTrue(view.onActiveKeyDown(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_LEFT)))
        assertTrue(view.onActiveKeyDown(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)))
        assertFalse(view.onActiveKeyDown(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)))
        assertTrue(view.isActive())

        // DPAD_CENTER opens card1 (the shown one) and exits, swapping to card2
        assertTrue(view.onActiveKeyDown(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)))
        assertFalse(view.isActive())
        assertEquals(View.VISIBLE, view.visibility)
        assertEquals(listOf(card1), clicked)

        // Next enter() + DPAD_CENTER opens card2
        assertTrue(view.enter())
        view.updateItem(null)
        assertTrue(view.hasCard()) // still card2 until exit
        assertTrue(view.onActiveKeyDown(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN)))
        assertFalse(view.isActive())
        assertEquals(View.VISIBLE, view.visibility)
        assertFalse(view.hasCard()) // null applied on exit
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

    private fun fakeInfoCardItem(title: String) = object : InfoCardItem {
        override val type: Int = InfoCardItem.TYPE_VIDEO
        override val teaser: String = title
        override val title: String = title
        override val metadata: String = "Sub"
        override val badge: String? = null
        override val imageUrl: String? = null
        override val videoId: String = "vid_$title"
        override val playlistId: String? = null
        override val channelId: String? = null
        override val url: String? = null
        override val startMs: Long = 0L
        override val endMs: Long = 1000L
        override val teaserDurationMs: Long = 5000L
    }
}
