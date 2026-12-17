package com.liskovsoft.appupdatechecker2.core

interface AppDownloaderListener {
    fun onApkDownloaded(path: String?)
    fun onDownloadError(e: Exception?)
}
