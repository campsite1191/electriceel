package com.campsite1191.cove.media.youtubeapi.app.models

import com.campsite1191.cove.media.googlecommon.common.converters.regexp.RegExpText
import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import com.campsite1191.cove.util.helpers.Helpers

/**
 * Parser for https://www.youtube.com/tv
 */
open class AppInfo {
    /**
     * Return JS decipher function as string<br></br>
     * Path example: <b>/s/player/e49bfb00/tv-player-ias.vflset/tv-player-ias.js</b>
     */
    private var mPlayerUrl: String? = null

    /**
     * Url for m=base script<br></br>
     * Which contains client_secret and client_id constants<br></br>
     * Path example: <b>/s/_/kabuki/_/js/k=kabuki.base.en_US.8vees7yb36s.O/am=RAQAmAAQ/d=1/rs=ANjRhVmalTy3cHtUi1JaaLqkXmz43jeSJw/m=base</b>
     */
    private var mClientUrl: String? = null

    /**
     * E.g. Cgs5azZUVjRoazRuNCiY8s6GBg%3D%3D
     */
    private var mVisitorData: String? = null

    /**
     * The TV poToken is bound to this id. E.g. wpeaWfYpTp8=
     */
    private var mLivingRoomPoTokenId: String? = null

    open fun getLivingRoomPoTokenId(): String? {
        return mLivingRoomPoTokenId?.replace("\\u003d", "=")
    }

    open fun getPlayerUrl(): String? {
        return ServiceHelper.tidyUrl(mPlayerUrl)
    }

    open fun getClientUrl(): String? {
        return ServiceHelper.tidyUrl(mClientUrl)
    }

    open fun getVisitorData(): String? {
        return mVisitorData
    }

    internal fun applyRegExp(content: String): Boolean {
        val values = RegExpText(content)
        mPlayerUrl = values.firstOf("\"player_url\":\"(.*?)\"")
        mClientUrl = values.firstOf(
            "id=\"base-js\" src=\"(.*?)\"",
            "\\.src = '(.*?m=base)'", // Cobalt path
            "\\.src = '(.*?)'; .\\.id = 'base-js'" // New Cobalt path
        )
        mVisitorData = values.firstOf("\"visitorData\":\"(.*?)\"")
        mLivingRoomPoTokenId = values.firstOf("\"LIVING_ROOM_PO_TOKEN_ID\":\"(.*?)\"")

        return listOf(mPlayerUrl, mClientUrl, mVisitorData, mLivingRoomPoTokenId).any { it != null }
    }

    override fun equals(obj: Any?): Boolean {
        if (obj is AppInfo) {
            return Helpers.equals(getPlayerUrl(), obj.getPlayerUrl()) &&
                Helpers.equals(getClientUrl(), obj.getClientUrl()) &&
                Helpers.equals(getVisitorData(), obj.getVisitorData()) &&
                Helpers.equals(getLivingRoomPoTokenId(), obj.getLivingRoomPoTokenId())
        }

        return super.equals(obj)
    }
}
