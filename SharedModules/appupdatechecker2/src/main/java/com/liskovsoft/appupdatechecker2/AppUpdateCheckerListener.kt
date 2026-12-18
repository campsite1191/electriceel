package com.liskovsoft.appupdatechecker2

interface AppUpdateCheckerListener {
    companion object {
        const val UPDATE_CHECK_DISABLED = "Update check disabled"
        const val LATEST_VERSION = "Latest version"
    }

    /**
     * Callback fired when update is found and apk is downloaded and ready to install.
     * @param changelog items what is changed: of every version newer than the installed one, in one list
     */
    fun onUpdateFound(versionName: String?, changelog: List<String>?, apkPath: String?)

    /**
     * The one the checker calls: {@link #onUpdateFound(String, List, String)} with each version's changes apart as well. A listener
     * that doesn't override it gets the changes in one list only.
     * @param changelogByVersion the changes of {@code changelog}, each version's under its name, the newest first (a version
     *                           without changes isn't in it)
     */
    @JvmSuppressWildcards
    fun onUpdateFound(
        versionName: String?,
        changelog: List<String>?,
        changelogByVersion: Map<String, List<String>>?,
        apkPath: String?,
    ) {
        onUpdateFound(versionName, changelog, apkPath)
    }

    fun onUpdateError(error: Exception?)
}
