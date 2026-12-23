package com.campsite1191.cove.media.youtubeapi.service.internal

import com.campsite1191.cove.media.googlecommon.service.oauth.YouTubeAccount
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.util.helpers.Helpers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeAccountManagerTest {
    /**
     * Stored before each account had a profile of its own: the accounts with the same name shared the one named after it
     */
    @Test
    fun sameNameRestoredGetProfilesOfTheirOwn() {
        val accounts = listOf(
            stored("Nathan Grennan", "first@example.com"), stored("Other", "other@example.com"),
            stored("Nathan Grennan", "second@example.com"),
        )

        assertTrue(YouTubeAccountManager.assignProfileNames(accounts, true))

        assertEquals("Nathan_Grennan", accounts[0].profileName)
        assertNull(accounts[0].sharedProfileName)
        assertEquals("Other", accounts[1].profileName)
        assertNull(accounts[1].sharedProfileName)
        assertEquals("Nathan_Grennan#2", accounts[2].profileName)
        assertEquals("Nathan_Grennan", accounts[2].sharedProfileName)
    }

    /**
     * Signed in after: it never shared one, so it starts from the defaults
     */
    @Test
    fun sameNameAddedLaterStartsWithItsOwn() {
        val accounts = listOf(stored("Nathan Grennan", "first@example.com"))
        YouTubeAccountManager.assignProfileNames(accounts, true)

        accounts.add(stored("Nathan Grennan", "second@example.com"))
        accounts.add(stored("Nathan Grennan", "third@example.com"))

        assertTrue(YouTubeAccountManager.assignProfileNames(accounts, false))
        assertEquals("Nathan_Grennan", accounts[0].profileName)
        assertEquals("Nathan_Grennan#2", accounts[1].profileName)
        assertNull(accounts[1].sharedProfileName)
        assertEquals("Nathan_Grennan#3", accounts[2].profileName)
        assertNull(accounts[2].sharedProfileName)
    }

    /**
     * Kept as long as the account is: saved with it, and not given again
     */
    @Test
    fun profilesKeptWithTheAccount() {
        val accounts = listOf(stored("Nathan Grennan", "first@example.com"), stored("Nathan Grennan", "second@example.com"))
        YouTubeAccountManager.assignProfileNames(accounts, true)

        val restored = listOf(
            YouTubeAccount.from(accounts[1].toString())!!,
            YouTubeAccount.from(accounts[0].toString())!!,
        )

        assertFalse(YouTubeAccountManager.assignProfileNames(restored, true))
        assertEquals("Nathan_Grennan#2", restored[0].profileName)
        assertEquals("Nathan_Grennan", restored[0].sharedProfileName)
        assertEquals("Nathan_Grennan", restored[1].profileName)
    }

    /**
     * The account read again from YouTube (e.g. its new avatar) replaces the stored one: it keeps the profile
     */
    @Test
    fun profileKeptWhenTheAccountIsReadAgain() {
        val accounts = listOf(stored("Nathan Grennan", "first@example.com"), stored("Nathan Grennan", "second@example.com"))
        YouTubeAccountManager.assignProfileNames(accounts, true)
        val readAgain = stored("Nathan Grennan", "second@example.com")

        readAgain.merge(accounts[1])

        assertEquals("Nathan_Grennan#2", readAgain.profileName)
        assertEquals("Nathan_Grennan", readAgain.sharedProfileName)
    }

    /**
     * The number of the profile isn't the one of another account's name
     */
    @Test
    fun numberedProfileIsNotAnotherName() {
        val accounts = listOf(stored("Nathan Grennan#2", "numbered@example.com"))
        YouTubeAccountManager.assignProfileNames(accounts, false)

        accounts.add(stored("Nathan Grennan", "first@example.com"))
        accounts.add(stored("Nathan Grennan", "second@example.com"))
        YouTubeAccountManager.assignProfileNames(accounts, false)

        assertEquals("Nathan_Grennan#2", accounts[0].profileName)
        assertEquals("Nathan_Grennan", accounts[1].profileName)
        assertEquals("Nathan_Grennan#3", accounts[2].profileName)
    }

    /**
     * Before it has one: the one every account had
     */
    @Test
    fun namedAfterTheAccountUntilItHasOne() {
        assertEquals("Nathan_Grennan", stored("Nathan Grennan", "first@example.com").profileName)
        assertEquals(YouTubeAccount.ANONYMOUS_PROFILE_NAME, stored(null, "first@example.com").profileName)
    }

    /**
     * The profiles of the sign-in are read again on every start: one the user removed stays removed
     */
    @Test
    fun removedProfileNotReadAgain() {
        val stored = listOf(profile("Nathan Grennan", "first@example.com", null, "token"))

        assertNull(YouTubeAccountManager.readAgain(stored, profile("Brand channel", "first@example.com", "page-2", null), "token"))
    }

    @Test
    fun keptProfileReadAgain() {
        val stored = listOf(
            profile("Nathan Grennan", "first@example.com", null, "token"),
            profile("Brand channel", "first@example.com", "page-2", "token"),
        )
        val readAgain = profile("Brand channel", "first@example.com", "page-2", null)

        assertEquals(readAgain, YouTubeAccountManager.readAgain(stored, readAgain, "token"))
        assertEquals("token", readAgain.getRefreshToken())
    }

    /**
     * Renamed on YouTube since (e.g. a channel was made): still the stored one, by the sign-in's token
     */
    @Test
    fun renamedProfileReadAgain() {
        val stored = listOf(profile("Nathan", "first@example.com", null, "token"))
        val renamed = profile("Nathan Grennan", "first@example.com", null, null)

        assertEquals(renamed, YouTubeAccountManager.readAgain(stored, renamed, "token"))
    }

    /**
     * As YouTube gives it: without the token, which is the sign-in's (null)
     */
    private fun profile(name: String, email: String, pageIdToken: String?, refreshToken: String?): YouTubeAccount {
        val account = YouTubeAccount.from(Helpers.mergeData(0, name, null, false, "-", email, true, pageIdToken, name))!!
        account.setRefreshToken(refreshToken)
        return account
    }

    private fun listOf(vararg accounts: Account): MutableList<Account> {
        return ArrayList(accounts.asList())
    }

    /**
     * As kept before each account had a profile of its own
     */
    private fun stored(name: String?, email: String): YouTubeAccount {
        return YouTubeAccount.from(Helpers.mergeData(0, name, null, false, "refresh-token-$email", email, true, null, name))!!
    }
}
