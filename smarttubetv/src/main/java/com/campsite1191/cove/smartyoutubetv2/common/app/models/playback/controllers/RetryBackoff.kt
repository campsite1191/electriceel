package com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.controllers

import androidx.annotation.Nullable
import com.campsite1191.cove.sharedutils.helpers.Helpers

/**
 * The waits before something that failed the same way is tried again, for one key (e.g. a video): the first, then twice the one before
 * up to the longest, till it's reset or another key comes. A retry a second later, every time, ran 40 engine restarts a minute for 10
 * minutes (FARAJV5R #17–#35), and 55 fetches a minute for 15 (#47–#99).
 */
class RetryBackoff(private val firstMs: Long, private val maxMs: Long) {
    @Nullable
    private var key: String? = null
    private var count = 0

    /**
     * The wait before the next try for the key: the first's for another key than the last
     */
    fun next(@Nullable key: String?): Long {
        if (!Helpers.equals(key, this.key)) {
            this.key = key
            count = 0
        }

        val delayMs = firstMs shl minOf(count, 16)
        count++

        return minOf(delayMs, maxMs)
    }

    /**
     * The waits given for the key so far
     */
    fun getCount(@Nullable key: String?): Int = if (Helpers.equals(key, this.key)) count else 0

    fun reset() {
        key = null
        count = 0
    }
}
