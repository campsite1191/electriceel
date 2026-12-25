package com.campsite1191.cove.config.prefs

import android.content.Context
import com.campsite1191.cove.di.MediaServiceEntryPoint
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.manager.MediaServiceManager.AccountChangeListener
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.util.helpers.Helpers
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AccountsData @Inject constructor(
    @ApplicationContext appContext: Context,
    private val appPrefs: AppPrefs
) : AccountChangeListener,
    AppPrefs.ProfileChangeListener {
    private val mediaServiceManager: MediaServiceManager = MediaServiceEntryPoint.from(appContext)
    private var isSelectAccountOnBootEnabled = false
    private var isNoneAccountHidden = false
    private var isPasswordAccepted = false
    private val passwords = HashMap<String?, PasswordItem>()

    init {
        mediaServiceManager.addAccountListener(this)
        restoreState()
        // The values are the device's, but a profile change may have written them: read them again, as a restart does
        appPrefs.addListener(this)
    }

    override fun onProfileChanged() {
        restoreState()
    }

    fun selectAccountOnBoot(select: Boolean) {
        isSelectAccountOnBootEnabled = select
        persistState()
    }

    fun isSelectAccountOnBootEnabled(): Boolean = isSelectAccountOnBootEnabled

    /**
     * The account button of the classic skin goes from the last account back to the first, never to None (no account).
     * Kept for the device, not for each account: the button switches between them.
     */
    fun applyNoneAccountHidden(hidden: Boolean) {
        isNoneAccountHidden = hidden
        persistState()
    }

    fun isNoneAccountHidden(): Boolean = isNoneAccountHidden

    fun storeAccountPassword(password: String?) {
        val profileName = profileName
        passwords[profileName] = PasswordItem(profileName, password)

        persistState()
    }

    val accountPassword: String?
        get() {
            val account = mediaServiceManager.selectedAccountValue ?: return null

            var passwordItem = passwords[account.profileName]

            // Kept by the name before each account had a profile of its own: the accounts with the name shared it
            if (passwordItem == null && account.name != null) {
                passwordItem = passwords[account.name]
            }

            return passwordItem?.password
        }

    fun isPasswordAccepted(): Boolean = isPasswordAccepted || accountPassword == null

    fun applyPasswordAccepted(accepted: Boolean) {
        isPasswordAccepted = accepted
    }

    private fun restoreState() {
        val data = appPrefs.getData(ACCOUNTS_DATA)

        val split = Helpers.splitData(data)

        isSelectAccountOnBootEnabled = Helpers.parseBoolean(split, 0, false)
        // mIsAccountProtectedWithPassword
        // mAccountPassword
        val passwordSpecs = Helpers.parseArray(split, 3)
        isNoneAccountHidden = Helpers.parseBoolean(split, 4, false)

        passwords.clear()

        if (passwordSpecs != null) {
            for (passwordSpec in passwordSpecs) {
                val item = PasswordItem.fromString(passwordSpec)
                passwords[item.accountName] = item
            }
        }
    }

    private fun persistState() {
        appPrefs.setData(
            ACCOUNTS_DATA,
            Helpers.mergeData(
                isSelectAccountOnBootEnabled,
                null,
                null,
                Helpers.mergeArray(*passwords.values.toTypedArray()),
                isNoneAccountHidden
            )
        )
    }

    /**
     * Each account has its own password, even when another has its name (see Account.getProfileName)
     */
    private val profileName: String?
        get() {
            val account = mediaServiceManager.selectedAccountValue
            return account?.profileName
        }

    override fun onAccountChanged(account: Account?) {
        isPasswordAccepted = false
    }

    private class PasswordItem(var accountName: String?, var password: String?) {
        override fun toString(): String = Helpers.mergeObj(accountName, password)

        companion object {
            fun fromString(specs: String?): PasswordItem {
                val split = Helpers.splitObj(specs)

                if (split == null || split.size != 2) {
                    return PasswordItem(null, null)
                }

                return PasswordItem(Helpers.parseStr(split[0]), Helpers.parseStr(split[1]))
            }
        }
    }

    companion object {
        private const val ACCOUNTS_DATA = "accounts_data"
    }
}
