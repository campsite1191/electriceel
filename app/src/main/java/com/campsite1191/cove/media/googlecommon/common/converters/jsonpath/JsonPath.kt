package com.campsite1191.cove.media.googlecommon.common.converters.jsonpath

@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FIELD)
annotation class JsonPath(vararg val value: String)
