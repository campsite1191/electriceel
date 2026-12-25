package com.campsite1191.cove.ui.playback

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.os.Looper
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ReplacementSpan
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.core.content.res.getColorOrThrow
import androidx.core.content.res.getDrawableOrThrow
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.DrawableCompat
import com.campsite1191.cove.R
import com.campsite1191.cove.playback.ui.PlaybackController
import com.campsite1191.cove.ui.main.MainApplication
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

/**
 * The metadata line's icons: a narrow outlined glyph (views' play arrow) must draw at the cap height
 * of the digits, with the same optical gap as the other metadata icons.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], application = MainApplication::class, qualifiers = "w960dp-h540dp-xhdpi")
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlayerTopBarTest {
    private class IconSpan(
        private val resId: Int,
        private val bounds: FloatArray
    ) : ReplacementSpan(),
        PlaybackController.MetaIcon {
        override val iconResId get() = resId
        override val inkLeft get() = bounds[0]
        override val inkTop get() = bounds[1]
        override val inkRight get() = bounds[2]
        override val inkBottom get() = bounds[3]
        override fun getSize(paint: Paint, text: CharSequence, start: Int, end: Int, fm: Paint.FontMetricsInt?) = 0
        override fun draw(canvas: Canvas, text: CharSequence, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint) = Unit
    }

    @Test
    fun measureMetaIconInk_keepsTheThinOutlineGlyphsFullBounds() {
        val ink = metaIconInk(R.drawable.ic_play_arrow)

        // The path's outer triangle spans x 320..734 and y 222..732 of the 960 viewport
        assertEquals(0.332f, ink[0], 0.005f)
        assertEquals(0.230f, ink[1], 0.005f)
        assertEquals(0.766f, ink[2], 0.005f)
        assertEquals(0.762f, ink[3], 0.005f)
    }

    @Test
    fun viewsArrow_inkIsAsTallAsDigitsWithTheSameGap() {
        val ink = metaIconInk(R.drawable.ic_play_arrow)
        val icon = SpannableString(" ").apply {
            setSpan(IconSpan(R.drawable.ic_play_arrow, ink), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val line = TextUtils.concat("• ", icon, " 23M")
        val glyphs = glyphs(render(line))

        // Bullet, play arrow, then the three digits
        assertTrue("glyphs: ${glyphs.map { it.minX..it.maxX }}", glyphs.size >= 5)
        val bullet = glyphs[0]
        val arrow = glyphs[1]
        val digits = glyphs.drop(2).take(3)

        val arrowHeight = arrow.maxY - arrow.minY + 1
        val digitHeight = digits.maxOf { it.maxY - it.minY + 1 }
        assertTrue("arrow height $arrowHeight, digit height $digitHeight", abs(arrowHeight - digitHeight) <= 1)

        val gapBefore = arrow.minX - bullet.maxX - 1
        val gapAfter = digits.first().minX - arrow.maxX - 1
        assertTrue("gap before $gapBefore, after $gapAfter", abs(gapBefore - gapAfter) <= 2)
    }

    private fun metaIconInk(resId: Int): FloatArray {
        val context = RuntimeEnvironment.getApplication()
        val drawable = ContextCompat.getDrawable(context, resId)!!.mutate()
        DrawableCompat.setTint(drawable, ContextCompat.getColor(context, R.color.player_meta_text))
        val companionField = PlaybackController::class.java.getDeclaredField("Companion")
        companionField.isAccessible = true
        val companion = companionField.get(null)
        val method = companion.javaClass.getDeclaredMethod("measureMetaIconInk", Int::class.javaPrimitiveType, Drawable::class.java)
        method.isAccessible = true
        return method.invoke(companion, resId, drawable) as FloatArray
    }

    private fun render(line: CharSequence): Bitmap {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setTheme(R.style.Theme_Cove)
        val state = PlayerTopBarState().apply {
            title = ""
            subtitle = line
        }
        val view = ComposeView(activity)
        view.setPlayerTopBarContent(state)
        activity.setContentView(view)
        shadowOf(Looper.getMainLooper()).idle()
        val width = 1920
        val height = 1080
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, width, height)
        shadowOf(Looper.getMainLooper()).idle()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.BLACK)
        view.draw(canvas)
        return bitmap
    }

    private data class Glyph(val minX: Int, val maxX: Int, val minY: Int, val maxY: Int)

    /** The ink bounds of each glyph: runs of adjacent columns holding bright pixels. */
    private fun glyphs(bitmap: Bitmap): List<Glyph> {
        val glyphs = mutableListOf<Glyph>()
        var minX = -1
        var maxX = -1
        var minY = bitmap.height
        var maxY = -1
        for (x in 0 until bitmap.width) {
            var hasInk = false
            for (y in 0 until bitmap.height) {
                val p = bitmap.getPixel(x, y)
                val lum = ((p shr 16) and 0xff) * 0.3f + ((p shr 8) and 0xff) * 0.59f + (p and 0xff) * 0.11f
                if (lum > 128) {
                    hasInk = true
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
            if (hasInk) {
                if (minX < 0) minX = x
                maxX = x
            } else if (minX >= 0) {
                glyphs.add(Glyph(minX, maxX, minY, maxY))
                minX = -1
                minY = bitmap.height
                maxY = -1
            }
        }
        if (minX >= 0) {
            glyphs.add(Glyph(minX, maxX, minY, maxY))
        }
        return glyphs
    }

    @Test
    fun title_stopsBeforeTrailingCornerClockInset() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setTheme(R.style.Theme_Cove)
        val state = PlayerTopBarState().apply {
            title = "A very long video title that should ellipsize before reaching the corner clock on the right side"
            subtitle = null
            trailingInsetPx = 420
        }
        val view = ComposeView(activity)
        view.setPlayerTopBarContent(state)
        activity.setContentView(view)
        shadowOf(Looper.getMainLooper()).idle()
        val width = 1920
        val height = 1080
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, width, height)
        shadowOf(Looper.getMainLooper()).idle()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.BLACK)
        view.draw(canvas)

        val glyphs = glyphs(bitmap)
        assertTrue("Expected title glyphs", glyphs.isNotEmpty())
        val maxGlyphX = glyphs.maxOf { it.maxX }
        assertTrue(
            "Expected title to stop before 1920 - 420 = 1500, got maxGlyphX=$maxGlyphX",
            maxGlyphX < width - 420
        )
    }
}
