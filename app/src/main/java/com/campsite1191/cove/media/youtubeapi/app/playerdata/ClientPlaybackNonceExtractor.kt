package com.campsite1191.cove.media.youtubeapi.app.playerdata

import com.campsite1191.cove.media.googlecommon.common.js.V8Runtime
import com.campsite1191.cove.util.helpers.Helpers

internal object ClientPlaybackNonceExtractor {
    private const val FUNCTION_RANDOM_BYTES: String =
        "var window={};window.crypto={getRandomValues:function(arr){for(var i=0;i<arr.length;i++){arr[i]=Math.floor(Math.random()*Math.floor(Math.pow(2,8*arr.BYTES_PER_ELEMENT)))}}};"

    /**
     * Return Client Playback Nonce (CPN) function that used in tracking as string.<br/>
     * A nonce is a unique value chosen by an entity in a protocol, and it is used to protect that entity against attacks which fall under the very large umbrella of "replay".<br/>
     * Used with History and other stuff.<br/>
     * Note: [\S\s]* - match any char (including new lines) after getRandomValues<br/>
     * Player url example: <b>https://www.youtube.com/s/player/e49bfb00/tv-player-ias.vflset/tv-player-ias.js</b>
     */
    private val mClientPlaybackNonceFunctionV1 = Regex(
        ";function [$\\w]+\\([\\w]?\\)\\{if\\(window\\.crypto&&window\\.crypto\\.getRandomValues[\\S\\s]*?" +
            "function [$\\w]+\\(\\)\\{for\\(var .*[\\w]\\.push\\(\".*\"\\.charAt\\(.*\\)\\);return [\\w]\\.join\\(\"\"\\)\\}"
    )

    /**
     * Return Client Playback Nonce (CPN) function that used in tracking as string.<br/>
     * A nonce is a unique value chosen by an entity in a protocol, and it is used to protect that entity against attacks which fall under the very large umbrella of "replay".<br/>
     * Used with History and other stuff.<br/>
     * Note: [\S\s]* - match any char (including new lines) after getRandomValues<br/>
     * Player url example: <b>https://www.youtube.com/s/player/e49bfb00/tv-player-ias.vflset/tv-player-ias.js</b>
     */
    private val mClientPlaybackNonceFunctionV2 = Regex(
        "function [$\\w]+\\([\\w]?\\)\\{if\\(window\\.crypto&&window\\.crypto\\.getRandomValues[\\S\\s]*?" +
            "function [$\\w]+\\([\\w]?\\)\\{.*for\\(\\w+ .*[\\w]\\.push\\(\".*\"\\.charAt\\(.*\\)\\);return [\\w]\\.join\\(\"\"\\)\\}"
    )
    private val SIGNATURE_CLIENT_PLAYBACK_NONCE_V1 = Regex("function [$\\w]+\\(\\)")
    private val SIGNATURE_CLIENT_PLAYBACK_NONCE_V2 = Regex("(function [$\\w]+\\(([\\w])\\)[\\S\\s]*)(function [$\\w]+\\([\\w]\\))([\\S\\s]*)")

    fun extractClientPlaybackNonceCode(jsCode: String): String? = extractRawClientPlaybackNonceFunction(jsCode)?.let { "${FUNCTION_RANDOM_BYTES}${it}getClientPlaybackNonce();" }

    fun createClientPlaybackNonce(clientPlaybackNonceCode: String): String? = V8Runtime.instance().evaluate(clientPlaybackNonceCode)

    private fun extractRawClientPlaybackNonceFunction(jsCode: String): String? {
        val matchV2 = mClientPlaybackNonceFunctionV2.find(jsCode)

        if (matchV2 != null) {
            return Helpers.replace(
                matchV2.value,
                SIGNATURE_CLIENT_PLAYBACK_NONCE_V2,
                "$1function getCPN($2)$4function getClientPlaybackNonce(){return getCPN(16)}"
            )
        }

        val matchV1 = mClientPlaybackNonceFunctionV1.find(jsCode)

        if (matchV1 != null) {
            return Helpers.replace(matchV1.value, SIGNATURE_CLIENT_PLAYBACK_NONCE_V1, "function getClientPlaybackNonce()")
        }

        return null
    }
}
