package com.campsite1191.cove.playback.ui.previewtimebar

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.collection.ArraySet
import androidx.core.graphics.drawable.toBitmap
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.size.Size
import coil3.toBitmap
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemStoryboard
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow

class StoryboardManager(private val context: Context) {
    fun interface Callback {
        fun onBitmapLoaded(bitmap: Bitmap)
    }

    private companion object {
        private val TAG = StoryboardManager::class.java.simpleName
        private const val FRAME_DURATION_MS = 10_000L
        private const val MAX_PRELOADED_IMAGES = 3
        private const val DIRECTION_RIGHT = 0
        private const val DIRECTION_LEFT = 1
    }

    private val mediaItemService: MediaItemService
    private var lengthMs: Long = 0
    private var storyboard: MediaItemStoryboard? = null
    private var formatAction: Job? = null
    private var seekPositions: LongArray? = null
    private var currentImgNum = -1
    private val cachedImageNums = ArraySet<Int>()
    private var seekDirection = DIRECTION_RIGHT

    init {
        val service = YouTubeServiceManager.instance()
        mediaItemService = service.getMediaItemService()
    }

    fun init(video: Video?, lengthMs: Long) {
        Log.d("EE_DBG", "SM init video=${video?.videoId} upcoming=${video?.isUpcoming} len=$lengthMs")
        this.lengthMs = lengthMs
        seekPositions = null
        storyboard = null
        cachedImageNums.clear()

        Coroutines.disposeActions(formatAction)

        if (video == null || video.isUpcoming) {
            return
        }

        val storyboardObserve: Flow<MediaItemStoryboard> =
            if (video.mediaItem != null) {
                mediaItemService.getStoryboardObserve(video.mediaItem)
            } else {
                mediaItemService.getStoryboardObserve(video.videoId)
            }

        formatAction = storyboardObserve.subscribe(
            { storyboard ->
                Log.d("EE_DBG", "SM storyboard arrived group=${storyboard.groupDurationMS} size=${storyboard.groupSize}")
                this.storyboard = storyboard
                initSeekPositions()
                Log.d("EE_DBG", "SM positions=${seekPositions?.size}")
            },
            { error ->
                Log.d("EE_DBG", "SM storyboard error ${error.message}")
                Log.e(TAG, String.format("Error obtaining format info: %s", error.message))
            }
        )
    }

    private fun initSeekPositions() {
        if (lengthMs <= 0 || storyboard == null) {
            return
        }

        val frameDurationMS = frameDurationMsAlt

        if (frameDurationMS <= 100) {
            return
        }

        val size = (lengthMs / frameDurationMS).toInt()
        val positions = LongArray(size)
        for (i in positions.indices) {
            positions[i] = i * (lengthMs / positions.size)
        }
        seekPositions = positions
    }

    private val frameDurationMsAlt: Long
        get() {
            val storyboard = storyboard ?: return -1

            val groupSize = storyboard.groupSize

            return storyboard.groupDurationMS / (groupSize.rowCount.toLong() * groupSize.colCount)
        }

    fun getSeekPositions(): LongArray? {
        val seekPositions = seekPositions
        if (seekPositions == null || seekPositions.size < 10) {
            // Preventing from video being skipped fully
            return null
        }

        return seekPositions
    }

    fun getBitmap(index: Int, callback: Callback) {
        val seekPositions = seekPositions
        if (storyboard == null || seekPositions == null || index >= seekPositions.size) {
            return
        }

        loadPreview(seekPositions[index], callback)
    }

    private fun loadPreview(currentPosition: Long, callback: Callback) {
        Log.d("EE_DBG", "SM loadPreview pos=$currentPosition sb=${storyboard != null}")
        val storyboard = storyboard
        if (storyboard == null || storyboard.groupDurationMS == 0) {
            return
        }

        val groupNum = currentPosition.toInt() / storyboard.groupDurationMS
        val realPosMS = currentPosition % storyboard.groupDurationMS
        val size = storyboard.groupSize
        val transformation = StoryboardThumbnailTransformation(
            realPosMS,
            size.width,
            size.height,
            size.rowCount,
            size.colCount,
            size.durationEachMS
        )

        // Log.d(TAG, "Loading preview. Position: %s, groupNum: %s, groupDurationMS: %s, groupSize", currentPosition, groupNum, mStoryboard.getGroupDurationMS(), size);

        context.imageLoader.enqueue(
            ImageRequest.Builder(context)
                .data(storyboard.getGroupUrl(groupNum))
                .size(Size.ORIGINAL)
                .transformations(transformation)
                .diskCachePolicy(CachePolicy.DISABLED)
                .memoryCachePolicy(CachePolicy.DISABLED)
                .target(
                    onSuccess = { image ->
                        // Log.d(TAG, "onPreviewLoaded: image hashCode: %s", resource.hashCode());
                        callback.onBitmapLoaded(image.toBitmap())
                    }
                )
                .build()
        )

        if (currentImgNum != groupNum) {
            seekDirection = if (currentImgNum < groupNum) DIRECTION_RIGHT else DIRECTION_LEFT
            cachedImageNums.add(groupNum)
            currentImgNum = groupNum

            preloadNextImage()
        }
    }

    private fun preloadNextImage() {
        if (storyboard == null) {
            return
        }

        for (i in 1..MAX_PRELOADED_IMAGES) {
            val imgNum = if (seekDirection == DIRECTION_RIGHT) currentImgNum + i else currentImgNum - i // get next image
            preloadImage(imgNum)
        }
    }

    private fun preloadImage(imgNum: Int) {
        if (cachedImageNums.contains(imgNum) || imgNum < 0) {
            return
        }

        Log.d(TAG, "Oops, image #$imgNum didn't cached yet")

        cachedImageNums.add(imgNum)

        val link = storyboard!!.getGroupUrl(imgNum)

        context.imageLoader.enqueue(
            ImageRequest.Builder(context)
                .data(link)
                .target(onSuccess = {}, onError = {})
                .build()
        )
    }
}
