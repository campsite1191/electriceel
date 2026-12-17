package com.liskovsoft.mediaserviceinterfaces.oauth

import io.reactivex.Observable

@JvmSuppressWildcards
interface SignInService {
    fun signOut()
    fun isSigned(): Boolean
    fun getAccounts(): List<Account?>?
    fun getSelectedAccount(): Account?
    fun selectAccount(account: Account?)
    fun removeAccount(account: Account?)
    fun setOnChange(onChange: Runnable?)

    // RxJava interfaces
    /**
     * Trying to login using 2-factor authentication
     * @return user code, user should apply this code on service web page (e.g. https://www.youtube.com/activate)
     */
    fun signInObserve(): Observable<SignInCode>
    fun signOutObserve(): Observable<Void>
    fun isSignedObserve(): Observable<Boolean>
    fun getAccountsObserve(): Observable<List<Account?>?>
}
