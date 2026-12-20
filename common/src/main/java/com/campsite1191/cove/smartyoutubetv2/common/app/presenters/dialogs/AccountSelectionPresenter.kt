package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.Drawable
import android.text.TextUtils
import com.campsite1191.cove.mediaserviceinterfaces.SignInService
import com.campsite1191.cove.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings.AccountSettingsPresenter
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AccountsData
import com.campsite1191.cove.smartyoutubetv2.common.utils.GlideIconFetcher
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils
import com.campsite1191.cove.youtubeapi.service.YouTubeServiceManager

class AccountSelectionPresenter(context: Context) : BasePresenter<Void>(context) {
    private val signInService: SignInService = YouTubeServiceManager.instance().getSignInService()

    fun show() {
        show(false)
    }

    fun show(force: Boolean) {
        if (!AccountsData.instance(context).isSelectAccountOnBootEnabled() && !force) {
            // user don't want to see selection dialog
            return
        }

        GlideIconFetcher.fetchDrawables(
            requireContext(),
            Helpers.map(signInService.getAccounts()) { account -> account.avatarImageUrl },
            { icons -> createAndShowDialog(signInService.getAccounts(), icons, force) }
        )
    }

    fun nextAccountOrDialog() {
        MediaServiceManager.instance().loadAccounts { accounts -> nextAccountOrDialog(accounts) }
    }

    fun unhold() {
        instance = null
    }

    private fun createAndShowDialog(accounts: List<Account>, icons: List<Drawable?>?, force: Boolean) {
        if (accounts.size <= 1 && !force) {
            return
        }

        val dialogPresenter = AppDialogPresenter.instance(context)

        appendAccountSelection(accounts, icons, dialogPresenter)

        dialogPresenter.showDialog(requireContext().getString(R.string.settings_accounts)) { unhold() }
    }

    private fun appendAccountSelection(
        accounts: List<Account>,
        icons: List<Drawable?>?,
        settingsPresenter: AppDialogPresenter
    ) {
        val optionItems = ArrayList<OptionItem>()

        optionItems.add(
            UiOptionItem.from(
                requireContext().getString(R.string.dialog_account_none),
                { _ ->
                    selectAccount(null)
                    settingsPresenter.closeDialog()
                },
                true
            )
        )

        var index = -1

        for (account in accounts) {
            index++
            val icon = Utils.icon(if (icons != null && accounts.size == icons.size) icons[index] else null)
            optionItems.add(
                UiOptionItem.from(
                    TextUtils.concat(icon, " ", formatAccount(account)),
                    { _ ->
                        selectAccount(account)
                        settingsPresenter.closeDialog()
                    },
                    account.isSelected
                )
            )
        }

        settingsPresenter.appendRadioCategory(requireContext().getString(R.string.dialog_account_list), optionItems)
    }

    private fun nextAccountOrDialog(accounts: List<Account>?) {
        if (accounts.isNullOrEmpty()) {
            AccountSettingsPresenter.instance(requireContext()).show()
            return
        }

        val current = getSelected(accounts)
        val next = getNext(accounts, current, AccountsData.instance(context).isNoneAccountHidden())

        // One account and None hidden: nothing to switch to
        if (next == current) {
            AccountSettingsPresenter.instance(requireContext()).show()
            return
        }

        selectAccount(next)
    }

    fun selectAccount(account: Account?) {
        signInService.selectAccount(account)
    }

    private fun formatAccount(account: Account): String? {
        val email = account.email

        return if (email != null) {
            String.format("%s (%s)", account.name, email)
        } else {
            account.name
        }
    }

    private fun requireContext(): Context = checkNotNull(context) { "No context" }

    companion object {
        @SuppressLint("StaticFieldLeak")
        private var instance: AccountSelectionPresenter? = null

        @JvmStatic
        fun instance(context: Context): AccountSelectionPresenter {
            val current = instance ?: AccountSelectionPresenter(context).also { instance = it }

            current.context = context

            return current
        }

        /**
         * @return null for None (no account)
         */
        @JvmStatic
        fun getSelected(accounts: List<Account>): Account? = accounts.firstOrNull { it.isSelected }

        /**
         * The account the account button switches to: the one after the current, None (null) after the last, the first after None.
         * With None hidden, the first after the last.
         *
         * @param current null for None
         */
        @JvmStatic
        fun getNext(accounts: List<Account>, current: Account?, isNoneHidden: Boolean): Account? {
            val nextIndex = accounts.indexOf(current) + 1

            if (nextIndex < accounts.size) {
                return accounts[nextIndex]
            }

            return if (isNoneHidden) accounts[0] else null
        }
    }
}
