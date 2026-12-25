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
    private var playerUrlValue: String? = null

    /**
     * Url for m=base script<br></br>
     * Which contains client_secret and client_id constants<br></br>
     * Path example: <b>/s/_/kabuki/_/js/k=kabuki.base.en_US.8vees7yb36s.O/am=RAQAmAAQ/d=1/rs=ANjRhVmalTy3cHtUi1JaaLqkXmz43jeSJw/m=base</b>
     */
    private var clientUrlValue: String? = null

    /**
     * E.g. Cgs5azZUVjRoazRuNCiY8s6GBg%3D%3D
     */
    private var visitorDataValue: String? = null

    /**
     * The TV poToken is bound to this id. E.g. wpeaWfYpTp8=
     */
    private var livingRoomPoTokenIdValue: String? = null

    open val livingRoomPoTokenIdProp: String? get() = livingRoomPoTokenIdValue?.replace("\\u003d", "=")

    open val playerUrlProp: String? get() = ServiceHelper.tidyUrl(playerUrlValue)

    open val clientUrlProp: String? get() = ServiceHelper.tidyUrl(clientUrlValue)

    open val visitorDataProp: String? get() = visitorDataValue

    internal fun applyRegExp(content: String): Boolean {
        val values = RegExpText(content)
        playerUrlValue = values.firstOf("\"player_url\":\"(.*?)\"")
        clientUrlValue = values.firstOf(
            "id=\"base-js\" src=\"(.*?)\"",
            "\\.src = '(.*?m=base)'", // Cobalt path
            "\\.src = '(.*?)'; .\\.id = 'base-js'" // New Cobalt path
        )
        visitorDataValue = values.firstOf("\"visitorData\":\"(.*?)\"")
        livingRoomPoTokenIdValue = values.firstOf("\"LIVING_ROOM_PO_TOKEN_ID\":\"(.*?)\"")

        return listOf(playerUrlValue, clientUrlValue, visitorDataValue, livingRoomPoTokenIdValue).any { it != null }
    }

    override fun equals(obj: Any?): Boolean {
        if (obj is AppInfo) {
            return Helpers.equals(playerUrlProp, obj.playerUrlProp) &&
                Helpers.equals(clientUrlProp, obj.clientUrlProp) &&
                Helpers.equals(visitorDataProp, obj.visitorDataProp) &&
                Helpers.equals(livingRoomPoTokenIdProp, obj.livingRoomPoTokenIdProp)
        }

        return super.equals(obj)
    }
}
