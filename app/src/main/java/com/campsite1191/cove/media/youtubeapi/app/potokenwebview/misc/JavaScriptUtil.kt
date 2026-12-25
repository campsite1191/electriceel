package com.campsite1191.cove.media.youtubeapi.app.potokenwebview.misc

import com.campsite1191.cove.media.youtubeapi.app.potokenwebview.core.FAILURE_NO_INTEGRITY_TOKEN
import com.campsite1191.cove.media.youtubeapi.app.potokenwebview.core.PoTokenException
import com.campsite1191.cove.util.okhttp.OkHttpManager
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okio.ByteString.Companion.decodeBase64
import okio.ByteString.Companion.toByteString

private fun JsonObjectBuilder.putString(key: String, value: String?) {
    put(key, if (value == null) JsonNull else JsonPrimitive(value))
}

private fun JsonElement?.stringOrNull(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun JsonElement?.stringArrayValue(): List<String?>? = (this as? JsonArray)?.map { it.stringOrNull() }

/**
 * Parses the raw challenge data obtained from the Create endpoint and returns an object that can be
 * embedded in a JavaScript snippet.
 */
internal fun parseChallengeData(rawChallengeData: String): String {
    val scrambled = Json.parseToJsonElement(rawChallengeData).jsonArray

    val challengeData = if (scrambled.size > 1 && scrambled[1].stringOrNull() != null) {
        val descrambled = descramble(scrambled[1].jsonPrimitive.content)
        Json.parseToJsonElement(descrambled).jsonArray
    } else {
        // Fixes a regression, where if the challenge data array size was one, the second element
        // would be accessed, leading to a crash.
        // This was introduced when porting the challenge parsing from JS to
        // Kotlin.
        scrambled[0].jsonArray
    }

    val messageId = challengeData[0].jsonPrimitive.content
    val interpreterHash = challengeData[3].jsonPrimitive.content
    val program = challengeData[4].jsonPrimitive.content
    val globalName = challengeData[5].jsonPrimitive.content
    val clientExperimentsStateBlob = challengeData[7].jsonPrimitive.content

    val privateDoNotAccessOrElseSafeScriptWrappedValue = challengeData.getOrNull(1)?.stringArrayValue()?.firstOrNull { it != null }
    val privateDoNotAccessOrElseTrustedResourceUrlWrappedValue = challengeData.getOrNull(2)?.stringArrayValue()?.firstOrNull { it != null }

    return Json.encodeToString(
        JsonElement.serializer(),
        buildJsonObject {
            putString("messageId", messageId)
            put(
                "interpreterJavascript",
                buildJsonObject {
                    putString("privateDoNotAccessOrElseSafeScriptWrappedValue", privateDoNotAccessOrElseSafeScriptWrappedValue)
                    putString("privateDoNotAccessOrElseTrustedResourceUrlWrappedValue", privateDoNotAccessOrElseTrustedResourceUrlWrappedValue)
                }
            )
            putString("interpreterHash", interpreterHash)
            putString("program", program)
            putString("globalName", globalName)
            putString("clientExperimentsStateBlob", clientExperimentsStateBlob)
        }
    )
}

/**
 * Parses the raw challenge data obtained from the Create endpoint and returns an object that can be
 * embedded in a JavaScript snippet.
 *
 * @param download gets the BotGuard interpreter's script from its URL, null for no body: e.g. a request told apart by its caller when it
 * fails (see TvPoTokenWebView4#botGuardRequest)
 */
internal fun parseDescrambledChallengeData(rawChallengeData: String, download: (String) -> String? = ::downloadInterpreter): String {
    val root = Json.parseToJsonElement(rawChallengeData).jsonObject
    val bgChallenge = root.getValue("bgChallenge").jsonObject

    val interpreterHash = bgChallenge.getValue("interpreterHash").jsonPrimitive.content
    val program = bgChallenge.getValue("program").jsonPrimitive.content
    val globalName = bgChallenge.getValue("globalName").jsonPrimitive.content
    val clientExperimentsStateBlob = bgChallenge.getValue("clientExperimentsStateBlob").jsonPrimitive.content

    val privateDoNotAccessOrElseTrustedResourceUrlWrappedValue = bgChallenge
        .getValue("interpreterUrl")
        .jsonObject
        .getValue("privateDoNotAccessOrElseTrustedResourceUrlWrappedValue")
        .jsonPrimitive
        .content
    val privateDoNotAccessOrElseSafeScriptWrappedValue =
        download("https:$privateDoNotAccessOrElseTrustedResourceUrlWrappedValue") ?: throw PoTokenException("Empty response body")

    return Json.encodeToString(
        JsonElement.serializer(),
        buildJsonObject {
            put(
                "interpreterJavascript",
                buildJsonObject {
                    putString("privateDoNotAccessOrElseSafeScriptWrappedValue", privateDoNotAccessOrElseSafeScriptWrappedValue)
                    putString("privateDoNotAccessOrElseTrustedResourceUrlWrappedValue", privateDoNotAccessOrElseTrustedResourceUrlWrappedValue)
                }
            )
            putString("interpreterHash", interpreterHash)
            putString("program", program)
            putString("globalName", globalName)
            putString("clientExperimentsStateBlob", clientExperimentsStateBlob)
        }
    )
}

/**
 * The BotGuard interpreter's script, null for no body (see parseDescrambledChallengeData)
 */
internal fun downloadInterpreter(url: String): String? = OkHttpManager.instance.doGetRequest(url).body?.string()

/**
 * ```text
 * --- PATCH(unstem 2026-08): homepage challenge + ytcfg (BgUtils#44) ------
 * parseLooseJSON vendored from LuanRT/BgUtils v4.0.3 (MIT). The ytAtN
 * payload is JS-object-literal-ish, not strict JSON.
 * ```
 */
internal fun parseLooseJSON(looseJson: String): Map<String, String> {
    val hexPattern = Regex("""\\x([0-9A-Fa-f]{2})""")

    val sanitizedString = buildString {
        var lastEnd = 0

        for (match in hexPattern.findAll(looseJson)) {
            append(looseJson, lastEnd, match.range.first)
            append(requireNotNull(match.groups[1]).value.toInt(16).toChar())
            lastEnd = match.range.last + 1
        }

        append(looseJson, lastEnd, looseJson.length)
    }

    val trailingCommaPattern = Regex(""",\s*([\]}])""")
    var jsonStr = trailingCommaPattern.replace(sanitizedString, "$1")

    val singleQuotePattern = Regex("""'((?:[^'\\]|\\[\s\S])*)'""")

    jsonStr = buildString {
        var lastEnd = 0

        for (match in singleQuotePattern.findAll(jsonStr)) {
            append(jsonStr, lastEnd, match.range.first)

            val innerStr = requireNotNull(match.groups[1]).value
                .replace("""\'""", "'")

            append(quoteJson(innerStr))

            lastEnd = match.range.last + 1
        }

        append(jsonStr, lastEnd, jsonStr.length)
    }

    val unquotedKeyPattern = Regex("""([{,]\s*)([a-zA-Z0-9_$]+)\s*:""")
    jsonStr = unquotedKeyPattern.replace(jsonStr, """$1"$2":""")

    val parsedData = Json.parseToJsonElement(jsonStr).jsonObject
    val result = LinkedHashMap<String, String>()

    for ((key, value) in parsedData) {
        result[key] = when (value) {
            is JsonNull -> "null"
            is JsonPrimitive -> value.content
            else -> value.toString()
        }
    }

    return result
}

private fun quoteJson(value: String): String = buildString {
    append('"')
    for (char in value) {
        when (char) {
            '\\' -> append("\\\\")

            '"' -> append("\\\"")

            '\b' -> append("\\b")

            '\u000C' -> append("\\f")

            '\n' -> append("\\n")

            '\r' -> append("\\r")

            '\t' -> append("\\t")

            else -> {
                if (char.code < 0x20) {
                    // Securely escape raw control chars to match RFC spec
                    // append("\\u%04x".format(char.code))
                    append("\\u00")
                    // Fast hex conversion for values 0-31 without allocations
                    append("0123456789abcdef"[char.code ushr 4])
                    append("0123456789abcdef"[char.code and 0x0F])
                } else {
                    append(char)
                }
            }
        }
    }
    append('"')
}

/**
 * Parses the raw integrity token data obtained from the GenerateIT endpoint to a JavaScript
 * `Uint8Array` that can be embedded directly in JavaScript code, and an [Int] representing the
 * duration of this token in seconds.
 */
internal fun parseIntegrityTokenData(rawIntegrityTokenData: String): Pair<String, Long> {
    val integrityTokenData = Json.parseToJsonElement(rawIntegrityTokenData).jsonArray

    // [token, ttl, threshold] (e.g. [token, 43200, 100]). BotGuard's run not trusted, the token isn't there: [null, ttl, threshold,
    // pot], which threw a NullPointerException here, told as a broken WebView (see PoTokenWebView#keepInitError). The WebView isn't.
    val token = integrityTokenData.getOrNull(0).stringOrNull()
    val ttl = (integrityTokenData.getOrNull(1) as? JsonPrimitive)?.takeIf { !it.isString }?.content?.toLongOrNull()

    if (integrityTokenData.size < 2 || token == null || ttl == null) {
        throw PoTokenException("GenerateIT: $FAILURE_NO_INTEGRITY_TOKEN (${integrityTokenData.size} elements)")
    }

    return base64ToU8(token) to ttl
}

/**
 * Converts a string (usually the identifier used as input to `obtainPoToken`) to a JavaScript
 * `Uint8Array` that can be embedded directly in JavaScript code.
 */
internal fun stringToU8(identifier: String): String = newUint8Array(identifier.toByteArray())

/**
 * Takes a poToken encoded as a sequence of bytes represented as integers separated by commas
 * (e.g. "97,98,99" would be "abc"), which is the output of `Uint8Array::toString()` in JavaScript,
 * and converts it to the specific base64 representation for poTokens.
 */
internal fun u8ToBase64(poToken: String): String = poToken.split(",")
    .map { it.toUByte().toByte() }
    .toByteArray()
    .toByteString()
    .base64()
    .replace("+", "-")
    .replace("/", "_")

/**
 * Takes the scrambled challenge, decodes it from base64, adds 97 to each byte.
 */
private fun descramble(scrambledChallenge: String): String = base64ToByteString(scrambledChallenge)
    .map { (it + 97).toByte() }
    .toByteArray()
    .decodeToString()

/**
 * Decodes a base64 string encoded in the specific base64 representation used by YouTube, and
 * returns a JavaScript `Uint8Array` that can be embedded directly in JavaScript code.
 */
private fun base64ToU8(base64: String): String = newUint8Array(base64ToByteString(base64))

private fun newUint8Array(contents: ByteArray): String = "new Uint8Array([" + contents.joinToString(separator = ",") { it.toUByte().toString() } + "])"

/**
 * Decodes a base64 string encoded in the specific base64 representation used by YouTube.
 */
private fun base64ToByteString(base64: String): ByteArray {
    val base64Mod = base64
        .replace('-', '+')
        .replace('_', '/')
        .replace('.', '=')

    return (base64Mod.decodeBase64() ?: throw PoTokenException("Cannot base64 decode"))
        .toByteArray()
}
