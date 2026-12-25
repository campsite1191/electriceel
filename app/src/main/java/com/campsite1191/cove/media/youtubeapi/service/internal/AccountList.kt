package com.campsite1191.cove.media.youtubeapi.service.internal

import com.campsite1191.cove.media.googlecommon.service.oauth.YouTubeAccount
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * The accounts, always in [ORDER]: the same on every device and every start, whatever order they were signed in or read
 * again from YouTube in (see YouTubeAccountManager.syncStorage, on every start). An account added again replaces the stored one in its
 * place, so it moves only when its name, email or handle change.<br/>
 * Copy on write: fixes ConcurrentModificationException when using YouTubeAccountManager.getSelectedAccount. The changes are
 * synchronized: an add finds the place of the account and puts it there in more than one step.
 */
internal class AccountList : CopyOnWriteArrayList<Account>() {
    private val stateLock = ReentrantLock()
    override fun add(element: Account?): Boolean {
        (stateLock).withLock {
            if (element == null) {
                return false
            }

            val index = indexOf(element)

            if (index == -1) {
                super.add(getPlace(element, -1), element)
                return true
            }

            val matched = get(index)

            // Don't keep the other matches or you won't be able to enter to the account.
            // Matched before the merge, which can make the account match more of them.
            for (i in size - 1 downTo index + 1) {
                if (element == get(i)) {
                    super.removeAt(i)
                }
            }

            // Do merge after the matching not before!!!
            (element as YouTubeAccount).merge(matched)

            // Replaced, never removed first: the selected account is always found (see YouTubeAccountManager.getSelectedAccount)
            set(index, element)
            moveToPlace(index)

            return true
        }
    }

    override fun remove(element: Account?): Boolean {
        (stateLock).withLock {
            return super.remove(element)
        }
    }

    override fun clear() {
        (stateLock).withLock {
            super.clear()
        }
    }

    /**
     * The account at the index, once replaced by one with another name, email or handle: added in its place before it's removed
     * from the old one, so it's never away from the list
     */
    private fun moveToPlace(index: Int) {
        val account = get(index)
        val place = getPlace(account, index)

        if (place == index) {
            return
        }

        if (place < index) {
            super.add(place, account)
            super.removeAt(index + 1)
        } else {
            super.add(place + 1, account)
            super.removeAt(index)
        }
    }

    /**
     * @param index the account's own, or -1 when it isn't in the list
     * @return its index among the others: the one it has when it's in order, else after the others it doesn't come before
     */
    private fun getPlace(account: Account, index: Int): Int {
        var before = 0
        var notAfter = 0

        for (i in 0 until size) {
            if (i == index) {
                continue
            }

            val result = ORDER.compare(get(i), account)

            if (result < 0) {
                before++
            }

            if (result <= 0) {
                notAfter++
            }
        }

        return if (index in before..notAfter) index else notAfter
    }

    companion object {
        /**
         * By the name shown for the account (its name, else its email), ignoring the case, then by its email and its handle
         */
        val ORDER: Comparator<Account> = Comparator { first, second ->
            var result = compareText(getLabel(first), getLabel(second))

            if (result == 0) {
                result = compareText(first.email, second.email)
            }

            if (result == 0) {
                result = compareText(getChannelName(first), getChannelName(second))
            }

            result
        }

        /**
         * As shown (see the account picker and the account dialog)
         */
        private fun getLabel(account: Account): String? = account.name ?: account.email

        private fun getChannelName(account: Account): String? = if (account is YouTubeAccount) account.channelNameValue else null

        /**
         * Ignoring the case, then by it so the order never depends on another one. The missing ones last.
         */
        private fun compareText(first: String?, second: String?): Int {
            if (first == null || second == null) {
                return if (first == null) (if (second == null) 0 else 1) else -1
            }

            val result = String.CASE_INSENSITIVE_ORDER.compare(first, second)

            return if (result != 0) result else first.compareTo(second)
        }
    }
}
