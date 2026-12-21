package com.campsite1191.cove.mediaserviceinterfaces.oauth

interface SignInCode {
    fun getSignInCode(): String?
    fun getSignInUrl(): String?
}
