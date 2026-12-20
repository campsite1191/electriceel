package com.liskovsoft.smartyoutubetv2.tv.presenter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.leanback.widget.VerticalGridPresenter
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil

class CustomVerticalGridPresenter @JvmOverloads constructor(
    private val layoutResId: Int = -1,
    private val rootResId: Int = -1
) : VerticalGridPresenter(ViewUtil.FOCUS_ZOOM_FACTOR, ViewUtil.FOCUS_DIMMER_ENABLED) {

    /**
     * Subclass may override this to inflate a different layout.
     */
    override fun createGridViewHolder(parent: ViewGroup): ViewHolder {
        if (layoutResId > 0 && rootResId > 0) {
            val root = LayoutInflater.from(parent.context).inflate(layoutResId, parent, false)
            return ViewHolder(root.findViewById(rootResId))
        }

        return super.createGridViewHolder(parent)
    }

    override fun initializeGridViewHolder(vh: ViewHolder) {
        super.initializeGridViewHolder(vh)

        ViewUtil.preloadNextItem(vh.gridView)
    }
}
