package com.liskovsoft.smartyoutubetv2.tv.ui.modern.common

import android.content.res.Resources
import android.os.Build
import android.text.StaticLayout
import android.text.TextPaint
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.MarginLayoutParams
import android.view.ViewTreeObserver
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.liskovsoft.smartyoutubetv2.tv.R

/**
 * The search bar of the settings screens of the modern skin, the same on all of them.
 */
class ModernSearchColumns(root: View, private val endColumn: List<View>) {
    private val field: TextView = root.findViewById(R.id.settings_search_field)
    private val results: View = root.findViewById(R.id.settings_search_results)
    private val empty: View = root.findViewById(R.id.settings_search_empty)
    private val textSize: Float = field.textSize
    private val narrow: Int
    private val wide: Int

    init {
        val resources = root.resources
        wide = resources.getDimensionPixelSize(R.dimen.settings_search_width)
        field.measure(
            View.MeasureSpec.makeMeasureSpec(wide, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        field.minHeight = field.measuredHeight
        narrow = resources.getDimensionPixelSize(R.dimen.modern_settings_title_x) +
            resources.getDimensionPixelSize(R.dimen.modern_dialog_page_list_width) -
            resources.getDimensionPixelSize(R.dimen.modern_settings_title_text_x) -
            resources.getDimensionPixelSize(R.dimen.settings_search_history_button_size) -
            resources.getDimensionPixelSize(R.dimen.settings_search_history_button_gap)
        setWide(false)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            root.post { follow() }
            insets
        }

        val onLayout = ViewTreeObserver.OnGlobalLayoutListener { follow() }
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                v.viewTreeObserver.addOnGlobalLayoutListener(onLayout)
            }

            override fun onViewDetachedFromWindow(v: View) {
                v.viewTreeObserver.removeOnGlobalLayoutListener(onLayout)
            }
        })

        if (ViewCompat.isAttachedToWindow(root)) {
            root.viewTreeObserver.addOnGlobalLayoutListener(onLayout)
        }
    }

    private fun follow() {
        val insets = ViewCompat.getRootWindowInsets(field)
        val isKeyboardShown = Build.VERSION.SDK_INT < 30 ||
            (insets != null && insets.isVisible(WindowInsetsCompat.Type.ime()))
        val isListShown = results.visibility == View.VISIBLE || empty.visibility == View.VISIBLE
        setWide((field.hasFocus() && isKeyboardShown) || isListShown)
    }

    private fun setWide(wide: Boolean) {
        val width = if (wide) this.wide else narrow
        fitHint(width)

        for (view in listOf(field, results, empty)) {
            val params: ViewGroup.LayoutParams = view.layoutParams
            if (params.width != width) {
                params.width = width
                view.layoutParams = params
            }
        }

        val alpha = if (wide) 0f else 1f
        endColumn.forEach { it.alpha = alpha }
    }

    private fun fitHint(width: Int) {
        val hint = field.hint
        var size = textSize

        if (hint != null) {
            val room = width - field.compoundPaddingLeft - field.compoundPaddingRight
            val paint = TextPaint(field.paint)
            paint.textSize = size

            while (room > 0 && paint.measureText(hint, 0, hint.length) > room && size > textSize / 2) {
                size--
                paint.textSize = size
            }
        }

        if (field.textSize != size) {
            field.setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
        }
    }

    companion object {
        @JvmStatic
        fun attach(root: View, title: TextView, divider: View, preview: View): ModernSearchColumns {
            val params = divider.layoutParams as MarginLayoutParams
            params.topMargin = endColumnTop(title)
            divider.layoutParams = params
            return ModernSearchColumns(root, listOf(divider, preview))
        }

        @JvmStatic
        fun lineHeight(title: TextView): Int {
            val paint = TextPaint(title.paint)
            paint.textSize = title.textSize
            val text = "A"
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, Int.MAX_VALUE / 2)
                .setLineSpacing(title.lineSpacingExtra, title.lineSpacingMultiplier)
                .setIncludePad(title.includeFontPadding)
                .build()
                .height
        }

        @JvmStatic
        fun endColumnTop(title: TextView): Int {
            return (title.layoutParams as MarginLayoutParams).topMargin + lineHeight(title) +
                title.resources.getDimensionPixelSize(R.dimen.settings_search_title_gap)
        }
    }
}
