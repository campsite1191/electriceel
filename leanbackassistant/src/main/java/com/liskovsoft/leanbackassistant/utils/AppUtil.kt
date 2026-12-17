package com.liskovsoft.leanbackassistant.utils

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.app.TaskStackBuilder
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.liskovsoft.sharedutils.configparser.AssetPropertyParser2
import com.liskovsoft.sharedutils.configparser.ConfigParser
import com.liskovsoft.sharedutils.helpers.AppInfoHelpers
import com.liskovsoft.sharedutils.helpers.GlobalConstants

class AppUtil private constructor(private val mContext: Context) {
    private var mParser: ConfigParser? = null

    fun getBootstrapClassName(): String? {
        return getParser().get("app_bootsrap_class_name")
    }

    fun getAppPackageName(): String {
        return mContext.getPackageName()
    }

    private fun getParser(): ConfigParser {
        val current = mParser
        if (current != null) {
            return current
        }

        val created = AssetPropertyParser2(mContext, "common.properties")
        mParser = created
        return created
    }

    fun createAppIntent(url: String?): Intent? {
        if (url == null) {
            return null
        }

        val mainActivityName = AppInfoHelpers.getMainActivityName(mContext)
        if (mainActivityName == null) {
            return null
        }

        val intent = Intent()
        intent.setAction(Intent.ACTION_VIEW)
        intent.setData(Uri.parse(url))
        intent.setClassName(mContext.getPackageName(), mainActivityName)
        intent.putExtra(GlobalConstants.ATV_INTENT, true)

        return intent
    }

    fun createAppPendingIntent(url: String?): PendingIntent? {
        val detailsIntent = createAppIntent(url)

        val stackBuilder = TaskStackBuilder.create(mContext)
        stackBuilder.addNextIntent(detailsIntent)

        var flags = PendingIntent.FLAG_UPDATE_CURRENT

        if (Build.VERSION.SDK_INT >= 23) {
            // IllegalArgumentException fix: Targeting S+ (version 31 and above) requires that one of FLAG_IMMUTABLE
            flags = flags or PendingIntent.FLAG_IMMUTABLE
        }

        return stackBuilder.getPendingIntent(0, flags)
    }

    companion object {
        @SuppressLint("StaticFieldLeak")
        private var sInstance: AppUtil? = null

        @JvmStatic
        fun getInstance(context: Context): AppUtil {
            val current = sInstance
            if (current != null) {
                return current
            }

            val created = AppUtil(context)
            sInstance = created
            return created
        }
    }
}
