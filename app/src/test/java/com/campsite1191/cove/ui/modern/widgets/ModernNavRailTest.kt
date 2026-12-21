package com.campsite1191.cove.ui.modern.widgets

import android.app.Activity
import android.app.Application
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.BrowseSection
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.modern.browse.RailModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

/**
 * A mouse over the rail: collapsed, only its icons take the clicks, past them the content under it does (#154)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], application = Application::class, qualifiers = "w960dp-h540dp-mdpi")
// The app's Conscrypt has no native library here, and no TLS is used
@ConscryptMode(ConscryptMode.Mode.OFF)
// The rail's gradient dithers an RGBA_F16 bitmap, which the legacy shadows can't hold
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ModernNavRailTest {
    private lateinit var root: FrameLayout
    private lateinit var rail: ModernNavRail
    private val clicks = ArrayList<String>()

    private class Listener(private val clicks: List<String>) : ModernNavRail.Listener {
        override fun onSectionFocused(sectionId: Int) {
        }

        override fun onSectionClicked(sectionId: Int) {
            (clicks as MutableList<String>).add("section$sectionId")
        }

        override fun onSectionLongPressed(sectionId: Int) {
        }

        override fun onAccountClicked() {
            (clicks as MutableList<String>).add("account")
        }

        override fun onAccountLongClicked() {
        }

        override fun onExpandChanged(fraction: Float) {
        }
    }

    /**
     * The content under the rail, as in ModernBrowseFragment: the rail is added last, on top
     */
    private fun show(rtl: Boolean, vararg sectionIds: Int) {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        // The theme of the screens the rail is on (see ModernBrowseActivity): its label and its pill take their colors from it
        activity.setTheme(R.style.Theme_Modern)
        root = FrameLayout(activity)
        root.layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR

        val content = View(activity)
        content.setOnClickListener { clicks.add("content") }
        content.setOnGenericMotionListener { _, _ ->
            clicks.add("content scroll")
            true
        }
        root.addView(content, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        rail = ModernNavRail(activity)
        rail.setListener(Listener(clicks))
        val model = RailModel()
        for (id in sectionIds) {
            model.add(-1, BrowseSection(id, "Section $id", BrowseSection.TYPE_GRID, 0))
        }
        rail.setModel(model)
        rail.setSelectedSection(sectionIds[0])
        root.addView(rail)

        activity.setContentView(root)
        idle()
    }

    private fun show(vararg sectionIds: Int) {
        show(false, *sectionIds)
    }

    private fun dp(value: Float): Int {
        return Math.round(value * root.resources.displayMetrics.density)
    }

    /**
     * The strip of the icons: the edge of the screen to the end of a collapsed item
     */
    private fun stripWidth(): Int {
        return root.resources.getDimensionPixelSize(R.dimen.modern_rail_item_x) +
            root.resources.getDimensionPixelSize(R.dimen.modern_rail_item_width_collapsed)
    }

    /**
     * The x a given distance from the start of the screen (the right in a right-to-left language)
     */
    private fun fromStart(distance: Int): Int {
        return if (root.layoutDirection == View.LAYOUT_DIRECTION_RTL) root.width - 1 - distance else distance
    }

    /**
     * The vertical center of a section's row, in the root, with the shift of the collapsed list
     */
    private fun rowCenterY(sectionId: Int): Int {
        val labels = ArrayList<View>()
        rail.findViewsWithText(labels, "Section $sectionId", View.FIND_VIEWS_WITH_TEXT)
        val item = labels[0].parent as View
        val itemLocation = IntArray(2)
        val rootLocation = IntArray(2)
        item.getLocationInWindow(itemLocation)
        root.getLocationInWindow(rootLocation)
        return itemLocation[1] - rootLocation[1] + item.height / 2
    }

    private fun click(x: Int, y: Int) {
        val downTime = SystemClock.uptimeMillis()
        root.dispatchTouchEvent(mouseEvent(downTime, MotionEvent.ACTION_DOWN, x.toFloat(), y.toFloat(), MotionEvent.BUTTON_PRIMARY, 0f))
        root.dispatchTouchEvent(mouseEvent(downTime, MotionEvent.ACTION_UP, x.toFloat(), y.toFloat(), 0, 0f))
        idle()
    }

    private fun wheelDown(x: Int, y: Int) {
        root.dispatchGenericMotionEvent(mouseEvent(SystemClock.uptimeMillis(), MotionEvent.ACTION_SCROLL, x.toFloat(), y.toFloat(), 0, -1f))
        idle()
    }

    @Test
    fun collapsed_clickPastTheIcons_reachesTheContent() {
        show(HOME, SUBSCRIPTIONS, HISTORY)

        // Where the label of the row would be (and the start of a settings category or a tile under it)
        click(fromStart(stripWidth() + dp(30f)), rowCenterY(HISTORY))
        // The end of the rail, still over its list
        click(fromStart(rail.width - dp(2f)), rowCenterY(SUBSCRIPTIONS))

        assertEquals(listOf("content", "content"), clicks)
    }

    @Test
    fun collapsed_clickBetweenAndBelowTheRows_reachesTheContent() {
        show(HOME, SUBSCRIPTIONS, HISTORY)
        val rowHeight = root.resources.getDimensionPixelSize(R.dimen.modern_rail_item_height)

        // Below the last row: the list of the rail, no row
        click(fromStart(stripWidth() + dp(30f)), rowCenterY(HISTORY) + rowHeight * 2)

        assertEquals(listOf("content"), clicks)
    }

    @Test
    fun collapsed_clickOverTheAccountRow_reachesTheContent() {
        show(HOME, SUBSCRIPTIONS, HISTORY)
        val accountCenterY = root.resources.getDimensionPixelSize(R.dimen.modern_rail_account_y) +
            root.resources.getDimensionPixelSize(R.dimen.modern_rail_item_height) / 2

        // The mic of the top bar is there
        click(fromStart(root.resources.getDimensionPixelSize(R.dimen.modern_content_left) + dp(10f)), accountCenterY)

        assertEquals(listOf("content"), clicks)
    }

    @Test
    fun collapsed_clickOnAnIcon_opensItsSection() {
        show(HOME, SUBSCRIPTIONS, HISTORY)

        click(fromStart(stripWidth() / 2), rowCenterY(HISTORY))
        // The last pixel of the strip
        click(fromStart(stripWidth() - 1), rowCenterY(SUBSCRIPTIONS))

        assertEquals(listOf("section$HISTORY", "section$SUBSCRIPTIONS"), clicks)
    }

    @Test
    fun collapsed_rightToLeft_mirrored() {
        show(true, HOME, SUBSCRIPTIONS, HISTORY)
        assertTrue("The rail at the right", rail.left > 0)

        click(fromStart(stripWidth() + dp(30f)), rowCenterY(HISTORY))
        click(fromStart(stripWidth() / 2), rowCenterY(HISTORY))

        assertEquals(listOf("content", "section$HISTORY"), clicks)
    }

    @Test
    fun expanded_clickOnALabel_staysInTheRail() {
        show(HOME, SUBSCRIPTIONS, HISTORY)
        assertTrue(rail.focusSelected())
        idle()
        assertTrue(rail.isExpanded)

        // The focused row, on its label: the rail is shown there
        click(fromStart(stripWidth() + dp(30f)), rowCenterY(HOME))

        assertEquals(listOf("section$HOME"), clicks)
    }

    @Test
    fun collapsed_wheelPastTheIcons_scrollsTheContent() {
        // More sections than fit: the list of the rail can scroll
        show(HOME, SUBSCRIPTIONS, HISTORY, 1001, 1002, 1003, 1004, 1005, 1006, 1007, 1008, 1009, 1010, 1011, 1012, 1013, 1014, 1015)

        wheelDown(fromStart(stripWidth() + dp(30f)), rowCenterY(HISTORY))

        assertEquals(listOf("content scroll"), clicks)
    }

    companion object {
        private const val HOME = MediaGroup.TYPE_HOME
        private const val SUBSCRIPTIONS = MediaGroup.TYPE_SUBSCRIPTIONS
        private const val HISTORY = MediaGroup.TYPE_HISTORY

        private fun idle() {
            shadowOf(Looper.getMainLooper()).idle()
        }

        private fun mouseEvent(downTime: Long, action: Int, x: Float, y: Float, buttonState: Int, vScroll: Float): MotionEvent {
            val properties = MotionEvent.PointerProperties()
            properties.id = 0
            properties.toolType = MotionEvent.TOOL_TYPE_MOUSE
            val coords = MotionEvent.PointerCoords()
            coords.x = x
            coords.y = y
            coords.setAxisValue(MotionEvent.AXIS_VSCROLL, vScroll)

            return MotionEvent.obtain(
                downTime, SystemClock.uptimeMillis(), action, 1, arrayOf(properties),
                arrayOf(coords), 0, buttonState, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0
            )
        }
    }
}
