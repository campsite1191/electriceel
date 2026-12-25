package com.campsite1191.cove.ui.webbrowser

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.View
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.campsite1191.cove.di.WebBrowserEntryPoint
import com.campsite1191.cove.util.helpers.MessageHelpers
import com.campsite1191.cove.view.WebBrowserView
import com.campsite1191.cove.view.HostActivityView
import com.campsite1191.cove.util.Utils

/**
 * The in-app web browser: the URL stays in WebBrowserPresenter, which loads it once the WebView is ready.
 * A missing or broken WebView provider reports its error and closes the destination.
 */
@SuppressLint("SetJavaScriptEnabled") // The in-app browser needs scripts for sign-in and other interactive pages.
@Composable
fun WebBrowserDestination(
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val currentOnClose = rememberUpdatedState(onClose)
    val presenter = remember { WebBrowserEntryPoint.from(context) }
    val viewImpl = remember { WebBrowserViewHolder(Utils.findActivity(context)) }
    var failure by remember { mutableStateOf<String?>(null) }

    DisposableEffect(presenter, viewImpl) {
        presenter.view = viewImpl
        presenter.onViewInitialized()

        onDispose {
            if (!presenter.isReplacedView(viewImpl)) {
                presenter.onViewDestroyed()
            }
        }
    }

    LaunchedEffect(failure) {
        val message = failure ?: return@LaunchedEffect
        MessageHelpers.showMessage(context, message)
        currentOnClose.value()
    }

    if (failure == null) {
        AndroidView(
            factory = { viewContext ->
                var created: WebView? = null
                try {
                    val webView = WebView(viewContext)
                    created = webView
                    webView.setBackgroundColor(Color.TRANSPARENT)
                    webView.settings.apply {
                        javaScriptEnabled = true
                        allowFileAccess = false
                        allowContentAccess = false
                        javaScriptCanOpenWindowsAutomatically = false
                        setSupportMultipleWindows(false)
                        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        cacheMode = WebSettings.LOAD_NO_CACHE
                    }
                    viewImpl.attach(webView)
                    webView
                } catch (e: Exception) {
                    // Failed to load WebView provider: No WebView installed
                    created?.destroy()
                    failure = e.message ?: e.toString()
                    FrameLayout(viewContext)
                }
            },
            modifier = Modifier.fillMaxSize(),
            onRelease = { view ->
                viewImpl.detach(view)
                (view as? WebView)?.destroy()
            }
        )
    }
}

private class WebBrowserViewHolder(override val hostActivity: android.app.Activity?) : WebBrowserView, HostActivityView {
    private var webView: WebView? = null
    private var pendingUrl: String? = null

    fun attach(view: WebView) {
        webView = view
        val url = pendingUrl
        pendingUrl = null
        if (url != null) {
            view.loadUrl(url)
        }
    }

    fun detach(view: View) {
        if (webView === view) {
            webView = null
        }
    }

    override fun loadUrl(url: String) {
        val view = webView
        if (view != null) {
            view.loadUrl(url)
        } else {
            pendingUrl = url
        }
    }
}
