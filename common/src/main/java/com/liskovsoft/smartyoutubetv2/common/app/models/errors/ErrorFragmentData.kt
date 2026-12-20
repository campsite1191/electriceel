package com.liskovsoft.smartyoutubetv2.common.app.models.errors

interface ErrorFragmentData {
    fun onAction()
    val message: String?
    val actionText: String?
}
