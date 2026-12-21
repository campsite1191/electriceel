package com.campsite1191.cove.smartyoutubetv2.common.prefs

import android.annotation.SuppressLint
import android.content.Context
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AppPrefs.ProfileChangeListener
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataChangeBase
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData

/**
 * The content hidden in the sections (Shorts, watched, upcoming, mixes, non-gaming videos of Gaming) and the Shorts and watched
 * quick toggles.<br></br>
 * Hidden streams moved to Streamed or Live (see AppPrefs.migrateHiddenStreams).<br></br>
 * The Home categories checked before they could be marked stay here: they're hidden until their filter is set (see CategoryFilterData).<br></br>
 * The ones in use stay in MediaServiceData: the shared modules hide the content by them.
 * This keeps a copy per account and puts the account's into MediaServiceData when the account changes.
 */
class HideContentData private constructor(context: Context) : DataChangeBase(), ProfileChangeListener {
    private val appPrefs: AppPrefs = AppPrefs.instance(context)

    init {
        // They were for all the accounts before: each account that has been used keeps them. Empty once that's done.
        if (appPrefs.getData(HIDE_CONTENT_DATA) == null) {
            appPrefs.setData(HIDE_CONTENT_DATA, currentData)
        }

        appPrefs.migrateToProfileData(HIDE_CONTENT_DATA)

        // The values just copied from the ones for all the accounts may have them
        val migrated = appPrefs.migrateHiddenStreams()

        if (migrated.isNotEmpty()) {
            appPrefs.onProfileDataSynced(migrated)
        }

        // E.g. copied from the profile the account shared since the last start (see AppPrefs.copySharedProfiles)
        restoreState()

        appPrefs.addListener(this)
    }

    fun setContentHidden(content: Int, hide: Boolean) {
        MediaServiceData.instance().setContentHidden(content, hide)
        persistState()
    }

    fun setShortsQuickToggleEnabled(enable: Boolean) {
        MediaServiceData.instance().setShortsQuickToggleEnabled(enable)
        persistState()
    }

    fun setShortsQuickToggleHiding(hide: Boolean) {
        MediaServiceData.instance().setShortsQuickToggleHiding(hide)
        persistState()
    }

    fun setWatchedQuickToggleEnabled(enable: Boolean) {
        MediaServiceData.instance().setWatchedQuickToggleEnabled(enable)
        persistState()
    }

    fun setWatchedQuickToggleHiding(hide: Boolean) {
        MediaServiceData.instance().setWatchedQuickToggleHiding(hide)
        persistState()
    }

    /**
     * The account (or the per account switch) has changed: its hidden content and quick toggles are the ones in use now
     */
    override fun onProfileChanged() {
        restoreState()
        onDataChange()
    }

    override fun onProfileDataSynced(keys: Set<String>) {
        if (keys.contains(HIDE_CONTENT_DATA)) {
            onProfileChanged()
        }
    }

    private fun restoreState() {
        val split = Helpers.splitData(appPrefs.getProfileData(HIDE_CONTENT_DATA))
        val hiddenContent = Helpers.parseInt(split, 0, MediaServiceData.CONTENT_HIDDEN_DEFAULT)
        val isShortsQuickToggleEnabled = Helpers.parseBoolean(split, 1, false)
        val isShortsQuickToggleHiding = Helpers.parseBoolean(split, 2, false)
        val isWatchedQuickToggleEnabled = Helpers.parseBoolean(split, 3, false)
        val isWatchedQuickToggleHiding = Helpers.parseBoolean(split, 4, false)
        val data = MediaServiceData.instance()

        if (data.getHiddenContentInSettings() != hiddenContent) {
            data.setHiddenContentInSettings(hiddenContent)
        }

        if (data.isShortsQuickToggleEnabled() != isShortsQuickToggleEnabled) {
            data.setShortsQuickToggleEnabled(isShortsQuickToggleEnabled)
        }

        if (data.isShortsQuickToggleHiding() != isShortsQuickToggleHiding) {
            data.setShortsQuickToggleHiding(isShortsQuickToggleHiding)
        }

        if (data.isWatchedQuickToggleEnabled() != isWatchedQuickToggleEnabled) {
            data.setWatchedQuickToggleEnabled(isWatchedQuickToggleEnabled)
        }

        if (data.isWatchedQuickToggleHiding() != isWatchedQuickToggleHiding) {
            data.setWatchedQuickToggleHiding(isWatchedQuickToggleHiding)
        }
    }

    private fun persistState() {
        appPrefs.setProfileData(HIDE_CONTENT_DATA, currentData)
        onDataChange()
    }

    companion object {
        @JvmField
        val HIDE_CONTENT_DATA = "hide_content_data"

        @SuppressLint("StaticFieldLeak")
        private var instance: HideContentData? = null

        @JvmStatic
        fun instance(context: Context?): HideContentData =
            instance ?: HideContentData(checkNotNull(context).applicationContext).also { instance = it }

        /**
         * The saved values without hidden streams in Subscriptions (see AppPrefs.migrateHiddenStreams)
         *
         * @return the new values or null when they weren't hidden
         */
        @JvmStatic
        fun removeHiddenStreams(data: String?): String? {
            val split = Helpers.splitData(data) ?: return null
            val hiddenContent = Helpers.parseInt(split, 0, MediaServiceData.CONTENT_HIDDEN_DEFAULT)

            if ((hiddenContent and MediaServiceData.CONTENT_STREAMS_SUBSCRIPTIONS) == 0) {
                return null
            }

            split[0] = (hiddenContent and MediaServiceData.CONTENT_STREAMS_SUBSCRIPTIONS.inv()).toString()

            return Helpers.mergeData(*split)
        }

        private val currentData: String
            get() {
                val data = MediaServiceData.instance()

                return Helpers.mergeData(
                    data.getHiddenContentInSettings(), data.isShortsQuickToggleEnabled(), data.isShortsQuickToggleHiding(),
                    data.isWatchedQuickToggleEnabled(), data.isWatchedQuickToggleHiding()
                )
            }

        /**
         * The next instance reads the saved values again. This one stops putting them in MediaServiceData, which the other tests use too.
         */
        @JvmStatic
        fun resetInstanceForTesting() {
            val current = instance
            if (current != null) {
                current.appPrefs.removeListener(current)
            }

            instance = null
        }
    }
}
