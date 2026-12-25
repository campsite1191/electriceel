package com.campsite1191.cove.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCrashHandlerTest {
    @Test
    fun neverSwallowsMainThreadOrOomExceptions() {
        val main = Thread.currentThread()
        val forwarded = mutableListOf<Throwable>()
        var oomFixed = false
        val handler = AppCrashHandler(
            defaultHandler = { _, e -> forwarded.add(e) },
            mainThread = main,
            applyOomFixes = { oomFixed = true },
            logWarning = { _, _ -> }
        )

        val bgEligible = IllegalStateException("KatnissVoiceInteractionService")
        handler.uncaughtException(main, bgEligible)
        assertEquals(1, forwarded.size)

        val oom = OutOfMemoryError("heap")
        handler.uncaughtException(Thread("bg"), oom)
        assertTrue(oomFixed)
        assertEquals(2, forwarded.size)
    }

    @Test
    fun ignoresOnlyScopedBackgroundQuirks() {
        val main = Thread("main")
        val forwarded = mutableListOf<Throwable>()
        val warnings = mutableListOf<String>()
        val handler = AppCrashHandler(
            defaultHandler = { _, e -> forwarded.add(e) },
            mainThread = main,
            applyOomFixes = {},
            logWarning = { msg, _ -> warnings.add(msg) }
        )

        handler.uncaughtException(Thread("bg"), IllegalStateException("KatnissVoiceInteractionService"))
        assertTrue(forwarded.isEmpty())
        assertEquals(1, warnings.size)

        assertFalse(AppCrashHandler.shouldIgnoreBackground(RuntimeException("real crash")))
    }
}
