package com.liskovsoft.appupdatechecker2.core

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.PackageManager.NameNotFoundException
import android.net.Uri
import android.os.AsyncTask
import android.os.SystemClock
import android.util.Log
import androidx.annotation.Nullable
import com.liskovsoft.appupdatechecker2.UpdateCheckException
import com.liskovsoft.appupdatechecker2.other.downloadmanager.DownloadManager
import com.liskovsoft.appupdatechecker2.other.downloadmanager.DownloadManager.MyRequest
import com.liskovsoft.appupdatechecker2.utils.StreamUtils
import com.liskovsoft.sharedutils.helpers.DeviceHelpers
import com.liskovsoft.sharedutils.locale.LocaleUtility
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.ArrayList
import java.util.Comparator
import java.util.LinkedHashMap
import java.util.TreeMap

/**
 * A fairly simple non-Market app update checker. Give it a URL pointing to a JSON file
 * and it will compare its version (from the manifest file) to the versions listed in the JSON.
 * If there are newer version(s), it will provide the changelog between the installed version
 * and the latest version. The updater compares the versionName (e.g. 32.56.3), dot-separated numbers;
 * versionCode is optional and only passed on.
 *
 * While you can create your own OnAppUpdateListener to listen for new updates, OnUpdateDialog is
 * a handy implementation that displays a Dialog with a bulleted list and a button to do the upgrade.
 *
 * The JSON format looks like this:
 * <pre>
 * {
 * "package": {
 * "downloadUrl": "http://locast.mit.edu/connects/lcc.apk"
 * },
 *
 * "1.4.3": {
 * "versionCode": 6,
 * "changelog": ["New automatic update checker", "Improved template interactions"]
 * "changelog_ru": ["Новая система проверки оьновлений", "Улучшенное взаимодействие шаблонов"]
 * },
 * "1.4.2": {
 * "versionCode": 5,
 * "changelog": ["fixed crash when saving cast"]
 * }
 * }
 * </pre>
 *
 * @author Steve Pomeroy
 */
@Suppress("DEPRECATION")
open class AppVersionChecker(
    context: Context?,
    listener: AppVersionCheckerListener?,
) {
    private var mCurrentVersionName: String? = null
    private var mVersionInfo: JSONObject? = null
    private val mContext: Context? = context
    private var mInProgress: Boolean = false
    private val mListener: AppVersionCheckerListener? = listener

    init {
        try {
            val ctx = context!!
            mCurrentVersionName = ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName
        } catch (e: NameNotFoundException) {
            val msg = "Cannot get version for self!"
            Log.e(TAG, msg)
            mListener!!.onCheckError(IllegalStateException(msg))
        }
    }

    /**
     * Checks for updates regardless of when the last check happened or if checking for updates is enabled.<br/>
     * URL pointing to a JSON file with the update list <br/>
     * @param versionListUrls url array, tests url by access, first worked is used
     */
    open fun checkForUpdates(versionListUrls: Array<Uri?>?) {
        Log.d(TAG, "Checking for updates...")

        if (mInProgress) {
            Log.e(TAG, "Another update is running. Cancelling...")
            return
        }

        if (versionListUrls == null || versionListUrls.isEmpty()) {
            Log.w(TAG, "Supplied url update list is null or empty")
        } else if (mJsonUpdateTask == null) {
            mListener!!.processDownloadUrls(versionListUrls)

            val task = GetVersionJsonTask()
            mJsonUpdateTask = task
            task.execute(versionListUrls)
        } else {
            val msg = "checkForUpdates() called while already checking for updates. Ignoring..."
            Log.e(TAG, msg)
            mListener!!.onCheckError(IllegalStateException(msg))
        }
    }

    // why oh why is the JSON API so poorly integrated into java?
    @Throws(JSONException::class)
    private fun triggerFromJson(jo: JSONObject) {
        val changelog = ArrayList<String>()
        // The same changes, each version's apart under its name, in the same order
        val changelogByVersion = LinkedHashMap<String, List<String>>()

        // keep a sorted map of versionName to the version information objects.
        // Most recent is at the top.
        val versionMap = TreeMap<String, JSONObject>(Comparator<String> { object1, object2 ->
            compareVersions(object2, object1)
        })

        var packageInfo: JSONObject? = null

        val i = jo.keys()
        while (i.hasNext()) {
            val versionName = i.next()
            if (versionName == "package") {
                packageInfo = jo.getJSONObject(versionName)
                continue
            }
            val versionInfo = jo.getJSONObject(versionName)
            versionInfo.put("versionName", versionName)

            versionMap[versionName] = versionInfo
        }

        if (versionMap.isEmpty()) {
            throw JSONException("No versions in the update manifest")
        }

        // Its download URLs: a manifest without them has nothing to download, and the ones of a check before aren't its
        val pkgInfo = packageInfo ?: throw JSONException("No package in the update manifest")

        mVersionInfo = pkgInfo

        val latestVersionName = versionMap.firstKey()
        val latestVersionNumber = versionMap[latestVersionName]!!.optInt("versionCode", 0)

        val downloadUrls: Array<Uri?>

        if (pkgInfo.has("downloadUrlList_" + DeviceHelpers.getPrimaryAbi())) {
            val urls = pkgInfo.getJSONArray("downloadUrlList_" + DeviceHelpers.getPrimaryAbi())
            downloadUrls = parse(urls)
        } else if (pkgInfo.has("downloadUrlList")) {
            val urls = pkgInfo.getJSONArray("downloadUrlList")
            downloadUrls = parse(urls)
        } else {
            val url = pkgInfo.getString("downloadUrl")
            downloadUrls = arrayOf<Uri?>(Uri.parse(url))
        }

        if (downloadUrls != null) {
            mListener!!.processDownloadUrls(downloadUrls)
        }

        val comparison = compareVersions(mCurrentVersionName, latestVersionName)

        if (comparison > 0) {
            Log.d(TAG, "We're newer than the latest published version (" + latestVersionName + "). Living in the future...")
            mListener!!.onChangelogReceived(true, latestVersionName, latestVersionNumber, null, null, downloadUrls)
            return
        }

        if (comparison == 0) {
            Log.d(TAG, "We're at the latest version (" + mCurrentVersionName + ")")
            mListener!!.onChangelogReceived(true, latestVersionName, latestVersionNumber, null, null, downloadUrls)
            return
        }

        // construct the changelog. Newest entries are at the top.
        for (version in versionMap.headMap(mCurrentVersionName).entries) {
            val versionInfo = version.value

            val versionChangelog = versionInfo.optJSONArray("changelog_" + LocaleUtility.getCurrentLanguage(mContext!!))
                ?: versionInfo.optJSONArray("changelog")

            if (versionChangelog != null) {
                val versionChanges = ArrayList<String>()
                val len = versionChangelog.length()
                for (i in 0 until len) {
                    versionChanges.add(versionChangelog.getString(i))
                }

                changelog.addAll(versionChanges)

                // A version without changes has no heading of its own
                if (versionChanges.isNotEmpty()) {
                    changelogByVersion[version.key] = versionChanges
                }
            }
        }

        mListener!!.onChangelogReceived(
            false, latestVersionName, latestVersionNumber, changelog, changelogByVersion, downloadUrls,
        )
    }

    /**
     * Compares versions like 32.56.3 part by part as numbers: 32.56.10 is newer than 32.56.9, and 32.56 is the same as
     * 32.56.0. A part's leading digits count (3-beta is 3), a part without them is 0, and so is a null version.
     */
    private fun parse(urls: JSONArray): Array<Uri?> {
        val res = ArrayList<Uri?>()
        for (i in 0 until urls.length()) {
            var url: String? = null
            try {
                url = urls.getString(i)
            } catch (e: JSONException) {
                e.printStackTrace()
            }

            if (url != null) {
                res.add(Uri.parse(url))
            }
        }
        return res.toTypedArray()
    }

    private class VersionCheckException(msg: String?) : Exception(msg) {
        companion object {
            private const val serialVersionUID = 397593559982487816L
        }
    }

    /**
     * Send off an intent to start the download of the app.
     */
    open fun startUpgrade() {
        try {
            val downloadUri = Uri.parse(mVersionInfo!!.getString("downloadUrl"))
            mContext!!.startActivity(Intent(Intent.ACTION_VIEW, downloadUri))
        } catch (e: JSONException) {
            e.printStackTrace()
        }
    }

    private var mJsonUpdateTask: GetVersionJsonTask? = null

    private inner class GetVersionJsonTask : AsyncTask<Array<Uri?>?, Int?, JSONObject?>() {
        /**
         * Each URL tried, in order: what a failed check reports (see UpdateCheckException)
         */
        private val mTries: MutableList<UpdateCheckException.Try> = ArrayList()

        /**
         * Of the manifest read: its start is reported when it isn't one after all (see #onPostExecute)
         */
        @Nullable
        private var mBody: String? = null

        protected override fun onProgressUpdate(vararg values: Int?) {
            Log.d(TAG, "update check progress: " + values[0])
            super.onProgressUpdate(*values)
        }

        protected override fun doInBackground(vararg params: Array<Uri?>?): JSONObject? {
            mInProgress = true
            publishProgress(0)

            val urls = params[0]!!
            var jo: JSONObject? = null

            publishProgress(50)

            for (url in urls) {
                jo = getJSON(url)
                if (jo != null) {
                    break
                }
            }

            return jo
        }

        private fun getJSON(url: Uri?): JSONObject? {
            val startMs = SystemClock.elapsedRealtime()
            var manager: DownloadManager? = null
            var body: String? = null
            var bytes = -1L

            try {
                val createdManager = DownloadManager(mContext)
                manager = createdManager
                val request = MyRequest(url)
                val reqId = createdManager.enqueue(request)

                val content = createdManager.getStreamForDownloadedFile(reqId)
                if (content == null) {
                    throw IOException("No response body")
                }

                content.use { stream ->
                    val data = StreamUtils.inputStreamToBytes(stream)
                    bytes = data.size.toLong()
                    body = String(data, StandardCharsets.UTF_8)
                }

                val jo = JSONObject(body!!)
                mTries.add(newTry(url, startMs, manager, bytes, null, null))
                mBody = body

                return jo
            } catch (ex: Exception) {
                // IllegalStateException | IllegalArgumentException | JSONException | SocketTimeoutException |
                // SocketException | StreamResetException | SSLException | ProtocolException
                Log.e(TAG, ex.message, ex)
                // A body read that isn't JSON: its start tells what answered (e.g. a captive portal's page, a 404's text)
                mTries.add(newTry(url, startMs, manager, bytes, UpdateCheckException.bodyStart(body), ex))
            } finally {
                publishProgress(100)
            }

            return null
        }

        private fun newTry(
            url: Uri?,
            startMs: Long,
            @Nullable manager: DownloadManager?,
            bytes: Long,
            @Nullable bodyStart: String?,
            @Nullable error: Throwable?,
        ): UpdateCheckException.Try {
            return UpdateCheckException.Try(
                url!!.toString(), SystemClock.elapsedRealtime() - startMs,
                if (manager != null) manager.getResponseCode() else -1,
                manager?.getContentType(),
                bytes,
                bodyStart, error,
            )
        }

        protected override fun onPostExecute(result: JSONObject?) {
            if (result != null) {
                try {
                    triggerFromJson(result)
                } catch (e: JSONException) {
                    val msg = "Error in JSON version file."
                    Log.e(TAG, msg, e)
                    // JSON, but not a manifest: the try that read it failed after all
                    val tries = ArrayList(mTries)
                    val last = tries.size - 1
                    tries[last] = tries[last].withError(e, UpdateCheckException.bodyStart(mBody))
                    mListener!!.onCheckError(UpdateCheckException(UpdateCheckException.STAGE_MANIFEST, msg, tries, null))
                }
            } else {
                mListener!!.onCheckError(
                    UpdateCheckException(UpdateCheckException.STAGE_MANIFEST, "Update manifest not read", mTries, null),
                )
            }

            mInProgress = false
            mJsonUpdateTask = null
        }
    }

    open fun isInProgress(): Boolean {
        return mInProgress
    }

    companion object {
        private const val TAG = "AppVersionChecker"

        /**
         * Compares versions like 32.56.3 part by part as numbers: 32.56.10 is newer than 32.56.9, and 32.56 is the same as
         * 32.56.0. A part's leading digits count (3-beta is 3), a part without them is 0, and so is a null version.
         */
        @JvmStatic
        fun compareVersions(version1: String?, version2: String?): Int {
            val parts1 = version1?.trim()?.split(Regex("\\.")) ?: emptyList()
            val parts2 = version2?.trim()?.split(Regex("\\.")) ?: emptyList()

            for (i in 0 until Math.max(parts1.size, parts2.size)) {
                val part1 = if (i < parts1.size) leadingNumber(parts1[i]) else 0L
                val part2 = if (i < parts2.size) leadingNumber(parts2[i]) else 0L

                if (part1 != part2) {
                    return if (part1 < part2) -1 else 1
                }
            }

            return 0
        }

        @JvmStatic
        private fun leadingNumber(part: String): Long {
            var end = 0
            while (end < part.length && end < 18 && Character.isDigit(part[end])) {
                end++
            }

            return if (end == 0) 0 else java.lang.Long.parseLong(part.substring(0, end))
        }
    }
}
