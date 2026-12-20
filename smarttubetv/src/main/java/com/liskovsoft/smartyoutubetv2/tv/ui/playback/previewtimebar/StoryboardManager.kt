package com.liskovsoft.smartyoutubetv2.tv.ui.playback.previewtimebar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.util.Log
import androidx.collection.ArraySet
import com.bumptech.glide.Glide
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.target.Target
import com.bumptech.glide.request.transition.Transition
import com.liskovsoft.mediaserviceinterfaces.MediaItemService
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemStoryboard
import com.liskovsoft.sharedutils.rx.RxHelper
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import io.reactivex.Observable
import io.reactivex.disposables.Disposable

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
    private var formatAction: Disposable? = null
    private var seekPositions: LongArray? = null
    private var currentImgNum = -1
    private val cachedImageNums = ArraySet<Int>()
    private var seekDirection = DIRECTION_RIGHT

    init {
        val service = YouTubeServiceManager.instance()
        mediaItemService = service.getMediaItemService()
    }

    fun init(video: Video?, lengthMs: Long) {
        this.lengthMs = lengthMs
        seekPositions = null
        storyboard = null
        cachedImageNums.clear()

        RxHelper.disposeActions(formatAction)

        if (video == null || video.isUpcoming) {
            return
        }

        val storyboardObserve: Observable<MediaItemStoryboard> =
            if (video.mediaItem != null) {
                mediaItemService.getStoryboardObserve(video.mediaItem)
            } else {
                mediaItemService.getStoryboardObserve(video.videoId)
            }

        formatAction = storyboardObserve.subscribe(
            { storyboard ->
                this.storyboard = storyboard
                initSeekPositions()
            },
            { error -> Log.e(TAG, String.format("Error obtaining format info: %s", error.message)) }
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

            val groupSize = storyboard.getGroupSize()

            return storyboard.getGroupDurationMS() / (groupSize.getRowCount().toLong() * groupSize.getColCount())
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
        val storyboard = storyboard
        if (storyboard == null || storyboard.getGroupDurationMS() == 0) {
            return
        }

        val groupNum = currentPosition.toInt() / storyboard.getGroupDurationMS()
        val realPosMS = currentPosition % storyboard.getGroupDurationMS()
        val size = storyboard.getGroupSize()
        val transformation = GlideThumbnailTransformation(
            realPosMS, size.getWidth(), size.getHeight(), size.getRowCount(), size.getColCount(), size.getDurationEachMS()
        )

        //Log.d(TAG, "Loading preview. Position: %s, groupNum: %s, groupDurationMS: %s, groupSize", currentPosition, groupNum, mStoryboard.getGroupDurationMS(), size);

        Glide.with(context)
            .asBitmap()
            .load(storyboard.getGroupUrl(groupNum))
            .apply(ViewUtil.glideOptions())
            .override(Target.SIZE_ORIGINAL, Target.SIZE_ORIGINAL)
            .transform(transformation)
            .into(object : CustomTarget<Bitmap>() {
                override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                    //Log.d(TAG, "onPreviewLoaded: image hashCode: %s", resource.hashCode());
                    callback.onBitmapLoaded(resource)
                }

                override fun onLoadCleared(placeholder: Drawable?) {
                    // NOP
                }
            })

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

        Glide.with(context)
            .load(link)
            .preload()
    }
}
