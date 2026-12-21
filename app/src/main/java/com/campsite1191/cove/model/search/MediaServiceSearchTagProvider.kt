package com.campsite1191.cove.model.search

import android.text.TextUtils
import android.util.Log
import com.campsite1191.cove.media.mediaserviceinterfaces.ContentService
import com.campsite1191.cove.model.search.vineyard.Tag
import com.campsite1191.cove.util.rx.RxHelper
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import io.reactivex.disposables.Disposable

class MediaServiceSearchTagProvider(private val mIgnoreEmptyQuery: Boolean) : SearchTagsProvider {
    private val mContentService: ContentService
    private var mTagsAction: Disposable? = null

    init {
        val service = YouTubeServiceManager.instance()
        mContentService = service.getContentService()
    }

    override fun search(query: String?, callback: SearchTagsProvider.ResultsCallback?) {
        RxHelper.disposeActions(mTagsAction)

        if (mIgnoreEmptyQuery && TextUtils.isEmpty(query)) {
            callback!!.onResults(null)
            return
        }

        mTagsAction = mContentService.getSearchTagsObserve(query)
            .subscribe(
                { tags -> callback!!.onResults(Tag.from(tags)) },
                { error -> Log.e(TAG, String.format("Result is empty. Just ignore it. Error msg: %s", error.message)) }
            )
    }

    companion object {
        private val TAG = MediaServiceSearchTagProvider::class.java.simpleName
    }
}
