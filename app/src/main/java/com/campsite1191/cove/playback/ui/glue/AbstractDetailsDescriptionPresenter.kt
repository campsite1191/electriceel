package com.campsite1191.cove.playback.ui.glue

import android.content.Context
import android.text.TextUtils
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.campsite1191.cove.R

/**
 * Presents the player's detailed description: the title, the subtitle and the body line of
 * the controls row.
 */
abstract class AbstractDetailsDescriptionPresenter {
    /**
     * Holder of the description view.
     */
    open class ViewHolder(val view: View) {
        val title: TextView = view.findViewById(R.id.player_details_title)
        val subtitle: TextView = view.findViewById(R.id.player_details_subtitle)
        val body: TextView = view.findViewById(R.id.player_details_body)
    }

    fun onCreateViewHolder(parent: ViewGroup): ViewHolder {
        val context = parent.context
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        layout.addView(styledTextView(context, R.id.player_details_title, R.attr.playerDetailsTitleStyle))
        layout.addView(styledTextView(context, R.id.player_details_subtitle, R.attr.playerDetailsSubtitleStyle))
        layout.addView(styledTextView(context, R.id.player_details_body, R.attr.playerDetailsBodyStyle))
        return ViewHolder(layout)
    }

    private fun styledTextView(context: Context, id: Int, styleAttr: Int): TextView {
        val attrs = context.obtainStyledAttributes(intArrayOf(styleAttr))
        val styleRes = attrs.getResourceId(0, 0)
        attrs.recycle()
        return TextView(context, null, 0, styleRes).apply {
            this.id = id
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
    }

    fun onBindViewHolder(viewHolder: ViewHolder, item: Any?) {
        onBindDescription(viewHolder, requireNotNull(item))

        viewHolder.title.visibility = if (TextUtils.isEmpty(viewHolder.title.text)) View.GONE else View.VISIBLE
        viewHolder.subtitle.visibility = if (TextUtils.isEmpty(viewHolder.subtitle.text)) View.GONE else View.VISIBLE
        viewHolder.body.visibility = if (TextUtils.isEmpty(viewHolder.body.text)) View.GONE else View.VISIBLE
    }

    protected abstract fun onBindDescription(viewHolder: ViewHolder, obj: Any)

    open fun onUnbindViewHolder(viewHolder: ViewHolder) {
    }

    open fun onViewAttachedToWindow(holder: ViewHolder) {
    }

    open fun onViewDetachedFromWindow(holder: ViewHolder) {
    }
}
