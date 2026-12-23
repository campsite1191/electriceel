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
    private val mOAuth2Service: OAuth2Service = OAuth2Service.instance()
    private var mUserCodeResult: UserCode? = null
    private var mOnChange: Runnable? = null

    /**
     * Fix ConcurrentModificationException when using [.getSelectedAccount]
     */
    private val mAccounts: MutableList<Account> = object : CopyOnWriteArrayList<Account>() {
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
        GlobalPreferencesEntryPoint.setOnInit {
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
    fun getSignInCode(): SignInCode? {
        mUserCodeResult = mOAuth2Service.getUserCode()

        return if (mUserCodeResult != null) {
            object : SignInCode {
                override fun getSignInCode(): String? = mUserCodeResult!!.getUserCode()

                override fun getSignInUrl(): String? = mUserCodeResult!!.getVerificationUrl()
            }
        } else {
            null
        }
    }

    fun waitUserCodeConfirmation() {
        if (mUserCodeResult == null) {
            return
        }

        try {
            val token: AccessToken = mOAuth2Service.getAccessTokenWait(mUserCodeResult!!.getDeviceCode())

            persistRefreshToken(token.getRefreshToken())
        } catch (e: InterruptedException) {
            // NOP
        } finally {
            mUserCodeResult = null
        }
    }

    fun getAccounts(): List<Account> {
        return mAccounts
    }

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
            for (account in mAccounts) {
                (account as YouTubeAccount).setSelected(false)
            }
        }

        mAccounts.add(newAccount)

        persistAccounts()
    }

    fun selectAccount(newAccount: Account?) {
        if (Helpers.equals(newAccount, getSelectedAccount())) {
            return
        }

        for (account in mAccounts) {
            (account as YouTubeAccount).setSelected(newAccount != null && newAccount == account)
        }

        persistAccounts()
    }

    fun removeAccount(account: Account?) {
        if (account != null && mAccounts.contains(account)) {
            mAccounts.remove(account)
            persistAccounts()
        }
    }

    public override fun getSelectedAccount(): Account? {
        for (account in mAccounts) {
            if (account != null && account.isSelected) {
                return account
            }
        }

        return null
    }

    private fun persistAccounts() {
        setAccountManagerData(Helpers.mergeArray(*mAccounts.toTypedArray()))

        invalidateCache()

        mOnChange?.let {
            // Fix sign in bug
            Coroutines.runUser(it)
        }
    }

    private fun restoreAccounts() {
        val data = getAccountManagerData()

        if (data != null) {
            val split = Helpers.splitArray(data)
            mAccounts.clear()

            if (split != null) {
                for (spec in split) {
                    YouTubeAccount.from(spec)?.let { mAccounts.add(it) }
                }
            }
        }

        mOnChange?.run()
    }

    private fun setAccountManagerData(data: String?) {
        // We don't have context, so can't create instance here.
        // Let's hope someone already created one for us.
        val context = GlobalPreferencesEntryPoint.context()
        if (context == null) {
            Log.e(TAG, "GlobalPreferences is null!")
            return
        }

        GlobalPreferencesEntryPoint.from(context).setOAuth2AccountData(data)
    }

    private fun getAccountManagerData(): String? {
        // We don't have context, so can't create instance here.
        // Let's hope someone already created one for us.
        val context = GlobalPreferencesEntryPoint.context()
        if (context == null) {
            Log.e(TAG, "GlobalPreferences is null!")
            return null
        }

        return GlobalPreferencesEntryPoint.from(context).getOAuth2AccountData()
    }

    fun init() {
        restoreAccounts()
    }

    fun setOnChange(onChange: Runnable?) {
        mOnChange = onChange
    }

    /**
     * Fix situations when there is no selected account<br></br>
     * Mark first one as selected.
     */
    private fun fixSelectedAccount() {
        if (mAccounts.isEmpty()) {
            return
        }

        if (getSelectedAccount() == null) {
            selectAccount(mAccounts[0])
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
            token = mOAuth2Service.updateAccessToken(refreshToken)
        }

        return token
    }

    companion object {
        private val TAG = OAuth2AccountManager::class.java.simpleName
        private var sInstance: OAuth2AccountManager? = null

        @JvmStatic
        fun instance(): OAuth2AccountManager {
            if (sInstance == null) {
                sInstance = OAuth2AccountManager()
            }

            return sInstance!!
        }
    }
}
