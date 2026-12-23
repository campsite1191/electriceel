package com.campsite1191.cove.ui.widgets.search

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.core.content.ContextCompat
import androidx.core.content.res.getColorOrThrow
import androidx.core.content.res.getDrawableOrThrow
import com.campsite1191.cove.R
import com.campsite1191.cove.di.GeneralDataEntryPoint

/**
 *     1) Add long click listener <br></br>
 *     2) Disable short click if corresponding option enabled
 *
 * A plain FrameLayout orb: an oval background under a centered icon. It keeps the parts of the
 * Leanback SearchOrbView API that the title bar uses (icon, colors, focus zoom, focus pulse), so
 * Leanback is no longer needed for it.
 */
class LongClickSearchOrbView(
    context: Context,
    attrs: AttributeSet?,
    defStyle: Int
) : FrameLayout(context, attrs, defStyle),
    View.OnClickListener,
    View.OnLongClickListener {
    constructor(context: Context, attrs: AttributeSet?) : this(context, attrs, 0)

    constructor(context: Context) : this(context, null, 0)

    /**
     * Same shape as SearchOrbView.Colors: a color, its brighter focus color and the icon tint.
     */
    class Colors constructor(
        var color: Int,
        var brightColor: Int = color,
        var iconColor: Int = 0
    ) {
        init {
            if (brightColor == color) {
                brightColor = getBrightColor(color)
            }
        }

        companion object {
            fun getBrightColor(color: Int): Int {
                val factor = 0.85f
                val base = 38.25f
                return Color.argb(
                    (Color.alpha(color) * factor + base).toInt(),
                    (Color.red(color) * factor + base).toInt(),
                    (Color.green(color) * factor + base).toInt(),
                    (Color.blue(color) * factor + base).toInt()
                )
            }
        }
    }

    private val orbView: View
    private val iconView: ImageView

    private var iconDrawable: Drawable? = null
    private var colors = Colors(Color.TRANSPARENT)
    private var orbClickListener: OnClickListener? = null
    private var longClickListener: OnLongClickListener? = null

    // SearchOrbView defaults: 120% focus zoom, 1000 ms pulse, 150 ms scale, 8dp/2dp focus Z
    private val focusedZoom = 1.2f
    private val pulseDurationMs = 1000
    private val scaleDurationMs = 150
    private val focusedZ = dp(8f).toFloat()
    private val unfocusedZ = dp(2f).toFloat()

    private val colorEvaluator = ArgbEvaluator()
    private var colorAnimator: ValueAnimator? = null
    private var colorAnimationEnabled = false
    private var attachedToWindow = false
    private var shadowFocusAnimator: ValueAnimator? = null

    init {
        setFocusable(true)
        setClipChildren(false)

        orbView = View(context).apply {
            layoutParams = LayoutParams(dp(52f), dp(52f), Gravity.CENTER)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL }
        }
        addView(orbView)

        iconView = ImageView(context).apply {
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER)
            elevation = focusedZ
        }
        addView(iconView)

        setOnClickListener(this)
        setOnLongClickListener(this)
        setSoundEffectsEnabled(false)
        setSearchOrbZ(0f)

        // The Leanback attributes in lb_title_view.xml are not ours to read: keep their values here
        setOrbIcon(ContextCompat.getDrawable(context, R.drawable.browse_title_account))
        setOrbColors(
            Colors(
                ContextCompat.getColor(context, R.color.orb_color),
                ContextCompat.getColor(context, R.color.orb_bright_color),
                ContextCompat.getColor(context, R.color.orb_icon_color)
            )
        )
    }

    override fun onClick(view: View) {
        // MOD: Disable short click if corresponding option enabled
        if (!GeneralDataEntryPoint.from(context).isOkButtonLongPressDisabled()) {
            orbClickListener?.onClick(view)
        } else {
            longClickListener?.onLongClick(view)
        }
    }

    override fun onLongClick(view: View): Boolean {
        val listener = longClickListener
        return if (listener != null) {
            listener.onLongClick(view)
        } else {
            orbClickListener?.onClick(view)
            true
        }
    }

    fun setOnOrbClickedListener(listener: OnClickListener?) {
        orbClickListener = listener
    }

    fun setOnOrbLongClickedListener(listener: OnLongClickListener?) {
        longClickListener = listener
    }

    fun setOrbIcon(drawable: Drawable?) {
        iconDrawable = drawable
        iconView.setImageDrawable(drawable)
    }

    fun getOrbIcon(): Drawable? = iconDrawable

    fun setOrbColor(color: Int) {
        setOrbColors(Colors(color))
    }

    fun setOrbColor(color: Int, brightColor: Int) {
        setOrbColors(Colors(color, brightColor))
    }

    fun getOrbColor(): Int = colors.color

    fun setOrbColors(colors: Colors) {
        this.colors = colors
        iconView.setColorFilter(colors.iconColor)
        if (colorAnimator == null) {
            setOrbViewColor(colors.color)
        } else {
            enableOrbColorAnimation(true)
        }
    }

    fun getOrbColors(): Colors = colors

    fun enableOrbColorAnimation(enabled: Boolean) {
        colorAnimationEnabled = enabled
        updateColorAnimator()
    }

    override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: Rect?) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
        animateOnFocus(gainFocus)
    }

    private fun animateOnFocus(hasFocus: Boolean) {
        val zoom = if (hasFocus) focusedZoom else 1f
        animate().scaleX(zoom).scaleY(zoom).setDuration(scaleDurationMs.toLong()).start()
        startShadowFocusAnimation(hasFocus, scaleDurationMs)
        enableOrbColorAnimation(hasFocus)
    }

    private fun startShadowFocusAnimation(hasFocus: Boolean, duration: Int) {
        val animator = shadowFocusAnimator ?: ValueAnimator.ofFloat(0f, 1f).apply {
            addUpdateListener { setSearchOrbZ(it.animatedFraction) }
        }.also { shadowFocusAnimator = it }

        if (hasFocus) animator.start() else animator.reverse()
        animator.duration = duration.toLong()
    }

    private fun setSearchOrbZ(progress: Float) {
        orbView.elevation = unfocusedZ + progress * (focusedZ - unfocusedZ)
    }

    private fun setOrbViewColor(color: Int) {
        (orbView.background as? GradientDrawable)?.setColor(color)
    }

    private fun updateColorAnimator() {
        colorAnimator?.end()
        colorAnimator = null

        if (colorAnimationEnabled && attachedToWindow) {
            colorAnimator = ValueAnimator.ofObject(
                colorEvaluator,
                colors.color,
                colors.brightColor,
                colors.color
            ).apply {
                repeatCount = ValueAnimator.INFINITE
                duration = (pulseDurationMs * 2).toLong()
                addUpdateListener { setOrbViewColor(it.animatedValue as Int) }
                start()
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        attachedToWindow = true
        updateColorAnimator()
    }

    override fun onDetachedFromWindow() {
        attachedToWindow = false
        updateColorAnimator()
        super.onDetachedFromWindow()
    }

    private fun dp(value: Float): Int = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics).toInt()
}
