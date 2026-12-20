package com.liskovsoft.googlecommon.common.converters.regexp

@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FIELD)
annotation class RegExp(vararg val value: String)
