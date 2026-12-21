package com.campsite1191.cove.media.youtubeapi.app.models.cached

import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.media.youtubeapi.app.models.AppInfo

class AppInfoCached private constructor(
    private val mPlayerUrl: String?,
    private val mClientUrl: String?,
    private val mVisitorData: String?,
    private val mLivingRoomPoTokenId: String?,
) : AppInfo() {
    override fun toString(): String {
        return Helpers.merge(DELIM, mPlayerUrl, mClientUrl, mVisitorData, mLivingRoomPoTokenId)
    }

    override fun getPlayerUrl(): String? = mPlayerUrl

    override fun getClientUrl(): String? = mClientUrl

    override fun getVisitorData(): String? = mVisitorData

    override fun getLivingRoomPoTokenId(): String? = mLivingRoomPoTokenId

    fun validate(): Boolean {
        return mPlayerUrl != null && mClientUrl != null && mVisitorData != null && mLivingRoomPoTokenId != null
    }

    companion object {
        private const val DELIM = "%aic%"

        @JvmStatic
        fun fromString(spec: String?): AppInfoCached? {
            if (spec == null) {
                return null
            }

            val split = Helpers.split(spec, DELIM)

            val playerUrl = Helpers.parseStr(split, 0)
            val clientUrl = Helpers.parseStr(split, 1)
            val visitorData = Helpers.parseStr(split, 2)
            val livingRoomPoTokenId = Helpers.parseStr(split, 3)

            return AppInfoCached(playerUrl, clientUrl, visitorData, livingRoomPoTokenId)
        }

        @JvmStatic
        fun from(appInfo: AppInfo?): AppInfoCached? {
            if (appInfo == null) {
                return null
            }

            return AppInfoCached(
                appInfo.getPlayerUrl(), appInfo.getClientUrl(), appInfo.getVisitorData(), appInfo.getLivingRoomPoTokenId()
            )
        }
    }
}
