package com.liskovsoft.appupdatechecker2.core

import android.net.Uri

interface AppVersionCheckerListener {
    /**
     * @param changelog the changes of every version newer than the installed one in one list, the newest version's first
     * @param changelogByVersion the same changes, each version's apart under its name, the newest first
     */
    fun onChangelogReceived(
        isLatestVersion: Boolean,
        latestVersionName: String?,
        latestVersionNumber: Int,
        changelog: List<String>?,
        changelogByVersion: Map<String, List<String>>?,
        downloadUris: Array<Uri?>?,
    )

    fun onCheckError(e: Exception?)
    fun processDownloadUrls(downloadUrls: Array<Uri?>?)
}
