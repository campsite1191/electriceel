package com.campsite1191.cove.util

import android.app.Activity
import android.content.Context
import com.campsite1191.cove.di.BrowseEntryPoint
import com.campsite1191.cove.di.ChannelEntryPoint
import com.campsite1191.cove.di.ChannelUploadsEntryPoint
import com.campsite1191.cove.di.PlaybackEntryPoint
import com.campsite1191.cove.di.SearchEntryPoint
import com.campsite1191.cove.di.ViewManagerEntryPoint
import com.campsite1191.cove.view.BrowseView
import com.campsite1191.cove.view.ChannelUploadsView
import com.campsite1191.cove.view.ChannelView
import com.campsite1191.cove.view.PlaybackView
import com.campsite1191.cove.view.SearchView

class LoadingManager private constructor() {
    companion object {
        fun showLoading(context: Context?, show: Boolean, view: Class<*>?) {
            if (context == null) {
                return
            }

            val topView: Class<*>? = ViewManagerEntryPoint.from(context).topView

            if (topView == view) {
                showLoading(context, show)
            }
        }

        fun showLoading(context: Context?, show: Boolean) {
            if (context !is Activity) {
                return
            }

            val topView: Class<*>? = ViewManagerEntryPoint.from(context).getView(context.javaClass)

            if (topView == BrowseView::class.java) {
                val browseView: BrowseView? = BrowseEntryPoint.from(context).view

                if (browseView != null) {
                    browseView.showProgressBar(show)
                }
            } else if (topView == SearchView::class.java) {
                val searchView: SearchView? = SearchEntryPoint.from(context).view

                if (searchView != null) {
                    searchView.showProgressBar(show)
                }
            } else if (topView == ChannelView::class.java) {
                val channelView: ChannelView? = ChannelEntryPoint.from(context).view

                if (channelView != null) {
                    channelView.showProgressBar(show)
                }
            } else if (topView == ChannelUploadsView::class.java) {
                val uploadsView: ChannelUploadsView? = ChannelUploadsEntryPoint.from(context).view

                if (uploadsView != null) {
                    uploadsView.showProgressBar(show)
                }
            } else if (topView == PlaybackView::class.java) {
                val playbackView: PlaybackView? = PlaybackEntryPoint.from(context).view

                if (playbackView != null) {
                    playbackView.showProgressBar(show)
                }
            }
        }
    }
}
