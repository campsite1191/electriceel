package com.campsite1191.cove.ui.search

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import com.campsite1191.cove.R
import com.campsite1191.cove.model.search.SearchFilterSelection
import com.campsite1191.cove.ui.components.CoveTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.hypot
import kotlin.math.max

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
class SearchFilterDialogTest {

    @Test
    fun focusedSelectedFilterChip_hasNoCornerBorderArtifactsOutsidePill() {
        val requester = FocusRequester()
        val bitmap = renderChip(
            label = "Relevance",
            selected = true,
            requester = requester,
            requestFocus = true,
        )
        assertPillHasNoCornerArtifacts(bitmap, expectBrightFocusedPixels = true)
    }

    @Test
    fun selectedUnfocusedFilterChip_hasNoCornerBorderArtifactsOutsidePill() {
        val bitmap = renderChip(
            label = "All time",
            selected = true,
            requester = null,
            requestFocus = false,
        )
        assertPillHasNoCornerArtifacts(bitmap, expectBrightFocusedPixels = false)
    }

    @Test
    fun unselectedUnfocusedFilterChip_borderMatchesPillShape() {
        val bitmap = renderChip(
            label = "Last hour",
            selected = false,
            requester = null,
            requestFocus = false,
        )
        assertPillHasNoCornerArtifacts(bitmap, expectBrightFocusedPixels = false)
    }

    @Test
    fun searchFilterCard_omitsFeaturesCategory() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setTheme(R.style.Theme_Cove)

        val composeView = ComposeView(activity).apply {
            setContent {
                CoveTheme {
                    SearchFilterCard(
                        selection = SearchFilterSelection(),
                        onSelectionChanged = {},
                        onDismiss = {},
                    )
                }
            }
        }

        val width = 960
        val height = 540
        activity.setContentView(composeView, ViewGroup.LayoutParams(width, height))
        shadowOf(Looper.getMainLooper()).idle()

        composeView.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        composeView.layout(0, 0, width, height)
        shadowOf(Looper.getMainLooper()).idle()

        val texts = collectAccessibilityTexts(composeView)
        assertTrue("Expected Upload date in $texts", texts.contains("Upload date"))
        assertTrue("Expected Duration in $texts", texts.contains("Duration"))
        assertTrue("Expected Type in $texts", texts.contains("Type"))
        assertTrue("Expected Sort by in $texts", texts.contains("Sort by"))
        assertTrue("Expected Relevance in $texts", texts.contains("Relevance"))
        assertTrue("Expected View count in $texts", texts.contains("View count"))

        assertFalse("Did not expect Features in $texts", texts.contains("Features"))
        assertFalse("Did not expect Live in $texts", texts.contains("Live"))
        assertFalse("Did not expect 4K in $texts", texts.contains("4K"))
        assertFalse("Did not expect HDR in $texts", texts.contains("HDR"))
    }

    private fun renderChip(
        label: String,
        selected: Boolean,
        requester: FocusRequester?,
        requestFocus: Boolean,
    ): Bitmap {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setTheme(R.style.Theme_Cove)

        val width = 480
        val height = 200
        val composeView = ComposeView(activity).apply {
            setContent {
                CoveTheme {
                    Box(
                        modifier = Modifier
                            .background(Color.Black)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        SearchFilterChip(
                            label = label,
                            selected = selected,
                            onClick = {},
                            requester = requester,
                        )
                    }
                }
            }
        }

        activity.setContentView(composeView, ViewGroup.LayoutParams(width, height))
        shadowOf(Looper.getMainLooper()).idle()

        if (requestFocus && requester != null) {
            requester.requestFocus()
            shadowOf(Looper.getMainLooper()).idle()
        }

        composeView.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        composeView.layout(0, 0, width, height)
        shadowOf(Looper.getMainLooper()).idle()

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        composeView.draw(Canvas(bitmap))
        return bitmap
    }

    private fun assertPillHasNoCornerArtifacts(bitmap: Bitmap, expectBrightFocusedPixels: Boolean) {
        var minX = Int.MAX_VALUE
        var maxX = Int.MIN_VALUE
        var minY = Int.MAX_VALUE
        var maxY = Int.MIN_VALUE
        var brightPixels = 0

        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                if (maxChannel(pixel) > 20) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                    if (luminance(pixel) > 180) {
                        brightPixels++
                    }
                }
            }
        }

        assertTrue("Expected non-background chip pixels", maxX > minX && maxY > minY)
        if (expectBrightFocusedPixels) {
            assertTrue("Expected bright focused chip pixels, got $brightPixels", brightPixels > 50)
        }

        val radius = (maxY - minY) / 2.0
        val centerY = (minY + maxY) / 2.0
        val leftCenterX = minX + radius
        val rightCenterX = maxX - radius

        var cornerArtifactPixels = 0
        for (y in minY..maxY) {
            for (x in minX..maxX) {
                val outsideLeftCap = x < leftCenterX && hypot(x - leftCenterX, y - centerY) > radius + 3.0
                val outsideRightCap = x > rightCenterX && hypot(x - rightCenterX, y - centerY) > radius + 3.0
                if ((outsideLeftCap || outsideRightCap) && maxChannel(bitmap.getPixel(x, y)) > 20) {
                    cornerArtifactPixels++
                }
            }
        }

        assertTrue(
            "Expected 0 corner border artifact pixels outside pill end-caps, found $cornerArtifactPixels",
            cornerArtifactPixels == 0,
        )
    }

    private fun collectAccessibilityTexts(composeView: ComposeView): Set<String> {
        val texts = linkedSetOf<String>()
        val androidComposeView = composeView.getChildAt(0) ?: return texts
        val semanticsOwner = androidComposeView.javaClass
            .getMethod("getSemanticsOwner")
            .invoke(androidComposeView) as androidx.compose.ui.semantics.SemanticsOwner
        for (node in semanticsOwner.getAllSemanticsNodes(false)) {
            node.config.getOrNull(SemanticsProperties.Text)
                ?.map { it.text }
                ?.filter { it.isNotBlank() }
                ?.let(texts::addAll)
        }
        return texts
    }

    private fun maxChannel(pixel: Int): Int = max(
        AndroidColor.red(pixel),
        max(AndroidColor.green(pixel), AndroidColor.blue(pixel)),
    )

    private fun luminance(pixel: Int): Int {
        val r = AndroidColor.red(pixel)
        val g = AndroidColor.green(pixel)
        val b = AndroidColor.blue(pixel)
        return (0.299 * r + 0.587 * g + 0.114 * b).toInt()
    }
}
