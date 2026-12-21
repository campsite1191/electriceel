package com.campsite1191.cove.model.errors

interface ErrorFragmentData {
    fun onAction()
    val message: String?
    val actionText: String?
}
