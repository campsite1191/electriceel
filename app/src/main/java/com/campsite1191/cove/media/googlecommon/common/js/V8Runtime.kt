package com.campsite1191.cove.media.googlecommon.common.js

import android.util.Log
import com.eclipsesource.v8.V8
import com.eclipsesource.v8.V8ResultUndefined
import com.eclipsesource.v8.V8ScriptExecutionException

class V8Runtime private constructor() {
    private var mRuntime: V8? = null

    fun evaluate(source: String): String? {
        try {
            return evaluateSafe(source)
        } catch (e: V8ScriptExecutionException) {
            Log.e(TAG, e.message ?: "null")
            e.printStackTrace()
        }

        return null
    }

    @Throws(V8ScriptExecutionException::class)
    fun evaluateWithErrors(source: String): String? = evaluateSafe(source)

    fun evaluate(sources: List<String>): String? {
        try {
            return evaluateSafe(sources)
        } catch (e: V8ScriptExecutionException) {
            Log.e(TAG, e.message ?: "null")
            e.printStackTrace()
        }

        return null
    }

    @Throws(V8ScriptExecutionException::class)
    fun evaluateWithErrors(sources: List<String>): String? = evaluateSafe(sources)

    /**
     * Not a thread safe. Possible 'Invalid V8 thread access' errors.
     */
    @Throws(V8ScriptExecutionException::class)
    private fun evaluateUnsafe(source: String): String? {
        var result: String? = null

        try {
            if (mRuntime == null) {
                mRuntime = V8.createV8Runtime()
            }
            mRuntime!!.locker.acquire() // Possible 'Invalid V8 thread access' errors
            result = mRuntime!!.executeStringScript(source)
        } finally {
            mRuntime?.locker?.release() // Possible 'Invalid V8 thread access' errors
        }

        return result
    }

    /**
     * Thread safe solution but performance a bit slow.
     */
    @Throws(V8ScriptExecutionException::class)
    private fun evaluateSafe(source: String): String? {
        var runtime: V8? = null
        val result: String

        try {
            runtime = V8.createV8Runtime()
            result = runtime.executeStringScript(source)
        } finally {
            runtime?.release(false)
        }

        return result
    }

    /**
     * Thread safe solution but performance a bit slow.
     */
    @Throws(V8ScriptExecutionException::class)
    private fun evaluateSafe(sources: List<String>): String? {
        var runtime: V8? = null
        var result: String? = null

        try {
            runtime = V8.createV8Runtime()
            for (source in sources) {
                try {
                    result = runtime.executeStringScript(source)
                } catch (e: V8ResultUndefined) {
                    // NOP
                }
            }
        } finally {
            runtime?.release(false)
        }

        return result
    }

    companion object {
        private val TAG = V8Runtime::class.java.simpleName
        private var sInstance: V8Runtime? = null

        @JvmStatic
        fun instance(): V8Runtime {
            if (sInstance == null) {
                sInstance = V8Runtime()
            }

            return sInstance!!
        }

        @JvmStatic
        fun unhold() {
            // NOTE: using 'release' produces 'Invalid V8 thread access: the locker has been released!'
            // if (sInstance != null) {
            //    sInstance.mRuntime.release();
            // }
            sInstance = null
        }
    }
}
