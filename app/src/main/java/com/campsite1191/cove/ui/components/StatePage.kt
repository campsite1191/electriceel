package com.campsite1191.cove.ui.components

import android.content.Context
import android.text.TextUtils
import android.view.View
import android.view.ViewGroup
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.widget.AppCompatImageView
import androidx.core.widget.ImageViewCompat
import android.content.res.ColorStateList
import com.campsite1191.cove.ui.widgets.shrinkwrap.ShrinkWrapTextView
import androidx.core.view.isNotEmpty
import com.campsite1191.cove.R
import com.campsite1191.cove.R as CommonR
import com.campsite1191.cove.model.errors.CategoryEmptyError
import com.campsite1191.cove.model.errors.ErrorData
import com.campsite1191.cove.model.errors.SignInError
import com.campsite1191.cove.model.errors.UpdateFoundData
import com.campsite1191.cove.ui.common.UpdateChangelog
import com.campsite1191.cove.util.ErrorMessages

/**
 * Empty, error and sign in states of a page, built from the error data of the presenters.
 */
internal object StatePage {
    /**
     * @param retry loads the page again, null to hide "Try again"
     */
    fun create(context: Context, parent: ViewGroup, data: ErrorData, retry: Runnable?): View {
        val action: Runnable = { data.onAction() }
        if (data is SignInError) {
            return SignInPromptView(context, data.message.orEmpty(), data.actionText.orEmpty(), data::onAction).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
        }

        if (data is UpdateFoundData) {
            return createUpdate(context, parent, data)
        }

        val res = context.resources
        val page = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            val start = res.getDimensionPixelSize(R.dimen.content_left)
            val end = res.getDimensionPixelSize(R.dimen.grid_end_margin)
            setPadding(start, 0, end, 0)
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val icon = AppCompatImageView(context).apply {
            id = R.id.state_icon
            val size = res.getDimensionPixelSize(R.dimen.state_icon_size)
            layoutParams = LinearLayout.LayoutParams(size, size)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            ImageViewCompat.setImageTintList(this, ColorStateList.valueOf(ColorScheme.textSecondary(context)))
        }
        page.addView(icon)
        val title = TextView(context).apply {
            id = R.id.state_title
            gravity = Gravity.CENTER
            includeFontPadding = false
            maxWidth = res.getDimensionPixelSize(R.dimen.state_text_width)
            setTextColor(ColorScheme.textPrimary(context))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.state_title_size))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = res.getDimensionPixelSize(R.dimen.state_gap)
            }
        }
        page.addView(title)
        val text = TextView(context).apply {
            id = R.id.state_text
            maxWidth = res.getDimensionPixelSize(R.dimen.state_text_width)
            setLineSpacing(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 3f, res.displayMetrics), 1f)
            setTextColor(ColorScheme.textSecondary(context))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.state_text_size))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = res.getDimensionPixelSize(R.dimen.state_text_gap)
            }
        }
        page.addView(text)
        val details = TextView(context).apply {
            id = R.id.state_details
            ellipsize = android.text.TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            maxLines = 2
            maxWidth = res.getDimensionPixelSize(R.dimen.state_text_width)
            setTextColor(ColorScheme.textSecondary(context))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.tile_meta_size))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = res.getDimensionPixelSize(R.dimen.state_text_gap)
            }
        }
        page.addView(details)
        val actions = LinearLayout(context).apply {
            id = R.id.state_actions
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = res.getDimensionPixelSize(R.dimen.state_actions_gap)
            }
        }
        page.addView(actions)

        if (data is SignInError) {
            icon.setImageResource(R.drawable.ic_account_circle)
            title.text = data.message
            addAction(actions, data.actionText, action)
        } else if (data is CategoryEmptyError && isEmpty(data.error)) {
            icon.setImageResource(R.drawable.ic_video_library)
            title.setText(CommonR.string.nothing_found)
            addAction(actions, retry?.let { context.getString(CommonR.string.try_again) }, retry)
        } else if (data is CategoryEmptyError) {
            val error = requireNotNull(data.error)
            icon.setImageResource(R.drawable.ic_info)
            icon.rotation = 180f
            val message = context.getString(CommonR.string.msg_cant_load_content).split("\n", limit = 2)
            title.text = trimEnd(message[0])
            setText(text, message.getOrNull(1))
            val described = ErrorMessages.describe(error)
            setText(
                details,
                if (described != null && described != error.message) {
                    described
                } else {
                    "${error.javaClass.simpleName}: ${error.message}"
                }
            )
            addAction(actions, retry?.let { context.getString(CommonR.string.try_again) }, retry)
            addAction(actions, data.actionText, action)
        } else {
            icon.setImageResource(R.drawable.ic_info)
            title.text = data.message
            addAction(actions, data.actionText, action)
        }

        if (text.text.isEmpty()) {
            text.visibility = View.GONE
        }

        if (details.text.isEmpty()) {
            details.visibility = View.GONE
        }

        if (actions.childCount == 0) {
            actions.visibility = View.GONE
        }

        return page
    }

    private fun createUpdate(context: Context, parent: ViewGroup, data: UpdateFoundData): View {
        val action: Runnable = { data.onAction() }
        val res = context.resources
        val page = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val start = res.getDimensionPixelSize(R.dimen.content_left)
            val end = res.getDimensionPixelSize(R.dimen.grid_end_margin)
            setPadding(start, res.getDimensionPixelSize(R.dimen.tile_top_margin), end, end)
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val actions = LinearLayout(context).apply {
            id = R.id.state_actions
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        page.addView(actions)
        val title = TextView(context).apply {
            id = R.id.state_title
            includeFontPadding = false
            maxWidth = res.getDimensionPixelSize(R.dimen.state_text_width)
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            setTextColor(ColorScheme.textPrimary(context))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.state_title_size))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = res.getDimensionPixelSize(R.dimen.state_actions_gap)
            }
        }
        page.addView(title)
        val scroll = ScrollView(context).apply {
            id = R.id.state_scroll
            isVerticalFadingEdgeEnabled = true
            setFadingEdgeLength(res.getDimensionPixelSize(R.dimen.settings_row_height))
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, 0, 1f).apply {
                topMargin = res.getDimensionPixelSize(R.dimen.state_text_gap)
            }
        }
        val text = ShrinkWrapTextView(context).apply {
            id = R.id.state_text
            setLineSpacing(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 3f, res.displayMetrics), 1f)
            maxWidth = res.getDimensionPixelSize(R.dimen.state_text_width)
            textAlignment = View.TEXT_ALIGNMENT_TEXT_START
            setTextColor(ColorScheme.textSecondary(context))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.update_changelog_text_size))
        }
        scroll.addView(text)
        page.addView(scroll)

        title.text = data.title
        UpdateChangelog.setChanges(text, data.changesByVersion)
        val button = addAction(actions, data.actionText, action)

        if (button != null) {
            val params = button.layoutParams as ViewGroup.MarginLayoutParams
            params.marginStart = 0
            button.layoutParams = params
        }

        UpdateChangelog.setupScroll(scroll, button)

        return page
    }

    /**
     * @return true if the page has an action and it took the focus
     */
    fun focus(page: View): Boolean {
        if (page is SignInPromptView) {
            page.requestActionFocus()
            return true
        }

        val actions = page.findViewById<ViewGroup>(R.id.state_actions)
        return actions.isNotEmpty() && actions.getChildAt(0).requestFocus()
    }

    private fun isEmpty(error: Throwable?): Boolean = error == null || ErrorMessages.isEmptyResult(error)

    private fun addAction(actions: ViewGroup, label: String?, action: Runnable?): View? {
        if (TextUtils.isEmpty(label) || action == null) {
            return null
        }

        val context = actions.context
        val res = context.resources
        val button = TextView(context).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, res.getDimensionPixelSize(R.dimen.search_box_height)).apply {
                marginStart = res.getDimensionPixelSize(R.dimen.state_action_gap)
                marginEnd = res.getDimensionPixelSize(R.dimen.state_action_gap)
            }
            setBackgroundResource(R.drawable.search_pill)
            isFocusable = true
            isFocusableInTouchMode = true
            gravity = Gravity.CENTER
            includeFontPadding = false
            minWidth = res.getDimensionPixelSize(R.dimen.state_action_min_width)
            val pad = res.getDimensionPixelSize(R.dimen.state_action_padding)
            setPadding(pad, 0, pad, 0)
            setTextColor(androidx.core.content.ContextCompat.getColor(context, R.color.search_text))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.rail_label_size))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            text = label.sentenceCase()
        }
        button.setOnClickListener { action.run() }
        actions.addView(button)
        return button
    }

    private fun setText(view: TextView, text: String?) {
        if (!TextUtils.isEmpty(text)) {
            view.text = text
        }
    }

    private fun trimEnd(title: String): String = if (title.endsWith(".")) title.substring(0, title.length - 1) else title
}
