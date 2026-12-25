package com.campsite1191.cove.ui.widgets.marqueetextview

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.TextView
import com.campsite1191.cove.util.helpers.Helpers

@SuppressLint("AppCompatCustomView")
class MarqueeTextView constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : TextView(context, attrs, defStyleAttr),
    View.OnLayoutChangeListener {
    private var defaultMarqueeSpeed = 0f
    private var marqueeSpeedFactor = 2.0f

    override fun onTextChanged(text: CharSequence, start: Int, lengthBefore: Int, lengthAfter: Int) {
        super.onTextChanged(text, start, lengthBefore, lengthAfter)

        addOnLayoutChangeListener(this)
    }

    private fun updateMarqueeSpeed() {
        val marquee = Helpers.getField(this, "mMarquee")

        if (marquee != null) {
            if (defaultMarqueeSpeed == 0f) {
                val speed = Helpers.getField(marquee, speedFieldName)
                if (speed != null) {
                    defaultMarqueeSpeed = speed as Float
                }
            }

            if (marqueeSpeedFactor > 0) {
                Helpers.setField(marquee, speedFieldName, defaultMarqueeSpeed * marqueeSpeedFactor)
            }
        }
    }

    private val speedFieldName: String
        get() = "mPixelsPerMs"

    override fun onLayoutChange(
        v: View,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        oldLeft: Int,
        oldTop: Int,
        oldRight: Int,
        oldBottom: Int
    ) {
        updateMarqueeSpeed()
    }

    fun updateMarqueeSpeedFactor(factor: Float) {
        if (factor > 0) {
            marqueeSpeedFactor = factor
        }
    }

    val marqueeSpeedFactorValue: Float get() = marqueeSpeedFactor
}
