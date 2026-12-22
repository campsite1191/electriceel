package com.campsite1191.cove.ui.modern.browse

import com.campsite1191.cove.R as CommonR

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.widget.ImageViewCompat
import androidx.leanback.widget.Presenter
import coil3.dispose
import coil3.load
import coil3.request.transformations
import coil3.transform.CircleCropTransformation
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.config.prefs.AiSListFilterData
import com.campsite1191.cove.di.AiSListFilterDataEntryPoint
import com.campsite1191.cove.R
import com.campsite1191.cove.presenter.VideoCardPresenter

/**
 * Row of a channels list (side list pages): round avatar and name.
 */
class ModernChannelItemPresenter : Presenter() {
    override fun onCreateViewHolder(parent: ViewGroup): ViewHolder {
        return ViewHolder(
            LayoutInflater.from(parent.context).inflate(R.layout.subscription_channel, parent, false),
        )
    }

    override fun onBindViewHolder(viewHolder: ViewHolder, item: Any?) {
        val channel = item as Video
        val view = viewHolder.view
        val name = view.findViewById<TextView>(R.id.modern_subs_name)
        name.text = if (channel.aiMarkList != -1) {
            VideoCardPresenter.addMark(
                view.context,
                channel.title,
                CommonR.string.aislist_mark,
                AiSListFilterDataEntryPoint.from(view.context).getMarkColor(channel.aiMarkList),
                false,
            )
        } else {
            channel.title
        }
        val avatar = view.findViewById<ImageView>(R.id.modern_subs_avatar)
        ImageViewCompat.setImageTintList(avatar, null)
        avatar.load(channel.getCardImageUrl()) { transformations(CircleCropTransformation()) }
    }

    override fun onUnbindViewHolder(viewHolder: ViewHolder) {
        val avatar: ImageView = viewHolder.view.findViewById(R.id.modern_subs_avatar)
        avatar.dispose()
    }
}
