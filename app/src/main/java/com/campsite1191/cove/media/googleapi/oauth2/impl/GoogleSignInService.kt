package com.campsite1191.cove.media.googleapi.oauth2.impl

import com.campsite1191.cove.media.googleapi.oauth2.manager.OAuth2AccountManager
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.SignInCode
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.SignInService
import com.campsite1191.cove.util.coroutines.Coroutines
import kotlinx.coroutines.flow.Flow

class GoogleSignInService private constructor() : SignInService {
    private val accountManager: OAuth2AccountManager = OAuth2AccountManager.instance()

    override fun signInObserve(): Flow<SignInCode> {
        return Coroutines.createLong { emitter ->
            val signInCode: SignInCode? = accountManager.getSignInCode()

            if (signInCode == null) {
                Coroutines.onError("User code result is empty")
                return@createLong
            }

            emitter.emit(signInCode)

            accountManager.waitUserCodeConfirmation()
        }
    }

    override fun signOut() {
        // Not implemented: accounts are removed one by one (see removeAccount)
    }

    override fun signOutObserve(): Flow<Unit> = Coroutines.create { emitter ->
        signOut()
    }

    override fun isSigned(): Boolean {
        // Condition created for the case when a device in offline mode.
        return accountManager.getSelectedAccount() != null
    }

    override fun isSignedObserve(): Flow<Boolean> = Coroutines.fromCallable { isSigned() }

    override fun getAccounts(): List<Account> = accountManager.getAccounts()

    override fun getAccountsObserve(): Flow<List<Account>> = Coroutines.fromCallable { getAccounts() }

    override fun getSelectedAccount(): Account? = accountManager.getSelectedAccount()

    override fun selectAccount(account: Account?) {
        accountManager.selectAccount(account)
    }

    override fun removeAccount(account: Account?) {
        accountManager.removeAccount(account)
    }

    override fun setOnChange(onChange: Runnable?) {
        accountManager.setOnChange(onChange)
    }

    fun checkAuth() {
        accountManager.checkAuth()
    }

    companion object {
        private var instance: GoogleSignInService? = null

        fun instance(): GoogleSignInService {
            if (instance == null) {
                instance = GoogleSignInService()
            }

            return instance!!
        }
    }
}
