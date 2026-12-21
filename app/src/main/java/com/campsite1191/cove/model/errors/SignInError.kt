package com.campsite1191.cove.model.errors

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.presenter.YTSignInPresenter

class SignInError(private val mContext: Context) : ErrorFragmentData {
    override fun onAction() {
        YTSignInPresenter.instance(mContext).start()
    }

    override val message: String?
        get() = mContext.getString(R.string.library_signin_to_show_more)

    override val actionText: String?
        get() = mContext.getString(R.string.action_signin)
}
