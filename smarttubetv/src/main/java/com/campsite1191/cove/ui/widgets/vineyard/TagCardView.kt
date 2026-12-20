package com.campsite1191.cove.ui.widgets.vineyard

import android.content.Context
import android.util.AttributeSet
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.leanback.widget.BaseCardView
import com.campsite1191.cove.R

open class TagCardView : BaseCardView {
    private lateinit var tagNameText: TextView
    private lateinit var resultImage: ImageView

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

    private fun buildLoadingCardView(styleResId: Int) {
        isFocusable = false
        isFocusableInTouchMode = false
        setCardType(CARD_TYPE_MAIN_ONLY)
        setBackgroundResource(R.color.primary_light)

        val inflater = LayoutInflater.from(context)
        val view = inflater.inflate(R.layout.view_tag_card, this)

        tagNameText = view.findViewById(R.id.text_tag_name)
        resultImage = view.findViewById(R.id.image_icon)

        val cardAttrs = context.obtainStyledAttributes(styleResId, androidx.leanback.R.styleable.lbImageCardView)
        cardAttrs.recycle()
    }

    fun setCardText(string: String) {
        tagNameText.text = string
    }

    fun setCardIcon(resource: Int) {
        resultImage.visibility = View.VISIBLE
        resultImage.setImageDrawable(ContextCompat.getDrawable(context, resource))
    }

    override fun hasOverlappingRendering(): Boolean {
        return false
    }

    fun setTextColor(color: Int) {
        if (this::tagNameText.isInitialized) {
            tagNameText.setTextColor(color)
        }
    }

    private companion object {
        private fun getStyledContext(context: Context, attrs: AttributeSet?, defStyleAttr: Int): Context {
            val style = getImageCardViewStyle(context, attrs, defStyleAttr)
            return ContextThemeWrapper(context, style)
        }

        private fun getImageCardViewStyle(context: Context, attrs: AttributeSet?, defStyleAttr: Int): Int {
            // Read style attribute defined in XML layout.
            var style = if (attrs == null) 0 else attrs.styleAttribute
            if (style == 0) {
                // Not found? Read global ImageCardView style from Theme attribute.
                val styledAttrs = context.obtainStyledAttributes(androidx.leanback.R.styleable.LeanbackTheme)
                style = styledAttrs.getResourceId(androidx.leanback.R.styleable.LeanbackTheme_imageCardViewStyle, 0)
                styledAttrs.recycle()
            }
            return style
        }
    }
}
