package com.liskovsoft.appupdatechecker2.other.downloadmanager

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.AsyncTask
import android.util.Log
import com.liskovsoft.sharedutils.helpers.FileHelpers
import java.io.File

open class DownloadManagerTask(
    listener: DownloadListener?,
    context: Context?,
    url: String?
) : AsyncTask<Void?, Int?, Int?>() {
    /**
     * Interface used to download the Crosswalk runtime
     */
    abstract class DownloadListener {
        /**
         * Run on the UI thread to notify download is started
         */
        open fun onDownloadStarted() {}

        /**
         * Run on the UI thread to notify the download progress
         * @param percentage Shows the download progress in percentage
         */
        open fun onDownloadUpdated(percentage: Int) {}

        /**
         * Run on the UI thread to notify download is cancelled
         */
        open fun onDownloadCancelled() {}

        /**
         * Run on the UI thread to notify download is completed successfully
         * @param uri The Uri where the downloaded file is stored
         */
        open fun onDownloadCompleted(uri: Uri?) {}

        /**
         * Run on the UI thread to notify download failed
         *
         * @param status The download status defined in android.app.DownloadManager.
         *               The value maybe STATUS_FAILED or STATUS_PAUSED
         * @param error The download error defined in android.app.DownloadManager.
         *              This parameter only makes sense when the status is STATUS_FAILED
         */
        open fun onDownloadFailed(status: Int, error: Int) {}
    }

    private val mListener: DownloadListener?
    @field:SuppressLint("StaticFieldLeak")
    private val mContext: Context?
    private val mDownloadUrl: String?
    private val mDownloadManager: DownloadManager
    private var mDownloadId: Long = 0
    private var isDone: Boolean = false

    init {
        mListener = listener
        mContext = context
        mDownloadUrl = url
        mDownloadManager = DownloadManager(mContext)
    }

    protected override fun onPreExecute() {
        Log.d(TAG, "DownloadManagerTask started, $mDownloadUrl")
        mListener!!.onDownloadStarted()
    }

    protected override fun doInBackground(vararg params: Void?): Int? {
        if (mDownloadUrl == null) return android.app.DownloadManager.STATUS_FAILED


        val savedFile = DEFAULT_DOWNLOAD_FILE_NAME

        val downloadDir = FileHelpers.getCacheDir(mContext)

        val downloadFile = File(downloadDir, savedFile)
        if (downloadFile.isFile) downloadFile.delete()

        val request = DownloadManager.MyRequest(Uri.parse(mDownloadUrl!!))
        request.setDestinationUri(Uri.fromFile(downloadFile))
        request.setProgressListener(DownloadManager.ProgressListener { bytesRead, contentLength, done ->
            publishProgress(bytesRead.toInt(), contentLength.toInt())
            isDone = done
        })

        try {
            mDownloadId = mDownloadManager.enqueue(request)
        } catch (ex: IllegalStateException) {
            Log.e(TAG, ex.message, ex)
        }

        return if (isDone) android.app.DownloadManager.STATUS_SUCCESSFUL else android.app.DownloadManager.STATUS_FAILED
    }

    protected override fun onProgressUpdate(vararg progress: Int?) {
        Log.d(TAG, "DownloadManagerTask updated: " + progress[0] + "/" + progress[1])
        var percentage = 0
        if (progress[1]!! > 0) {
            percentage = (progress[0]!! * 100.0 / progress[1]!!).toInt()
            mListener!!.onDownloadUpdated(percentage)
        }
    }

    protected override fun onCancelled(result: Int?) {
        mDownloadManager.remove(mDownloadId)

        Log.d(TAG, "DownloadManagerTask cancelled")
        mListener!!.onDownloadCancelled()
    }

    protected override fun onPostExecute(result: Int?) {
        Log.d(TAG, "DownloadManagerTask finished, $result")

        val status = result!!
        if (status == android.app.DownloadManager.STATUS_SUCCESSFUL) {
            try {
                val uri = mDownloadManager.getUriForDownloadedFile(mDownloadId)

                Log.d(TAG, "Uri for downloaded file: $uri")

                if (uri != null) {
                    mListener!!.onDownloadCompleted(uri)
                }
            } catch (ex: IllegalStateException) {
                Log.e(TAG, ex.message, ex)
                mListener!!.onDownloadFailed(status, android.app.DownloadManager.ERROR_UNKNOWN)
            }
        } else {
            val error = android.app.DownloadManager.ERROR_UNKNOWN
            mListener!!.onDownloadFailed(status, error)
        }
    }

    companion object {
        private const val TAG = "DownloadManagerTask"
        private const val DEFAULT_DOWNLOAD_FILE_NAME = "tmp.apk"
    }
}
