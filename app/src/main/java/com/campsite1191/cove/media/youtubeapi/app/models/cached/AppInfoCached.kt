package com.campsite1191.cove.media.youtubeapi.app.models.cached

import com.campsite1191.cove.media.youtubeapi.app.models.AppInfo
import com.campsite1191.cove.util.helpers.Helpers

class AppInfoCached private constructor(
    private val playerUrlValue: String?,
    private val clientUrlValue: String?,
    private val visitorDataValue: String?,
    private val livingRoomPoTokenIdValue: String?
) : AppInfo() {
    override fun toString(): String = Helpers.merge(DELIM, playerUrlValue, clientUrlValue, visitorDataValue, livingRoomPoTokenIdValue)

    override val playerUrlProp: String? get() = playerUrlValue

    override val clientUrlProp: String? get() = clientUrlValue

    override val visitorDataProp: String? get() = visitorDataValue

    override val livingRoomPoTokenIdProp: String? get() = livingRoomPoTokenIdValue

    fun validate(): Boolean = playerUrlValue != null && clientUrlValue != null && visitorDataValue != null && livingRoomPoTokenIdValue != null

    companion object {
        private const val DELIM = "%aic%"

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

        fun from(appInfo: AppInfo?): AppInfoCached? {
            if (appInfo == null) {
                return null
            }

            return AppInfoCached(
                appInfo.playerUrlProp,
                appInfo.clientUrlProp,
                appInfo.visitorDataProp,
                appInfo.livingRoomPoTokenIdProp
            )
        }
    }
}
