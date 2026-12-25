package com.campsite1191.cove.ui.modern.playback
import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout
import androidx.core.view.isGone
import com.campsite1191.cove.R
import kotlin.math.max


/**
 * Root of the modern controls row: the title and metadata card spans the row between the row's margins.
 */
class TransportRowLayout(
    context: Context,
    attrs: AttributeSet?
) : FrameLayout(context, attrs) {
    constructor(context: Context) : this(context, null)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)

        val card = findViewById<View?>(R.id.controls_card)

        if (card == null || card.isGone || card.layoutParams !is MarginLayoutParams) {
            return
        }

        val cardParams = card.layoutParams as MarginLayoutParams
        val cardMargin = cardParams.marginStart
        val width = max(0, measuredWidth - paddingLeft - paddingRight - cardMargin * 2)
        val heightSpec = getChildMeasureSpec(
            heightMeasureSpec,
            paddingTop + paddingBottom + cardParams.topMargin + cardParams.bottomMargin,
            cardParams.height
        )
        card.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), heightSpec)
    }
}
