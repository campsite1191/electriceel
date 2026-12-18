package com.liskovsoft.smartyoutubetv2.tv.ui.modern.common

import android.annotation.SuppressLint
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.ColorSpace
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.Half
import android.util.SparseArray
import android.view.View
import androidx.annotation.RequiresApi
import androidx.core.graphics.ColorUtils
import com.liskovsoft.smartyoutubetv2.common.prefs.GradientThemes.GradientTheme
import com.liskovsoft.smartyoutubetv2.tv.R
import java.lang.ref.WeakReference
import java.nio.ShortBuffer
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The gradient of a color scheme (GradientThemes), drawn as CSS's linear-gradient, dithered for dark screens.
 */
class ModernGradientDrawable private constructor(
    private val theme: GradientTheme,
    private val image: Bitmap?,
    private val scrimColor: Int,
    private val cornerRadius: Float,
) : Drawable() {
    constructor(resources: Resources, theme: GradientTheme, scrimColor: Int, cornerRadius: Float) : this(
        theme,
        image(resources, theme),
        scrimColor,
        cornerRadius,
    )

    private val shaderDither = Build.VERSION.SDK_INT >= 28 && image == null &&
        isOpaque(theme.colors) && isSkiaRenderer()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var frame: Rect? = null

    init {
        paint.isDither = !shaderDither
    }

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        rect.set(bounds)
        paint.shader = createShader(frame ?: bounds)
    }

    fun setFrame(frame: Rect?) {
        if (if (frame == null) this.frame == null else frame == this.frame) {
            return
        }

        this.frame = frame?.let { Rect(it) }
        paint.shader = createShader(this.frame ?: bounds)
        invalidateSelf()
    }

    private fun createShader(bounds: Rect): Shader {
        val bitmap = image
        if (bitmap != null) {
            return createImageShader(bounds, bitmap)
        }

        val angle = Math.toRadians(theme.angle.toDouble())
        val dx = sin(angle).toFloat()
        val dy = -cos(angle).toFloat()
        val halfLength = (abs(bounds.width() * dx) + abs(bounds.height() * dy)) / 2
        val cx = bounds.exactCenterX()
        val cy = bounds.exactCenterY()

        val x0 = cx - dx * halfLength
        val y0 = cy - dy * halfLength
        val x1 = cx + dx * halfLength
        val y1 = cy + dy * halfLength

        val colors = colorsUnderScrim()
        val gradient: Shader = (if (shaderDither) {
            exactGradient(x0, y0, x1, y1, colors, theme.positions)
        } else {
            null
        }) ?: LinearGradient(x0, y0, x1, y1, colors, theme.positions, Shader.TileMode.CLAMP)

        if (Build.VERSION.SDK_INT >= 28 && shaderDither) {
            return ComposeShader(gradient, dither(bounds), PorterDuff.Mode.ADD)
        }

        return gradient
    }

    private fun colorsUnderScrim(): IntArray {
        if (scrimColor == 0) {
            return theme.colors
        }

        return IntArray(theme.colors.size) { underScrim(theme.colors[it]) }
    }

    private fun underScrim(color: Int): Int {
        if (Color.alpha(color) != 255) {
            return ColorUtils.compositeColors(scrimColor, color)
        }

        val alpha = Color.alpha(scrimColor) / 255f
        return Color.rgb(
            (Color.red(color) * (1 - alpha) + Color.red(scrimColor) * alpha).roundToInt(),
            (Color.green(color) * (1 - alpha) + Color.green(scrimColor) * alpha).roundToInt(),
            (Color.blue(color) * (1 - alpha) + Color.blue(scrimColor) * alpha).roundToInt(),
        )
    }

    private fun createImageShader(bounds: Rect, bitmap: Bitmap): Shader {
        val shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val scale = max(bounds.width().toFloat() / bitmap.width, bounds.height().toFloat() / bitmap.height)
        val matrix = Matrix()
        matrix.setScale(scale, scale)
        matrix.postTranslate(
            bounds.exactCenterX() - bitmap.width * scale / 2,
            bounds.exactCenterY() - bitmap.height * scale / 2,
        )
        shader.setLocalMatrix(matrix)

        if (scrimColor == 0) {
            return shader
        }

        val scrim = LinearGradient(0f, 0f, 0f, 1f, scrimColor, scrimColor, Shader.TileMode.CLAMP)
        return ComposeShader(shader, scrim, PorterDuff.Mode.SRC_OVER)
    }

    override fun draw(canvas: Canvas) {
        if (cornerRadius > 0) {
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, paint)
        } else {
            canvas.drawRect(rect, paint)
        }
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }

    override fun getConstantState(): ConstantState {
        return object : ConstantState() {
            override fun newDrawable(): Drawable {
                val drawable = ModernGradientDrawable(theme, image, scrimColor, cornerRadius)
                drawable.frame = frame?.let { Rect(it) }
                return drawable
            }

            override fun getChangingConfigurations(): Int = 0
        }
    }

    override fun getOpacity(): Int {
        return if (cornerRadius > 0) PixelFormat.TRANSLUCENT else PixelFormat.OPAQUE
    }

    companion object {
        private const val BAYER_SIZE = 16
        private const val THRESHOLD_STEP = 0.75f / 256
        private const val SRGB_LINEAR_SLOPE = 12.92f
        private val images = SparseArray<WeakReference<Bitmap>>()
        private var ditherBitmap: Bitmap? = null
        private var skiaRenderer: Boolean? = null

        @JvmStatic
        fun anchorToWindow(view: View) = anchorTo(view, null)

        @JvmStatic
        fun anchorTo(view: View, frame: View?) {
            val listening = view.getTag(R.id.modern_window_gradient) != null
            view.setTag(R.id.modern_window_gradient, frame ?: true)
            updateFrame(view)

            if (!listening) {
                view.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ -> updateFrame(v) }
            }
        }

        private fun updateFrame(view: View) {
            val anchor = view.getTag(R.id.modern_window_gradient)
            val frame = anchor as? View ?: view.rootView

            if (view.background !is ModernGradientDrawable || view.width == 0 || frame.width == 0) {
                return
            }

            val location = IntArray(2)
            view.getLocationInWindow(location)
            val origin = IntArray(2)
            frame.getLocationInWindow(origin)
            val left = origin[0] - location[0]
            val top = origin[1] - location[1]
            (view.background as ModernGradientDrawable).setFrame(
                Rect(left, top, left + frame.width, top + frame.height),
            )
        }

        private fun image(resources: Resources, theme: GradientTheme): Bitmap? {
            if (theme.imageResId == 0) {
                return null
            }

            var image = images.get(theme.imageResId)?.get()
            if (image == null) {
                image = BitmapFactory.decodeResource(resources, theme.imageResId)
                images.put(theme.imageResId, WeakReference(image))
            }
            return image
        }

        private fun exactGradient(
            x0: Float,
            y0: Float,
            x1: Float,
            y1: Float,
            colors: IntArray,
            positions: FloatArray?,
        ): Shader? {
            val last = colors.size - 1

            if (last < 1 || (positions != null && positions.size != colors.size)) {
                return null
            }

            val stops = positions ?: evenStops(colors.size)

            for (i in 1..last) {
                if (!(stops[i] > stops[i - 1])) {
                    return null
                }
            }

            var gradient: Shader? = null

            for (first in ((last - 1) / 2 * 2) downTo 0 step 2) {
                val end = min(first + 2, last)
                val piece = piece(x0, y0, x1, y1, colors, stops, first, end)

                val current = gradient
                if (current == null) {
                    gradient = piece
                    continue
                }

                val mask = LinearGradient(
                    x0, y0, x1, y1,
                    intArrayOf(Color.BLACK, Color.BLACK, Color.TRANSPARENT, Color.TRANSPARENT),
                    floatArrayOf(0f, stops[end], stops[end], 1f),
                    Shader.TileMode.CLAMP,
                )
                gradient = ComposeShader(
                    ComposeShader(piece, mask, PorterDuff.Mode.DST_IN),
                    ComposeShader(current, mask, PorterDuff.Mode.DST_OUT),
                    PorterDuff.Mode.ADD,
                )
            }

            return gradient
        }

        private fun piece(
            x0: Float,
            y0: Float,
            x1: Float,
            y1: Float,
            colors: IntArray,
            stops: FloatArray,
            first: Int,
            end: Int,
        ): Shader {
            val from = stops[first]
            val to = stops[end]
            val fromX = x0 + (x1 - x0) * from
            val fromY = y0 + (y1 - y0) * from
            val toX = x0 + (x1 - x0) * to
            val toY = y0 + (y1 - y0) * to

            if (end - first == 1) {
                return LinearGradient(fromX, fromY, toX, toY, colors[first], colors[end], Shader.TileMode.CLAMP)
            }

            return LinearGradient(
                fromX, fromY, toX, toY,
                intArrayOf(colors[first], colors[first + 1], colors[end]),
                floatArrayOf(0f, (stops[first + 1] - from) / (to - from), 1f),
                Shader.TileMode.CLAMP,
            )
        }

        private fun evenStops(count: Int): FloatArray {
            return FloatArray(count) { i -> i / (count - 1).toFloat() }
        }

        @SuppressLint("PrivateApi")
        private fun isSkiaRenderer(): Boolean {
            var cached = skiaRenderer
            if (cached == null) {
                cached = when {
                    Build.VERSION.SDK_INT >= 29 -> true
                    Build.VERSION.SDK_INT < 28 -> false
                    else -> {
                        val renderer = try {
                            val systemProperties = Class.forName("android.os.SystemProperties")
                            systemProperties.getMethod("get", String::class.java)
                                .invoke(null, "debug.hwui.renderer") as String?
                        } catch (e: Exception) {
                            null
                        }

                        renderer != null &&
                            (renderer.isEmpty() || renderer == "skiagl" || renderer == "skiavk")
                    }
                }
                skiaRenderer = cached
            }
            return cached
        }

        @RequiresApi(26)
        private fun dither(frame: Rect): Shader {
            val dither = BitmapShader(ditherBitmap(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            val matrix = Matrix()
            matrix.setTranslate(frame.left.toFloat(), frame.top.toFloat())
            dither.setLocalMatrix(matrix)
            return dither
        }

        @RequiresApi(26)
        private fun ditherBitmap(): Bitmap {
            ditherBitmap?.let { return it }

            val linear = Build.VERSION.SDK_INT < 29
            val scale = THRESHOLD_STEP / 255 / (if (linear) SRGB_LINEAR_SLOPE else 1f)
            val matrix = bayer()
            val opaque = Half.toHalf(1f)
            val pixels = ShortArray(matrix.size * 4)

            for (i in matrix.indices) {
                val threshold = Half.toHalf((matrix[i] - 127.5f) * scale)
                pixels[i * 4] = threshold
                pixels[i * 4 + 1] = threshold
                pixels[i * 4 + 2] = threshold
                pixels[i * 4 + 3] = opaque
            }

            val dither = Bitmap.createBitmap(
                BAYER_SIZE,
                BAYER_SIZE,
                Bitmap.Config.RGBA_F16,
                true,
                ColorSpace.get(
                    if (linear) ColorSpace.Named.LINEAR_EXTENDED_SRGB else ColorSpace.Named.EXTENDED_SRGB,
                ),
            )
            dither.copyPixelsFromBuffer(ShortBuffer.wrap(pixels))
            ditherBitmap = dither
            return dither
        }

        private fun bayer(): IntArray {
            var matrix = intArrayOf(0)

            var size = 1
            while (size < BAYER_SIZE) {
                val doubled = size * 2
                val next = IntArray(doubled * doubled)

                for (y in 0 until size) {
                    for (x in 0 until size) {
                        val threshold = matrix[y * size + x] * 4
                        next[y * doubled + x] = threshold
                        next[y * doubled + x + size] = threshold + 2
                        next[(y + size) * doubled + x] = threshold + 3
                        next[(y + size) * doubled + x + size] = threshold + 1
                    }
                }

                matrix = next
                size *= 2
            }

            return matrix
        }

        private fun isOpaque(colors: IntArray): Boolean = colors.all { Color.alpha(it) == 255 }
    }
}
