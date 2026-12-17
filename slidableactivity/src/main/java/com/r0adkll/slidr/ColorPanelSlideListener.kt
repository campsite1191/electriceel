package com.r0adkll.slidr

import android.animation.ArgbEvaluator
import android.app.Activity
import android.os.Build
import androidx.annotation.ColorInt
import com.r0adkll.slidr.widget.SliderPanel

internal open class ColorPanelSlideListener(
    private val activity: Activity,
    @ColorInt primaryColor: Int,
    @ColorInt secondaryColor: Int
) : SliderPanel.OnPanelSlideListener {

    private val primaryColor = primaryColor
    private val secondaryColor = secondaryColor
    private val evaluator = ArgbEvaluator()

    override fun onStateChanged(state: Int) {
        // Unused.
    }

    override fun onClosed() {
        activity.finish()
        activity.overridePendingTransition(0, 0)
    }

    override fun onOpened() {
        // Unused.
    }

    override fun onSlideChange(percent: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && areColorsValid()) {
            val newColor = evaluator.evaluate(percent, primaryColor, secondaryColor) as Int
            activity.window.statusBarColor = newColor
        }
    }

    protected open fun getPrimaryColor(): Int = primaryColor

    protected open fun getSecondaryColor(): Int = secondaryColor

    protected open fun areColorsValid(): Boolean {
        return getPrimaryColor() != -1 && getSecondaryColor() != -1
    }
}
