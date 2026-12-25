package com.campsite1191.cove.media.mediaserviceinterfaces.oauth

import kotlinx.coroutines.flow.Flow

interface SignInService {
    fun signOut()
    fun isSigned(): Boolean
    val accountsProp: List<Account>
    val selectedAccountValue: Account?
    fun selectAccount(account: Account?)
    fun removeAccount(account: Account?)
    fun updateOnChange(onChange: Runnable?)

    // Flow interfaces

    /**
     * Trying to login using 2-factor authentication
     * @return user code, user should apply this code on service web page (e.g. https://www.youtube.com/activate)
     */
    fun signInObserve(): Flow<SignInCode>
    fun signOutObserve(): Flow<Unit>
    fun isSignedObserve(): Flow<Boolean>
    val accountsObserve: Flow<List<Account>>
}
