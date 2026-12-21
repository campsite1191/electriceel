package com.campsite1191.cove.smartyoutubetv2.common.misc

import android.content.Context
import android.util.Log
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup
import com.campsite1191.cove.smartyoutubetv2.common.prefs.DeArrowData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataChangeBase.OnDataChange
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import io.reactivex.disposables.Disposable

class DeArrowProcessor(context: Context, onItemReady: BrowseProcessor.OnItemReady) : OnDataChange, BrowseProcessor {
    private val TAG = DeArrowProcessor::class.java.simpleName
    private val mOnItemReady: BrowseProcessor.OnItemReady = onItemReady
    private val mItemService: MediaItemService = YouTubeServiceManager.instance().getMediaItemService()
    private val mDeArrowData: DeArrowData = DeArrowData.instance(context)
    private var mIsReplaceTitlesEnabled = false
    private var mIsReplaceThumbnailsEnabled = false
    private var mResult: Disposable? = null

    init {
        mDeArrowData.setOnChange(this)
        initData()
    }

    override fun onDataChange() {
        initData()
    }

    private fun initData() {
        mIsReplaceTitlesEnabled = mDeArrowData.isReplaceTitlesEnabled
        mIsReplaceThumbnailsEnabled = mDeArrowData.isReplaceThumbnailsEnabled
    }

    override fun process(videoGroup: VideoGroup?) {
        if ((!mIsReplaceTitlesEnabled && !mIsReplaceThumbnailsEnabled) || videoGroup == null || videoGroup.isEmpty()) {
            return
        }

        val videoIds = getVideoIds(videoGroup)

        // Each one asked already (e.g. processed again when the filters showed cards again, see BasePresenter.onFiltersApplied)
        if (videoIds.isEmpty()) {
            return
        }

        mResult = mItemService.getDeArrowDataObserve(videoIds)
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
                mOnItemReady.onItemReady(video)
            }, { _ ->
                Log.d(TAG, "DeArrow cannot process the video")
            })
    }

    override fun dispose() {
        RxHelper.disposeActions(mResult)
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
}
