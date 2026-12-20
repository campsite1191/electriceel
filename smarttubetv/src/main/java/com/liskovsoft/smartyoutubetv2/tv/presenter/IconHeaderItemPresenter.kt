package com.liskovsoft.smartyoutubetv2.tv.presenter

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.Nullable
import androidx.core.content.ContextCompat
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.ListRow
import androidx.leanback.widget.PageRow
import androidx.leanback.widget.Presenter
import androidx.leanback.widget.RowHeaderPresenter
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil

class IconHeaderItemPresenter(
    private val resId: Int,
    private val iconUrl: String?
) : RowHeaderPresenter() {
    private var unselectedAlpha = 0f
    private var defaultIcon: Drawable? = null

    override fun onCreateViewHolder(viewGroup: ViewGroup): ViewHolder {
        unselectedAlpha = viewGroup.resources.getFraction(androidx.leanback.R.fraction.lb_browse_header_unselect_alpha, 1, 1)
        val inflater = viewGroup.context.getSystemService(Context.LAYOUT_INFLATER_SERVICE) as LayoutInflater
        defaultIcon = ColorDrawable(ContextCompat.getColor(viewGroup.context, androidx.leanback.R.color.lb_grey))

        val view = inflater.inflate(R.layout.icon_header_item, null)
        view.alpha = unselectedAlpha // Initialize icons to be at half-opacity.

        return ViewHolder(view)
    }

    override fun onBindViewHolder(viewHolder: Presenter.ViewHolder, item: Any) {
        val headerItem: HeaderItem = if (item is PageRow) {
            item.headerItem
        } else {
            (item as ListRow).headerItem
        }

        val rootView = viewHolder.view
        rootView.isFocusable = true

        val iconView = rootView.findViewById<ImageView>(R.id.header_icon)
        if (iconView != null) {
            val iconUrl = iconUrl
            if (iconUrl != null) {
                Glide.with(rootView.context)
                    .load(iconUrl)
                    .apply(ViewUtil.glideOptions().error(defaultIcon))
                    .listener(errorListener)
                    .into(iconView)
            } else {
                val icon = if (resId > 0) ContextCompat.getDrawable(rootView.context, resId) else defaultIcon
                iconView.setImageDrawable(icon)
            }
        }

        val label = rootView.findViewById<TextView>(R.id.header_label)
        label?.text = headerItem.name
    }

    override fun onUnbindViewHolder(viewHolder: Presenter.ViewHolder) {
        // NOP
    }

    // TODO: This is a temporary fix. Remove me when leanback onCreateViewHolder no longer sets the
    // mUnselectAlpha, and also assumes the xml inflation will return a RowHeaderView.
    override fun onSelectLevelChanged(holder: RowHeaderPresenter.ViewHolder) {
        holder.view.alpha = unselectedAlpha + holder.selectLevel * (1.0f - unselectedAlpha)
    }

    private val errorListener = object : RequestListener<Drawable> {
        override fun onLoadFailed(
            @Nullable e: GlideException?,
            model: Any?,
            target: Target<Drawable>,
            isFirstResource: Boolean
        ): Boolean {
            Log.e(TAG, "Glide load failed: $e")
            return false
        }

        override fun onResourceReady(
            resource: Drawable,
            model: Any?,
            target: Target<Drawable>,
            dataSource: DataSource,
            isFirstResource: Boolean
        ): Boolean {
            return false
        }
    }

    private companion object {
        private val TAG = IconHeaderItemPresenter::class.java.simpleName
    }
}
