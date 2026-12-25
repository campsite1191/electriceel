package com.campsite1191.cove.ui.main

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Safer uncaught exception handler:
 * - Re-entrancy guarded via [AtomicBoolean].
 * - Never swallows crashes on [mainThread] or any [Error] (including [OutOfMemoryError]).
 * - Tightly scopes background-thread ignore rules to known non-fatal OEM/platform quirks.
 * - Guards OOM recovery so secondary throws never hide the original crash.
 */
internal class AppCrashHandler(
    private val defaultHandler: Thread.UncaughtExceptionHandler,
    private val mainThread: Thread,
    private val applyOomFixes: (Throwable) -> Unit,
    private val logWarning: (String, Throwable) -> Unit
) : Thread.UncaughtExceptionHandler {
    private val handling = AtomicBoolean(false)

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        if (!handling.compareAndSet(false, true)) {
            defaultHandler.uncaughtException(thread, throwable)
            return
        }

        try {
            if (thread !== mainThread && shouldIgnoreBackground(throwable)) {
                logWarning("Ignored non-fatal background exception: ${throwable.javaClass.simpleName}", throwable)
                return
            }

            if (isOom(throwable)) {
                try {
                    applyOomFixes(throwable)
                } catch (_: Throwable) {
                }
            }

            defaultHandler.uncaughtException(thread, throwable)
        } finally {
            handling.set(false)
        }
    }

    companion object {
        internal fun isOom(t: Throwable?): Boolean {
            var cur = t
            while (cur != null) {
                if (cur is OutOfMemoryError) return true
                cur = cur.cause
            }
            return false
        }

        internal fun shouldIgnoreBackground(e: Throwable): Boolean {
            if (e is Error) return false

            val msg = e.message.orEmpty()
            if (e is IllegalStateException && msg.contains("KatnissVoiceInteractionService")) {
                return true
            }
            if (e is RuntimeException &&
                msg.contains("android.hardware.usb.action.USB_DEVICE_ATTACHED") &&
                e.cause is NullPointerException
            ) {
                return true
            }
            if (e.javaClass.name == "org.chromium.base.JniAndroid\$UncaughtExceptionException") {
                val cause = e.cause
                if (cause is InterruptedException) return true
                if (cause is SecurityException && cause.message.orEmpty().contains("InputDevicesChangedListener")) {
                    return true
                }
            }
            return false
        }
    }
}
