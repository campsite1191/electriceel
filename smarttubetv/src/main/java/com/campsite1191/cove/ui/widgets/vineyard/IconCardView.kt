package com.campsite1191.cove.ui.widgets.vineyard

import android.content.Context
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.leanback.widget.BaseCardView
import com.campsite1191.cove.R

class IconCardView : BaseCardView {
    private lateinit var layout: RelativeLayout
    private lateinit var icon: ImageView
    private lateinit var titleView: TextView
    private lateinit var value: TextView

    constructor(context: Context) : this(context, null)

    constructor(context: Context, attrs: AttributeSet?) :
            this(context, attrs, androidx.leanback.R.attr.imageCardViewStyle)

    constructor(context: Context, styleResId: Int) : super(ContextThemeWrapper(context, styleResId), null, 0) {
        buildCardView(styleResId)
    }

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) :
            super(getStyledContext(context, attrs, defStyleAttr), attrs, defStyleAttr) {
        buildCardView(getImageCardViewStyle(context, attrs, defStyleAttr))
    }

    private fun buildCardView(styleResId: Int) {
        // Make sure the ImageCardView is focusable.
        isFocusable = true
        isFocusableInTouchMode = true
        //setCardType(CARD_TYPE_INFO_UNDER);
        setCardType(CARD_TYPE_MAIN_ONLY)
        setBackgroundResource(R.color.primary_dark)

        val inflater = LayoutInflater.from(context)
        val view = inflater.inflate(R.layout.view_options_item, this)

        layout = view.findViewById(R.id.layout_option_card)
        icon = view.findViewById(R.id.image_option)
        titleView = view.findViewById(R.id.text_option_title)
        value = view.findViewById(R.id.text_option_value)

        val cardAttrs = context.obtainStyledAttributes(styleResId, androidx.leanback.R.styleable.lbImageCardView)
        cardAttrs.recycle()
    }

    fun setMainImageDimensions(width: Int, height: Int) {
        val lp: ViewGroup.LayoutParams = layout.layoutParams
        lp.width = width
        lp.height = height
        layout.layoutParams = lp
    }

    fun setOptionIcon(drawable: Drawable?) {
        icon.setImageDrawable(drawable)
    }

    fun setOptionTitleText(titleText: String?) {
        titleView.text = titleText
    }

    fun setOptionValueText(valueText: String?) {
        value.text = valueText
    }

    override fun hasOverlappingRendering(): Boolean {
        return false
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
