package com.campsite1191.cove.media.youtubeapi.auth

import android.util.Log
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.models.auth.AccessToken
import com.campsite1191.cove.media.googlecommon.common.models.auth.UserCode
import com.campsite1191.cove.media.googlecommon.common.models.auth.info.AccountInt
import com.campsite1191.cove.media.googlecommon.common.models.auth.info.AccountsList
import com.campsite1191.cove.media.youtubeapi.app.AppService
import retrofit2.Call

class AuthService private constructor() {
    private val authApi: AuthApi = RetrofitHelper.create(AuthApi::class.java)
    private val appService: AppService = AppService.instance

    /**
     * Returns user code that user should apply on the page<br></br>
     * <a href=https://youtube.com/activate>https://youtube.com/activate</a>
     * @return response with user code and device code
     */
    val userCodeValue: UserCode? get() {
        val wrapper: Call<UserCode> = authApi.getUserCode(
            AuthApiHelper.getUserCodeQuery(appService.clientId)
        )
        return RetrofitHelper.get(wrapper)
    }

    /**
     * Note, before calling this method user should apply the 'user code' on the page<br></br>
     * <a href=https://youtube.com/activate>https://youtube.com/activate</a>
     * @param deviceCode the code contained inside the response of the method [.getUserCode]
     * @return refresh token that should be stored inside the app registry for future use
     */
    fun getAccessToken(deviceCode: String?): AccessToken? {
        val wrapper: Call<AccessToken> = authApi.getAccessToken(
            AuthApiHelper.getRefreshTokenQuery(
                deviceCode,
                appService.clientId,
                appService.clientSecret
            )
        )
        return RetrofitHelper.get(wrapper)
    }

    /**
     * Returns temporal access token that should be refreshed after some period of time
     * @param refreshToken token obtained from previous method
     * @return temporal access token
     */
    fun updateAccessToken(refreshToken: String?): AccessToken? {
        val wrapper: Call<AccessToken> = authApi.updateAccessToken(
            AuthApiHelper.getAccessTokenQuery(
                refreshToken,
                appService.clientId,
                appService.clientSecret
            )
        )
        return RetrofitHelper.getWithErrors(wrapper)
    }

    @Throws(InterruptedException::class)
    fun getAccessTokenWait(deviceCode: String?): AccessToken {
        var tokenResult: AccessToken? = null

        for (i in 0 until REFRESH_TOKEN_ATTEMPTS) {
            Thread.sleep(REFRESH_TOKEN_ATTEMPT_INTERVAL_MS)

            tokenResult = getAccessToken(deviceCode)

            if (tokenResult?.refreshTokenValue != null) {
                break
            }
        }

        val result = tokenResult

        if (result?.refreshTokenValue != null) {
            return result
        }

        val msg = String.format(
            "Error. Refresh token is empty!\nDebug data: device code: %s, client id: %s, client secret: %s\nError msg: %s",
            deviceCode,
            appService.clientId,
            appService.clientSecret,
            result?.errorProp ?: ""
        )

        Log.e(TAG, msg)
        throw IllegalStateException(msg)
    }

    /**
     * NOTE: Requires the auth header to be set before the call
     */
    val accountsProp: List<AccountInt>? get() {
        val wrapper: Call<AccountsList> = authApi.getAccountsList(AuthApiHelper.accountsListQuery)

        val accountsList: AccountsList? = RetrofitHelper.get(wrapper)

        return accountsList?.accountsProp
    }

    companion object {
        private val TAG = AuthService::class.java.simpleName
        private var singleton: AuthService? = null
        private const val REFRESH_TOKEN_ATTEMPTS = 200
        private const val REFRESH_TOKEN_ATTEMPT_INTERVAL_MS = 3_000L

        val instance: AuthService
            get() {

                if (singleton == null) {
                    singleton = AuthService()
                }

                return requireNotNull(singleton)
                    }
    }
}
