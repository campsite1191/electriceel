package com.campsite1191.cove.media.googlecommon.common.converters.json

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType

internal val JSON_MEDIA_TYPE = "application/json; charset=UTF-8".toMediaType()

/**
 * For the responses and stored files the app reads: unknown keys and null for a non-null field are accepted,
 * and the syntax is forgiving.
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
