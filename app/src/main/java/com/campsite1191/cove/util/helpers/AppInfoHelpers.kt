package com.campsite1191.cove.util.helpers

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.PackageManager.NameNotFoundException
import android.content.pm.ProviderInfo
import android.content.res.Resources.NotFoundException
import android.os.Build.VERSION
import android.util.Log

open class AppInfoHelpers {
    companion object {
        private val TAG = AppInfoHelpers::class.java.simpleName
        private var sRealSdkVersion = -1

                fun getAppVersion(context: Context): String {
            return formatAppVersion(getAppVersionName(context), getActivityLabel(context))
        }

                fun getAppVersionRobust(context: Context, launchActivityName: String?): String {
            return formatAppVersion(getAppVersionName(context), getActivityLabelRobust(context, launchActivityName))
        }

                private fun formatAppVersion(version: String?, label: String?): String {
            return String.format("%s (%s)", version, label)
        }

                fun getActivityLabelRobust(context: Context, launchActivityName: String?): String? {
            return getActivityLabel(context, launchActivityName)
        }

        @Suppress("DEPRECATION")
                fun getAppVersionCode(context: Context): Int {
            val packageInfo = getPackageInfo(context)
            if (packageInfo != null) {
                return packageInfo.versionCode
                // modern version
                // return (int) PackageInfoCompat.getLongVersionCode(packageInfo);
            }

            return -1
        }

                fun getAppVersionName(context: Context): String? {
            val packageInfo = getPackageInfo(context)
            if (packageInfo != null) {
                return packageInfo.versionName
            }

            return null
        }

                fun getAppLabel(context: Context): String? {
            val packageInfo = getPackageInfo(context)

            if (packageInfo != null) {
                return packageInfo.applicationInfo!!.loadLabel(context.packageManager).toString()
            }

            return null
        }

                private fun getPackageInfo(context: Context): PackageInfo? {
            try {
                return context
                    .packageManager
                    .getPackageInfo(context.packageName, 0)
            } catch (e: NameNotFoundException) {
                Log.d(TAG, e.toString())
                e.printStackTrace()
            }

            return null
        }

                fun getActivityLabel(context: Context): String? {
            return getActivityLabel(context, null as String?)
        }

                fun getActivityLabel(context: Context, cls: String?): String? {
            if (cls != null) {
                return getActivityLabel(context, ComponentName(context, cls))
            } else if (context is Activity) {
                val activity = context
                return getActivityLabel(context, activity.componentName)
            }

            return null
        }

                private fun getActivityLabel(context: Context, name: ComponentName?): String? {
            val pm = context.packageManager

            var info: ActivityInfo? = null
            var label: String? = "No Label"

            try {
                val activityInfo = pm.getActivityInfo(name!!, PackageManager.GET_META_DATA)
                info = activityInfo
                label = context.resources.getString(activityInfo.labelRes)
            } catch (e: NameNotFoundException) {
                val currentInfo = info
                if (currentInfo != null) {
                    if (currentInfo.metaData != null && currentInfo.metaData.containsKey("AppLabel")) {
                        label = currentInfo.metaData.getString("AppLabel")
                    } else {
                        label = Helpers.getSimpleClassName(currentInfo.name) // label not found, return simple class name
                    }
                }
            } catch (e: NotFoundException) {
                val currentInfo = info
                if (currentInfo != null) {
                    if (currentInfo.metaData != null && currentInfo.metaData.containsKey("AppLabel")) {
                        label = currentInfo.metaData.getString("AppLabel")
                    } else {
                        label = Helpers.getSimpleClassName(currentInfo.name) // label not found, return simple class name
                    }
                }
            }

            return label
        }

                fun getActivityInfo(ctx: Context, componentName: ComponentName?): ActivityInfo? {
            var ai: ActivityInfo? = null
            try {
                ai = ctx.packageManager.getActivityInfo(componentName!!, PackageManager.GET_META_DATA)
            } catch (e: PackageManager.NameNotFoundException) {
                e.printStackTrace()
            }
            return ai
        }

                fun getProviderInfo(ctx: Context, componentName: ComponentName?): ProviderInfo? {
            var ai: ProviderInfo? = null
            try {
                ai = ctx.packageManager.getProviderInfo(componentName!!, PackageManager.GET_META_DATA)
            } catch (e: PackageManager.NameNotFoundException) {
                e.printStackTrace()
            }
            return ai
        }

                fun getActivityList(context: Context): Array<ActivityInfo>? {
            val pm = context.packageManager

            var list: Array<ActivityInfo>? = null

            try {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_ACTIVITIES)
                list = info.activities
            } catch (e: NameNotFoundException) {
                e.printStackTrace()
            }

            return list
        }

                fun isActivityExists(context: Context, actName: String): Boolean {
            val list = getActivityList(context)

            if (list != null) {
                for (activityInfo in list) {
                    if (activityInfo.name.contains(actName)) {
                        return true
                    }
                }
            }

            return false
        }

                fun getMainActivityName(context: Context): String? {
            val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)

            if (intent != null) {
                val component = intent.component
                if (component != null) {
                    return component.className
                }
            }

            return null
        }

                private fun getTargetSdkVersion(context: Context): Int {
            return context.applicationInfo.targetSdkVersion
        }

                fun getRealSdkVersion(context: Context): Int {
            if (sRealSdkVersion == -1) {
                sRealSdkVersion = Math.min(getTargetSdkVersion(context), VERSION.SDK_INT)
            }

            return sRealSdkVersion
        }
    }
}
