package com.campsite1191.cove.config.prefs

import android.content.Context
import com.campsite1191.cove.util.prefs.SharedPreferencesBase
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HiddenPrefs @Inject constructor(@ApplicationContext context: Context) :
    SharedPreferencesBase(context, SHARED_PREFERENCES_NAME) {
    fun getUniqueId(): String? = getString(UNIQUE_ID, null)

    fun setUniqueId(id: String?) {
        putString(UNIQUE_ID, id)
    }

    companion object {
        @JvmField
        val SHARED_PREFERENCES_NAME: String = HiddenPrefs::class.java.name

        private const val UNIQUE_ID = "unique_id"
    }
}
