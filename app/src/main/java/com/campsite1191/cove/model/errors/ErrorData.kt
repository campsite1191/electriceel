package com.campsite1191.cove.model.errors

interface ErrorData {
    fun onAction()
    val message: String?
    val actionText: String?
    val appError: AppError
}
