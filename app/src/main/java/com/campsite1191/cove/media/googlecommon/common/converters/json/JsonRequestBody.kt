package com.campsite1191.cove.media.googlecommon.common.converters.json

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody

internal val JSON_MEDIA_TYPE = "application/json; charset=UTF-8".toMediaType()

/**
 * Wraps JSON built by the legacy query assemblers as a request body; Retrofit's built-in converter sends it unchanged.
 * New requests should use a serializable model instead.
 */
internal fun String.toJsonRequestBody(): RequestBody = toRequestBody(JSON_MEDIA_TYPE)
