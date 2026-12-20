package com.liskovsoft.smartyoutubetv2.tv.presenter.vineyard

import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.leanback.widget.Presenter
import com.liskovsoft.smartyoutubetv2.common.app.models.search.vineyard.Option
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.vineyard.IconCardView

class IconItemPresenter : Presenter() {
    override fun onCreateViewHolder(parent: ViewGroup): ViewHolder {
        return ViewHolder(IconCardView(parent.context))
    }

    override fun onBindViewHolder(viewHolder: ViewHolder, item: Any) {
        if (item is Option) {
            val optionView = viewHolder.view as IconCardView
            optionView.setMainImageDimensions(GRID_ITEM_WIDTH, GRID_ITEM_HEIGHT)
            optionView.setOptionTitleText(item.title)
            item.value?.let { optionView.setOptionValueText(it) }
            optionView.setOptionIcon(ContextCompat.getDrawable(viewHolder.view.context, item.iconResource))
        }
    }

    override fun onUnbindViewHolder(viewHolder: ViewHolder) {
    }

    private companion object {
        private const val GRID_ITEM_WIDTH = 350
        private const val GRID_ITEM_HEIGHT = 400
    }
}
