package com.liskovsoft.smartyoutubetv2.sabr

import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting
import java.util.LinkedHashMap

/**
 * What each SABR init request's response held, its parts as SabrStream#getInitResponseParts reads them: put when its chunk loaded (see
 * DefaultSabrChunkSource#onChunkLoadCompleted), taken by the app with the load's completion, which the player tells after. A start whose
 * first init answers were 1 KB loaded each track's init twice more, 1-3 s each on its network, and nothing told what the first answers
 * held instead of an init segment (PB228QS1, six starts). By the request's URL, unique by its request number (rn). No Android dependency.
 */
object SabrInitParts {
    /**
     * Kept, the oldest dropped past it: one not taken (e.g. its completion told to no one) doesn't pile up
     */
    @VisibleForTesting
    internal const val MAX_REQUESTS = 16
    private val sParts = LinkedHashMap<String, String>()

    @JvmStatic
    @Synchronized
    internal fun put(@Nullable requestUrl: String?, @Nullable parts: String?) {
        if (requestUrl == null || parts == null || parts.isEmpty()) {
            return
        }

        sParts[requestUrl] = parts
        val oldest = sParts.keys.iterator()

        while (sParts.size > MAX_REQUESTS && oldest.hasNext()) {
            oldest.next()
            oldest.remove()
        }
    }

    /**
     * The request's response's parts, e.g. "35:120 42:60 20:28(248/init) 21x1:1520 22:1", null for not known (not a SABR init request).
     * Taken: asked again, null.
     */
    @JvmStatic
    @Synchronized
    @Nullable
    fun take(@Nullable requestUrl: String?): String? {
        return if (requestUrl != null) sParts.remove(requestUrl) else null
    }

    @JvmStatic
    @Synchronized
    @VisibleForTesting
    fun clearForTesting() {
        sParts.clear()
    }
}
