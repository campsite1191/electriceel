package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.annotation.SuppressLint
import android.content.Context
import com.campsite1191.cove.sharedutils.prefs.SharedPreferencesBase

class HiddenPrefs private constructor(context: Context) :
    SharedPreferencesBase(context, SHARED_PREFERENCES_NAME) {
    fun getUniqueId(): String? = getString(UNIQUE_ID, null)

    fun setUniqueId(id: String?) {
        putString(UNIQUE_ID, id)
    }

    companion object {
        @JvmField
        val SHARED_PREFERENCES_NAME: String = HiddenPrefs::class.java.name

        private const val UNIQUE_ID = "unique_id"

        @SuppressLint("StaticFieldLeak")
        private var instance: HiddenPrefs? = null

        @JvmStatic
        fun instance(context: Context?): HiddenPrefs =
            instance ?: HiddenPrefs(checkNotNull(context).applicationContext).also { instance = it }
    }
}
