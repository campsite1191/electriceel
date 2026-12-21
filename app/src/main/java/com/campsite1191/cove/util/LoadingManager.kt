package com.campsite1191.cove.util

import android.app.Activity
import android.content.Context
import com.campsite1191.cove.presenter.BrowsePresenter
import com.campsite1191.cove.presenter.ChannelPresenter
import com.campsite1191.cove.presenter.ChannelUploadsPresenter
import com.campsite1191.cove.presenter.PlaybackPresenter
import com.campsite1191.cove.presenter.SearchPresenter
import com.campsite1191.cove.view.BrowseView
import com.campsite1191.cove.view.ChannelUploadsView
import com.campsite1191.cove.view.ChannelView
import com.campsite1191.cove.view.PlaybackView
import com.campsite1191.cove.view.SearchView
import com.campsite1191.cove.view.ViewManager

class LoadingManager private constructor() {
    companion object {
        @JvmStatic
        fun showLoading(context: Context?, show: Boolean, view: Class<*>?) {
            val topView: Class<*>? = ViewManager.instance(context!!).topView

            if (topView == view) {
                showLoading(context, show)
            }
        }

        @JvmStatic
        fun showLoading(context: Context?, show: Boolean) {
            if (context !is Activity) {
                return
            }

            val topView: Class<*>? = ViewManager.instance(context).getView(context.javaClass)

            if (topView == BrowseView::class.java) {
                val browseView: BrowseView? = BrowsePresenter.instance(context).view

                if (browseView != null) {
                    browseView.showProgressBar(show)
                }
            } else if (topView == SearchView::class.java) {
                val searchView: SearchView? = SearchPresenter.instance(context).view

                if (searchView != null) {
                    searchView.showProgressBar(show)
                }
            } else if (topView == ChannelView::class.java) {
                val channelView: ChannelView? = ChannelPresenter.instance(context).view

                if (channelView != null) {
                    channelView.showProgressBar(show)
                }
            } else if (topView == ChannelUploadsView::class.java) {
                val uploadsView: ChannelUploadsView? = ChannelUploadsPresenter.instance(context).view

                if (uploadsView != null) {
                    uploadsView.showProgressBar(show)
                }
            } else if (topView == PlaybackView::class.java) {
                val playbackView: PlaybackView? = PlaybackPresenter.instance(context).view

                if (playbackView != null) {
                    playbackView.showProgressBar(show)
                }
            }
        }
    }
}
