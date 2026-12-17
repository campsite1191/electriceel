package com.liskovsoft.appupdatechecker2.core

import android.content.Context
import android.net.Uri
import android.os.AsyncTask
import android.os.SystemClock
import android.util.Log
import android.webkit.URLUtil
import androidx.annotation.Nullable
import androidx.annotation.WorkerThread
import com.liskovsoft.appupdatechecker2.InstallSpace
import com.liskovsoft.appupdatechecker2.NotEnoughSpaceException
import com.liskovsoft.appupdatechecker2.UpdateCheckException
import com.liskovsoft.appupdatechecker2.other.downloadmanager.DownloadManager
import com.liskovsoft.appupdatechecker2.other.downloadmanager.DownloadManager.MyRequest
import com.liskovsoft.sharedutils.helpers.FileHelpers
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.ArrayList
import java.util.Collections

/**
 * Usage:
 * <pre>
 *   downloader = new AppDownloader(ctx, listener);
 *   downloader.download(new String[]{"http://serverurl/appfile.apk"});
 * </pre>
 */
open class AppDownloader(
    context: Context?,
    listener: AppDownloaderListener?,
    minApkSizeBytes: Int,
) {
    private val mContext: Context? = context
    private var mInProgress: Boolean = false
    private val mListener: AppDownloaderListener? = listener
    private val mMinApkSizeBytes: Int = minApkSizeBytes
    private var mDownloadTask: AppDownloadTask? = null

    /**
     * Of the last download, each URL tried: what a failure of the apk it got reports (see AppUpdateChecker#onApkDownloaded)
     */
    private var mLastTries: List<UpdateCheckException.Try> = Collections.emptyList()

    /**
     * Uses first available url in the list.
     */
    open fun download(downloadUris: Array<Uri?>?) {
        if (!mInProgress) {
            if (mDownloadTask == null) {
                mDownloadTask = AppDownloadTask()
                mDownloadTask!!.execute(downloadUris)
            } else {
                Log.e(TAG, "DownloadTask not null. Strange...")
            }
        } else {
            Log.e(TAG, "Another downloading in progress. Canceling...")
        }
    }

    private inner class AppDownloadTask : AsyncTask<Array<Uri?>?, Void, String?>() {
        /**
         * Each URL tried, in order: what a failed download reports (see UpdateCheckException)
         */
        private val mTries: MutableList<UpdateCheckException.Try> = ArrayList()

        protected override fun doInBackground(vararg args: Array<Uri?>?): String? {
            mInProgress = true

            val uris = args[0]!!

            var path: String? = null
            for (uri in uris) {
                val uriString = uri!!.toString()
                if (URLUtil.isValidUrl(uriString)) {
                    path = downloadPackage(uriString)
                    // No room for it: the same from any server
                    if (path != null || isNotEnoughSpace()) {
                        break
                    }
                } else {
                    mTries.add(
                        UpdateCheckException.Try(
                            uriString, 0L, -1, null, -1L, null,
                            IllegalArgumentException("Not a valid URL"),
                        ),
                    )
                }
            }

            return path
        }

        protected override fun onPostExecute(path: String?) {
            mLastTries = ArrayList(mTries)

            if (path != null) {
                mListener!!.onApkDownloaded(path)
            } else {
                val msg = if (isNotEnoughSpace()) "Not enough space for the update" else "Error while download. Install path is null"
                Log.e(TAG, msg)
                mListener!!.onDownloadError(UpdateCheckException(UpdateCheckException.STAGE_APK, msg, mTries, null))
            }

            mInProgress = false
            mDownloadTask = null
        }

        private fun downloadPackage(uri: String): String? {
            val startMs = SystemClock.elapsedRealtime()
            val apkDir = getApkDir(mContext)
            if (apkDir == null) {
                mTries.add(
                    UpdateCheckException.Try(
                        uri, 0L, -1, null, -1L, null,
                        IllegalStateException("No dir to download to"),
                    ),
                )
                return null
            }
            // The apk an older version kept in the cache (see APK_DIR): a download means it isn't the update wanted
            val cacheDir = FileHelpers.getCacheDir(mContext)
            if (cacheDir != null) {
                FileHelpers.delete(File(cacheDir, CURRENT_APK))
            }
            val outputFile = File(apkDir, CURRENT_APK)
            var path: String? = null
            var manager: DownloadManager? = null
            var error: Throwable? = null
            var bodyStart: String? = null
            try {
                val createdManager = DownloadManager(mContext)
                manager = createdManager
                val request = MyRequest(Uri.parse(uri))
                request.setDestinationUri(Uri.fromFile(outputFile))
                // Not begun when there's no room for it and the installer's copies after it: the installer would fail with a
                // generic "App not installed" (SmartTube #6654), and a download that fills the storage takes the last of it. The
                // file it overwrites gives its space back.
                request.setSpaceCheck { length ->
                    val space = if (length > 0) InstallSpace.forDownload(mContext, length, outputFile.length()) else null

                    if (space != null && space.isShort()) {
                        throw NotEnoughSpaceException(space)
                    }
                }
                try {
                    val id = createdManager.enqueue(request)
                    val size = createdManager.getSizeForDownloadedFile(id)
                    val destination: Uri? = createdManager.getUriForDownloadedFile(id)

                    if (destination != null) {
                        // It could be a web page instead of apk
                        if (size > mMinApkSizeBytes) {
                            path = destination.getPath()
                        } else { // do cleanup
                            if (createdManager.isCut()) {
                                // Why, and how far it got: "Cut, 25 KB/s or less after 61 s: 1433600 bytes"
                                error = IllegalStateException(
                                    "Cut, " + createdManager.getCutReason() + ": " +
                                            createdManager.getReadBytes() + " bytes",
                                )
                            } else {
                                error = IllegalStateException(
                                    "Too small for an apk: " + size + " bytes, over " + mMinApkSizeBytes +
                                            " wanted",
                                )
                                bodyStart = readTextStart(destination.getPath())
                            }

                            FileHelpers.delete(destination.getPath())
                        }
                    } else {
                        error = IllegalStateException("Nothing downloaded")
                    }
                } catch (ex: RuntimeException) { // 403 or something else
                    Log.d(TAG, ex.toString())
                    error = ex
                }
            } catch (ex: IllegalStateException) { // CANNOT OBTAIN WRITE PERMISSIONS
                Log.e(TAG, ex.message, ex)
                error = ex
            }

            mTries.add(
                UpdateCheckException.Try(
                    uri, SystemClock.elapsedRealtime() - startMs,
                    if (manager != null) manager.getResponseCode() else -1,
                    manager?.getContentType(),
                    if (manager != null) manager.getReadBytes() else -1L, bodyStart, error,
                ),
            )

            return path
        }

        /**
         * The last try was refused for want of space (see #downloadPackage)
         */
        private fun isNotEnoughSpace(): Boolean {
            return mTries.isNotEmpty() && NotEnoughSpaceException.find(mTries[mTries.size - 1].error) != null
        }
    }

    /**
     * Of the last download, each URL tried, in order
     */
    open fun getLastTries(): List<UpdateCheckException.Try> {
        return mLastTries
    }

    open fun isInProgress(): Boolean {
        return mInProgress
    }

    companion object {
        private const val TAG = "AppDownloader"
        private const val CURRENT_APK = "update.apk"

        /**
         * Of the apk, in no_backup (see #getApkDir). It was in the cache dir, which Android empties on its own: when the storage runs low
         * (under 1.5 times its reserve, back to twice it), and with Clear cache in Settings, which the user is told to do to make room (see
         * InstallSpace). On the onn 4K Pro (Android 14) on 2026-12-14 the apk was gone by the time Install update was pressed, and the
         * installer said "There was a problem parsing the package". Not in the files dir: the app's Auto Backup takes it, up to 25 MB.
         * The installer reads it through the update provider (see provider_paths.xml).
         */
        private const val APK_DIR = "updates"

        /**
         * Where the apk is downloaded to (see APK_DIR), made when it isn't there: null when it can't be. Not on the main thread.
         */
        @JvmStatic
        @Nullable
        @WorkerThread
        fun getApkDir(context: Context?): File? {
            val noBackup: File? = context!!.noBackupFilesDir
            val dir = if (noBackup != null) File(noBackup, APK_DIR) else null

            return if (dir != null && (dir.isDirectory || dir.mkdirs())) dir else null
        }

        /**
         * Of a file downloaded instead of the apk, its start when it's text (e.g. an error page): null when it isn't, or can't be read
         */
        @JvmStatic
        @Nullable
        private fun readTextStart(path: String?): String? {
            val buffer = ByteArray(UpdateCheckException.BODY_START_CHARS * 4)
            var length = 0

            try {
                FileInputStream(path!!).use { input ->
                    while (length < buffer.size) {
                        val read = input.read(buffer, length, buffer.size - length)
                        if (read == -1) {
                            break
                        }
                        length += read
                    }
                }
            } catch (e: IOException) {
                return null
            }

            for (i in 0 until length) {
                if (buffer[i] == 0.toByte()) {
                    return null // binary
                }
            }

            return UpdateCheckException.bodyStart(String(buffer, 0, length, StandardCharsets.UTF_8))
        }
    }
}
