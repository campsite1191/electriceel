package com.campsite1191.cove.presenter.base

import androidx.leanback.widget.Presenter

fun interface OnItemLongPressedListener {
    fun onItemLongPressed(itemViewHolder: Presenter.ViewHolder?, item: Any?)
}
