package com.campsite1191.cove.media.youtubeapi.service.internal

import com.campsite1191.cove.media.googlecommon.service.oauth.YouTubeAccount
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.util.helpers.Helpers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class AccountListTest {
    /**
     * Read again from YouTube on every start (see YouTubeAccountManager.syncStorage): the accounts of the selected one's sign-in
     * went to the end, so the order depended on the account selected when the app started
     */
    @Test
    fun accountsReadAgainKeepTheirPlace() {
        val accounts = accountListOf(
            account("Alice", "alice@example.com", "token-a", "page-1"),
            account("Bob", "bob@example.com", "token-b", "page-2"),
            account("Carol", "carol@example.com", "token-a", "page-3")
        )

        val readAgain = account("Alice", "alice@example.com", "token-a", "page-1")
        accounts.add(readAgain)

        assertEquals(names("Alice", "Bob", "Carol"), namesOf(accounts))
        assertSame(readAgain, accounts[0])
    }

    /**
     * The order the accounts are signed in or stored in doesn't matter
     */
    @Test
    fun sameOrderWhateverTheOrderAdded() {
        val first = accountListOf(
            account("Carol", "carol@example.com", "token-c", "page-3"),
            account("alice", "alice@example.com", "token-a", "page-1"),
            account("Bob", "bob@example.com", "token-b", "page-2")
        )
        val second = accountListOf(
            account("Bob", "bob@example.com", "token-b", "page-2"),
            account("Carol", "carol@example.com", "token-c", "page-3"),
            account("alice", "alice@example.com", "token-a", "page-1")
        )

        assertEquals(names("alice", "Bob", "Carol"), namesOf(first))
        assertEquals(namesOf(first), namesOf(second))
    }

    /**
     * The one signed in last goes in its place, not at the end
     */
    @Test
    fun newAccountGoesInItsPlace() {
        val accounts = accountListOf(
            account("Alice", "alice@example.com", "token-a", "page-1"),
            account("Carol", "carol@example.com", "token-c", "page-3")
        )

        accounts.add(account("Bob", "bob@example.com", "token-b", "page-2"))

        assertEquals(names("Alice", "Bob", "Carol"), namesOf(accounts))
    }

    /**
     * Renamed, e.g. once it has a channel: it's matched by its token and page and moves to its new place
     */
    @Test
    fun renamedAccountMovesToItsNewPlace() {
        val accounts = accountListOf(
            account("Alice", "alice@example.com", "token-a", "page-1"),
            account("Bob", "bob@example.com", "token-b", "page-2"),
            account("Carol", "carol@example.com", "token-c", "page-3")
        )

        accounts.add(account("Zed", "alice@example.com", "token-a", "page-1"))
        assertEquals(names("Bob", "Carol", "Zed"), namesOf(accounts))

        accounts.add(account("Aaron", "carol@example.com", "token-c", "page-3"))
        assertEquals(names("Aaron", "Bob", "Zed"), namesOf(accounts))
    }

    /**
     * Same name: by the email, then the handle
     */
    @Test
    fun sameNameByEmailThenHandle() {
        val accounts = accountListOf(
            account("Nathan", "second@example.com", "token-2", "page-2"),
            account("Nathan", "first@example.com", "token-1", "page-1", "@zed"),
            account("Nathan", "first@example.com", "token-3", "page-3", "@alice")
        )

        assertEquals("@alice", (accounts[0] as YouTubeAccount).getChannelName())
        assertEquals("@zed", (accounts[1] as YouTubeAccount).getChannelName())
        assertEquals("second@example.com", accounts[2].email)
    }

    /**
     * Without a name it's shown, and sorted, by its email
     */
    @Test
    fun namelessByItsEmail() {
        val accounts = accountListOf(
            account("Carol", "carol@example.com", "token-c", "page-3"),
            account(null, "bob@example.com", "token-b", "page-2"),
            account("Alice", "alice@example.com", "token-a", "page-1")
        )

        assertEquals("Alice", accounts[0].name)
        assertEquals("bob@example.com", accounts[1].email)
        assertEquals("Carol", accounts[2].name)
    }

    /**
     * The stored one's profile and token stay with the account read again; the other matches are dropped
     */
    @Test
    fun readAgainMergedAndDuplicatesDropped() {
        val accounts = AccountList()
        val stored = account("Alice", "alice@example.com", "token-a", "page-1")
        stored.setProfileName("Alice", null)
        accounts.add(stored)
        accounts.add(account("Bob", "bob@example.com", "token-b", "page-2"))
        // Matches Alice by name only: stored before the page was known
        accounts.addAll(accountListOf(account("Alice", null, "token-old", null)))

        val readAgain = account("Alice", "alice@example.com", null, null)
        accounts.add(readAgain)

        assertEquals(names("Alice", "Bob"), namesOf(accounts))
        assertSame(readAgain, accounts[0])
        assertEquals("token-a", readAgain.getRefreshToken())
        assertEquals("page-1", readAgain.getPageIdToken())
        assertEquals("Alice", readAgain.profileName)
    }

    private fun accountListOf(vararg accounts: Account): AccountList {
        val list = AccountList()

        for (account in accounts) {
            list.add(account)
        }

        return list
    }

    private fun account(name: String?, email: String?, token: String?, pageId: String?): YouTubeAccount {
        return account(name, email, token, pageId, null)
    }

    private fun account(name: String?, email: String?, token: String?, pageId: String?, channelName: String?): YouTubeAccount {
        val account = YouTubeAccount.from(Helpers.mergeData(0, name, null, false, "pending", email, true, pageId, channelName))!!
        account.setRefreshToken(token)
        return account
    }

    private fun names(vararg names: String): List<String> {
        val result = ArrayList<String>()

        for (name in names) {
            result.add(name)
        }

        return result
    }

    private fun namesOf(accounts: List<Account>): List<String?> {
        val result = ArrayList<String?>()

        for (account in accounts) {
            result.add(account.name)
        }

        return result
    }
}
