package com.liskovsoft.smartyoutubetv2.tv.presenter.base

import androidx.leanback.widget.Presenter

fun interface OnItemLongPressedListener {
    fun onItemLongPressed(itemViewHolder: Presenter.ViewHolder?, item: Any?)
}
