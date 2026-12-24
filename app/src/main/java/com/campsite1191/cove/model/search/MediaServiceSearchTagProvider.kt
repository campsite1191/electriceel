package com.campsite1191.cove.model.search

import android.text.TextUtils
import android.util.Log
import com.campsite1191.cove.media.mediaserviceinterfaces.ContentService
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.model.search.vineyard.Tag
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.coroutines.Coroutines.subscribe
import kotlinx.coroutines.Job

class MediaServiceSearchTagProvider(private val ignoreEmptyQuery: Boolean) : SearchTagsProvider {
    private val contentService: ContentService = YouTubeServiceManager.instance().getContentService()
    private var tagsAction: Job? = null

    override fun search(query: String?, callback: SearchTagsProvider.ResultsCallback?) {
        Coroutines.disposeActions(tagsAction)

        if (ignoreEmptyQuery && TextUtils.isEmpty(query)) {
            callback?.onResults(null)
            return
        }

        tagsAction = contentService.getSearchTagsObserve(query)
            .subscribe(
                { tags -> callback?.onResults(Tag.from(tags)) },
                { error -> Log.e(TAG, String.format("Result is empty. Just ignore it. Error msg: %s", error.message)) }
            )
    }

    companion object {
        private val TAG = MediaServiceSearchTagProvider::class.java.simpleName
    }
}
