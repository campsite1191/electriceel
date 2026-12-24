package com.campsite1191.cove.config.ui.settingscards

import android.content.Context
import android.content.res.ColorStateList
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.widget.AppCompatImageView
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.components.ColorScheme

/** Programmatic rows and bar of the settings search (formerly settings_search_bar/search_row XML). */
internal fun createSettingsSearchBar(context: Context): LinearLayout {
    val res = context.resources
    val bar = LinearLayout(context).apply {
        id = R.id.settings_search
        orientation = LinearLayout.VERTICAL
        visibility = View.GONE
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }
    val fieldRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
    val field = EditText(context).apply {
        id = R.id.settings_search_field
        layoutParams = LinearLayout.LayoutParams(res.getDimensionPixelSize(R.dimen.settings_search_width), ViewGroup.LayoutParams.WRAP_CONTENT)
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        background = ContextCompat.getDrawable(context, R.drawable.settings_search_field)
        setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.settings_search_icon, 0, 0, 0)
        compoundDrawablePadding = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 10f, res.displayMetrics).toInt()
        hint = context.getString(R.string.find_setting)
        imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH or android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
        inputType = android.text.InputType.TYPE_CLASS_TEXT
        maxLines = 1
        val h = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 16f, res.displayMetrics).toInt()
        val v = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 5f, res.displayMetrics).toInt()
        setPadding(h, v, h, v)
        setTextColor(ContextCompat.getColor(context, R.color.white))
        setHintTextColor(ContextCompat.getColor(context, R.color.white_50))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
    }
    fieldRow.addView(field)
    val history = AppCompatImageView(context).apply {
        id = R.id.settings_search_history_button
        val size = res.getDimensionPixelSize(R.dimen.settings_search_history_button_size)
        layoutParams = LinearLayout.LayoutParams(size, ViewGroup.LayoutParams.MATCH_PARENT).apply {
            marginStart = res.getDimensionPixelSize(R.dimen.settings_search_history_button_gap)
        }
        setBackgroundResource(R.drawable.settings_search_field)
        contentDescription = context.getString(R.string.settings_search_history)
        isFocusable = true
        val pad = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 5f, res.displayMetrics).toInt()
        setPadding(pad, pad, pad, pad)
        setImageResource(R.drawable.settings_search_history_icon)
    }
    fieldRow.addView(history)
    bar.addView(fieldRow)

    val margin6 = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 6f, res.displayMetrics).toInt()
    val width = res.getDimensionPixelSize(R.dimen.settings_search_width)
    val empty = TextView(context).apply {
        id = R.id.settings_search_empty
        layoutParams = LinearLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = margin6 }
        setBackgroundResource(R.drawable.settings_search_results)
        val h = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 18f, res.displayMetrics).toInt()
        val v = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 14f, res.displayMetrics).toInt()
        setPadding(h, v, h, v)
        setTextColor(ContextCompat.getColor(context, R.color.white_50))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
        visibility = View.GONE
    }
    bar.addView(empty)
    val results = ListView(context).apply {
        id = R.id.settings_search_results
        layoutParams = LinearLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = margin6 }
        setBackgroundResource(R.drawable.settings_search_results)
        divider = null
        selector = ContextCompat.getDrawable(context, R.drawable.settings_search_row_focused)
        isDrawSelectorOnTop = false
        val p = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 6f, res.displayMetrics).toInt()
        setPadding(p, p, p, p)
        visibility = View.GONE
    }
    bar.addView(results)
    return bar
}

internal fun createSettingsSearchRow(context: Context): LinearLayout {
    val res = context.resources
    val row = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }
    val title = TextView(context).apply {
        id = R.id.settings_search_row_title
        setTextColor(ColorScheme.textPrimary(context))
        setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.rail_label_size))
    }
    row.addView(title)
    val where = TextView(context).apply {
        id = R.id.settings_search_row_where
        setTextColor(ColorScheme.textSecondary(context))
        setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.tile_meta_size))
    }
    row.addView(where)
    return row
}
