package com.campsite1191.cove.ui.components

import android.content.Context
import android.content.res.ColorStateList
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.widget.AppCompatImageView
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import com.campsite1191.cove.R

/** The mic, search field and Videos/Shorts toggle built in code (formerly search_box.xml/kind_toggle.xml). */
internal object SearchBoxViews {
    fun createMic(context: Context): AppCompatImageView = AppCompatImageView(context).apply {
        id = R.id.top_bar_mic
        val size = context.resources.getDimensionPixelSize(R.dimen.search_mic_size)
        layoutParams = android.widget.LinearLayout.LayoutParams(size, size)
        setBackgroundResource(R.drawable.mic_circle)
        contentDescription = context.getString(R.string.search_by_voice)
        isFocusable = true
        isFocusableInTouchMode = true
        val pad = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 9f, context.resources.displayMetrics).toInt()
        setPadding(pad, pad, pad, pad)
        setImageResource(R.drawable.ic_mic)
        ImageViewCompat.setImageTintList(this, ColorStateList.valueOf(ContextCompat.getColor(context, R.color.top_bar_content)))
    }

    fun createSearchField(context: Context): TextView = TextView(context).apply {
        id = R.id.top_bar_search
        val res = context.resources
        layoutParams = android.widget.LinearLayout.LayoutParams(
            res.getDimensionPixelSize(R.dimen.search_box_width),
            res.getDimensionPixelSize(R.dimen.search_box_height)
        ).apply { marginStart = res.getDimensionPixelSize(R.dimen.search_box_gap) }
        setBackgroundResource(R.drawable.search_pill)
        isFocusable = true
        isFocusableInTouchMode = true
        gravity = Gravity.CENTER_VERTICAL or Gravity.START
        includeFontPadding = false
        val pad = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 16f, res.displayMetrics).toInt()
        setPadding(pad, 0, pad, 0)
        setText(R.string.settings_search)
        textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        setTextColor(ContextCompat.getColor(context, R.color.search_text))
        setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.search_field_text))
        setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    fun createKindToggle(context: Context): AppCompatImageView = AppCompatImageView(context).apply {
        id = R.id.top_bar_kind_toggle
        val res = context.resources
        val size = res.getDimensionPixelSize(R.dimen.search_mic_size)
        layoutParams = android.widget.LinearLayout.LayoutParams(size, size).apply { marginStart = res.getDimensionPixelSize(R.dimen.search_box_gap) }
        setBackgroundResource(R.drawable.mic_circle)
        contentDescription = context.getString(R.string.context_menu_videos)
        isFocusable = true
        isFocusableInTouchMode = true
        val pad = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 9f, res.displayMetrics).toInt()
        setPadding(pad, pad, pad, pad)
        setImageResource(R.drawable.ic_smart_display)
        ImageViewCompat.setImageTintList(this, ColorStateList.valueOf(ContextCompat.getColor(context, R.color.top_bar_content)))
        visibility = View.GONE
    }
}
