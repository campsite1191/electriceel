package com.liskovsoft.appupdatechecker2

import android.content.Context
import android.content.pm.PackageInfo
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.annotation.Nullable
import androidx.annotation.WorkerThread
import com.liskovsoft.appupdatechecker2.core.AppDownloader
import com.liskovsoft.appupdatechecker2.core.AppDownloaderListener
import com.liskovsoft.appupdatechecker2.core.AppVersionChecker
import com.liskovsoft.appupdatechecker2.core.AppVersionCheckerListener
import com.liskovsoft.appupdatechecker2.other.SettingsManager
import com.liskovsoft.sharedutils.helpers.FileHelpers
import com.liskovsoft.sharedutils.helpers.Helpers
import java.io.File
import java.util.ArrayList
import java.util.Arrays
import java.util.Comparator

open class AppUpdateChecker(
    context: Context?,
    listener: AppUpdateCheckerListener?,
    minApkSizeBytes: Int,
) : AppVersionCheckerListener, AppDownloaderListener {
    private val mContext: Context?
    private val mVersionChecker: AppVersionChecker
    private val mDownloader: AppDownloader
    private val mListener: AppUpdateCheckerListener?
    private val mSettingsManager: SettingsManager
    private var mChangeLog: List<String>? = null
    private var mChangelogByVersion: Map<String, List<String>>? = null
    private var mLatestVersionName: String? = null
    private var mLatestVersionNumber: Int = 0

    constructor(context: Context?, listener: AppUpdateCheckerListener?) : this(context, listener, MIN_APK_SIZE_BYTES) {
    }

    init {
        Log.d(TAG, "Starting...")

        // Only where it may have to ask for the storage permission (Android 6 and before, see FileHelpers#checkCachePermissions).
        // Elsewhere it asks for nothing, and its look at the external cache dir is a call to the system's storage service on the
        // caller's thread: the main one, as the app starts. electriceel G1VTVZX2 #1-#3: three "isn't responding" exits in 65 s on a
        // TCL TV (Android 14), each with the main thread in StorageManager.mkdirs under this constructor. The download makes its
        // own dir on its own thread (see AppDownloader).
        if (Build.VERSION.SDK_INT <= 23) {
            FileHelpers.checkCachePermissions(context) // should be an Activity context
        }

        val appContext = context!!.applicationContext
        mContext = appContext
        mListener = listener
        mVersionChecker = AppVersionChecker(appContext, this)
        mDownloader = AppDownloader(appContext, this, minApkSizeBytes)
        mSettingsManager = SettingsManager(appContext)

        // Cleanup the storage. I don't want to accidentally install old version.
        //FileHelpers.delete(mSettingsManager.getApkPath());
    }

    /**
     * You normally shouldn't need to call this, as {@link #checkForUpdates(String[] versionListUrls)} checks it before doing any updates.
     *
     * @return true if the updater should check for updates
     */
    private fun isStale(): Boolean {
        if (mSettingsManager.getMinIntervalMs() < 0) {
            return false
        }

        return System.currentTimeMillis() - mSettingsManager.getLastCheckedMs() > mSettingsManager.getMinIntervalMs()
    }

    open fun checkForUpdates(updateManifestUrl: String?) {
        checkForUpdates(arrayOf<String?>(updateManifestUrl))
    }

    /**
     * Checks for updates if updates haven't been checked for recently and if checking is enabled.
     */
    open fun checkForUpdates(updateManifestUrls: Array<String?>?) {
        if (isUpdateCheckEnabled() && isStale()) {
            checkForUpdatesInt(updateManifestUrls)
        } else {
            mListener!!.onUpdateError(IllegalStateException(AppUpdateCheckerListener.UPDATE_CHECK_DISABLED))
        }
    }

    open fun forceCheckForUpdates(updateManifestUrl: String?) {
        forceCheckForUpdates(arrayOf<String?>(updateManifestUrl))
    }

    open fun forceCheckForUpdates(updateManifestUrls: Array<String?>?) {
        checkForUpdatesInt(updateManifestUrls)
    }

    private fun checkForUpdatesInt(updateManifestUrls: Array<String?>?) {
        if (!checkPostponed()) {
            val uris = arrayOfNulls<Uri>(updateManifestUrls!!.size)

            for (i in updateManifestUrls.indices) {
                uris[i] = Uri.parse(updateManifestUrls[i])
            }

            checkForUpdatesInt(uris)
        }
    }

    private fun checkForUpdatesInt(updateManifestUrls: Array<Uri?>?) {
        if (!checkPostponed()) {
            mVersionChecker.checkForUpdates(updateManifestUrls)
        }
    }

    private fun checkPostponed(): Boolean {
        return false
    }

    override fun onChangelogReceived(
        isLatestVersion: Boolean,
        latestVersionName: String?,
        latestVersionNumber: Int,
        changelog: List<String>?,
        changelogByVersion: Map<String, List<String>>?,
        downloadUris: Array<Uri?>?,
    ) {
        if (!isLatestVersion) {
            if (downloadUris != null) {
                mChangeLog = changelog
                mChangelogByVersion = changelogByVersion
                mLatestVersionName = latestVersionName
                mLatestVersionNumber = latestVersionNumber

                // By the name: versions can share a versionCode (see AppVersionChecker)
                if (Helpers.equals(latestVersionName, mSettingsManager.getLatestVersionName()) &&
                    checkApk(mSettingsManager.getApkPath())
                ) {
                    mListener!!.onUpdateFound(
                        latestVersionName, changelog, changelogByVersion, mSettingsManager.getApkPath(),
                    )
                } else {
                    mDownloader.download(downloadUris)
                }
            }
        } else {
            // No update is needed.
            mSettingsManager.setLastCheckedMs(System.currentTimeMillis())

            // Remove old apks.
            FileHelpers.delete(mSettingsManager.getApkPath())

            mListener!!.onUpdateError(IllegalStateException(AppUpdateCheckerListener.LATEST_VERSION))
        }
    }

    override fun onApkDownloaded(path: String?) {
        // Report it, or the listener waits forever (e.g. a broken file, or another package's apk)
        val problem = getApkProblem(path)

        if (problem != null) {
            val msg = "Downloaded apk isn't an update of " + mContext!!.getPackageName()
            Log.e(TAG, "$msg: $problem")
            // The try that downloaded it failed after all
            val tries = ArrayList<UpdateCheckException.Try>(mDownloader.getLastTries())
            val error = IllegalStateException(problem)

            if (tries.isNotEmpty()) {
                val last = tries.size - 1
                tries[last] = tries[last].withError(error, null)
            }

            mListener!!.onUpdateError(UpdateCheckException(UpdateCheckException.STAGE_APK, msg, tries, mLatestVersionName, error))
            return
        }

        mSettingsManager.setApkPath(path)
        mSettingsManager.setLatestVersionName(mLatestVersionName)
        mSettingsManager.setLatestVersionNumber(mLatestVersionNumber)

        Log.d(TAG, "App update received. Apk path: " + path)
        Log.d(TAG, "App update received. Changelog: " + mChangeLog)

        mListener!!.onUpdateFound(mLatestVersionName, mChangeLog, mChangelogByVersion, path)
    }

    override fun onCheckError(e: Exception?) {
        mListener!!.onUpdateError(e)
    }

    override fun onDownloadError(e: Exception?) {
        // With the version it was to download
        if (e is UpdateCheckException && e.getVersionName() == null) {
            mListener!!.onUpdateError(
                UpdateCheckException(e.getStage(), e.message, e.getTries(), mLatestVersionName, e.cause),
            )
        } else {
            mListener!!.onUpdateError(e)
        }
    }

    override fun processDownloadUrls(downloadUrls: Array<Uri?>?) {
        val preferredHost = getPreferredHost()

        if (preferredHost == null) {
            return
        }

        Arrays.sort(downloadUrls!!, Comparator<Uri?> { o1, o2 ->
            val firstMatch = o1 != null && Helpers.equals(preferredHost, o1.getHost())
            val secondMatch = o2 != null && Helpers.equals(preferredHost, o2.getHost())

            if (firstMatch == secondMatch) 0 else if (firstMatch) -1 else 1
        })
    }

    open fun installUpdate() {
        Helpers.installPackage(mContext, mSettingsManager.getApkPath())
    }

    /**
     * Whether there's room to install the apk downloaded (see InstallSpace): null when there's no apk, or the storage can't be read.
     * Asks the system's storage service: not on the main thread.
     */
    @Nullable
    @WorkerThread
    open fun getInstallSpace(): InstallSpace? {
        val path = mSettingsManager.getApkPath()
        val apk = if (path != null) File(path) else null

        return if (apk != null && apk.isFile) {
            InstallSpace.forInstall(mContext, apk.length(), InstallSpace.nativeLibBytes(apk, Build.SUPPORTED_ABIS))
        } else {
            null
        }
    }

    /**
     * The apk downloaded is there and is an update of the app, however old (see #getApkProblem): false when it's gone, e.g. Clear storage,
     * or an apk an older version kept in the cache that Android cleared (see AppDownloader#APK_DIR). Reads the file: not on the main
     * thread.
     */
    @WorkerThread
    open fun hasApk(): Boolean {
        val path: String? = mSettingsManager.getApkPath()

        return path != null && File(path).isFile && getArchiveProblem(path) == null
    }

    open fun isUpdateCheckEnabled(): Boolean {
        return mSettingsManager.getMinIntervalMs() > 0
    }

    open fun setUpdateCheckEnabled(enable: Boolean) {
        mSettingsManager.setMinIntervalMs(if (enable) SettingsManager.CHECK_INTERVAL_DEFAULT_MS else -1L)
    }

    open fun getPreferredHost(): String? {
        return mSettingsManager.getPreferredHost()
    }

    open fun setPreferredHost(host: String?) {
        mSettingsManager.setPreferredHost(host)
    }

    /**
     * Checks the package is not broken
     */
    private fun checkApk(path: String?): Boolean {
        return getApkProblem(path) == null
    }

    /**
     * Why the file isn't an update of the app, e.g. "not an apk": null when it is
     */
    @Nullable
    @Suppress("DEPRECATION")
    private fun getApkProblem(path: String?): String? {
        if (!FileHelpers.isFreshFile(path, FRESH_TIME_MS)) {
            val file = if (path != null) File(path) else null

            if (file == null || !file.exists()) {
                return "no file"
            }

            // See FileHelpers#isFreshFile
            return if (file.length() / 1024 < 1_000) "under 1 MB: " + file.length() + " bytes"
            else "older than " + FRESH_TIME_MS / 60_000 + " min"
        }

        return getArchiveProblem(path!!)
    }

    /**
     * Why the file there isn't an apk of the app, e.g. "not an apk": null when it is
     */
    @Nullable
    @Suppress("DEPRECATION")
    private fun getArchiveProblem(path: String): String? {
        val context = mContext!!
        val archInfo: PackageInfo? = context.getPackageManager().getPackageArchiveInfo(path, 0)

        if (archInfo == null) {
            return "not an apk: " + File(path).length() + " bytes"
        }

        return if (context.getPackageName().equals(archInfo.packageName)) null else "the apk of " + archInfo.packageName
    }

    companion object {
        private const val TAG = "AppUpdateChecker"
        private const val FRESH_TIME_MS = 15 * 60 * 1_000 // 15 minutes
        private const val MIN_APK_SIZE_BYTES = 1_000_000 // 1 MB
    }
}
