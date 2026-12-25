package com.campsite1191.cove.ui.dialogs

import android.os.SystemClock

/** The page a settings card asks for before opening its panel (the panel itself is Compose now). */
internal object DialogPageRequest {
    private const val TTL_MS = 3_000L
    private var requestedAt = 0L
    private var requestedPath: CharSequence? = null

    fun requestPage() = requestPage(null)

    fun requestPage(path: CharSequence?) {
        requestedAt = SystemClock.uptimeMillis()
        requestedPath = path
    }

    fun consume(): CharSequence? {
        val fresh = requestedAt != 0L && SystemClock.uptimeMillis() - requestedAt < TTL_MS
        val path = if (fresh) requestedPath else null
        requestedAt = 0L
        requestedPath = null
        return path
    }
}
