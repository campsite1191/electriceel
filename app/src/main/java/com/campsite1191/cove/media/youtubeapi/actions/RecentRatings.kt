package com.campsite1191.cove.media.youtubeapi.actions

import com.campsite1191.cove.sharedutils.helpers.Helpers
import java.util.HashMap

/**
 * The videos rated in the app: liked, disliked, or the rating taken away. YouTube tells about a rating only a while after it's
 * saved, so these come before what it tells, for a few minutes or until another account is picked.
 */
internal class RecentRatings internal constructor(private val mClock: Clock) {
    internal fun interface Clock {
        fun nowMs(): Long
    }

    internal class Rating internal constructor(
        internal val likeStatus: Int,
        internal val timeMs: Long,
        /**
         * The one it took the place of, put back when it can't be saved
         */
        internal val previous: Rating?,
        /**
         * YouTube didn't get it: never put back
         */
        internal var isFailed: Boolean = false,
    )

    private val mRatings: MutableMap<String, Rating> = HashMap()

    internal constructor() : this(Clock { System.currentTimeMillis() })

    /**
     * Puts the rating, then sends it with the request. Undone when the request throws, as YouTube didn't get it.
     *
     * @param likeStatus one of MediaItemMetadata.LIKE_STATUS_*
     */
    fun rate(videoId: String, likeStatus: Int, request: Runnable) {
        val rating = put(videoId, likeStatus)

        try {
            request.run()
        } catch (e: RuntimeException) {
            undo(videoId, rating)
            throw e
        }
    }

    /**
     * @param likeStatus one of MediaItemMetadata.LIKE_STATUS_*
     * @return the rating, to [.undo] it with when it can't be saved
     */
    @Synchronized
    fun put(videoId: String, likeStatus: Int): Rating {
        val nowMs = mClock.nowMs()

        // The ones YouTube tells about by now
        Helpers.removeIf(mRatings.values) { rating -> isExpired(rating, nowMs) }

        val rating = Rating(likeStatus, nowMs, mRatings[videoId])
        mRatings[videoId] = rating
        return rating
    }

    /**
     * Puts back the rating it took the place of, unless a later one took its place in turn. Then it's left out when that one is
     * undone too.
     */
    @Synchronized
    fun undo(videoId: String, rating: Rating) {
        rating.isFailed = true

        if (mRatings[videoId] !== rating) {
            return
        }

        var previous = rating.previous

        while (previous != null && previous.isFailed) {
            previous = previous.previous
        }

        if (previous != null) {
            mRatings[videoId] = previous
        } else {
            mRatings.remove(videoId)
        }
    }

    /**
     * @return one of MediaItemMetadata.LIKE_STATUS_*, or null when the video wasn't rated in the last minutes
     */
    @Synchronized
    fun get(videoId: String): Int? {
        val rating = mRatings[videoId]
        return if (rating != null && !isExpired(rating, mClock.nowMs())) rating.likeStatus else null
    }

    @Synchronized
    fun clear() {
        mRatings.clear()
    }

    companion object {
        /**
         * Long enough for YouTube to tell about the rating, short enough not to hide one made on another device since
         */
        const val MAX_AGE_MS = 10 * 60 * 1_000L

        private fun isExpired(rating: Rating, nowMs: Long): Boolean {
            return nowMs - rating.timeMs > MAX_AGE_MS
        }
    }
}
