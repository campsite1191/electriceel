package com.liskovsoft.smartyoutubetv2.tv.presenter.vineyard

import android.view.ViewGroup
import androidx.leanback.widget.Presenter
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.vineyard.LoadingCardView

class LoadingPresenter : Presenter() {
    override fun onCreateViewHolder(parent: ViewGroup): ViewHolder {
        return ViewHolder(LoadingCardView(parent.context))
    }

    override fun onBindViewHolder(viewHolder: ViewHolder, item: Any) {
        if (item is LoadingCardView) {
            (viewHolder.view as LoadingCardView).isLoading(true)
        }
    }

    override fun onUnbindViewHolder(viewHolder: ViewHolder) {
        if (viewHolder.view is LoadingCardView) {
            (viewHolder.view as LoadingCardView).isLoading(false)
        }
    }
}
