package com.liskovsoft.leanbackassistant.search

import android.app.Activity
import android.os.Bundle
import android.util.Log
import androidx.annotation.Nullable
import androidx.core.content.IntentCompat.EXTRA_START_PLAYBACK
import com.liskovsoft.googlecommon.common.helpers.ServiceHelper
import com.liskovsoft.leanbackassistant.utils.AppUtil
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.sharedutils.helpers.Helpers

class SearchableActivity : Activity() {
    override fun onCreate(@Nullable savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val currentIntent = intent
        Log.d(TAG, "Search data ${currentIntent?.data}")

        if (currentIntent != null) {
            val uri = currentIntent.data
            if (uri != null) {
                val lastPathSegment = uri.lastPathSegment
                if (lastPathSegment != null) {
                    val id = Helpers.parseInt(lastPathSegment)

                    val startPlayback = currentIntent.getBooleanExtra(EXTRA_START_PLAYBACK, false)
                    Log.d(TAG, "Should start playback? ${if (startPlayback) "yes" else "no"}")

                    val url = obtainVideoOrChannelUrl(id)

                    if (url != null) {
                        val appIntent = AppUtil.getInstance(this).createAppIntent(url)
                        Log.d(TAG, "Starting search intent: $appIntent")

                        appIntent?.let { startActivity(it) }
                    } else {
                        Log.e(TAG, String.format("Cannot find video id inside the url: %s", uri))
                    }
                }
            }
        }

        finish()
    }

    private fun obtainVideoOrChannelUrl(id: Int): String? {
        val video: MediaItem = VideoContentProvider.findVideoWithId(id) ?: return null
        val videoId = video.videoId

        return if (videoId != null) {
            ServiceHelper.videoIdToFullUrl(videoId)
        } else {
            ServiceHelper.channelIdToFullUrl(video.channelId)
        }
    }

    companion object {
        private const val TAG = "SearchableActivity"
    }
}
