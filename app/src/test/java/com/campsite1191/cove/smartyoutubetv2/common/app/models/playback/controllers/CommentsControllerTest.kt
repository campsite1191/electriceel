package com.campsite1191.cove.playback.models.controllers

import android.app.Activity

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import com.campsite1191.cove.R
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.playback.models.manager.PlayerUI

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

import java.lang.reflect.Proxy

/**
 * What the comments button does between a new video and its metadata
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class CommentsControllerTest {
    private lateinit var activity: Activity

    @Before
    fun setUp() {
        activity = Robolectric.buildActivity(Activity::class.java).setup().get()
    }

    /**
     * The next video's metadata is still loading: the button waits for it, rather than opening the comments of the previous one.
     * Once it came, the button goes by its keys (here a video with its comments turned off).
     */
    @Test
    fun newVideo_waitsForItsMetadata() {
        val controller = CommentsController(activity, metadata("previousKey", null))

        controller.onNewVideo(video("next"))
        controller.onButtonClicked(R.id.action_chat, PlayerUI.BUTTON_ON)

        assertEquals(activity.getString(R.string.wait_data_loading), ShadowToast.getTextOfLatestToast())

        controller.onMetadata(metadata(null, null))
        controller.onButtonClicked(R.id.action_chat, PlayerUI.BUTTON_ON)

        assertEquals(activity.getString(R.string.comments_disabled), ShadowToast.getTextOfLatestToast())
    }

    private fun video(videoId: String): Video =
        Video().apply { this.videoId = videoId }

    private fun metadata(commentsKey: String?, liveChatKey: String?): MediaItemMetadata {
        val values = hashMapOf<String, Any?>(
            "getCommentsKey" to commentsKey,
            "getLiveChatKey" to liveChatKey
        )

        return stub(MediaItemMetadata::class.java, values)
    }

    /**
     * By method name; the defaults (false, 0, null) for the others
     */
    private fun <T> stub(type: Class<T>, values: Map<String, Any?>): T =
        type.cast(Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, _ ->
            if (values.containsKey(method.name)) {
                return@newProxyInstance values[method.name]
            }

            when (method.returnType) {
                Boolean::class.javaPrimitiveType -> false
                Int::class.javaPrimitiveType -> 0
                Long::class.javaPrimitiveType -> 0L
                Float::class.javaPrimitiveType -> 0f
                else -> null
            }
        })
}
