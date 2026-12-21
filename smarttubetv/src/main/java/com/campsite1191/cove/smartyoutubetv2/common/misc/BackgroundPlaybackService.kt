package com.campsite1191.cove.smartyoutubetv2.common.misc

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.campsite1191.cove.sharedutils.helpers.Helpers

/**
 * This service isn't used at all! It can be safely removed in the future.
 */
class BackgroundPlaybackService : Service() {
    override fun onCreate() {
        super.onCreate()

        if (Build.VERSION.SDK_INT >= 26) {
            val CHANNEL_ID = "my_channel_01"
            val channel = NotificationChannel(CHANNEL_ID,
                "Channel human readable title",
                NotificationManager.IMPORTANCE_DEFAULT)

            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)

            val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("")
                .setContentText("").build()

            startForeground(1, notification)
        }
    }

    override fun onBind(intent: Intent?): IBinder? {
        Log.d(TAG, String.format("onBind: %s", Helpers.toString(intent)))

        return null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, String.format("onStartCommand: %s", Helpers.toString(intent)))

        return super.onStartCommand(intent, flags, startId)
    }

    companion object {
        private val TAG = BackgroundPlaybackService::class.java.simpleName

        @JvmStatic
        fun start(context: Context) {
            if (Build.VERSION.SDK_INT >= 26) {
                // Fake service to prevent the app from destroying
                val serviceIntent = Intent(context, BackgroundPlaybackService::class.java)
                context.startForegroundService(serviceIntent)
            }
        }

        @JvmStatic
        fun stop(context: Context) {
            if (Build.VERSION.SDK_INT >= 26) {
                // Fake service to prevent the app from destroying
                val serviceIntent = Intent(context, BackgroundPlaybackService::class.java)
                context.stopService(serviceIntent)
            }
        }
    }
}
