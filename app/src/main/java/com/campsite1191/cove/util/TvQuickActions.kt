package com.campsite1191.cove.util

import android.content.Context
import android.content.Intent
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem

class TvQuickActions private constructor() {
    companion object {
        private const val PACKAGE = "dev.vodik7.tvquickactions"

        @JvmStatic
        fun sendStopAFR(context: Context?) {
            if (context == null) {
                return
            }

            val intent = Intent()
            intent.setPackage(PACKAGE)
            intent.setAction(PACKAGE + ".STOP_AFR")
            context.sendBroadcast(intent)
        }

        @JvmStatic
        fun sendStartAFR(context: Context?, videoFormat: FormatItem?) {
            if (videoFormat != null) {
                val intent = Intent()
                intent.setPackage(PACKAGE)
                intent.setAction(PACKAGE + ".START_AFR")
                intent.putExtra("fps", videoFormat.frameRate)
                intent.putExtra("height", videoFormat.height)
                context!!.sendBroadcast(intent)
            }
        }
    }
}
