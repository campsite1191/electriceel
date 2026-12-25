package com.campsite1191.cove.ui.modern.common

import android.content.Context
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.isNotEmpty
import com.campsite1191.cove.R
import com.campsite1191.cove.R as CommonR
import com.campsite1191.cove.model.errors.CategoryEmptyError
import com.campsite1191.cove.model.errors.ErrorFragmentData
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
    fun create(context: Context, parent: ViewGroup, data: ErrorFragmentData, retry: Runnable?): View {
        if (data is SignInError) {
            return SignInPromptView(context, data.message.orEmpty(), data.actionText.orEmpty(), data::onAction).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
        }

        if (data is UpdateFoundData) {
            return createUpdate(context, parent, data)
        }

        val page = LayoutInflater.from(context).inflate(R.layout.state, parent, false)
        val icon = page.findViewById<ImageView>(R.id.modern_state_icon)
        val title = page.findViewById<TextView>(R.id.modern_state_title)
        val text = page.findViewById<TextView>(R.id.modern_state_text)
        val details = page.findViewById<TextView>(R.id.modern_state_details)
        val actions = page.findViewById<ViewGroup>(R.id.modern_state_actions)

        if (data is SignInError) {
            icon.setImageResource(R.drawable.ic_account_circle)
            title.text = data.message
            addAction(actions, data.actionText, { data.onAction() })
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
            addAction(actions, data.actionText, { data.onAction() })
        } else {
            icon.setImageResource(R.drawable.ic_info)
            title.text = data.message
            addAction(actions, data.actionText, { data.onAction() })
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
        val page = LayoutInflater.from(context).inflate(R.layout.state_update, parent, false)
        val title = page.findViewById<TextView>(R.id.modern_state_title)
        val text = page.findViewById<TextView>(R.id.modern_state_text)
        val scroll = page.findViewById<ScrollView>(R.id.modern_state_scroll)
        val actions = page.findViewById<ViewGroup>(R.id.modern_state_actions)

        title.text = data.title
        UpdateChangelog.setChanges(text, data.changesByVersion)
        val button = addAction(actions, data.actionText, { data.onAction() })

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

        val actions = page.findViewById<ViewGroup>(R.id.modern_state_actions)
        return actions.isNotEmpty() && actions.getChildAt(0).requestFocus()
    }

    private fun isEmpty(error: Throwable?): Boolean = error == null || ErrorMessages.isEmptyResult(error)

    private fun addAction(actions: ViewGroup, label: String?, action: Runnable?): View? {
        if (TextUtils.isEmpty(label) || action == null) {
            return null
        }

        val button = LayoutInflater.from(actions.context).inflate(R.layout.state_action, actions, false) as TextView
        button.text = label.sentenceCase()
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
