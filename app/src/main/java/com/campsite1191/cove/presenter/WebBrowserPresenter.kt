package com.campsite1191.cove.presenter

import android.content.Context
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.view.WebBrowserView
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WebBrowserPresenter @Inject constructor(
    @ApplicationContext context: Context
) : BasePresenter<WebBrowserView>(context) {
    private var url: String? = null
    var openHandler: (() -> Boolean)? = null

    override fun onViewInitialized() {
        val url = url
        if (url != null) {
            view?.loadUrl(url)
        }
    }

    fun loadUrl(url: String?) {
        this.url = url

        if (openHandler?.invoke() != true) {
            getViewManager().startView(WebBrowserView::class.java)
        }

        if (url != null) {
            view?.loadUrl(url)
        }
    }
}
