package com.campsite1191.cove.media.youtubeapi.app.models

import com.grack.nanojson.JsonParser
import com.grack.nanojson.JsonParserException
import com.campsite1191.cove.media.googlecommon.common.converters.regexp.RegExpText
import com.campsite1191.cove.media.googlecommon.common.helpers.ServiceHelper

/**
 * Parser for https://www.youtube.com/tv_config?action_get_config=true&client=lb4&theme=cl<br></br>
 * Same endpoint the official TV app queries on startup. Commonly points to the
 * TCL player (<b>tv-player-*-tcl.vflset/tv-player-*-tcl.js</b>).
 */
class TvConfig {
    /**
     * Path example: <b>/s/player/000000/tv-player-ias-tcl.vflset/tv-player-ias-tcl.js</b>
     */
    private var mJsUrl: String? = null

    /**
     * BotGuard request key of the living room (TV) client. Differs from the web one.
     */
    private var mChallengeRequestKey: String? = null

    /**
     * Escaped JSON of the ready to use BotGuard challenge (contains <b>bgChallenge</b> object).
     */
    private var mChallengeRaw: String? = null

    internal fun applyRegExp(content: String): Boolean {
        val values = RegExpText(content)
        mJsUrl = values.firstOf("\"WEB_PLAYER_CONTEXT_CONFIG_ID_LIVING_ROOM_WATCH\":\\{.*?\"jsUrl\":\"(.*?)\"")
        mChallengeRequestKey = values.firstOf("\"challengeRequestKey\":\"(.*?)\"")
        mChallengeRaw = values.firstOf("\"challengeParams\":\\{\"R\":\"(.*?[^\\\\])\",\"T\"")

        return listOf(mJsUrl, mChallengeRequestKey, mChallengeRaw).any { it != null }
    }

    fun getJsUrl(): String? {
        return ServiceHelper.tidyUrl(mJsUrl)
    }

    fun getChallengeRequestKey(): String? {
        return mChallengeRequestKey
    }

    /**
     * @return unescaped challenge JSON or null
     */
    fun getChallenge(): String? {
        val challengeRaw = mChallengeRaw ?: return null

        try {
            return JsonParser.`object`().from("{\"challenge\":\"" + challengeRaw + "\"}").getString("challenge")
        } catch (e: JsonParserException) {
            return null
        }
    }

    companion object {
        /**
         * Whether the player url is the TCL one (different n-function code shape
         * than the regular web/TV player).
         */
        @JvmStatic
        fun isTclPlayerUrl(playerUrl: String?): Boolean {
            return playerUrl != null && playerUrl.contains("-tcl.js")
        }
    }
}
