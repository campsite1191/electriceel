package com.campsite1191.cove.presenter.dialogs

import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The account the account button of the classic skin switches to: None (no account) comes after the last one, unless it's
 * hidden (User interface > Skins)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class AccountSelectionPresenterTest {
    @Test
    fun noneAfterTheLastAccount() {
        assertSame(SECOND, AccountSelectionPresenter.getNext(ACCOUNTS, FIRST, false))
        assertNull(AccountSelectionPresenter.getNext(ACCOUNTS, SECOND, false))
        assertSame(FIRST, AccountSelectionPresenter.getNext(ACCOUNTS, null, false))
    }

    @Test
    fun firstAfterTheLastAccountWithNoneHidden() {
        assertSame(SECOND, AccountSelectionPresenter.getNext(ACCOUNTS, FIRST, true))
        assertSame(FIRST, AccountSelectionPresenter.getNext(ACCOUNTS, SECOND, true))
    }

    /**
     * None picked elsewhere (the Accounts settings): the button goes on to the first account
     */
    @Test
    fun firstAfterNoneWithNoneHidden() {
        assertSame(FIRST, AccountSelectionPresenter.getNext(ACCOUNTS, null, true))
    }

    @Test
    fun oneAccountSwitchesWithNone() {
        val accounts = listOf(FIRST)

        assertNull(AccountSelectionPresenter.getNext(accounts, FIRST, false))
        assertSame(FIRST, AccountSelectionPresenter.getNext(accounts, null, false))
    }

    /**
     * Nothing to switch to: the presenter opens the Accounts settings instead
     */
    @Test
    fun oneAccountStaysWithNoneHidden() {
        assertSame(FIRST, AccountSelectionPresenter.getNext(listOf(FIRST), FIRST, true))
    }

    @Test
    fun selectedAccount() {
        val selected = account("Selected", true)

        assertSame(selected, AccountSelectionPresenter.getSelected(listOf(FIRST, selected)))
    }

    @Test
    fun noSelectedAccountIsNone() {
        assertNull(AccountSelectionPresenter.getSelected(ACCOUNTS))
    }

    companion object {
        private fun account(accountName: String, selected: Boolean): Account = object : Account {
            override val id: Int = accountName.hashCode()
            override val name: String = accountName
            override val email: String? = null
            override val avatarImageUrl: String? = null
            override val isSelected: Boolean = selected
            override val isEmpty: Boolean = false
            override val profileName: String = accountName
            override val sharedProfileName: String? = null

            override fun hasChannel(): Boolean = true
        }

        private val FIRST = account("First", false)
        private val SECOND = account("Second", false)
        private val ACCOUNTS = listOf(FIRST, SECOND)
    }
}
