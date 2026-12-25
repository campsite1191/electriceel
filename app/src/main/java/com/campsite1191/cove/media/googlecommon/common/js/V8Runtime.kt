package com.campsite1191.cove.media.googlecommon.common.js

import android.util.Log

/**
 * One-shot JavaScript evaluation, backed by the WebView worker runtime (see [WebViewJsEngine]) instead of the removed j2v8 library.
 */
class V8Runtime private constructor() {
    private val engine: WebViewJsEngine by lazy { WebViewJsEngine() }

    fun evaluate(source: String): String? {
        try {
            return evaluateSafe(source)
        } catch (e: JsScriptExecutionException) {
            Log.e(TAG, e.message ?: "null")
            e.printStackTrace()
        }

        return null
    }

    fun evaluateWithErrors(source: String): String? = evaluateSafe(source)

    fun evaluate(sources: List<String>): String? {
        try {
            return evaluateSafe(sources)
        } catch (e: JsScriptExecutionException) {
            Log.e(TAG, e.message ?: "null")
            e.printStackTrace()
        }

        return null
    }

    fun evaluateWithErrors(sources: List<String>): String? = evaluateSafe(sources)

    private fun evaluateSafe(source: String): String? = engine.execute(source)

    private fun evaluateSafe(sources: List<String>): String? {
        var result: String? = null
        for (source in sources) {
            engine.execute(source)?.let { result = it }
        }
        return result
    }

    companion object {
        private val TAG = V8Runtime::class.java.simpleName
        private var singleton: V8Runtime? = null

        val instance: V8Runtime
            get() {

                if (singleton == null) {
                    singleton = V8Runtime()
                }

                return requireNotNull(singleton)
                    }

        fun unhold() {
            singleton?.engine?.release()
            singleton = null
        }
    }
}
