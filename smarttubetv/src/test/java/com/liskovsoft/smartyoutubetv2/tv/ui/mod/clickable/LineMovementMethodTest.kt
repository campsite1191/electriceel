package com.liskovsoft.smartyoutubetv2.tv.ui.mod.clickable

import android.app.Application
import android.text.Layout
import android.text.Spannable
import android.view.KeyEvent
import android.view.View.MeasureSpec
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// The app's Conscrypt has no native library here, and no TLS is used
@ConscryptMode(ConscryptMode.Mode.OFF)
class LineMovementMethodTest {
    private lateinit var view: TextView

    @Before
    fun setUp() {
        view = TextView(RuntimeEnvironment.getApplication())
        view.setPadding(0, PADDING, 0, PADDING)
        val text = StringBuilder()

        for (i in 1..LINES) {
            text.append("line ").append(i).append(if (i < LINES) "\n" else "")
        }

        view.text = text
        view.movementMethod = LineMovementMethod.getInstance()

        // Five and a half lines high: lining up the bottom line would cut the top one
        val height = view.lineHeight * 11 / 2 + 2 * PADDING
        view.measure(
            MeasureSpec.makeMeasureSpec(600, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, 600, height)
    }

    @Test
    fun downMovesALineWithTheTopOneWhole() {
        val layout = view.layout

        for (line in 1..10) {
            assertTrue(press(KeyEvent.KEYCODE_DPAD_DOWN))
            assertEquals(layout.getLineTop(line).toLong(), view.scrollY.toLong())
        }
    }

    @Test
    fun upMovesALineBack() {
        val layout = view.layout

        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertTrue(press(KeyEvent.KEYCODE_DPAD_UP))

        assertEquals(layout.getLineTop(2).toLong(), view.scrollY.toLong())
    }

    @Test
    fun downStopsOnceTheLastLineIsWhole() {
        val layout = view.layout
        val innerHeight = view.height - 2 * PADDING
        var presses = 0

        while (press(KeyEvent.KEYCODE_DPAD_DOWN)) {
            presses++
            assertEquals(0L, (view.scrollY - layout.getLineTop(layout.getLineForVertical(view.scrollY))).toLong())
        }

        assertTrue(layout.getLineBottom(LINES - 1) <= view.scrollY + innerHeight)
        // Five lines are whole in view: the sixth line can go to the top once the first is gone
        assertEquals((LINES - 5).toLong(), presses.toLong())
        assertFalse(press(KeyEvent.KEYCODE_DPAD_DOWN))
    }

    @Test
    fun pageDownBringsTheFirstLineNotWholeToTheTop() {
        assertTrue(press(KeyEvent.KEYCODE_PAGE_DOWN))

        assertEquals(view.layout.getLineTop(5).toLong(), view.scrollY.toLong())
    }

    private fun press(keyCode: Int): Boolean {
        return view.movementMethod!!.onKeyDown(view, view.text as Spannable, keyCode, KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
    }

    companion object {
        private const val LINES = 40
        private const val PADDING = 14
    }
}
