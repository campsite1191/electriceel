package com.liskovsoft.leanbackassistant.channels

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.liskovsoft.sharedutils.helpers.Helpers

/*
 * The receiver is automatically invoked when the app is first installed from Play
 * Store. Use this as a run once signal to publish the app's first channel and add others to
 * "Customize Channels" menu.
 */
class UpdateChannelsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        Log.d(TAG, "Synchronizing database")

        if (Build.VERSION.SDK_INT < 21) {
            return
        }

        if (Helpers.isATVChannelsSupported(context) || Helpers.isATVRecommendationsSupported(context)) {
            UpdateChannelsWorker.schedule(context)
        }
    }

    companion object {
        private const val TAG = "UpdateChannelsReceiver"
    }
}
