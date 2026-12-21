package com.campsite1191.cove.media.youtubeapi.app.potoken

import android.util.Base64
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray

internal class Challenge {
    data class Result(val messageId: String?,
                      val interpreterJavascript: InterpreterJavascript?,
                      val interpreterHash: String?,
                      val program: String?,
                      val globalName: String?,
                      val clientExperimentsStateBlob: String?) {
        data class InterpreterJavascript(val privateDoNotAccessOrElseSafeScriptWrappedValue: String?)
    }
    data class Data(val messageId: String?,
                    val wrappedScript: List<String?>?,
                    val unknown1: String?,
                    val interpreterHash: String?,
                    val program: String?,
                    val globalName: String?,
                    val unknown2: String?,
                    val clientExperimentsStateBlob: String?)

    fun create(bgConfig: BotGuardConfig, interpreterHash: String? = null): Result? {
        val requestKey = bgConfig.requestKey
        val payload = listOfNotNull(requestKey, interpreterHash)
        val wrapper = bgConfig.api.createChallenge(Json.encodeToString(payload))

        val result = RetrofitHelper.get(wrapper) ?: return null

        return parseChallengeData(result)
    }

    private fun parseChallengeData(rawData: List<String?>): Result {
        var challengeData: Data? = null

        if (rawData.getOrNull(1)?.isNotEmpty() == true) {
            val descrambled = descramble(rawData[1]!!)
            val jsonElements = Json.parseToJsonElement(descrambled!!).jsonArray

            challengeData = Data(
                jsonElements.getOrNull(0).asStringOrNull(),
                (jsonElements.getOrNull(1) as? JsonArray)?.map { it.asStringOrNull() },
                null,
                jsonElements.getOrNull(3).asStringOrNull(),
                jsonElements.getOrNull(4).asStringOrNull(),
                jsonElements.getOrNull(5).asStringOrNull(),
                null,
                jsonElements.getOrNull(7).asStringOrNull(),
            )
        } else if (rawData.getOrNull(0)?.isNotEmpty() == true) {
            TODO("Not yet implemented")
            // challengeData = rawData[0];
        }

        val privateDoNotAccessOrElseSafeScriptWrappedValue = challengeData?.wrappedScript?.firstNotNullOfOrNull { it }

        return Result(
            challengeData?.messageId,
            Result.InterpreterJavascript(privateDoNotAccessOrElseSafeScriptWrappedValue),
            challengeData?.interpreterHash,
            challengeData?.program,
            challengeData?.globalName,
            challengeData?.clientExperimentsStateBlob
        )
    }

    /** Gson's `asString`, but null for a missing element, JSON null or a non-primitive. */
    private fun JsonElement?.asStringOrNull(): String? = (this as? JsonPrimitive)?.contentOrNull

    /**
     * Descrambles the given challenge data.
     */
    private fun descramble(scrambledChallenge: String): String? {
        val buffer = Base64.decode(scrambledChallenge, Base64.DEFAULT)

        if (buffer.isEmpty())
            return null

        return buffer.map { (it + 97).toByte() }.toByteArray().toString(Charsets.UTF_8)
    }
}