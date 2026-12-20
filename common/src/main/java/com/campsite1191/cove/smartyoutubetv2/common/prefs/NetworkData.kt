package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataSaverBase

class NetworkData private constructor(context: Context) : DataSaverBase(context, true) {
    fun isConscryptEnabled(): Boolean = getBoolean(0, false)

    fun setConscryptEnabled(enable: Boolean) {
        setBoolean(0, enable)
    }

    companion object {
        private var instance: NetworkData? = null

        @JvmStatic
        fun instance(context: Context?): NetworkData =
            instance ?: NetworkData(checkNotNull(context)).also { instance = it }
    }
}
