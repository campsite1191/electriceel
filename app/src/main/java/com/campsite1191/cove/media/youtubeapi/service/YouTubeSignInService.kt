package com.campsite1191.cove.media.youtubeapi.service

import android.util.Log
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.models.auth.AccessToken
import com.campsite1191.cove.media.googlecommon.common.models.auth.AuthHeader
import com.campsite1191.cove.media.googlecommon.common.models.auth.info.AccountInt
import com.campsite1191.cove.media.googlecommon.service.oauth.YouTubeAccount
import com.campsite1191.cove.media.mediaserviceinterfaces.SignInService
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.media.youtubeapi.auth.AuthService
import com.campsite1191.cove.media.youtubeapi.service.internal.KeptTokens
import com.campsite1191.cove.media.youtubeapi.service.internal.YouTubeAccountManager
import com.campsite1191.cove.util.coroutines.Coroutines
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.prefs.GlobalPreferences
import java.util.concurrent.Callable
import kotlinx.coroutines.flow.Flow
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

class YouTubeSignInService private constructor() : SignInService {
    private val stateLock = ReentrantLock()
    companion object {
        private val TAG = YouTubeSignInService::class.java.simpleName
        private const val MAX_REJECTED_HEADERS = 8
        private var singleton: YouTubeSignInService? = null

        val instance: YouTubeSignInService
            get() {

                if (singleton == null) {
                    singleton = YouTubeSignInService()
                }

                return requireNotNull(singleton)
                    }

        private val authService: AuthService get() = AuthService.instance

        private fun getProfileName(account: Account?): String? = account?.profileName
    }

    private val accountManager: YouTubeAccountManager = YouTubeAccountManager.instance(this)

    /**
     * Of the selected account, made again before it expires (see AuthHeader#isFresh)
     */
    private var authHeaderValue: AuthHeader? = null

    /**
     * One update of the authorization header at a time, the others wait for it. Not this object's lock, which selectAccount takes:
     * the update makes requests, which can take long (e.g. a slow network), and the account is changed on the main thread.
     */
    private val authHeadersLock: ReentrantLock = ReentrantLock()

    /**
     * Changes when the header is invalidated, e.g. with the account (see invalidateCache): an update made before isn't used
     */
    private var authHeadersVersion: Int = 0

    /**
     * Of the header the stored accounts are being synced with (see syncAccounts), -1 for none: one sync per header at a time
     */
    private var accountsSyncVersion: Int = -1

    /**
     * The header kept by a run before may be taken (see KeptTokens), till one this run had is invalidated: then a new one is made
     */
    private var mayTakeKeptHeaderValue: Boolean = true

    /**
     * The account of the requests made on this thread, when it has one of its own (see callAs)
     */
    private val callAccountValue: ThreadLocal<CallAccount> = ThreadLocal()

    /**
     * The authorization header of each refresh token the calls used (see callAs)
     */
    private val callAuthorizations: MutableMap<String, AuthHeader> = HashMap()

    /**
     * Of the headers a request got 401 with, the refresh token each was made from, null for the selected account's: a request made with
     * one later (e.g. by a call that had it already) is retried with the one made instead (see onUnauthorized)
     */
    private val rejectedHeadersLock = ReentrantLock()
    private val rejectedHeaders: MutableMap<String, String?> = object : LinkedHashMap<String, String?>() {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String?>?): Boolean = size > MAX_REJECTED_HEADERS
    }

    /**
     * When a 401 last made a header be made again (see AuthHeader#MIN_UNAUTHORIZED_INTERVAL_MS). Guarded by mRejectedHeaders.
     */
    private var unauthorizedTimeMs: Long = 0

    private val callAuthorizationsLock: ReentrantLock = ReentrantLock()

    private class CallAccount(val account: Account?)

    init {
        RetrofitOkHttpHelper.addUnauthorizedHandler(this::onUnauthorized)

        GlobalPreferencesEntryPoint.updateOnInit {
            accountManager.init()
            try {
                updateAuthHeadersIfNeeded()
            } catch (e: Exception) {
                // Host not found
                e.printStackTrace()
            }
        }
    }

    override fun signInObserve(): Flow<String> = accountManager.signInObserve()

    fun checkAuth() {
        updateAuthHeadersIfNeeded()
    }

    private fun updateAuthHeadersIfNeeded() {
        (authHeadersLock).withLock {
            while (!updateAuthHeaders()) {
                Log.d(TAG, "Authorization header invalidated while updated. Updating again...")
            }
        }
    }

    /**
     * The requests are made off this object's lock, what they get is set under it
     * @return false when invalidated meanwhile (e.g. the account changed): it's not set
     */
    private fun updateAuthHeaders(): Boolean {
        var version = -1
        var account: Account? = null
        var mayTakeKeptHeader = false

        (stateLock).withLock {
            val authHeader = authHeaderValue

            if (authHeader != null &&
                Helpers.equals(authHeader.header, RetrofitOkHttpHelper.authHeaders["Authorization"]) &&
                authHeader.isFresh()
            ) {
                return true
            }

            version = authHeadersVersion
            account = accountManager.selectedAccountValue
            mayTakeKeptHeader = mayTakeKeptHeaderValue
        }

        val refreshToken = if (account != null) (account as YouTubeAccount).refreshTokenValue else null
        // The one a run before made for the account, while it's fresh: the first requests don't wait for a new one
        var authHeader: AuthHeader? = if (mayTakeKeptHeader) KeptTokens.loadAuthHeader(refreshToken) else null

        if (authHeader == null) {
            // get or create authorization on fly
            authHeader = createAuthHeader(refreshToken)
            KeptTokens.storeAuthHeader(refreshToken, authHeader)
        }

        (stateLock).withLock {
            if (version != authHeadersVersion) {
                return false
            }

            authHeaderValue = authHeader
            syncWithRetrofit()
        }

        syncAccounts(version)

        return true
    }

    /**
     * The avatars, names and emails of the stored accounts, once, fetched with the header just set. On their own thread: what waits for
     * the header (e.g. a video's formats) doesn't need them.
     * Another update sets a header meanwhile only for another account, which changes the version: then they're synced on the next update.
     */
    private fun syncAccounts(version: Int) {
        (stateLock).withLock {
            if (accountsSyncVersion == version || accountManager.isStorageSynced()) {
                return
            }

            accountsSyncVersion = version
        }

        Coroutines.runAsync {
            try {
                val accounts: List<AccountInt>? = accountManager.accountsToSync

                (stateLock).withLock {
                    if (version == authHeadersVersion) {
                        accountManager.syncStorage(accounts)
                    }
                }
            } finally {
                (stateLock).withLock {
                    if (accountsSyncVersion == version) {
                        accountsSyncVersion = -1
                    }
                }
            }
        }
    }

    override fun isSigned(): Boolean {
        // Condition created for the case when a device in offline mode.
        return accountManager.selectedAccountValue != null
    }

    override val accountsProp: List<Account> get() = accountManager.accountsProp ?: emptyList()

    override val selectedAccountValue: Account? get() = accountManager.selectedAccountValue

    fun invalidateCache() {
        stateLock.withLock {
            if (authHeaderValue != null) {
                mayTakeKeptHeaderValue = false
            }

            authHeaderValue = null
            authHeadersVersion++
        }
    }

    // Fix empty content when quickly switch accounts???
    // An update of the header isn't waited for (see updateAuthHeaders): one made for the account before isn't used.
    override fun selectAccount(account: Account?) {
        stateLock.withLock {
            accountManager.selectAccount(account)
        }
    }

    override fun removeAccount(account: Account?) {
        stateLock.withLock {
            accountManager.removeAccount(account)
        }
    }

    override fun printDebugInfo(): String {
        var name = "none"
        var header = "none"
        var token = "none"

        if (authHeaderValue != null) {
            header = "ok"
        }

        val account = selectedAccountValue

        if (account is YouTubeAccount) {
            if (account.name != null) {
                name = "ok"
            }
            if (account.refreshTokenValue != null) {
                token = "ok"
            }
        }

        return String.format("name=%s;header=%s;token=%s", name, header, token)
    }

    /**
     * Authorization should be updated periodically (see expire_in field in response)
     */
    private fun createAuthHeader(refreshToken: String?): AuthHeader? {
        Log.d(TAG, "Updating authorization header...")

        val createdMs = System.currentTimeMillis()
        val authHeader = AuthHeader.from(obtainAccessToken(refreshToken), createdMs)

        if (authHeader == null) {
            Log.e(TAG, "Access token is null!")
        }

        return authHeader
    }

    private fun obtainAccessToken(refreshToken: String?): AccessToken? {
        // We don't have context, so can't create instance here.
        // Let's hope someone already created one for us.
        if (!GlobalPreferencesEntryPoint.isInitialized()) {
            Log.e(TAG, "GlobalPreferences is null!")
            return null
        }

        var token: AccessToken? = null

        if (refreshToken != null) {
            token = authService.updateAccessToken(refreshToken)
        }

        return token
    }

    private fun syncWithRetrofit() {
        if (Helpers.isJUnitTest()) {
            return
        }

        val headers = RetrofitOkHttpHelper.authHeaders
        headers.clear()

        val selectedAccount = selectedAccountValue
        val authHeader = authHeaderValue

        if (authHeader != null && selectedAccount != null) {
            headers["Authorization"] = requireNotNull(authHeader.header)
            val pageIdToken = (selectedAccount as YouTubeAccount).pageIdTokenValue
            if (pageIdToken != null) {
                // Apply branded account rights (restricted videos). Branded refresh token with current account page id.
                headers["X-Goog-Pageid"] = pageIdToken
            }
        }
    }

    @Throws(Exception::class)
    override fun <T> callAs(account: Account?, callable: Callable<T>): T {
        val previous = callAccountValue.get()
        callAccountValue.set(CallAccount(account))

        try {
            return RetrofitOkHttpHelper.callWithAuthHeaders(createCallAuthHeaders(account), callable)
        } finally {
            if (previous != null) {
                callAccountValue.set(previous)
            } else {
                callAccountValue.remove()
            }
        }
    }

    /**
     * The requests made on this thread are the selected account's (see callAs): the data kept on the device for it is theirs too
     */
    val isSelectedAccountCall: Boolean
        get() {
            val callAccount = callAccountValue.get()

            if (callAccount == null) {
                return true
            }

            return Helpers.equals(getProfileName(callAccount.account), getProfileName(selectedAccountValue))
        }

    /**
     * Built like the selected account's (see syncWithRetrofit)
     * @throws IllegalStateException the account can't sign in (e.g. offline): its requests aren't made signed out instead
     */
    private fun createCallAuthHeaders(account: Account?): MutableMap<String, String> {
        val headers: MutableMap<String, String> = HashMap()

        if (account !is YouTubeAccount) { // signed out
            return headers
        }

        val authorizationHeader = getCallAuthorizationHeader(account.refreshTokenValue)

        if (authorizationHeader == null) {
            throw IllegalStateException("Can't sign in the account " + account.name)
        }

        headers["Authorization"] = authorizationHeader

        if (account.pageIdTokenValue != null) {
            // Apply branded account rights (restricted videos). Branded refresh token with current account page id.
            headers["X-Goog-Pageid"] = requireNotNull(account.pageIdTokenValue)
        }

        return headers
    }

    private fun getCallAuthorizationHeader(refreshToken: String?): String? {
        if (refreshToken == null) {
            return null
        }

        // Not the lock of the selected account's: its header isn't held up by these
        (callAuthorizationsLock).withLock {
            val authorization = callAuthorizations[refreshToken]

            if (authorization != null && authorization.isFresh()) {
                return authorization.header
            }

            val authHeader = createAuthHeader(refreshToken)

            if (authHeader != null) {
                callAuthorizations[refreshToken] = authHeader
            }

            return authHeader?.header
        }
    }

    /**
     * A request with the header got 401: its token was revoked or expired early (e.g. the password was changed). The header is made
     * again, once for all the requests that had it, and not taken from the kept ones (see KeptTokens).
     * Locks: this object's is never held while waiting for the calls', which waits for their token requests (see
     * getCallAuthorizationHeader); mRejectedHeaders' is taken last and holds nothing up.
     * @return the header to retry with, null when it isn't one of this service's
     */
    private fun onUnauthorized(header: String): String? {
        var refreshToken: String?
        var isRejected: Boolean

        (callAuthorizationsLock).withLock {
            (rejectedHeadersLock).withLock {
                isRejected = rejectedHeaders.containsKey(header)
                refreshToken = if (isRejected) rejectedHeaders[header] else findCallRefreshToken(header)

                if (!isRejected && refreshToken != null) {
                    if (!mayRemakeOnUnauthorized()) {
                        return null
                    }

                    callAuthorizations.remove(refreshToken)
                    rejectedHeaders[header] = refreshToken
                    isRejected = true
                }
            }
        }

        if (!isRejected) {
            (stateLock).withLock {
                (rejectedHeadersLock).withLock {
                    if (rejectedHeaders.containsKey(header)) {
                        // By another request meanwhile
                        refreshToken = rejectedHeaders[header]
                    } else if (authHeaderValue != null && header == requireNotNull(authHeaderValue).header && mayRemakeOnUnauthorized()) {
                        rejectedHeaders[header] = null
                        invalidateCache()
                    } else {
                        return null
                    }
                }
            }

            KeptTokens.clearAuthHeader(header)
        }

        if (refreshToken != null) {
            return getCallAuthorizationHeader(refreshToken)
        }

        updateAuthHeadersIfNeeded()
        val authHeader = authHeaderValue

        return authHeader?.header
    }

    /**
     * Under mRejectedHeaders' lock
     */
    private fun mayRemakeOnUnauthorized(): Boolean {
        val nowMs = System.currentTimeMillis()

        if (nowMs >= unauthorizedTimeMs && nowMs - unauthorizedTimeMs < AuthHeader.MIN_UNAUTHORIZED_INTERVAL_MS) {
            return false
        }

        unauthorizedTimeMs = nowMs

        return true
    }

    /**
     * Of a call's header (see callAs), null for another one
     */
    private fun findCallRefreshToken(header: String): String? {
        for ((refreshToken, authHeader) in callAuthorizations) {
            if (header == authHeader.header) {
                return refreshToken
            }
        }

        return null
    }

    override fun addOnAccountChange(listener: SignInService.OnAccountChange?) {
        accountManager.addOnAccountChange(listener)
    }
}
