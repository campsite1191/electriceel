package com.campsite1191.cove.media.mediaserviceinterfaces

import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import io.reactivex.Observable
import java.util.concurrent.Callable

interface SignInService {
    fun interface OnAccountChange {
        fun onAccountChanged(account: Account?)
    }

    fun isSigned(): Boolean
    fun getAccounts(): List<Account>
    fun getSelectedAccount(): Account?
    fun addOnAccountChange(listener: OnAccountChange?)
    fun selectAccount(account: Account?)
    fun removeAccount(account: Account?)
    fun printDebugInfo(): String

    /**
     * Runs the callable on this thread as the account, whichever is selected: the requests it makes on this thread are the
     * account's.
     * @param account null: signed out
     */
    @Throws(Exception::class)
    fun <T> callAs(account: Account?, callable: Callable<T>): T

    // RxJava interfaces
    /**
     * Trying to login using 2-factor authentication
     * @return user code, user should apply this code on service web page (e.g. <a href="https://yt.be/activate">https://yt.be/activate</a>)
     */
    fun signInObserve(): Observable<String>
}
