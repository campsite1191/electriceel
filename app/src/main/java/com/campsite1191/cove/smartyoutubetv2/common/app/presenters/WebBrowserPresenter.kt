package com.campsite1191.cove.smartyoutubetv2.common.app.presenters

import android.annotation.SuppressLint
import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.views.WebBrowserView

class WebBrowserPresenter private constructor(context: Context?) : BasePresenter<WebBrowserView>(context) {
    private var url: String? = null

    override fun onViewInitialized() {
        val url = url
        if (url != null) {
            view?.loadUrl(url)
        }
    }

    fun loadUrl(url: String?) {
        this.url = url

        getViewManager().startView(WebBrowserView::class.java)

        if (url != null) {
            view?.loadUrl(url)
        }
    }

    companion object {
        @SuppressLint("StaticFieldLeak")
        private var instance: WebBrowserPresenter? = null

        @JvmStatic
        fun instance(context: Context?): WebBrowserPresenter {
            val current = instance ?: WebBrowserPresenter(context).also { instance = it }

            current.context = context

            return current
        }

        @JvmStatic
        fun unhold() {
            instance = null
        }
    }
}
