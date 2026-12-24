package com.campsite1191.cove.playback.ui.host

import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.os.Bundle
import android.view.LayoutInflater
import androidx.appcompat.app.AppCompatActivity
import com.campsite1191.cove.R
import com.campsite1191.cove.playback.ui.glue.PlaybackControlsRow
import com.campsite1191.cove.playback.ui.glue.PlaybackRowPresenter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], application = android.app.Application::class, qualifiers = "w960dp-h540dp-mdpi")
@ConscryptMode(ConscryptMode.Mode.OFF)
class PlaybackHostTest {
    class HostActivity : AppCompatActivity()

    private lateinit var root: View

    class TestPresenter : PlaybackRowPresenter() {
        var boundItem: Any? = null
        var unbinds = 0
        var reappears = 0

        override fun createRowViewHolder(parent: ViewGroup): ViewHolder = ViewHolder(
            FrameLayout(parent.context).apply {
                isFocusable = true
                isFocusableInTouchMode = true
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
        )

        override fun onBindRowViewHolder(holder: ViewHolder, item: Any) {
            super.onBindRowViewHolder(holder, item)
            boundItem = item
        }

        override fun onUnbindRowViewHolder(holder: ViewHolder) {
            unbinds++
            super.onUnbindRowViewHolder(holder)
        }

        override fun onReappear(holder: ViewHolder) {
            reappears++
        }
    }

    @Test
    fun rowPresenter_bindsTheControlsRowAndLetsItGo() {
        val (host, presenter) = createHost()
        val row = PlaybackControlsRow("video")

        host.setPlaybackRowPresenter(presenter)
        host.setPlaybackRow(row)
        shadowOf(android.os.Looper.getMainLooper()).idle()

        val dock = root.findViewById<ViewGroup>(R.id.playback_controls_dock)
        assertEquals(1, dock.childCount)
        assertEquals("video", (presenter.boundItem as PlaybackControlsRow).item)

        host.setPlaybackRow(null)
        assertEquals(0, dock.childCount)
        assertEquals(1, presenter.unbinds)
    }

    @Test
    fun hiddenControls_startTheRowHiddenAndShowingBringsItBack() {
        val (host, presenter) = createHost()

        host.hideControlsOverlay(false)
        host.setPlaybackRowPresenter(presenter)
        host.setPlaybackRow(PlaybackControlsRow("video"))
        shadowOf(android.os.Looper.getMainLooper()).idle()

        val rowView = root.findViewById<ViewGroup>(R.id.playback_controls_dock).getChildAt(0)
        assertEquals(0f, rowView.alpha)

        host.showControlsOverlay(false)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(1f, rowView.alpha, 0.001f)
        assertTrue(host.isControlsOverlayVisible())
    }

    @Test
    fun keyOfTheFocusedControlsRow_goesToTheGlueFirst() {
        val (host, presenter) = createHost()
        host.setPlaybackRowPresenter(presenter)
        host.setPlaybackRow(PlaybackControlsRow("video"))
        shadowOf(android.os.Looper.getMainLooper()).idle()

        var receivedKey = -1
        host.setOnKeyInterceptListener { _, keyCode, _ ->
            receivedKey = keyCode
            true
        }

        val rowView = root.findViewById<ViewGroup>(R.id.playback_controls_dock).getChildAt(0)
        assertNotNull(rowView)
        rowView.requestFocus()
        val key = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_A)

        assertTrue(root.dispatchKeyEvent(key))
        assertEquals(KeyEvent.KEYCODE_A, receivedKey)

        // An event with the focus outside the controls row is not the row's
        val other = View(root.context).apply {
            isFocusable = true
            isFocusableInTouchMode = true
        }
        (root as ViewGroup).addView(other)
        other.requestFocus()
        receivedKey = -1

        assertFalse(root.dispatchKeyEvent(key))
        assertEquals(-1, receivedKey)
    }

    private fun createHost(): Pair<PlaybackHost, TestPresenter> {
        val activity = Robolectric.buildActivity(HostActivity::class.java).setup().get()
        activity.setTheme(R.style.Theme_Modern_Player)
        val host = PlaybackHost(activity)
        host.onCreate(Bundle())
        root = host.onCreateView(LayoutInflater.from(activity), null, Bundle())
        host.onViewCreated(root, null)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        return host to TestPresenter()
    }
}
