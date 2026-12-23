package com.campsite1191.cove.media.mediaserviceinterfaces.oauth

import kotlinx.coroutines.flow.Flow

interface SignInService {
    fun signOut()
    fun isSigned(): Boolean
    fun getAccounts(): List<Account>
    fun getSelectedAccount(): Account?
    fun selectAccount(account: Account?)
    fun removeAccount(account: Account?)
    fun setOnChange(onChange: Runnable?)

    // Flow interfaces

    /**
     * Trying to login using 2-factor authentication
     * @return user code, user should apply this code on service web page (e.g. https://www.youtube.com/activate)
     */
    fun signInObserve(): Flow<SignInCode>
    fun signOutObserve(): Flow<Unit>
    fun isSignedObserve(): Flow<Boolean>
    fun getAccountsObserve(): Flow<List<Account>>
}
