package com.campsite1191.cove.ui.webbrowser

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.fragment.app.Fragment
import com.campsite1191.cove.R
import com.campsite1191.cove.presenter.WebBrowserPresenter
import com.campsite1191.cove.view.WebBrowserView
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.properties.Delegates

@AndroidEntryPoint
class WebBrowserFragment :
    Fragment(),
    WebBrowserView {
    private var webView: WebView by Delegates.notNull()

    @JvmField @Inject var webBrowserPresenterBacking: WebBrowserPresenter? = null
    val webBrowserPresenter: WebBrowserPresenter get() = requireNotNull(webBrowserPresenterBacking)

    override fun onCreate(@Nullable savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        webBrowserPresenter.view = this
    }

    @Nullable
    override fun onCreateView(
        @NonNull inflater: LayoutInflater,
        @Nullable container: ViewGroup?,
        @Nullable savedInstanceState: Bundle?
    ): View? {
        try {
            return inflater.inflate(R.layout.webbrowser, null)
        } catch (e: Exception) { // Failed to load WebView provider: No WebView installed
            e.printStackTrace()
        }

        return null
    }

    override fun onViewCreated(@NonNull view: View, @Nullable savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        webView = view.findViewById(R.id.webview)
        webView.setBackgroundColor(Color.TRANSPARENT)
        val webSettings = webView.settings
        webSettings.javaScriptEnabled = true

        // No caching
        // webSettings.setAppCacheEnabled(false);
        webSettings.cacheMode = WebSettings.LOAD_NO_CACHE
    }

    override fun onDestroy() {
        super.onDestroy()
        if (!webBrowserPresenter.isReplacedView(this)) {
            webBrowserPresenter.onViewDestroyed()
        }
    }

    override fun onActivityCreated(@Nullable savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)

        webBrowserPresenter.onViewInitialized()
    }

    override fun loadUrl(url: String) {
        webView.loadUrl(url)
    }
}
