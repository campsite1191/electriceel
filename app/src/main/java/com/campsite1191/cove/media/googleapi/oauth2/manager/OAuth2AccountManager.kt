package com.campsite1191.cove.media.googleapi.oauth2.manager

import android.util.Log
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.googleapi.oauth2.OAuth2Service
import com.campsite1191.cove.media.googlecommon.common.models.auth.AccessToken
import com.campsite1191.cove.media.googlecommon.common.models.auth.UserCode
import com.campsite1191.cove.media.googlecommon.service.oauth.YouTubeAccount
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.SignInCode
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.prefs.GlobalPreferences
import java.util.concurrent.CopyOnWriteArrayList

class OAuth2AccountManager private constructor() : OAuth2AccountManagerBase() {
    private val oauth2Service: OAuth2Service = OAuth2Service.instance
    private var userCodeResult: UserCode? = null
    private var onChangeListener: Runnable? = null

    /**
     * Fix ConcurrentModificationException when using [.getSelectedAccount]
     */
    private val accounts: MutableList<Account> = object : CopyOnWriteArrayList<Account>() {
        override fun add(account: Account?): Boolean {
            if (account == null) {
                return false
            }

            merge(account)

            // Don't remove these lines or you won't be able to enter to the account.
            while (contains(account)) {
                remove(account)
            }

            return super.add(account)
        }

        private fun merge(account: Account) {
            val index = indexOf(account)

            if (index != -1) {
                val matched = get(index)
                (account as YouTubeAccount).merge(matched)
                remove(matched)
            }
        }
    }

    init {
        GlobalPreferencesEntryPoint.updateOnInit {
            init()
            try {
                updateAuthHeadersIfNeeded()
            } catch (e: Exception) {
                // Host not found
                e.printStackTrace()
            }
        }
    }

    /**
     * The code is working limited amount of time. Need to be confirmed instantly.
     */
    val signInCode: SignInCode? get() {
        userCodeResult = oauth2Service.userCodeValue

        return if (userCodeResult != null) {
            object : SignInCode {
                override val signInCode: String? get() = requireNotNull(userCodeResult).userCodeValue

                override val signInUrl: String? get() = requireNotNull(userCodeResult).verificationUrlValue
            }
        } else {
            null
        }
    }

    fun waitUserCodeConfirmation() {
        if (userCodeResult == null) {
            return
        }

        try {
            val token: AccessToken = oauth2Service.getAccessTokenWait(requireNotNull(userCodeResult).deviceCodeValue)

            persistRefreshToken(token.refreshTokenValue)
        } catch (e: InterruptedException) {
            // NOP
        } finally {
            userCodeResult = null
        }
    }

    val accountsProp: List<Account> get() = accounts

    /**
     * Set selected account token
     */
    private fun persistRefreshToken(refreshToken: String?) {
        if (refreshToken == null) {
            Log.e(TAG, "Refresh token is null")
            return
        }

        // Create initial account (with only refresh key)
        val tempAccount = YouTubeAccount.fromToken(refreshToken)
        addAccount(tempAccount)

        // // Use initial account to create auth header
        // checkAuth()
        //
        // // Remove initial account (with only refresh key)
        // removeAccount(tempAccount)
        //
        // List<AccountInt> accountsInt = mOAuth2Service.getAccounts(); // runs under auth header from above
        //
        // if (accountsInt != null) {
        //    for (AccountInt accountInt : accountsInt) {
        //        AccountImpl account = AccountImpl.from(accountInt);
        //        account.setRefreshToken(refreshToken);
        //        addAccount(account);
        //    }
        // }
        //
        // fixSelectedAccount()
        //
        // // Apply merged tokens
        // checkAuth()

        Log.d(TAG, "Success. Refresh token stored successfully in registry")
    }

    private fun addAccount(newAccount: Account) {
        if (newAccount.isSelected) {
            for (account in accounts) {
                (account as YouTubeAccount).updateSelected(false)
            }
        }

        accounts.add(newAccount)

        persistAccounts()
    }

    fun selectAccount(newAccount: Account?) {
        if (Helpers.equals(newAccount, selectedAccountValue)) {
            return
        }

        for (account in accounts) {
            (account as YouTubeAccount).updateSelected(newAccount != null && newAccount == account)
        }

        persistAccounts()
    }

    fun removeAccount(account: Account?) {
        if (account != null && accounts.contains(account)) {
            accounts.remove(account)
            persistAccounts()
        }
    }

    public override val selectedAccountValue: Account? get() {
        for (account in accounts) {
            if (account != null && account.isSelected) {
                return account
            }
        }

        return null
    }

    private fun persistAccounts() {
        updateAccountManagerData(Helpers.mergeArray(*accounts.toTypedArray()))

        invalidateCache()

        onChangeListener?.let {
            // Fix sign in bug
            Coroutines.runUser(it)
        }
    }

    private fun restoreAccounts() {
        val data = accountManagerData

        if (data != null) {
            val split = Helpers.splitArray(data)
            accounts.clear()

            if (split != null) {
                for (spec in split) {
                    YouTubeAccount.from(spec)?.let { accounts.add(it) }
                }
            }
        }

        onChangeListener?.run()
    }

    private fun updateAccountManagerData(data: String?) {
        // We don't have context, so can't create instance here.
        // Let's hope someone already created one for us.
        val context = GlobalPreferencesEntryPoint.context()
        if (context == null) {
            Log.e(TAG, "GlobalPreferences is null!")
            return
        }

        GlobalPreferencesEntryPoint.from(context).oauth2AccountData = data
    }

    private val accountManagerData: String? get() {
        // We don't have context, so can't create instance here.
        // Let's hope someone already created one for us.
        val context = GlobalPreferencesEntryPoint.context()
        if (context == null) {
            Log.e(TAG, "GlobalPreferences is null!")
            return null
        }

        return GlobalPreferencesEntryPoint.from(context).oauth2AccountData
    }

    fun init() {
        restoreAccounts()
    }

    fun updateOnChange(onChange: Runnable?) {
        onChangeListener = onChange
    }

    /**
     * Fix situations when there is no selected account<br></br>
     * Mark first one as selected.
     */
    private fun fixSelectedAccount() {
        if (accounts.isEmpty()) {
            return
        }

        if (selectedAccountValue == null) {
            selectAccount(accounts[0])
        }
    }

    override fun obtainAccessToken(refreshToken: String?): AccessToken? {
        // We don't have context, so can't create instance here.
        // Let's hope someone already created one for us.
        if (!GlobalPreferencesEntryPoint.isInitialized()) {
            Log.e(TAG, "GlobalPreferences is null!")
            return null
        }

        var token: AccessToken? = null

        if (refreshToken != null) {
            token = oauth2Service.updateAccessToken(refreshToken)
        }

        return token
    }

    companion object {
        private val TAG = OAuth2AccountManager::class.java.simpleName
        private var singleton: OAuth2AccountManager? = null

        val instance: OAuth2AccountManager
            get() {

                if (singleton == null) {
                    singleton = OAuth2AccountManager()
                }

                return requireNotNull(singleton)
                    }
    }
}
