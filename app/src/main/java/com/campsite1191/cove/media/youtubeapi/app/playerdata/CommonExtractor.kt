package com.campsite1191.cove.media.youtubeapi.app.playerdata

import android.util.Log
import com.campsite1191.cove.media.googlecommon.common.js.JSInterpret
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal object CommonExtractor {
    private val TAG = CommonExtractor::class.java.simpleName
    private val mGlobalVarPattern = Regex(
        """(?x)
            (["'])use\s+strict\1;\s*
            (
                var\s+([a-zA-Z0-9_$]+)\s*=\s*
                (
                    (["'])(?:(?!\5).|\\.)+\5
                    \.split\((["'])(?:(?!\6).)+\6\)
                    |\[\s*(?:(["'])(?:(?!\7).|\\.)*\7\s*,?\s*)+\]
                )
            )[;,]
        """,
        RegexOption.COMMENTS
    )

    /**
     * Used in get_video_info
     */
    private val mSignatureTimestamp = Regex("signatureTimestamp:(\\d+)")

    fun extractPlayerJsGlobalVar(jsCode: String): Triple<String?, String?, String?> {
        val match = mGlobalVarPattern.find(jsCode)

        return if (match != null) {
            val varCode = match.groups[2]?.value // full expression. E.g. var tmp = "hello";
            val varName = match.groups[3]?.value // assigned var name. E.g. tmp
            val varValue = match.groups[4]?.value // right side of assignment. E.g. "hello"
            Triple(varCode, varName, varValue)
        } else {
            Log.d(TAG, "No global array variable found in player JS")
            Triple(null, null, null)
        }
    }

    fun interpretPlayerJsGlobalVar(globalVarData: Triple<String?, String?, String?>): Triple<String?, List<String>?, String?> {
        val (_, varName, varValue) = globalVarData

        val globalList = varValue?.let { JSInterpret.interpretExpression(it) }

        var varCode: String? = null

        if (varName != null && globalList != null) {
            Log.d(TAG, "Creating global array variable \"$varName\"")
            varCode = "var $varName=${Json.encodeToString(globalList)}"
        }

        return Triple(varName, globalList, varCode)
    }

    fun extractSignatureTimestamp(jsCode: String): String? = mSignatureTimestamp.find(jsCode)?.groups?.get(1)?.value
}
