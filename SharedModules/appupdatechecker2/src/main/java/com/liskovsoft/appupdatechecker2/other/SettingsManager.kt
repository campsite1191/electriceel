package com.liskovsoft.appupdatechecker2.other

import android.content.Context
import android.content.SharedPreferences
import android.util.Log

open class SettingsManager(context: Context?) {
    private val mContext: Context?
    private val mPrefs: SharedPreferences

    init {
        Log.d(TAG, "Starting...")

        val ctx = context!!
        mContext = ctx.applicationContext
        mPrefs = ctx.getSharedPreferences(SHARED_PREFERENCES_NAME, Context.MODE_PRIVATE)
    }

    open fun getLastCheckedMs(): Long {
        // Do not store as var cause object not persistent in memory!
        return mPrefs.getLong(PREF_LAST_CHECKED_MS, 0)
    }

    open fun setLastCheckedMs(milliseconds: Long) {
        mPrefs.edit().putLong(PREF_LAST_CHECKED_MS, milliseconds).apply()
    }

    open fun getApkPath(): String? {
        return mPrefs.getString(PREF_APK_PATH, null)
    }

    open fun setApkPath(path: String?) {
        mPrefs.edit().putString(PREF_APK_PATH, path).apply()
    }

    open fun getLatestVersionName(): String? {
        return mPrefs.getString(PREF_LATEST_VERSION_NAME, null)
    }

    open fun setLatestVersionName(lastVersionName: String?) {
        mPrefs.edit().putString(PREF_LATEST_VERSION_NAME, lastVersionName).apply()
    }

    open fun getLatestVersionNumber(): Int {
        return mPrefs.getInt(PREF_LATEST_VERSION_NUMBER, 0)
    }

    open fun setLatestVersionNumber(latestVersionNumber: Int) {
        mPrefs.edit().putInt(PREF_LATEST_VERSION_NUMBER, latestVersionNumber).apply()
    }

    open fun getMinIntervalMs(): Long {
        val interval = mPrefs.getString(PREF_CHECK_INTERVAL_MS, null)
        return if (interval != null) java.lang.Long.parseLong(interval) else CHECK_INTERVAL_DEFAULT_MS
    }

    open fun setMinIntervalMs(milliseconds: Long) {
        mPrefs.edit().putString(PREF_CHECK_INTERVAL_MS, milliseconds.toString()).apply()
    }

    open fun setPreferredHost(host: String?) {
        mPrefs.edit().putString(PREF_MAIN_HOST, host).apply()
    }

    open fun getPreferredHost(): String? {
        return mPrefs.getString(PREF_MAIN_HOST, null)
    }

    companion object {
        const val CHECK_INTERVAL_DEFAULT_MS: Long = 60 * 1_000L
        private const val TAG = "SettingsManager"
        private const val SHARED_PREFERENCES_NAME = "com.liskovsoft.appupdatechecker2.preferences"
        private const val PREF_CHECK_INTERVAL_MS = "check_interval_ms"
        private const val PREF_LAST_CHECKED_MS = "last_checked_ms"
        private const val PREF_APK_PATH = "apk_path"
        private const val PREF_LATEST_VERSION_NAME = "latest_version_name"
        private const val PREF_LATEST_VERSION_NUMBER = "latest_version_number"
        private const val PREF_MAIN_HOST = "main_host"
    }
}
