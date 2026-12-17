package com.liskovsoft.leanbackassistant.recommendations

import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.annotation.RequiresApi
import com.liskovsoft.leanbackassistant.R
import com.liskovsoft.leanbackassistant.media.Playlist
import com.liskovsoft.leanbackassistant.utils.AppUtil
import com.liskovsoft.sharedutils.okhttp.OkHttpManager

@RequiresApi(21)
class RecommendationsProvider {
    companion object {
        private const val TAG = "RecommendationsProvider"
        private const val MAX_RECOMMENDATIONS = 30

        @JvmStatic
        fun createOrUpdateRecommendations(context: Context, playlist: Playlist?) {
            if (playlist != null) {
                val notificationManager =
                    context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

                if (notificationManager != null) {
                    var clipCounter = 0
                    for (clip in playlist.clips.orEmpty()) {
                        if (clipCounter++ > MAX_RECOMMENDATIONS) {
                            break
                        }

                        var image: Bitmap? = null

                        val response = OkHttpManager.instance().doGetRequest(clip.cardImageUrl)
                        if (response != null) {
                            response.use {
                                val body = it.body()
                                if (body != null) {
                                    image = BitmapFactory.decodeStream(body.byteStream())
                                }
                            }
                        }

                        val rec = RecommendationBuilder()
                            .setContext(context)
                            .setDescription(clip.description)
                            .setImage(image)
                            .setTitle(clip.title)
                            .setSmallIcon(R.drawable.generic_channels)
                            .setIntent(AppUtil.getInstance(context).createAppPendingIntent(clip.videoUrl))
                            .build()

                        notificationManager.notify(Integer.parseInt(clip.clipId), rec)

                        Log.d(TAG, "Posting recommendation: ${clip.title}")
                    }
                }
            }
        }
    }
}
