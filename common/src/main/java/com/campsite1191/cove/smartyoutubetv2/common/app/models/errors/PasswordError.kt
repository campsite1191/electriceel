package com.campsite1191.cove.smartyoutubetv2.common.app.models.errors

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings.AccountSettingsPresenter

class PasswordError(private val mContext: Context) : ErrorFragmentData {
    override fun onAction() {
        AccountSettingsPresenter.instance(mContext).showCheckPasswordDialog()
    }

    override val message: String?
        get() = null

    override val actionText: String?
        get() = mContext.getString(R.string.enter_account_password)
}
