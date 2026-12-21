package com.campsite1191.cove.ui.widgets.vineyard

import android.content.Context
import android.content.res.TypedArray
import android.util.AttributeSet
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.ProgressBar
import androidx.leanback.widget.BaseCardView
import com.campsite1191.cove.R

class LoadingCardView : BaseCardView {
    private lateinit var progressBar: ProgressBar

    constructor(context: Context) : this(context, null)

    constructor(context: Context, attrs: AttributeSet?) :
            this(context, attrs, androidx.leanback.R.attr.imageCardViewStyle)

    constructor(context: Context, styleResId: Int) : super(ContextThemeWrapper(context, styleResId), null, 0) {
        buildLoadingCardView(styleResId)
    }

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) :
            super(getStyledContext(context, attrs, defStyleAttr), attrs, defStyleAttr) {
        buildLoadingCardView(getImageCardViewStyle(context, attrs, defStyleAttr))
    }

    override fun hasOverlappingRendering(): Boolean {
        return false
    }

    private fun buildLoadingCardView(styleResId: Int) {
        isFocusable = false
        isFocusableInTouchMode = false
        setCardType(CARD_TYPE_MAIN_ONLY)
        setBackgroundResource(R.color.primary_light)

        val inflater = LayoutInflater.from(context)
        inflater.inflate(R.layout.view_loading_card, this)
        val cardAttrs: TypedArray = context.obtainStyledAttributes(styleResId, androidx.leanback.R.styleable.lbImageCardView)

        progressBar = findViewById(R.id.progress_indicator)
        cardAttrs.recycle()
    }

    fun isLoading(isLoading: Boolean) {
        progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
    }

    private companion object {
        private fun getStyledContext(context: Context, attrs: AttributeSet?, defStyleAttr: Int): Context {
            val style = getImageCardViewStyle(context, attrs, defStyleAttr)
            return ContextThemeWrapper(context, style)
        }

        private fun getImageCardViewStyle(context: Context, attrs: AttributeSet?, defStyleAttr: Int): Int {
            var style = if (attrs == null) 0 else attrs.styleAttribute
            if (style == 0) {
                val styledAttrs = context.obtainStyledAttributes(androidx.leanback.R.styleable.LeanbackTheme)
                style = styledAttrs.getResourceId(androidx.leanback.R.styleable.LeanbackTheme_imageCardViewStyle, 0)
                styledAttrs.recycle()
            }
            return style
        }
    }
}
