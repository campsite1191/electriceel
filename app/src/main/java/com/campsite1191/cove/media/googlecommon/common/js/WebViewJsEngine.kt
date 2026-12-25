package com.campsite1191.cove.media.googlecommon.common.js

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import java.io.ByteArrayInputStream
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutionException
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

internal class JsScriptExecutionException(message: String?, cause: Throwable? = null) : Exception(message, cause)

/**
 * A persistent JavaScript runtime in a Web Worker inside one shared, hidden WebView. The worker gets a clean V8-like global (no DOM,
 * no location/navigator, no network APIs) and keeps its globals between calls, as the V8 runtimes it replaces did. Calls block the
 * calling thread (never the main thread) until the worker answers, so the existing synchronous callers stay synchronous.
 */
internal class WebViewJsEngine {
    private val runtimeId = WebViewJsHost.newRuntime()
    private val lock = ReentrantLock()

    @Volatile
    private var released = false

    fun execute(source: String): String? = run(JsWorkerMessage(op = "eval", code = source))

    fun executeWithGlobalString(global: String, value: String, source: String): String? = run(JsWorkerMessage(op = "evalWithGlobal", name = global, value = value, code = source))

    fun setGlobalString(global: String, value: String) {
        run(JsWorkerMessage(op = "setGlobal", name = global, value = value))
    }

    fun clearGlobal(global: String) {
        if (released) {
            return
        }

        run(JsWorkerMessage(op = "clearGlobal", name = global))
    }

    fun takeGlobalString(global: String): String? = run(JsWorkerMessage(op = "takeGlobal", name = global))

    fun release() {
        if (released) {
            return
        }

        released = true
        WebViewJsHost.terminate(runtimeId)
    }

    private fun run(message: JsWorkerMessage): String? = (lock).withLock {
        if (released) {
            throw JsScriptExecutionException("JS runtime released")
        }

        val token = WebViewJsHost.nextToken()
        val payload = WebViewJsHost.send(runtimeId, token, message)
        val result = json.decodeFromString<JsWorkerResult>(payload)

        if (!result.ok) {
            val details = result.stack?.takeIf { it.isNotEmpty() }?.let { "${result.error}\n$it" } ?: result.error
            throw JsScriptExecutionException(details ?: "JS runtime error")
        }

        if (result.kind == "empty") null else result.value
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}

@Serializable
internal data class JsWorkerMessage(
    val op: String,
    val token: String = "",
    val code: String? = null,
    val name: String? = null,
    val value: String? = null
)

@Serializable
internal data class JsWorkerResult(
    val ok: Boolean,
    val kind: String? = null,
    val value: String? = null,
    val error: String? = null,
    val stack: String? = null
)

/**
 * The one hidden WebView that hosts the JS workers, and the bridge that completes the callers' futures from the page.
 */
// The process-scoped runtime owns a WebView created with application context only.
@SuppressLint("StaticFieldLeak")
internal object WebViewJsHost {
    private const val TAG = "WebViewJsHost"
    private const val WORKER_ASSET = "jsruntime/worker.js"
    private val json = Json { ignoreUnknownKeys = true }
    private val mainHandler = Handler.createAsync(Looper.getMainLooper())
    private val nextRuntimeId = AtomicInteger()
    private val nextToken = AtomicLong()
    private val pending = ConcurrentHashMap<String, Pending>()
    private val terminated = ConcurrentHashMap.newKeySet<Int>()
    private val pendingOnMain = ArrayDeque<() -> Unit>() // main thread only

    @Volatile
    private var appContext: Context? = null
    private var webView: WebView? = null
    private var isReady = false

    private class Pending(val runtimeId: Int, val future: CompletableFuture<String>)

    private val bridge = JsBridge()

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun newRuntime(): Int = nextRuntimeId.incrementAndGet()

    fun nextToken(): String = nextToken.incrementAndGet().toString()

    fun onMessage(runtimeId: Int, token: String, payload: String) {
        val entry = pending[token] ?: return
        if (entry.runtimeId != runtimeId || entry.future.isDone) {
            return
        }

        pending.remove(token, entry)
        entry.future.complete(payload)
    }

    fun onError(runtimeId: Int, message: String) {
        failRuntime(runtimeId, message)
    }

    fun send(runtimeId: Int, token: String, message: JsWorkerMessage): String {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            throw JsScriptExecutionException("JS runtime can't run on the main thread")
        }

        if (runtimeId in terminated) {
            throw JsScriptExecutionException("JS runtime released")
        }

        val future = CompletableFuture<String>()
        pending[token] = Pending(runtimeId, future)
        val messageJson = json.encodeToString(message.copy(token = token)).escapeLineSeparators()
        postToMain {
            if (future.isDone) {
                return@postToMain
            }
            ensureWebViewOnMain()
            if (future.isDone) {
                return@postToMain
            }
            if (isReady) {
                dispatchToWorkerOnMain(runtimeId, messageJson)
            } else {
                pendingOnMain.addLast { dispatchToWorkerOnMain(runtimeId, messageJson) }
            }
        }

        return try {
            future.get()
        } catch (e: ExecutionException) {
            pending.remove(token)
            throw JsScriptExecutionException(e.cause?.message ?: "JS runtime error", e.cause)
        } catch (e: InterruptedException) {
            pending.remove(token)
            Thread.currentThread().interrupt()
            throw JsScriptExecutionException("Interrupted", e)
        }
    }

    fun terminate(runtimeId: Int) {
        terminated.add(runtimeId)
        failRuntime(runtimeId, "JS runtime released")
        postToMain {
            if (isReady && webView != null) {
                evaluateOnMain("__coveTerminate($runtimeId)")
            }
        }
    }

    private fun postToMain(task: () -> Unit) {
        val posted = mainHandler.post {
            try {
                task()
            } catch (t: Throwable) {
                Log.e(TAG, "JS host task failed", t)
                failAll(t.message ?: "JS host task failed")
            }
        }

        if (!posted) {
            failAll("Can't post to the main thread")
        }
    }

    private fun dispatchToWorkerOnMain(runtimeId: Int, messageJson: String) {
        if (runtimeId in terminated) {
            return
        }

        val view = webView
        if (view == null || !isReady) {
            pendingOnMain.addLast { dispatchToWorkerOnMain(runtimeId, messageJson) }
            return
        }

        evaluateOnMain("(function () { try { __coveEnsure($runtimeId); __coveSend($runtimeId, $messageJson); } catch (e) { CoveJsBridge.onError($runtimeId, String(e)); } })()")
    }

    private fun evaluateOnMain(script: String) {
        webView?.evaluateJavascript(script, null)
    }

    private fun isInBackground(): Boolean {
        val info = ActivityManager.RunningAppProcessInfo()

        return try {
            ActivityManager.getMyMemoryState(info)
            info.importance >= ActivityManager.RunningAppProcessInfo.IMPORTANCE_SERVICE
        } catch (e: RuntimeException) {
            false
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun ensureWebViewOnMain() {
        if (webView != null) {
            return
        }

        val context = appContext ?: GlobalPreferencesEntryPoint.context()?.applicationContext
        if (context == null) {
            failAll("JS host isn't initialized")
            return
        }

        if (isInBackground()) {
            failAll("JS WebView isn't created while the app is in the background")
            return
        }

        val pageHtml = buildPageHtml(readWorkerSource(context))
        val view = WebView(context)
        view.settings.apply {
            javaScriptEnabled = true
            blockNetworkLoads = true
            allowFileAccess = false
            allowContentAccess = false
            domStorageEnabled = false
            databaseEnabled = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            cacheMode = WebSettings.LOAD_NO_CACHE
        }
        view.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                if (view === webView) {
                    isReady = true
                    flushPendingOnMain()
                }
            }

            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true

            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? = if (request?.url?.scheme?.startsWith("http") == true) {
                WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
            } else {
                null
            }

            override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                if (view === webView) {
                    webView = null
                    isReady = false
                    pendingOnMain.clear()
                    failAll("JS WebView renderer is gone")
                }

                mainHandler.post { view?.destroy() }

                return true
            }
        }
        view.addJavascriptInterface(bridge, "CoveJsBridge")
        webView = view
        isReady = false
        view.loadDataWithBaseURL("https://www.youtube.com/", pageHtml, "text/html", "utf-8", null)
    }

    private fun readWorkerSource(context: Context): String = try {
        context.assets.open(WORKER_ASSET).bufferedReader().use { it.readText() }
    } catch (e: Exception) {
        Log.e(TAG, "Can't read $WORKER_ASSET", e)
        throw JsScriptExecutionException("Can't read $WORKER_ASSET", e)
    }

    private fun buildPageHtml(workerSource: String): String {
        val sourceJson = json.encodeToString(workerSource).escapeLineSeparators()

        return """
            <!DOCTYPE html>
            <html><head><meta charset="utf-8"></head><body><script>
            (function () {
                var WORKER_SOURCE = $sourceJson;
                var workers = {};

                window.__coveEnsure = function (id) {
                    if (workers[id]) {
                        return;
                    }
                    var blob = new Blob([WORKER_SOURCE], { type: 'text/javascript' });
                    var url = URL.createObjectURL(blob);
                    var worker = new Worker(url);
                    workers[id] = { worker: worker, url: url };
                    worker.onmessage = function (event) {
                        var data = event.data || {};
                        CoveJsBridge.onMessage(id, String(data.token), JSON.stringify(data));
                    };
                    worker.onerror = function (event) {
                        CoveJsBridge.onError(id, event.message || 'JS worker error');
                        try { worker.terminate(); } catch (e) {}
                        try { URL.revokeObjectURL(url); } catch (e) {}
                        delete workers[id];
                    };
                };

                window.__coveSend = function (id, message) {
                    var entry = workers[id];
                    if (!entry) {
                        CoveJsBridge.onError(id, 'No JS worker');
                        return;
                    }
                    entry.worker.postMessage(message);
                };

                window.__coveTerminate = function (id) {
                    var entry = workers[id];
                    if (!entry) {
                        return;
                    }
                    delete workers[id];
                    try { entry.worker.terminate(); } catch (e) {}
                    try { URL.revokeObjectURL(entry.url); } catch (e) {}
                };
            })();
            </script></body></html>
        """.trimIndent()
    }

    private fun flushPendingOnMain() {
        while (pendingOnMain.isNotEmpty() && isReady) {
            pendingOnMain.removeFirst().invoke()
        }
    }

    private fun failRuntime(runtimeId: Int, message: String) {
        val iterator = pending.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.value.runtimeId == runtimeId) {
                iterator.remove()
                entry.value.future.completeExceptionally(JsScriptExecutionException(message))
            }
        }
    }

    private fun failAll(message: String) {
        val iterator = pending.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            iterator.remove()
            entry.value.future.completeExceptionally(JsScriptExecutionException(message))
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            pendingOnMain.clear()
        }
    }

    private fun String.escapeLineSeparators(): String = replace("\u2028", "\\u2028").replace("\u2029", "\\u2029")
}

internal class JsBridge {
    @JavascriptInterface
    fun onMessage(runtimeId: Int, token: String, payload: String) {
        WebViewJsHost.onMessage(runtimeId, token, payload)
    }

    @JavascriptInterface
    fun onError(runtimeId: Int, message: String) {
        WebViewJsHost.onError(runtimeId, message)
    }
}
