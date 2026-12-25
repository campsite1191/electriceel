package com.campsite1191.cove.model.errors

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.di.YTSignInEntryPoint

class SignInError(private val context: Context) : ErrorData {
    override fun onAction() {
        YTSignInEntryPoint.from(context).start()
    }

    override val message: String?
        get() = context.getString(R.string.library_signin_to_show_more)

    override val actionText: String?
        get() = context.getString(R.string.action_signin)

    override val appError: AppError = AppError.Auth(AppError.AuthReason.SIGN_IN_REQUIRED)
}
