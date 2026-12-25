package com.campsite1191.cove.media.youtubeapi.service.internal

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * The formats fetched last, and the next video's fetched ahead (see FormatInfoWrapper#prefetchFormatInfo), one of each: the ones fetched
 * ahead don't replace the ones of the video playing, which still asks for its own (e.g. its history, its storyboard). Only the ones still
 * usable are given (see MediaItemFormatInfo#isCacheActual).
 * The fetches use it under their lock, one at a time. It's cleared from any thread (see FormatInfoWrapper#invalidateCache), a fetch
 * ahead running or not. Whether formats are still usable is asked outside its own lock: that asks the app's and the poToken's state.
 */
internal class FormatInfoCache {
    private val stateLock = ReentrantLock()
    private var cachedValue: MediaItemFormatInfo? = null
    private var prefetchedValue: MediaItemFormatInfo? = null

    /**
     * Of the clears: a fetch ahead that ends after one keeps nothing, nor puts back what was cached
     */
    private var clearsValue = 0

    /**
     * The ones fetched last, when they're the video's
     */
    fun get(videoId: String?): MediaItemFormatInfo? = (stateLock).withLock { cachedValue }?.takeIf { isUsableFor(it, videoId) }

    /**
     * Fetched for the video: they're the cached ones. Unplayable ones aren't kept, the next fetch asks again.
     *
     * @param clears of the fetch when it began (see clears), null for any: after a clear since, what it got isn't kept. It may be what
     * the clear was for (e.g. the formats of a client picked away from, see FormatInfoWrapper#pickClient), and the next fetch would take it.
     */
    fun put(formatInfo: MediaItemFormatInfo?, clears: Int? = null) {
        val kept = formatInfo?.takeUnless { it.isUnplayable }

        (stateLock).withLock {
            if (clears == null || clears == clearsValue) {
                cachedValue = kept
            }
        }
    }

    /**
     * Of the clears so far (see put)
     */
    val clears: Int
        get() = (stateLock).withLock { clearsValue }

    /**
     * Cached or fetched ahead
     */
    fun contains(videoId: String?): Boolean = get(videoId) != null || (stateLock).withLock { prefetchedValue }?.takeIf { isUsableFor(it, videoId) } != null

    /**
     * The ones fetched ahead for the video, left there (see takePrefetched)
     */
    fun peekPrefetched(videoId: String?): MediaItemFormatInfo? = (stateLock).withLock { prefetchedValue }?.takeIf { isUsableFor(it, videoId) }

    /**
     * The ones fetched ahead for the video become the cached ones, in place of the ones before: the video plays now
     */
    fun takePrefetched(videoId: String?): MediaItemFormatInfo? {
        val prefetched = (stateLock).withLock { prefetchedValue }?.takeIf { isUsableFor(it, videoId) } ?: return null

        (stateLock).withLock {
            // Cleared meanwhile
            if (prefetchedValue !== prefetched) {
                return null
            }

            prefetchedValue = null
            cachedValue = prefetched
        }

        return prefetched
    }

    /**
     * Fetched ahead: what the fetch puts (see put) is kept apart for the video, and the cached ones are put back. Not while the fetch
     * runs: it's not a lock to hold for a request.
     */
    fun prefetch(videoId: String, fetch: () -> Unit) {
        val cached: MediaItemFormatInfo?
        val clears: Int

        (stateLock).withLock {
            cached = cachedValue
            clears = clearsValue
            prefetchedValue = null
        }

        var isFetched = false

        try {
            fetch()
            isFetched = true
        } finally {
            (stateLock).withLock {
                if (clearsValue == clears) {
                    prefetchedValue = if (isFetched) cachedValue?.takeIf { it.videoId == videoId } else null
                    cachedValue = cached
                } else {
                    // Cleared meanwhile (e.g. another account): neither is used
                    prefetchedValue = null
                    cachedValue = null
                }
            }
        }
    }

    fun clear() = stateLock.withLock {
        cachedValue = null
        prefetchedValue = null
        clearsValue++
    }

    private fun isUsableFor(formatInfo: MediaItemFormatInfo, videoId: String?): Boolean = videoId != null && formatInfo.videoId == videoId && formatInfo.isCacheActual
}
