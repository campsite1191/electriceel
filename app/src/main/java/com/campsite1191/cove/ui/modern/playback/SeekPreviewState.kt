package com.campsite1191.cove.ui.modern.playback

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.ui.previewtimebar.StoryboardManager

/**
 * The storyboard preview above the seek bar while scrubbing: the frame of the position scrubbed
 * to, with its time. Fed by [ModernPlaybackFragment], drawn by [TransportRow].
 *
 * The frames come from the player's [StoryboardManager] (the same storyboard the Leanback
 * preview used): the frame index is binary-searched in its seek positions, a frame is requested
 * only when the index changes, and the loaded bitmaps are kept in an LRU cache.
 */
class SeekPreviewState(context: Context) {
    private val storyboardManager = StoryboardManager(context)
    private val cache = object : LruCache<Int, Bitmap>(MAX_CACHED_FRAMES) {}

    private var video: Video? = null
    private var durationMs = 0L
    private var positions: LongArray? = null
    private var requestedIndex = -1

    /** The frame of the last previewed position, null until its bitmap loads. */
    var bitmap by mutableStateOf<Bitmap?>(null)
        private set

    /** The storyboard keyframe time of the last previewed position. */
    var timeMs by mutableStateOf(0L)
        private set

    /**
     * The video to preview, and its duration. The duration may still be 0 when the metadata
     * arrives: [updateDuration] inits again once it is known.
     */
    fun init(video: Video?, durationMs: Long) {
        android.util.Log.d("EE_DBG", "SP init video=${video?.videoId} dur=$durationMs same=${video === this.video && durationMs == this.durationMs}")
        if (video === this.video && durationMs == this.durationMs) {
            return
        }

        this.video = video
        this.durationMs = durationMs
        positions = null
        requestedIndex = -1
        bitmap = null
        cache.evictAll()

        if (video == null || durationMs <= 0) {
            return
        }

        storyboardManager.init(video, durationMs)
    }

    /** The duration arrived (or changed) after [init]: the storyboard is made for it. */
    fun updateDuration(durationMs: Long) {
        android.util.Log.d("EE_DBG", "SP updateDuration $durationMs (have ${this.durationMs})")
        if (durationMs > 0 && durationMs != this.durationMs) {
            init(video, durationMs)
        }
    }

    /** The position scrubbed to: the frame there, requested when its index changed. */
    fun preview(positionMs: Long) {
        val positions = seekPositions()
        android.util.Log.d("EE_DBG", "SP preview pos=$positionMs positions=${positions?.size}")
        if (positions == null) return
        if (positions.isEmpty()) {
            return
        }

        val index = indexOf(positions, positionMs)
        timeMs = positions[index]

        val cached = cache.get(index)
        if (cached != null) {
            bitmap = cached
            return
        }

        if (index == requestedIndex) {
            return
        }
        requestedIndex = index

        android.util.Log.d("EE_DBG", "SP request index=$index")
        storyboardManager.getBitmap(index) { frame ->
            android.util.Log.d("EE_DBG", "SP frame loaded index=$index")
            cache.put(index, frame)
            // The user may have scrubbed on while it loaded
            if (index == requestedIndex) {
                bitmap = frame
            }
        }
    }

    /** The seek bar lost the focus: the next scrub requests its frame again. */
    fun clear() {
        requestedIndex = -1
        bitmap = null
    }

    private fun seekPositions(): LongArray? {
        // Null until the storyboard arrives: asked again on every preview until it does
        val positions = positions ?: storyboardManager.getSeekPositions()?.also { positions = it }

        return positions
    }

    private companion object {
        private const val MAX_CACHED_FRAMES = 16

        /** The keyframe nearest to [positionMs], by binary search in the ascending [positions]. */
        private fun indexOf(positions: LongArray, positionMs: Long): Int {
            val found = positions.binarySearch(positionMs)
            if (found >= 0) {
                return found
            }

            val insertion = -found - 1
            if (insertion <= 0) {
                return 0
            }
            if (insertion >= positions.size) {
                return positions.lastIndex
            }

            val before = positions[insertion - 1]
            val after = positions[insertion]

            return if (positionMs - before <= after - positionMs) insertion - 1 else insertion
        }
    }
}
