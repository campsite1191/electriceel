package com.campsite1191.cove.presenter.vineyard

import android.view.ViewGroup
import androidx.leanback.widget.Presenter
import com.campsite1191.cove.ui.widgets.vineyard.LoadingCardView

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
