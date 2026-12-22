package com.campsite1191.cove.media.googlecommon.common.converters.json

import kotlinx.serialization.json.Json

/**
 * Lenient like Gson's parser: unknown keys and null for a non-null field are accepted, and the syntax is forgiving.
 */
internal val APP_JSON: Json = Json {
    isLenient = true
    ignoreUnknownKeys = true
    coerceInputValues = true
    allowTrailingComma = true
    allowComments = true
    encodeDefaults = true
    explicitNulls = false
}
