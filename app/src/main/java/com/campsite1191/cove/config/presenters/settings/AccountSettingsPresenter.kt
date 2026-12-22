package com.campsite1191.cove.config.presenters.settings

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.Drawable
import android.text.TextUtils
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.helpers.MessageHelpers
import com.campsite1191.cove.R
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.playback.models.ui.UiOptionItem
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.di.BrowseEntryPoint
import com.campsite1191.cove.di.YTSignInEntryPoint
import com.campsite1191.cove.presenter.base.BasePresenter
import com.campsite1191.cove.di.AccountSelectionEntryPoint
import com.campsite1191.cove.manager.MediaServiceManager
import com.campsite1191.cove.config.prefs.AccountsData
import com.campsite1191.cove.di.AccountsDataEntryPoint
import com.campsite1191.cove.config.prefs.AppPrefs
import com.campsite1191.cove.util.AppDialogUtil
import com.campsite1191.cove.util.IconFetcher
import com.campsite1191.cove.util.PasswordDialog
import com.campsite1191.cove.util.Utils

class AccountSettingsPresenter(context: Context) : BasePresenter<Void>(context) {
    private val mMediaServiceManager: MediaServiceManager = getServiceManager()

    fun unhold() {
        sInstance = null
    }

    fun show() {
        mMediaServiceManager.loadAccounts { accounts -> fetchImagesAndShowDialog(accounts) }
    }

    private fun fetchImagesAndShowDialog(accounts: List<Account>?) {
        IconFetcher.fetchDrawables(
            context!!,
            Helpers.map(accounts) { account -> account.avatarImageUrl },
            { icons -> createAndShowDialog(accounts, icons) }
        )
    }

    private fun createAndShowDialog(accounts: List<Account>?, icons: MutableList<Drawable?>?) {
        val settingsPresenter: AppDialogPresenter = AppDialogEntryPoint.from(context)

        appendSelectAccountSection(accounts, icons, settingsPresenter)
        appendSignInButton(settingsPresenter)
        appendSignOutSection(accounts, icons, settingsPresenter)
        appendProtectAccountWithPassword(settingsPresenter)
        appendCopySettingsSection(accounts, icons, settingsPresenter)
        appendSelectAccountOnBoot(settingsPresenter)
        appendHideNoneAccount(settingsPresenter)

        val account: Account? = getSignInService().getSelectedAccount()
        val accountIndex = if (accounts != null) accounts.indexOf(account) else -1
        val accountIcon: CharSequence? = if (accountIndex != -1) Utils.icon(icons!![accountIndex]) else null
        settingsPresenter.showDialog(
            if (account != null) TextUtils.concat(accountIcon, " ", account.name)
            else context!!.getString(R.string.settings_accounts),
            Runnable { unhold() }
        )
    }

    private fun appendSelectAccountSection(accounts: List<Account>?, icons: List<Drawable?>?, settingsPresenter: AppDialogPresenter) {
        if (accounts == null || accounts.isEmpty()) {
            return
        }

        val optionItems = mutableListOf<OptionItem>()
        // None is the choice only without an account selected: its list's value is the account's name otherwise
        var isAccountSelected = false

        for (account in accounts) {
            isAccountSelected = isAccountSelected or account.isSelected
        }

        optionItems.add(
            UiOptionItem.from(
                context!!.getString(R.string.dialog_account_none),
                {
                    AccountSelectionEntryPoint.from(context!!).selectAccount(null)
                    settingsPresenter.closeDialog()
                },
                !isAccountSelected
            )
        )

        var accountName: CharSequence = " (" + context!!.getString(R.string.dialog_account_none) + ")"

        var index = -1

        for (account in accounts) {
            index++
            val icon: CharSequence = Utils.icon(icons!![index])
            optionItems.add(
                UiOptionItem.from(
                    TextUtils.concat(icon, " ", getFullName(account)),
                    {
                        AccountSelectionEntryPoint.from(context!!).selectAccount(account)
                        settingsPresenter.closeDialog()
                    },
                    account.isSelected
                )
            )

            if (account.isSelected) {
                accountName = " (" + getSimpleName(account) + ")"
            }
        }

        val categoryTitle = context!!.getString(R.string.dialog_account_list)
        settingsPresenter.appendRadioCategory(categoryTitle, optionItems)
    }

    private fun appendSignOutSection(accounts: List<Account>?, icons: List<Drawable?>?, settingsPresenter: AppDialogPresenter) {
        if (accounts == null || accounts.isEmpty()) {
            return
        }

        val optionItems = mutableListOf<OptionItem>()

        var index = -1

        for (account in accounts) {
            index++
            val icon: CharSequence = Utils.icon(icons!![index])
            optionItems.add(
                UiOptionItem.from(
                    TextUtils.concat(icon, " ", getFullName(account))
                ) {
                    AppDialogUtil.showConfirmationDialog(
                        context!!, context!!.getString(R.string.dialog_remove_account), Runnable {
                            removeAccount(account)
                            settingsPresenter.closeDialog()
                            MessageHelpers.showMessage(context, R.string.msg_done)
                        }
                    )
                }
            )
        }

        settingsPresenter.appendStringsCategory(context!!.getString(R.string.dialog_remove_account), optionItems)
    }

    private fun appendSignInButton(settingsPresenter: AppDialogPresenter) {
        settingsPresenter.appendSingleButton(
            UiOptionItem.from(context!!.getString(R.string.dialog_add_account)) { YTSignInEntryPoint.from(context).start() }
        )
    }

    private fun appendSelectAccountOnBoot(settingsPresenter: AppDialogPresenter) {
        settingsPresenter.appendSingleSwitch(
            UiOptionItem.from(
                context!!.getString(R.string.select_account_on_boot),
                { optionItem -> AccountsDataEntryPoint.from(context).selectAccountOnBoot(optionItem.isSelected()) },
                AccountsDataEntryPoint.from(context).isSelectAccountOnBootEnabled()
            )
        )
    }

    /**
     * The account button goes from the last account back to the first, never to None
     */
    private fun appendHideNoneAccount(settingsPresenter: AppDialogPresenter) {
        val accountsData: AccountsData = AccountsDataEntryPoint.from(context)

        settingsPresenter.appendSingleSwitch(
            UiOptionItem.from(
                context!!.getString(R.string.hide_none_account, context!!.getString(R.string.dialog_account_none)),
                { optionItem -> accountsData.setNoneAccountHidden(optionItem.isSelected()) },
                accountsData.isNoneAccountHidden()
            )
        )
    }

    private fun appendProtectAccountWithPassword(settingsPresenter: AppDialogPresenter) {
        settingsPresenter.appendSingleSwitch(
            UiOptionItem.from(
                context!!.getString(R.string.protect_account_with_password),
                { optionItem ->
                    if (optionItem.isSelected()) {
                        showAddPasswordDialog(settingsPresenter)
                    } else {
                        showRemovePasswordDialog(settingsPresenter)
                    }
                },
                AccountsDataEntryPoint.from(context).accountPassword != null
            )
        )
    }

    /**
     * Into the selected account (or none) from another one
     */
    private fun appendCopySettingsSection(accounts: List<Account>?, icons: List<Drawable?>?, settingsPresenter: AppDialogPresenter) {
        if (accounts == null) {
            return
        }

        val optionItems = mutableListOf<OptionItem>()

        var index = -1

        for (account in accounts) {
            index++

            if (account.isSelected) {
                continue
            }

            val icon: CharSequence = Utils.icon(icons!![index])
            optionItems.add(
                UiOptionItem.from(
                    TextUtils.concat(icon, " ", getFullName(account))
                ) {
                    AppDialogUtil.showConfirmationDialog(
                        context!!,
                        context!!.getString(R.string.copy_settings_from_account_confirm, getSimpleName(account)),
                        Runnable {
                            AppPrefs.instance(context).copyProfileData(account)
                            BrowseEntryPoint.from(context).updateSections()
                            settingsPresenter.closeDialog()
                            MessageHelpers.showMessage(context, R.string.msg_done)
                        }
                    )
                }
            )
        }

        if (optionItems.isEmpty()) {
            return
        }

        settingsPresenter.appendStringsCategory(context!!.getString(R.string.copy_settings_from_account), optionItems)
    }

    private fun getFullName(account: Account): String? {
        return if (account.email != null) {
            String.format("%s (%s)", account.name, account.email)
        } else {
            account.name
        }
    }

    private fun getSimpleName(account: Account): String? = account.name ?: account.email

    private fun removeAccount(account: Account) {
        getSignInService().removeAccount(account)
        BrowseEntryPoint.from(context).refresh(false)
    }

    private fun showAddPasswordDialog(settingsPresenter: AppDialogPresenter) {
        settingsPresenter.closeDialog()
        PasswordDialog.showNew(
            context!!,
            context!!.getString(R.string.enter_account_password)
        ) { newValue ->
            AccountsDataEntryPoint.from(context).setAccountPassword(newValue)
            BrowseEntryPoint.from(context).updateSections()
            //onSuccess.run();
            true
        }
    }

    private fun showRemovePasswordDialog(settingsPresenter: AppDialogPresenter) {
        val password: String? = AccountsDataEntryPoint.from(context).accountPassword

        if (password == null) {
            return
        }

        settingsPresenter.closeDialog()
        PasswordDialog.showCheck(
            context!!,
            context!!.getString(R.string.enter_account_password),
            password
        ) { newValue ->
            if (Utils.passwordMatch(password, newValue)) {
                AccountsDataEntryPoint.from(context).setAccountPassword(null)
                BrowseEntryPoint.from(context).updateSections()
                //onSuccess.run();
                true
            } else {
                false
            }
        }
    }

    fun showCheckPasswordDialog() {
        val password: String? = AccountsDataEntryPoint.from(context).accountPassword

        if (password == null) {
            return
        }

        PasswordDialog.showCheck(
            context!!,
            context!!.getString(R.string.enter_account_password),
            password
        ) { newValue ->
            if (Utils.passwordMatch(password, newValue)) {
                AccountsDataEntryPoint.from(context).setPasswordAccepted(true)
                BrowseEntryPoint.from(context).updateSections()
                //onSuccess.run();
                true
            } else {
                false
            }
        }
    }

    companion object {
        private const val TAG = "AccountSettingsPresenter"

        @SuppressLint("StaticFieldLeak")
        private var sInstance: AccountSettingsPresenter? = null

        @JvmStatic
        fun instance(context: Context): AccountSettingsPresenter {
            if (sInstance == null) {
                sInstance = AccountSettingsPresenter(context)
            }

            sInstance!!.context = context

            return sInstance!!
        }
    }
}
