package com.campsite1191.cove.media.mediaserviceinterfaces.oauth

interface SignInCode {
    fun getSignInCode(): String?
    fun getSignInUrl(): String?
}
