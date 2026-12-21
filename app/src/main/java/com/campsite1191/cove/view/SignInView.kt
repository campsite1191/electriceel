package com.campsite1191.cove.view

interface SignInView {
    fun showCode(userCode: String, signInUrl: String)
    fun showCode(userCode: String, signInUrl: String, fullSignInUrl: String)
    fun close()
}
