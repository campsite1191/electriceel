package com.campsite1191.cove.ui.modern.common

import com.campsite1191.cove.smartyoutubetv2.common.R as CommonR

import android.content.Context
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import com.campsite1191.cove.smartyoutubetv2.common.app.models.errors.CategoryEmptyError
import com.campsite1191.cove.smartyoutubetv2.common.app.models.errors.ErrorFragmentData
import com.campsite1191.cove.smartyoutubetv2.common.app.models.errors.SignInError
import com.campsite1191.cove.smartyoutubetv2.common.app.models.errors.UpdateFoundData
import com.campsite1191.cove.smartyoutubetv2.common.utils.ErrorMessages
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.common.UpdateChangelog

/**
 * Empty, error and sign in states of a page, built from the error data of the presenters.
 */
object ModernStatePage {
    /**
     * @param retry loads the page again, null to hide "Try again"
     */
    @JvmStatic
    fun create(context: Context, parent: ViewGroup, data: ErrorFragmentData, retry: Runnable?): View {
        if (data is UpdateFoundData) {
            return createUpdate(context, parent, data)
        }

        val page = LayoutInflater.from(context).inflate(R.layout.modern_state, parent, false)
        val icon = page.findViewById<ImageView>(R.id.modern_state_icon)
        val title = page.findViewById<TextView>(R.id.modern_state_title)
        val text = page.findViewById<TextView>(R.id.modern_state_text)
        val details = page.findViewById<TextView>(R.id.modern_state_details)
        val actions = page.findViewById<ViewGroup>(R.id.modern_state_actions)

        if (data is SignInError) {
            icon.setImageResource(R.drawable.modern_ic_account_circle)
            title.text = data.message
            addAction(actions, data.actionText, Runnable { data.onAction() })
        } else if (data is CategoryEmptyError && isEmpty(data.error)) {
            icon.setImageResource(R.drawable.modern_ic_video_library)
            title.setText(CommonR.string.nothing_found)
            addAction(actions, retry?.let { context.getString(CommonR.string.modern_try_again) }, retry)
        } else if (data is CategoryEmptyError) {
            val error = data.error!!
            icon.setImageResource(R.drawable.modern_ic_info)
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
                },
            )
            addAction(actions, retry?.let { context.getString(CommonR.string.modern_try_again) }, retry)
            addAction(actions, data.actionText, Runnable { data.onAction() })
        } else {
            icon.setImageResource(R.drawable.modern_ic_info)
            title.text = data.message
            addAction(actions, data.actionText, Runnable { data.onAction() })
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
        val page = LayoutInflater.from(context).inflate(R.layout.modern_state_update, parent, false)
        val title = page.findViewById<TextView>(R.id.modern_state_title)
        val text = page.findViewById<TextView>(R.id.modern_state_text)
        val scroll = page.findViewById<ScrollView>(R.id.modern_state_scroll)
        val actions = page.findViewById<ViewGroup>(R.id.modern_state_actions)

        title.text = data.title
        UpdateChangelog.setChanges(text, data.changesByVersion)
        val button = addAction(actions, data.actionText, Runnable { data.onAction() })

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
    @JvmStatic
    fun focus(page: View): Boolean {
        val actions = page.findViewById<ViewGroup>(R.id.modern_state_actions)
        return actions.childCount > 0 && actions.getChildAt(0).requestFocus()
    }

    private fun isEmpty(error: Throwable?): Boolean {
        return error == null || ErrorMessages.isEmptyResult(error)
    }

    private fun addAction(actions: ViewGroup, label: String?, action: Runnable?): View? {
        if (TextUtils.isEmpty(label) || action == null) {
            return null
        }

        val button = LayoutInflater.from(actions.context).inflate(R.layout.modern_state_action, actions, false) as TextView
        button.text = ModernText.sentenceCase(label)
        button.setOnClickListener { action.run() }
        actions.addView(button)
        return button
    }

    private fun setText(view: TextView, text: String?) {
        if (!TextUtils.isEmpty(text)) {
            view.text = text
        }
    }

    private fun trimEnd(title: String): String {
        return if (title.endsWith(".")) title.substring(0, title.length - 1) else title
    }
}
