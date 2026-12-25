package com.campsite1191.cove.media.youtubeapi.app.models

import com.campsite1191.cove.media.googlecommon.common.converters.regexp.RegExpText
import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/**
 * Parser for https://www.youtube.com/tv_config?action_get_config=true&client=lb4&theme=cl<br></br>
 * Same endpoint the official TV app queries on startup. Commonly points to the
 * TCL player (<b>tv-player-*-tcl.vflset/tv-player-*-tcl.js</b>).
 */
class TvConfig {
    /**
     * Path example: <b>/s/player/000000/tv-player-ias-tcl.vflset/tv-player-ias-tcl.js</b>
     */
    private var jsUrlValue: String? = null

    /**
     * BotGuard request key of the living room (TV) client. Differs from the web one.
     */
    private var challengeRequestKeyValue: String? = null

    /**
     * Escaped JSON of the ready to use BotGuard challenge (contains <b>bgChallenge</b> object).
     */
    private var challengeRawValue: String? = null

    internal fun applyRegExp(content: String): Boolean {
        val values = RegExpText(content)
        jsUrlValue = values.firstOf("\"WEB_PLAYER_CONTEXT_CONFIG_ID_LIVING_ROOM_WATCH\":\\{.*?\"jsUrl\":\"(.*?)\"")
        challengeRequestKeyValue = values.firstOf("\"challengeRequestKey\":\"(.*?)\"")
        challengeRawValue = values.firstOf("\"challengeParams\":\\{\"R\":\"(.*?[^\\\\])\",\"T\"")

        return listOf(jsUrlValue, challengeRequestKeyValue, challengeRawValue).any { it != null }
    }

    val jsUrl: String? get() = ServiceHelper.tidyUrl(jsUrlValue)

    val challengeRequestKey: String? get() = challengeRequestKeyValue

    /**
     * @return unescaped challenge JSON or null
     */
    val challengeValue: String? get() {
        val challengeRaw = challengeRawValue ?: return null

        return runCatching {
            val root = Json.parseToJsonElement("{\"challenge\":\"" + challengeRaw + "\"}").jsonObject
            (root["challenge"] as? JsonPrimitive)?.content
        }.getOrNull()
    }

    companion object {
        /**
         * Whether the player url is the TCL one (different n-function code shape
         * than the regular web/TV player).
         */
        fun isTclPlayerUrl(playerUrl: String?): Boolean = playerUrl != null && playerUrl.contains("-tcl.js")
    }
}
