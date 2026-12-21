package com.campsite1191.cove.presenter.interfaces

import com.campsite1191.cove.model.Video

interface VideoGroupPresenter {
    fun onVideoItemSelected(item: Video)
    fun onVideoItemClicked(item: Video)
    fun onVideoItemLongClicked(item: Video)
    fun onScrollEnd(item: Video)

    /**
     * Moving toward the end of a row. Its next page is loaded before it's needed, without the loading bar where
     * overridden, like at the end otherwise.
     */
    fun onScrollNearEnd(item: Video) {
        onScrollEnd(item)
    }

    fun hasPendingActions(): Boolean
}
