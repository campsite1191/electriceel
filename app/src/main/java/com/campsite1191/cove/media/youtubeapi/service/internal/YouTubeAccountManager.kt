package com.campsite1191.cove.media.youtubeapi.service.internal

import android.util.Log
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.googlecommon.common.models.auth.info.AccountInt
import com.campsite1191.cove.media.googlecommon.service.oauth.YouTubeAccount
import com.campsite1191.cove.media.mediaserviceinterfaces.SignInService.OnAccountChange
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.media.youtubeapi.app.AppService
import com.campsite1191.cove.media.youtubeapi.auth.AuthService
import com.campsite1191.cove.media.youtubeapi.service.YouTubeSignInService
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.prefs.GlobalPreferences
import java.util.Collections
import java.util.WeakHashMap
import kotlinx.coroutines.flow.Flow
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

class YouTubeAccountManager private constructor(signInService: YouTubeSignInService) {
    companion object {
        private val TAG = YouTubeAccountManager::class.java.simpleName
        private var instance: YouTubeAccountManager? = null

        /**
         * Between the name and the number of the profile of an account whose name another account has (see assignProfileNames)
         */
        private const val PROFILE_NUMBER_DELIM = "#"

        fun instance(signInService: YouTubeSignInService): YouTubeAccountManager {
            if (instance == null) {
                instance = YouTubeAccountManager(signInService)
            }

            return requireNotNull(instance)
        }

        /**
         * Each account gets a profile of its own (see Account.getProfileName): the one named after it, or, when another account has
         * that one, the name and the first number free.
         * @param isRestored restored without one: the accounts with the same name shared the profile named after them. The ones that
         *                   get another start as a copy of it (see Account.getSharedProfileName).
         * @return any account got one
         */
        fun assignProfileNames(accounts: List<Account>, isRestored: Boolean): Boolean {
            var isAssigned = false

            for (account in accounts) {
                val youTubeAccount = account as YouTubeAccount

                if (youTubeAccount.hasProfileName()) {
                    continue
                }

                val nameProfileName = youTubeAccount.nameProfileName
                var profileName = nameProfileName

                var number = 2
                while (isProfileNameTaken(accounts, profileName)) {
                    profileName = nameProfileName + PROFILE_NUMBER_DELIM + number
                    number++
                }

                youTubeAccount.updateProfileName(profileName, if (isRestored && profileName != nameProfileName) nameProfileName else null)
                isAssigned = true
            }

            return isAssigned
        }

        private fun isProfileNameTaken(accounts: List<Account>, profileName: String): Boolean {
            for (account in accounts) {
                if ((account as YouTubeAccount).hasProfileName() && profileName == account.profileName) {
                    return true
                }
            }

            return false
        }

        /**
         * The account of the sign-in as YouTube has it now, with the sign-in's token (see syncStorage). Null when it isn't stored: the
         * user removed it, and adding it again brought it back on every start. A profile made on YouTube since comes with the next
         * sign-in (see persistRefreshToken).
         */
        fun readAgain(storedAccounts: List<Account>, account: YouTubeAccount, refreshToken: String?): YouTubeAccount? {
            // Before the match: by the token, the account renamed since is still the stored one
            if (refreshToken != null) {
                account.updateRefreshToken(refreshToken)
            }

            return if (storedAccounts.contains(account)) account else null
        }

        private val authService: AuthService get() = AuthService.instance
    }

    private val restoreLock: ReentrantLock = ReentrantLock()

    @Volatile
    private var restored: Boolean = false

    @Volatile
    private var storageSynced: Boolean = false

    private val signInService: YouTubeSignInService = signInService

    private val listeners: MutableSet<OnAccountChange> = Collections.newSetFromMap(WeakHashMap())
    private val listenersLock = ReentrantLock()

    /**
     * In the same order on every device and every start (see AccountList)
     */
    private val accountsValue: MutableList<Account> = AccountList()

    fun signInObserve(): Flow<String> {
        return Coroutines.createLong { emitter ->
            val userCodeResult = authService.userCodeValue

            if (userCodeResult == null) {
                Coroutines.onError("User code result is empty")
                return@createLong
            }

            emitter.emit(requireNotNull(userCodeResult.userCodeValue))

            try {
                val token = authService.getAccessTokenWait(userCodeResult.deviceCodeValue)

                persistRefreshToken(token.refreshTokenValue)
            } catch (e: InterruptedException) {
                // NOP
            }
        }
    }

    val accountsProp: List<Account>? get() {
        restoreAccountsOnce()

        return accountsValue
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

        // Use initial account to create auth header and fetch the accounts below
        signInService.invalidateCache()
        signInService.checkAuth()

        // Remove initial account (with only refresh key)
        accountsValue.remove(tempAccount) // multi thread fix

        val accountsInt = authService.accountsProp // runs under auth header from above

        if (accountsInt != null) {
            for (accountInt in accountsInt) {
                val account = YouTubeAccount.from(accountInt)
                account.updateRefreshToken(refreshToken)
                addAccount(account)
            }
        }

        fixSelectedAccount()

        // Apply merged tokens
        signInService.checkAuth()

        persistAccounts()
        onAccountChanged()
    }

    private fun addAccount(newAccount: Account) {
        if (newAccount.isSelected) {
            for (account in accountsValue) {
                (account as YouTubeAccount).updateSelected(false)
            }
        }

        accountsValue.add(newAccount)
    }

    fun selectAccount(newAccount: Account?) {
        if (Helpers.equals(newAccount, selectedAccountValue)) {
            return
        }

        for (account in accountsValue) {
            (account as YouTubeAccount).updateSelected(newAccount != null && newAccount == account)
        }

        persistAccounts()

        onAccountChanged()
    }

    fun removeAccount(account: Account?) {
        if (account != null && accountsValue.contains(account)) {
            accountsValue.remove(account)
            persistAccounts()

            onAccountChanged()
        }
    }

    val selectedAccountValue: Account? get() {
        restoreAccountsOnce()

        for (account in accountsValue) {
            if (account.isSelected) {
                return account
            }
        }

        return null
    }

    private fun persistAccounts() {
        assignProfileNames(accountsValue, false)
        updateAccountManagerData(Helpers.mergeArray(*accountsValue.toTypedArray()))
    }

    /**
     * Once, by the first that needs them: the init runs on a thread of its own (see YouTubeSignInService), and the accounts
     * can be needed before it does (e.g. the home screen channels, updated with nothing else of the app running)
     */
    private fun restoreAccountsOnce() {
        if (restored) {
            return
        }

        (restoreLock).withLock {
            // Not stored yet
            if (restored || !GlobalPreferencesEntryPoint.isInitialized()) {
                return
            }

            restoreAccounts()
            restored = true
        }
    }

    private fun restoreAccounts() {
        val data = accountManagerData

        if (data != null) {
            val split = Helpers.splitArray(data)
            accountsValue.clear()

            if (split != null) {
                for (spec in split) {
                    YouTubeAccount.from(spec)?.let { accountsValue.add(it) }
                }
            }
        }

        if (assignProfileNames(accountsValue, true)) {
            updateAccountManagerData(Helpers.mergeArray(*accountsValue.toTypedArray()))
        }

        // notifyListeners();
    }

    private fun updateAccountManagerData(data: String?) {
        // We don't have context, so can't create instance here.
        // Let's hope someone already created one for us.
        val context = GlobalPreferencesEntryPoint.context()
        if (context == null) {
            Log.e(TAG, "GlobalPreferences is null!")
            return
        }

        GlobalPreferencesEntryPoint.from(context).mediaServiceAccountData = data
    }

    private val accountManagerData: String? get() {
        // We don't have context, so can't create instance here.
        // Let's hope someone already created one for us.
        val context = GlobalPreferencesEntryPoint.context()
        if (context == null) {
            Log.e(TAG, "GlobalPreferences is null!")
            return null
        }

        return GlobalPreferencesEntryPoint.from(context).mediaServiceAccountData
    }

    fun init() {
        restoreAccountsOnce()
    }

    fun addOnAccountChange(listener: OnAccountChange?) {
        if (listener != null) {
            (listenersLock).withLock { listeners.add(listener) }
        }
    }

    /**
     * Fix situations when there is no selected account<br></br>
     * Mark first one as selected.
     */
    private fun fixSelectedAccount() {
        if (accountsValue.isEmpty()) {
            return
        }

        if (selectedAccountValue == null) {
            selectAccount(accountsValue[0])
        }
    }

    private fun onAccountChanged() {
        signInService.invalidateCache()
        AppService.instance.invalidateCache() // regenerate visitor data
        FormatInfoWrapper.resetFormatForAccount()

        notifyListeners()
    }

    fun isStorageSynced(): Boolean = storageSynced

    /**
     * The ones to sync the avatars, names and emails with, once (see syncStorage). Fetched apart: this makes a request.
     * @return null when synced already, none is stored or they can't be fetched
     */
    val accountsToSync: List<AccountInt>? get() {
        if (storageSynced) {
            return null
        }

        val storedAccounts = accountsProp

        if (storedAccounts == null || storedAccounts.isEmpty()) {
            return null
        }

        return authService.accountsProp
    }

    /**
     * Sync avatars, names and emails
     * @param newAccounts the ones fetched with the selected account's authorization (see getAccountsToSync)
     */
    fun syncStorage(newAccounts: List<AccountInt>?) {
        if (storageSynced) {
            return
        }

        if (newAccounts != null) {
            val selectedAccount = selectedAccountValue
            // They're the accounts of the selected one's sign-in (see persistRefreshToken). Matched by it, not by the name,
            // which changes, e.g. when a channel is created: else the renamed account is added apart and the selected one stays stale.
            val refreshToken = if (selectedAccount != null) (selectedAccount as YouTubeAccount).refreshTokenValue else null

            for (newAccount in newAccounts) {
                val account = readAgain(accountsValue, YouTubeAccount.from(newAccount), refreshToken)

                if (account == null) {
                    continue
                }

                account.updateSelected(account == selectedAccount)
                addAccount(account)
            }
            persistAccounts()
        }

        storageSynced = true
    }

    private fun notifyListeners() {
        val account = selectedAccountValue

        // Fix sign in bug
        val listeners = (listenersLock).withLock {
            listeners.sortedBy { if (it is MediaServicePrefs) 0 else 1 }
        }

        listeners.forEach { listener ->
            if (listener is MediaServicePrefs) {
                listener.onAccountChanged(account)
            } else {
                Coroutines.runUser { listener.onAccountChanged(account) }
            }
        }
    }
}
