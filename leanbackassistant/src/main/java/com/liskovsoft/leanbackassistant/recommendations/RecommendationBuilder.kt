package com.liskovsoft.leanbackassistant.recommendations

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.liskovsoft.leanbackassistant.R

@RequiresApi(21)
class RecommendationBuilder {
    private var mTitle: String? = null
    private var mDescription: String? = null
    private var mContext: Context? = null
    private var mSmallIcon = 0
    private var mIntent: PendingIntent? = null
    private var mImage: Bitmap? = null

    fun setTitle(title: String?): RecommendationBuilder {
        mTitle = title
        return this
    }

    fun setDescription(description: String?): RecommendationBuilder {
        mDescription = description
        return this
    }

    fun setImage(image: Bitmap?): RecommendationBuilder {
        mImage = image
        return this
    }

    fun setContext(context: Context?): RecommendationBuilder {
        mContext = context
        return this
    }

    fun setSmallIcon(smallIcon: Int): RecommendationBuilder {
        mSmallIcon = smallIcon
        return this
    }

    fun setIntent(intent: PendingIntent?): RecommendationBuilder {
        mIntent = intent
        return this
    }

    fun build(): Notification {
        val context = mContext ?: throw IllegalStateException("Context is not set")

        return NotificationCompat.BigPictureStyle(
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setContentTitle(mTitle)
                .setContentText(mDescription)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setLocalOnly(true)
                .setOngoing(true)
                .setColor(ContextCompat.getColor(context, R.color.fastlane_background))
                .setCategory(Notification.CATEGORY_RECOMMENDATION)
                .setLargeIcon(mImage)
                .setSmallIcon(mSmallIcon)
                .setContentIntent(mIntent)
        ).build()!!
    }

    companion object {
        @JvmField
        val CHANNEL_ID: String = NotificationCompat.CATEGORY_RECOMMENDATION
        const val CHANNEL_NAME = "Recommendations"
    }
}
