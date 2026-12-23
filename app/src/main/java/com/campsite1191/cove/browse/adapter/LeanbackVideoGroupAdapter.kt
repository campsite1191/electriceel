package com.campsite1191.cove.browse.adapter

import androidx.leanback.widget.ObjectAdapter
import androidx.leanback.widget.Presenter
import androidx.leanback.widget.PresenterSelector

/**
 * Bridge for the classic Leanback path only: a [ListRow][androidx.leanback.widget.ListRow] and its
 * presenter need a Leanback [ObjectAdapter], while the list itself is the app-owned
 * [VideoGroupObjectAdapter]. This exposes the [delegate] as one and forwards its changes to the
 * row's observers.
 *
 * The modern Compose views use the [delegate] directly and never bind this.
 */
class LeanbackVideoGroupAdapter : ObjectAdapter {
    val delegate: VideoGroupObjectAdapter

    private val observer = object : VideoGroupObjectAdapter.Observer {
        override fun onChanged() = notifyChanged()

        override fun onItemRangeChanged(positionStart: Int, itemCount: Int) =
            notifyItemRangeChanged(positionStart, itemCount)

        override fun onItemRangeInserted(positionStart: Int, itemCount: Int) =
            notifyItemRangeInserted(positionStart, itemCount)

        override fun onItemRangeRemoved(positionStart: Int, itemCount: Int) =
            notifyItemRangeRemoved(positionStart, itemCount)
    }

    constructor(delegate: VideoGroupObjectAdapter, presenter: Presenter) : super(presenter) {
        this.delegate = delegate
        delegate.registerObserver(observer)
    }

    constructor(delegate: VideoGroupObjectAdapter, presenterSelector: PresenterSelector) : super(presenterSelector) {
        this.delegate = delegate
        delegate.registerObserver(observer)
    }

    override fun size(): Int = delegate.size()

    override fun get(index: Int): Any? = delegate.get(index)
}
