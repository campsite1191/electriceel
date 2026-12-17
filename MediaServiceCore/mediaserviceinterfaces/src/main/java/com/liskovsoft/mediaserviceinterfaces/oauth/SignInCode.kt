package com.liskovsoft.mediaserviceinterfaces.oauth

@JvmSuppressWildcards
interface SignInCode {
    val signInCode: String?
    val signInUrl: String?
}
