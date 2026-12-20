package com.liskovsoft.smartyoutubetv2.tv.ui.playback.previewtimebar

import android.content.Context
import androidx.leanback.media.PlaybackGlue
import androidx.leanback.widget.PlaybackSeekDataProvider
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.framedrops.PlaybackTransportControlGlue

class StoryboardSeekDataProvider(context: Context) : PlaybackSeekDataProvider() {
    private val storyboardManager = StoryboardManager(context)

    fun init(video: Video?, lengthMs: Long) {
        storyboardManager.init(video, lengthMs)
    }

    override fun getSeekPositions(): LongArray? {
        return storyboardManager.getSeekPositions()
    }

    override fun getThumbnail(index: Int, callback: ResultCallback) {
        storyboardManager.getBitmap(index) { bitmap -> callback.onThumbnailLoaded(bitmap, index) }
    }

    companion object {
        @JvmStatic
        fun setSeekProvider(glue: PlaybackTransportControlGlue<*>) {
            if (glue.isPrepared) {
                glue.setSeekProvider(StoryboardSeekDataProvider(glue.context))
            } else {
                glue.addPlayerCallback(object : PlaybackGlue.PlayerCallback() {
                    override fun onPreparedStateChanged(glue: PlaybackGlue) {
                        if (glue.isPrepared) {
                            glue.removePlayerCallback(this)
                            val transportControlGlue = glue as PlaybackTransportControlGlue<*>
                            transportControlGlue.setSeekProvider(StoryboardSeekDataProvider(glue.context))
                        }
                    }
                })
            }
        }
    }
}
