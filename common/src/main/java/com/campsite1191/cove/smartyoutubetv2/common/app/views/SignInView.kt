package com.campsite1191.cove.smartyoutubetv2.common.app.views

interface SignInView {
    fun showCode(userCode: String, signInUrl: String)
    fun showCode(userCode: String, signInUrl: String, fullSignInUrl: String)
    fun close()
}
