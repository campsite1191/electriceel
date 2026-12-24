package com.campsite1191.cove.manager

import android.content.Context
import android.util.Log
import android.util.Pair
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.config.prefs.common.DataChangeBase.OnDataChange
import com.campsite1191.cove.di.MainUIDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe
import com.campsite1191.cove.util.helpers.Helpers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.map

class UnlocalizedTitleProcessor(context: Context, onItemReady: BrowseProcessor.OnItemReady) :
    OnDataChange,
    BrowseProcessor {
    private val tag = UnlocalizedTitleProcessor::class.java.simpleName
    private val mOnItemReady: BrowseProcessor.OnItemReady = onItemReady
    private val mItemService: MediaItemService = YouTubeServiceManager.instance().getMediaItemService()
    private val mMainUIData: MainUIData = MainUIDataEntryPoint.from(context)
    private var mIsUnlocalizedTitlesEnabled = false
    private var mResult: Job? = null

    init {
        mMainUIData.registerOnChange(this)
        initData()
    }

    override fun onDataChange() {
        initData()
    }

    private fun initData() {
        mIsUnlocalizedTitlesEnabled = mMainUIData.isUnlocalizedTitlesEnabled
    }

    override fun process(videoGroup: VideoGroup?) {
        if (!mIsUnlocalizedTitlesEnabled || videoGroup == null || videoGroup.isEmpty()) {
            return
        }

        val videoIds = getVideoIds(videoGroup)

        // Each one asked already (e.g. processed again when the filters showed cards again, see BasePresenter.onFiltersApplied)
        if (videoIds.isEmpty()) {
            return
        }

        mResult = videoIds.asFlow()
            .flatMapMerge(Int.MAX_VALUE) { videoId ->
                mItemService.getUnlocalizedTitleObserve(videoId)
                    .map { newTitle -> Pair(videoId, newTitle) }
            }
            .subscribe({ title ->
                val video = videoGroup.findVideoById(title.first)
                if (video == null) {
                    return@subscribe
                }
                // Its own field: DeArrow's title goes before it, and a DeArrow answer without a title doesn't clear it
                video.unlocalizedTitle = title.second // sometimes player titles localized while cards not
                if (!Helpers.equals(video.title, video.unlocalizedTitle)) {
                    mOnItemReady.onItemReady(video)
                }
            }, { _ ->
                Log.d(tag, "Unlocalized title: Cannot process the video")
            })
    }

    override fun dispose() {
        Coroutines.disposeActions(mResult)
    }

    private fun getVideoIds(videoGroup: VideoGroup): List<String> {
        val result = ArrayList<String>()

        for (video in videoGroup.videos) {
            // Not DeArrow's flag: DeArrow goes first (see BrowseProcessorManager) and marks every video
            if (video.unlocalizedTitleProcessed) {
                continue
            }
            video.unlocalizedTitleProcessed = true

            // A card without a video (e.g. a channel's) has no title to look up, and a null id ends Observable.fromIterable with an
            // error, which left the rest of the row untranslated
            val videoId = video.videoId
            if (videoId != null) {
                result.add(videoId)
            }
        }

        return result
    }
}
