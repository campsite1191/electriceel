package com.campsite1191.cove.media.youtubeapi.app.models

import com.campsite1191.cove.media.googlecommon.common.converters.regexp.RegExpText
import com.campsite1191.cove.util.helpers.Helpers
import java.util.regex.Pattern

/**
 * Parser for https://www.youtube.com/s/player/11aba956/tv-player-ias.vflset/tv-player-ias.js
 */
open class PlayerData {
    // Begin ClientPlaybackNonceFunction

    /**
     * Return Client Playback Nonce (CPN) function that used in tracking as string.<br></br>
     * A nonce is a unique value chosen by an entity in a protocol, and it is used to protect that entity against attacks which fall under the very large umbrella of "replay".<br></br>
     * Used with History and other stuff.<br></br>
     * Note: [\S\s]* - match any char (including new lines) after getRandomValues<br></br>
     * Player url example: <b>https://www.youtube.com/s/player/e49bfb00/tv-player-ias.vflset/tv-player-ias.js</b>
     */
    private var mClientPlaybackNonceFunctionV1: String? = null

    /**
     * Return Client Playback Nonce (CPN) function that used in tracking as string.<br></br>
     * A nonce is a unique value chosen by an entity in a protocol, and it is used to protect that entity against attacks which fall under the very large umbrella of "replay".<br></br>
     * Used with History and other stuff.<br></br>
     * Note: [\S\s]* - match any char (including new lines) after getRandomValues<br></br>
     * Player url example: <b>https://www.youtube.com/s/player/e49bfb00/tv-player-ias.vflset/tv-player-ias.js</b>
     */
    private var mClientPlaybackNonceFunctionV2: String? = null

    open fun getClientPlaybackNonceFunction(): String? {
        val cpn = getRawClientPlaybackNonceFunction()

        return if (cpn != null) FUNCTION_RANDOM_BYTES + cpn + "getClientPlaybackNonce();" else null
    }

    open fun getRawClientPlaybackNonceFunction(): String? {
        var cpn = getClientPlaybackNonceFunctionV2()

        if (cpn == null) {
            cpn = getClientPlaybackNonceFunctionV1()
        }

        return cpn
    }

    private fun getClientPlaybackNonceFunctionV1(): String? {
        return Helpers.replace(mClientPlaybackNonceFunctionV1, SIGNATURE_CLIENT_PLAYBACK_NONCE_V1, "function getClientPlaybackNonce()")
    }

    private fun getClientPlaybackNonceFunctionV2(): String? {
        return Helpers.replace(
            mClientPlaybackNonceFunctionV2, SIGNATURE_CLIENT_PLAYBACK_NONCE_V2,
            "\$1function getCPN(\$2)\$4function getClientPlaybackNonce(){return getCPN(16)}"
        )
    }

    // End ClientPlaybackNonceFunction

    // Begin DecipherFunction

    /**
     * Return JS decipher function as string.<br></br>
     * Used when deciphering music items.<br></br>
     * Player url example: <b>https://www.youtube.com/s/player/e49bfb00/tv-player-ias.vflset/tv-player-ias.js</b>
     */
    private var mDecipherFunction: String? = null

    private var mDecipherFunctionPart1: String? = null

    private var mDecipherFunctionPart2: String? = null

    open fun getDecipherFunction(): String? {
        var deFunc: String? = null

        val decipherFunction = mDecipherFunction
        val decipherFunctionPart1 = mDecipherFunctionPart1
        val decipherFunctionPart2 = mDecipherFunctionPart2

        if (decipherFunction != null) {
            deFunc = Helpers.replace(decipherFunction, SIGNATURE_DECIPHER, "function decipherSignature(\$1)")
        } else if (decipherFunctionPart1 != null && decipherFunctionPart2 != null) {
            deFunc = Helpers.replace(decipherFunctionPart1, SIGNATURE_DECIPHER, "function decipherSignature(\$1)") + ";" + decipherFunctionPart2
        }

        return deFunc
    }

    // End DecipherFunction

    // Begin SignatureTimestamp

    private var mSignatureTimestamp: String? = null

    open fun getSignatureTimestamp(): String? {
        return mSignatureTimestamp
    }

    // End SignatureTimestamp

    internal fun applyRegExp(content: String): Boolean {
        val values = RegExpText(content)
        mClientPlaybackNonceFunctionV1 = values.firstOf(
            ";function [$\\w]+\\([\\w]?\\)\\{if\\(window\\.crypto&&window\\.crypto\\.getRandomValues[\\S\\s]*?" +
                "function [$\\w]+\\(\\)\\{for\\(var .*[\\w]\\.push\\(\".*\"\\.charAt\\(.*\\)\\);return [\\w]\\.join\\(\"\"\\)\\}"
        )
        mClientPlaybackNonceFunctionV2 = values.firstOf(
            "function [$\\w]+\\([\\w]?\\)\\{if\\(window\\.crypto&&window\\.crypto\\.getRandomValues[\\S\\s]*?" +
                "function [$\\w]+\\([\\w]?\\)\\{.*for\\(\\w+ .*[\\w]\\.push\\(\".*\"\\.charAt\\(.*\\)\\);return [\\w]\\.join\\(\"\"\\)\\}"
        )
        mDecipherFunction = values.firstOf(
            ";\\w+ [$\\w]+=\\{[\\S\\s]{10,200}?[\\w]\\.reverse\\(\\)[\\S\\s]*?function [$\\w]+\\([\\w]\\)\\{.*[\\w]\\.split\\(\"\"\\).*;return [\\w]\\.join\\(\"\"\\)\\}",
        )
        mDecipherFunctionPart1 = values.firstOf(
            ";\\w+ [$\\w]+=\\{[\\S\\s]{10,200}?[\\w]\\.reverse\\(\\)[\\S\\s]*?function [$\\w]+\\([\\w]\\)\\{.*[\\w]\\.split\\(.+\\).*;return [\\w]\\.join\\([$\\w]+\\[\\d+\\]\\)\\}",
        )
        mDecipherFunctionPart2 = values.firstOf(
            "'use strict';(var [$\\w]+=[.\\S\\s]+?\\.split\\(.+?\\);)",
        )
        mSignatureTimestamp = values.firstOf("signatureTimestamp:(\\d+)")

        // The first field was optional, so the old reflective parser always produced an instance.
        return true
    }

    companion object {
        private const val FUNCTION_RANDOM_BYTES =
            "var window={};window.crypto={getRandomValues:function(arr){for(var i=0;i<arr.length;i++){arr[i]=Math.floor(Math.random()*Math.floor(Math.pow(2,8*arr.BYTES_PER_ELEMENT)))}}};"

        private val SIGNATURE_CLIENT_PLAYBACK_NONCE_V1: Pattern = Pattern.compile("function [$\\w]+\\(\\)")
        private val SIGNATURE_CLIENT_PLAYBACK_NONCE_V2: Pattern =
            Pattern.compile("(function [$\\w]+\\(([\\w])\\)[\\S\\s]*)(function [$\\w]+\\([\\w]\\))([\\S\\s]*)")

        private val SIGNATURE_DECIPHER: Pattern = Pattern.compile("function [$\\w]+\\(([\\w])\\)")
    }
}
