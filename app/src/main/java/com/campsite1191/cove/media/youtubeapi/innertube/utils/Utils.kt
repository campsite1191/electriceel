package com.campsite1191.cove.media.youtubeapi.innertube.utils

import com.campsite1191.cove.util.helpers.Helpers
import java.util.regex.Pattern
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * Finds a string between two delimiters.
 * @param data the data
 * @param startString start string
 * @param endString end string
 * @return the string between start and end, or null if not found
 */
internal fun getStringBetweenStrings(data: String, startString: String, endString: String): String? {
    val regex = escapeStringRegexp(startString) + "(.*?)" + escapeStringRegexp(endString)
    val pattern = Pattern.compile(regex, Pattern.DOTALL)
    val matcher = pattern.matcher(data)
    if (matcher.find()) {
        return matcher.group(1)
    } else {
        return null
    }
}

/**
 * Escapes a string to be used in a regex.
 * @param input input string
 * @return escaped string
 */
internal fun escapeStringRegexp(input: String): String {
    // Escape special regex characters
    val escaped = input.replace("([|\\\\{}()\\[\\]^$+*?.])".toRegex(), "\\\\$1")
    // Replace dash
    return escaped.replace("-", "\\x2d")
}

internal enum class DeviceCategory {
    MOBILE,
    DESKTOP
}

internal fun UserAgents.byCategory(category: DeviceCategory): List<String> =
    when (category) {
        DeviceCategory.DESKTOP -> desktop
        DeviceCategory.MOBILE -> mobile
    }

internal fun getRandomUserAgent(type: DeviceCategory): String {
    return UserAgents
        .byCategory(type)
        .random()
}

/**
 * The same JSON Gson wrote: null fields left out, the ones with a default value kept.
 */
private val json = Json {
    encodeDefaults = true
    explicitNulls = false
}

internal inline fun <reified T> toJsonString(obj: T): String = json.encodeToString(obj)


/**
 * Generates a random string with the given length.
 *
 */
internal fun generateRandomString(length: Int): String {
    val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    val result = StringBuilder(length)

    repeat(length) {
        result.append(alphabet[Helpers.getRandom().nextInt(alphabet.length)])
    }

    return result.toString()
}

/**
 * Extracts props from complex json e.g.
 *
 * ```
 * val parser = JsonParser()
 * val root = parser.parse(ytCfgStr?.ytCfg).asJsonObject
 *
 * val encryptedHostFlags = traverse(
 *             root,
 *             "WEB_PLAYER_CONTEXT_CONFIGS",
 *             "WEB_PLAYER_CONTEXT_CONFIG_ID_EMBEDDED_PLAYER",
 *             "encryptedHostFlags"
 *         )?.asString
 * ```
 */
internal fun traverseObj(root: JsonElement?, vararg path: String): JsonElement? {
    var current = root ?: return null
    var i = 0

    while (i < path.size) {
        val key = path[i]

        if (key == "...") {
            val nextKey = path.getOrNull(i + 1) ?: return current
            current = findDeep(current, nextKey) ?: return null
            i += 2
            continue
        }

        current = resolveObj(current, key) ?: return null
        i++
    }

    return current
}

private fun resolveObj(el: JsonElement, key: String): JsonElement? {
    // array index support
    key.toIntOrNull()?.let { index ->
        val arr = el as? JsonArray ?: return null
        return arr.getOrNull(index)
    }

    // object key
    return (el as? JsonObject)?.get(key)
}

private fun findDeep(el: JsonElement?, key: String): JsonElement? {
    if (el == null) return null

    if (el is JsonObject) {
        el[key]?.let { return it }

        for (value in el.values) {
            findDeep(value, key)?.let { return it }
        }
    } else if (el is JsonArray) {
        for (item in el) {
            findDeep(item, key)?.let { return it }
        }
    }

    return null
}
