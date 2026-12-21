package com.campsite1191.cove.media.googleapi.oauth2.impl

import com.campsite1191.cove.media.googleapi.oauth2.manager.OAuth2AccountManager
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.SignInCode
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.SignInService
import com.campsite1191.cove.sharedutils.rx.RxHelper
import io.reactivex.Observable

class GoogleSignInService private constructor() : SignInService {
    private val mAccountManager: OAuth2AccountManager = OAuth2AccountManager.instance()

    override fun signInObserve(): Observable<SignInCode> {
        return RxHelper.createLong { emitter ->
            val signInCode: SignInCode? = mAccountManager.getSignInCode()

            if (signInCode == null) {
                RxHelper.onError(emitter, "User code result is empty")
                return@createLong
            }

            emitter.onNext(signInCode)

            mAccountManager.waitUserCodeConfirmation()

            emitter.onComplete()
        }
    }

    override fun signOut() {
        // Not implemented: accounts are removed one by one (see removeAccount)
    }

    override fun signOutObserve(): Observable<Void> {
        return RxHelper.create { emitter ->
            signOut()
            emitter.onComplete()
        }
    }

    override fun isSigned(): Boolean {
        // Condition created for the case when a device in offline mode.
        return mAccountManager.getSelectedAccount() != null
    }

    override fun isSignedObserve(): Observable<Boolean> {
        return RxHelper.fromCallable { isSigned() }
    }

    override fun getAccounts(): List<Account> {
        return mAccountManager.getAccounts()
    }

    override fun getAccountsObserve(): Observable<List<Account>> {
        return RxHelper.fromCallable { getAccounts() }
    }

    override fun getSelectedAccount(): Account? {
        return mAccountManager.getSelectedAccount()
    }

    override fun selectAccount(account: Account?) {
        mAccountManager.selectAccount(account)
    }

    override fun removeAccount(account: Account?) {
        mAccountManager.removeAccount(account)
    }

    override fun setOnChange(onChange: Runnable?) {
        mAccountManager.setOnChange(onChange)
    }

    fun checkAuth() {
        mAccountManager.checkAuth()
    }

    companion object {
        private var sInstance: GoogleSignInService? = null

        @JvmStatic
        fun instance(): GoogleSignInService {
            if (sInstance == null) {
                sInstance = GoogleSignInService()
            }

            return sInstance!!
        }
    }
}
