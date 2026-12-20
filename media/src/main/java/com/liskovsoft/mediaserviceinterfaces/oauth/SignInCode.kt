package com.liskovsoft.mediaserviceinterfaces.oauth

interface SignInCode {
    fun getSignInCode(): String?
    fun getSignInUrl(): String?
}
