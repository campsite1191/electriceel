package com.liskovsoft.smartyoutubetv2.tv.ui.modern.browse

import com.liskovsoft.smartyoutubetv2.common.R as CommonR

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.widget.ImageViewCompat
import androidx.leanback.widget.Presenter
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CircleCrop
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.prefs.AiSListFilterData
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.presenter.VideoCardPresenter

/**
 * Row of a channels list (side list pages): round avatar and name.
 */
class ModernChannelItemPresenter : Presenter() {
    override fun onCreateViewHolder(parent: ViewGroup): ViewHolder {
        return ViewHolder(
            LayoutInflater.from(parent.context).inflate(R.layout.modern_subscription_channel, parent, false),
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
                AiSListFilterData.instance(view.context).getMarkColor(channel.aiMarkList),
                false,
            )
        } else {
            channel.title
        }
        val avatar = view.findViewById<ImageView>(R.id.modern_subs_avatar)
        ImageViewCompat.setImageTintList(avatar, null)
        Glide.with(view.context).load(channel.getCardImageUrl()).transform(CircleCrop()).into(avatar)
    }

    override fun onUnbindViewHolder(viewHolder: ViewHolder) {
        val avatar: ImageView = viewHolder.view.findViewById(R.id.modern_subs_avatar)
        Glide.with(viewHolder.view.context).clear(avatar)
    }
}
