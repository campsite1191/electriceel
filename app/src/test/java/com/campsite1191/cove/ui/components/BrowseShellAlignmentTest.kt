package com.campsite1191.cove.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import com.campsite1191.cove.R
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
class BrowseShellAlignmentTest {

    @Test
    fun expandedFocusedRailItem_centersIconAndLabelVerticallyInPill() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setTheme(R.style.Theme_Cove)

        val controller = ShellController()
        val state = ShellState().apply {
            sections = listOf(
                ShellSection(id = 1, title = "Home"),
                ShellSection(id = 2, title = "History"),
            )
            selectedId = 1
        }
        val host = object : ShellHost {
            override fun onSectionFocused(sectionId: Int) = Unit
            override fun onSectionClicked(sectionId: Int) = Unit
            override fun onSectionLongPressed(sectionId: Int) = Unit
            override fun onAccountClicked() = Unit
            override fun onAccountLongClicked() = Unit
            override fun onSearchClicked() = Unit
            override fun onQuickToggleClicked() = Unit
            override fun onBackgroundVideoClicked() = Unit
            override fun onKindToggleClicked() = Unit
            override fun onExpandChanged(fraction: Float) = Unit
            override fun onFocusContent() = Unit
        }

        val composeView = ComposeView(activity).apply {
            setContent {
                CoveTheme {
                    BrowseShell(
                        controller = controller,
                        state = state,
                        host = host,
                        requestContentFocus = false,
                    )
                }
            }
        }

        activity.setContentView(
            composeView,
            ViewGroup.LayoutParams(960, 540),
        )
        shadowOf(Looper.getMainLooper()).idle()

        controller.focusSelected(1)
        shadowOf(Looper.getMainLooper()).idle()

        val width = 960
        val height = 540
        composeView.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        composeView.layout(0, 0, width, height)
        shadowOf(Looper.getMainLooper()).idle()

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        composeView.draw(Canvas(bitmap))

        // Find the bright stadium pill (expanded focused rail item background).
        var pillMinY = Int.MAX_VALUE
        var pillMaxY = Int.MIN_VALUE
        var pillMinX = Int.MAX_VALUE
        var pillMaxX = Int.MIN_VALUE

        for (y in 0 until height) {
            for (x in 0 until 400) {
                val pixel = bitmap.getPixel(x, y)
                val lum = luminance(pixel)
                if (lum > 180) {
                    if (y < pillMinY) pillMinY = y
                    if (y > pillMaxY) pillMaxY = y
                    if (x < pillMinX) pillMinX = x
                    if (x > pillMaxX) pillMaxX = x
                }
            }
        }

        assertTrue("Expected bright focused pill in rail", pillMaxY > pillMinY)

        // Find dark ink (icon + label) inside the pill bounds.
        var inkMinY = Int.MAX_VALUE
        var inkMaxY = Int.MIN_VALUE
        for (y in pillMinY..pillMaxY) {
            for (x in pillMinX..pillMaxX) {
                val pixel = bitmap.getPixel(x, y)
                if (luminance(pixel) < 120) {
                    if (y < inkMinY) inkMinY = y
                    if (y > inkMaxY) inkMaxY = y
                }
            }
        }

        assertTrue("Expected dark icon/label ink inside pill", inkMaxY > inkMinY)

        val pillCenterY = (pillMinY + pillMaxY) / 2.0
        val inkCenterY = (inkMinY + inkMaxY) / 2.0
        assertTrue(
            "Expected inkCenterY ($inkCenterY) within 2px of pillCenterY ($pillCenterY)",
            abs(pillCenterY - inkCenterY) <= 2.0,
        )
    }

    @Test
    fun topBarTitle_usesAvailableWidthWithout315dpTruncation() {
        val longTitle = "Related to your past searches and subscriptions"
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setTheme(R.style.Theme_Cove)

        val controller = ShellController()
        val state = ShellState().apply {
            sections = listOf(ShellSection(id = 1, title = "Home"))
            selectedId = 1
            activeShelfTitle = longTitle
            searchGroupVisible = true
            showClock = false
        }
        val host = object : ShellHost {
            override fun onSectionFocused(sectionId: Int) = Unit
            override fun onSectionClicked(sectionId: Int) = Unit
            override fun onSectionLongPressed(sectionId: Int) = Unit
            override fun onAccountClicked() = Unit
            override fun onAccountLongClicked() = Unit
            override fun onSearchClicked() = Unit
            override fun onQuickToggleClicked() = Unit
            override fun onBackgroundVideoClicked() = Unit
            override fun onKindToggleClicked() = Unit
            override fun onExpandChanged(fraction: Float) = Unit
            override fun onFocusContent() = Unit
        }
        val composeView = ComposeView(activity).apply {
            setContent {
                CoveTheme {
                    BrowseShell(
                        controller = controller,
                        state = state,
                        host = host,
                        requestContentFocus = false,
                    )
                }
            }
        }
        activity.setContentView(composeView, ViewGroup.LayoutParams(960, 540))
        shadowOf(Looper.getMainLooper()).idle()

        val root = activity.window.decorView
        root.measure(
            View.MeasureSpec.makeMeasureSpec(960, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(540, View.MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, 960, 540)
        val bitmap = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))

        // Top bar title ink should extend past 315dp (which would end around x=393)
        var maxTitleX = 0
        for (y in 20..160) {
            for (x in 80 until 900) {
                if (luminance(bitmap.getPixel(x, y)) > 180 && x > maxTitleX) {
                    maxTitleX = x
                }
            }
        }
        assertTrue(
            "Expected topBarTitle ink to extend past 450px without 315dp cap, got maxTitleX=$maxTitleX",
            maxTitleX > 450,
        )
    }

    @Test
    fun rail_pinsSettingsAtBottomSeparatelyFromPrimarySections() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setTheme(R.style.Theme_Cove)

        val controller = ShellController()
        val state = ShellState().apply {
            sections = listOf(
                ShellSection(id = 1, title = "Home"),
                ShellSection(id = com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup.TYPE_SETTINGS, title = "Settings"),
                ShellSection(id = 2, title = "Subscriptions"),
            )
            selectedId = 1
        }
        val host = object : ShellHost {
            override fun onSectionFocused(sectionId: Int) = Unit
            override fun onSectionClicked(sectionId: Int) = Unit
            override fun onSectionLongPressed(sectionId: Int) = Unit
            override fun onAccountClicked() = Unit
            override fun onAccountLongClicked() = Unit
            override fun onSearchClicked() = Unit
            override fun onQuickToggleClicked() = Unit
            override fun onBackgroundVideoClicked() = Unit
            override fun onKindToggleClicked() = Unit
            override fun onExpandChanged(fraction: Float) = Unit
            override fun onFocusContent() = Unit
        }
        val composeView = ComposeView(activity).apply {
            setContent {
                CoveTheme {
                    BrowseShell(
                        controller = controller,
                        state = state,
                        host = host,
                        requestContentFocus = false,
                    )
                }
            }
        }
        activity.setContentView(composeView, ViewGroup.LayoutParams(960, 540))
        shadowOf(Looper.getMainLooper()).idle()

        val root = activity.window.decorView
        root.measure(
            View.MeasureSpec.makeMeasureSpec(960, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(540, View.MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, 960, 540)
        val bitmap = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))

        // Settings icon/label should be pinned near the bottom of the 540px rail (y > 430)
        var maxRailInkY = 0
        for (y in 400 until 540) {
            for (x in 0 until 200) {
                if (luminance(bitmap.getPixel(x, y)) > 150 && y > maxRailInkY) {
                    maxRailInkY = y
                }
            }
        }
        assertTrue(
            "Expected Settings pinned near bottom of 540px rail (maxRailInkY=$maxRailInkY)",
            maxRailInkY > 430,
        )
    }

    @Test
    fun activeChannelsFilterButton_isHighlightedInTopBar() {
        fun render(active: Boolean): Bitmap {
            val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
            activity.setTheme(R.style.Theme_Cove)

            val controller = ShellController()
            val state = ShellState().apply {
                sections = listOf(ShellSection(id = 1, title = "Home"))
                selectedId = 1
                searchGroupVisible = true
                channelsFilterVisible = true
                channelsFilterActive = active
            }
            val host = object : ShellHost {
                override fun onSectionFocused(sectionId: Int) = Unit
                override fun onSectionClicked(sectionId: Int) = Unit
                override fun onSectionLongPressed(sectionId: Int) = Unit
                override fun onAccountClicked() = Unit
                override fun onAccountLongClicked() = Unit
                override fun onSearchClicked() = Unit
                override fun onQuickToggleClicked() = Unit
                override fun onBackgroundVideoClicked() = Unit
                override fun onKindToggleClicked() = Unit
                override fun onExpandChanged(fraction: Float) = Unit
                override fun onFocusContent() = Unit
            }
            val composeView = ComposeView(activity).apply {
                setContent {
                    CoveTheme {
                        BrowseShell(
                            controller = controller,
                            state = state,
                            host = host,
                            requestContentFocus = false,
                        )
                    }
                }
            }
            activity.setContentView(composeView, ViewGroup.LayoutParams(960, 540))
            shadowOf(Looper.getMainLooper()).idle()

            val root = activity.window.decorView
            root.measure(
                View.MeasureSpec.makeMeasureSpec(960, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(540, View.MeasureSpec.EXACTLY),
            )
            root.layout(0, 0, 960, 540)
            val bitmap = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bitmap))
            return bitmap
        }

        val inactive = render(active = false)
        val active = render(active = true)

        var differingPixels = 0
        for (y in 0 until 160) {
            for (x in 0 until 960) {
                if (inactive.getPixel(x, y) != active.getPixel(x, y)) {
                    differingPixels++
                }
            }
        }
        assertTrue(
            "Expected the active Channels filter button to be highlighted (differingPixels=$differingPixels)",
            differingPixels > 400,
        )
    }

    private fun luminance(pixel: Int): Int {
        val r = Color.red(pixel)
        val g = Color.green(pixel)
        val b = Color.blue(pixel)
        return (0.299 * r + 0.587 * g + 0.114 * b).toInt()
    }
}
