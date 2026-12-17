package com.liskovsoft.appupdatechecker2.other.downloadmanager

import android.app.DownloadManager as AndroidDownloadManager
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.AsyncTask
import android.os.Environment
import android.provider.OpenableColumns
import android.util.Log
import android.webkit.URLUtil
import android.widget.Toast

import java.io.IOException
import java.net.HttpURLConnection
import java.net.MalformedURLException
import java.net.URL

open class DownloadListener(private val mContext: Context?) {

    open fun downloadFile(uriStr: String?) {
        GetFileInfo(object : GetFileInfoListener {
            override fun onTaskCompleted(result: String?) {
                enqueueFile(uriStr, result)
                showProgress()
            }
        }).execute(uriStr)
    }

    private fun showProgress() {
        val intent = Intent()
        intent.action = AndroidDownloadManager.ACTION_VIEW_DOWNLOADS
        mContext!!.startActivity(intent)
    }

    private fun enqueueFile(uriStr: String?, fileName: String?) {
        Log.d(this.javaClass.name, "trying to run external download manager on $uriStr")

        val uri = Uri.parse(uriStr)
        val r = AndroidDownloadManager.Request(uri)

        // This put the download in the same Download dir the browser uses
        val name = fileName ?: getFileName(uri)
        r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name!!)

        // When downloading music and videos they will be listed in the player
        // (Seems to be available since Honeycomb only)
        r.allowScanningByMediaScanner()

        // Notify user when download is completed
        // (Seems to be available since Honeycomb only)
        r.setNotificationVisibility(AndroidDownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)

        // Start download
        val dm = mContext!!.getSystemService(Context.DOWNLOAD_SERVICE) as AndroidDownloadManager
        dm.enqueue(r)

        Toast.makeText(mContext!!, "Starting download: $name", Toast.LENGTH_LONG).show()
    }

    private fun getFileName(uri: Uri): String? {
        var result: String? = null
        if (uri.scheme!!.equals("content")) {
            val cursor: Cursor? = mContext!!.contentResolver.query(uri, null, null, null, null)
            try {
                if (cursor != null && cursor.moveToFirst()) {
                    val columnIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (columnIndex != -1) {
                        result = cursor.getString(columnIndex)
                    }
                }
            } finally {
                cursor?.close()
            }
        }
        if (result == null) {
            val path = uri.path!!
            val cut = path.lastIndexOf('/')
            if (cut != -1) {
                result = path.substring(cut + 1)
            } else {
                result = path
            }
        }
        return result
    }

    fun interface GetFileInfoListener {
        fun onTaskCompleted(result: String?)
    }

    internal open class GetFileInfo(private val mListener: GetFileInfoListener?) : AsyncTask<String?, Int?, String?>() {

        protected override fun doInBackground(vararg urls: String?): String? {
            var filename: String? = null
            try {
                val url = URL(urls[0])
                val conn = url.openConnection() as HttpURLConnection
                conn.connect()
                conn.setInstanceFollowRedirects(false)

                val depo = conn.getHeaderField("Content-Disposition")

                if (depo != null)
                    filename = depo.replaceFirst("(?i)^.*filename=\"?([^\"]+)\"?.*\$".toRegex(), "\$1")
                else
                    filename = URLUtil.guessFileName(urls[0], null, null)
            } catch (e1: MalformedURLException) {
                e1.printStackTrace()
            } catch (e: IOException) {
            }
            return filename
        }

        protected override fun onPreExecute() {
            super.onPreExecute()
        }

        protected override fun onPostExecute(result: String?) {
            super.onPostExecute(result)
            mListener?.onTaskCompleted(result)
        }
    }
}
