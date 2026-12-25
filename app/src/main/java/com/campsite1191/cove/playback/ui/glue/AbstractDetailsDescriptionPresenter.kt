package com.campsite1191.cove.playback.ui.glue

import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.player_details_description, parent, false)
        return ViewHolder(view)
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
