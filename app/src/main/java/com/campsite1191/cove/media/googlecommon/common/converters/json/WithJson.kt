package com.campsite1191.cove.media.googlecommon.common.converters.json

/**
 * Marks a Retrofit API whose answers are JSON, read with kotlinx.serialization (see [JsonConverterFactory]).
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class WithJson
