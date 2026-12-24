package com.campsite1191.cove.manager

import android.util.Log
import com.campsite1191.cove.config.prefs.DeArrowData
import com.campsite1191.cove.config.prefs.common.DataChangeBase.OnDataChange
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Job

/**
 * Replaces the cards' titles and thumbnails with DeArrow's. One instance for the app: the settings it reads are the
 * app's, while each screen keeps its own request in flight through its session (see create).
 */
@Singleton
class DeArrowProcessor @Inject constructor(
    private val mDeArrowData: DeArrowData,
    private val mItemService: MediaItemService
) : OnDataChange {
    private val tag = DeArrowProcessor::class.java.simpleName
    private var mIsReplaceTitlesEnabled = false
    private var mIsReplaceThumbnailsEnabled = false

    init {
        mDeArrowData.registerOnChange(this)
        initData()
    }

    override fun onDataChange() {
        initData()
    }

    private fun initData() {
        mIsReplaceTitlesEnabled = mDeArrowData.isReplaceTitlesEnabled
        mIsReplaceThumbnailsEnabled = mDeArrowData.isReplaceThumbnailsEnabled
    }

    /**
     * The processing of one screen: it holds that screen's callback and request in flight, disposed with the screen.
     */
    fun create(onItemReady: BrowseProcessor.OnItemReady): BrowseProcessor = Session(onItemReady)

    private fun process(videoGroup: VideoGroup?, onItemReady: BrowseProcessor.OnItemReady): Job? {
        if ((!mIsReplaceTitlesEnabled && !mIsReplaceThumbnailsEnabled) || videoGroup == null || videoGroup.isEmpty()) {
            return null
        }

        val videoIds = getVideoIds(videoGroup)

        // Each one asked already (e.g. processed again when the filters showed cards again, see BasePresenter.onFiltersApplied)
        if (videoIds.isEmpty()) {
            return null
        }

        return mItemService.getDeArrowDataObserve(videoIds)
            .subscribe({ deArrowData ->
                val video = videoGroup.findVideoById(deArrowData.videoId)
                // Gone from the group meanwhile (e.g. removed with the menu)
                if (video == null) {
                    return@subscribe
                }
                if (mIsReplaceTitlesEnabled) {
                    video.deArrowTitle = deArrowData.title
                }
                if (mIsReplaceThumbnailsEnabled) {
                    video.altCardImageUrl = deArrowData.thumbnailUrl
                }
                onItemReady.onItemReady(video)
            }, { _ ->
                Log.d(tag, "DeArrow cannot process the video")
            })
    }

    private fun getVideoIds(videoGroup: VideoGroup): List<String> {
        val result = ArrayList<String>()

        for (video in videoGroup.videos) {
            if (video.deArrowProcessed) {
                continue
            }
            video.deArrowProcessed = true
            // A card without a video (e.g. a channel's) has no id to look up, and DeArrow ignores a null one anyway
            video.videoId?.let { result.add(it) }
        }

        return result
    }

    private inner class Session(private val mOnItemReady: BrowseProcessor.OnItemReady) : BrowseProcessor {
        private var mResult: Job? = null

        override fun process(videoGroup: VideoGroup?) {
            // Kept when nothing was asked, as the processor's own request was
            this@DeArrowProcessor.process(videoGroup, mOnItemReady)?.let { mResult = it }
        }

        override fun dispose() {
            Coroutines.disposeActions(mResult)
        }
    }
}
