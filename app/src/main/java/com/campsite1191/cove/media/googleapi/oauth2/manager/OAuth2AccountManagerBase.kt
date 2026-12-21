package com.campsite1191.cove.media.googleapi.oauth2.manager

import android.util.Log
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.models.auth.AccessToken
import com.campsite1191.cove.media.googlecommon.common.models.auth.AuthHeader
import com.campsite1191.cove.media.googlecommon.service.oauth.YouTubeAccount
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.sharedutils.helpers.Helpers

abstract class OAuth2AccountManagerBase {
    /**
     * Made again before it expires (see AuthHeader#isFresh)
     */
    private var mAuthHeader: AuthHeader? = null

    /**
     * The last one a request got 401 with: a request made with it later is retried with the one made instead (see onUnauthorized)
     */
    private var mRejectedHeader: String? = null

    /**
     * When a 401 last made the header be made again (see AuthHeader#MIN_UNAUTHORIZED_INTERVAL_MS)
     */
    private var mUnauthorizedTimeMs: Long = 0

    protected constructor() {
        RetrofitOkHttpHelper.addUnauthorizedHandler { header -> onUnauthorized(header) }
    }

    protected abstract fun getSelectedAccount(): Account?

    protected abstract fun obtainAccessToken(refreshToken: String?): AccessToken?

    fun checkAuth() {
        updateAuthHeadersIfNeeded()
    }

    protected fun updateAuthHeadersIfNeeded() {
        val authHeader = mAuthHeader

        if (authHeader != null && Helpers.equals(authHeader.header, RetrofitOkHttpHelper.authHeaders["Authorization"])
            && authHeader.isFresh()
        ) {
            return
        }

        updateAuthHeaders()
    }

    private fun updateAuthHeaders() {
        val account = getSelectedAccount()
        val refreshToken = if (account != null) (account as YouTubeAccount).getRefreshToken() else null
        // get or create authorization on fly
        mAuthHeader = createAuthHeader(refreshToken)
        syncWithRetrofit()
    }

    /**
     * For testing purposes
     */
    fun setAuthorizationHeader(authorizationHeader: String?) {
        mAuthHeader = AuthHeader.of(authorizationHeader, System.currentTimeMillis(), 0)

        syncWithRetrofit()
    }

    fun invalidateCache() {
        mAuthHeader = null
    }

    /**
     * A request with the header got 401: its token was revoked or expired early. It's made again, once for the requests that had it.
     * @return the header to retry with, null when it isn't this manager's
     */
    @Synchronized
    private fun onUnauthorized(header: String): String? {
        if (header != mRejectedHeader) {
            val nowMs = System.currentTimeMillis()

            if (mAuthHeader == null || header != mAuthHeader?.header
                || (nowMs >= mUnauthorizedTimeMs && nowMs - mUnauthorizedTimeMs < AuthHeader.MIN_UNAUTHORIZED_INTERVAL_MS)
            ) {
                return null
            }

            mUnauthorizedTimeMs = nowMs
            mRejectedHeader = header
            invalidateCache()
        }

        updateAuthHeadersIfNeeded()

        return mAuthHeader?.header
    }

    /**
     * Authorization should be updated periodically (see expire_in field in response)
     */
    @Synchronized
    private fun createAuthHeader(refreshToken: String?): AuthHeader? {
        Log.d(TAG, "Updating authorization header...")

        val authHeader = AuthHeader.from(obtainAccessToken(refreshToken), System.currentTimeMillis())

        if (authHeader == null) {
            Log.e(TAG, "Access token is null!")
        }

        return authHeader
    }

    private fun syncWithRetrofit() {
        if (Helpers.isJUnitTest()) {
            return
        }

        val headers = RetrofitOkHttpHelper.authHeaders
        headers.clear()

        val authHeader = mAuthHeader
        val account = getSelectedAccount()

        if (authHeader != null && account != null) {
            authHeader.header?.let { headers["Authorization"] = it }
            val pageIdToken = (account as YouTubeAccount).getPageIdToken()
            if (pageIdToken != null) {
                // Apply branded account rights (restricted videos). Branded refresh token with current account page id.
                headers["X-Goog-Pageid"] = pageIdToken
            }
        }
    }

    companion object {
        private val TAG = OAuth2AccountManagerBase::class.java.simpleName
    }
}
