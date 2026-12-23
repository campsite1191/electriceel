package com.campsite1191.cove.media.googleapi.oauth2

import android.util.Log
import com.campsite1191.cove.media.googlecommon.common.constants.ConstantsService
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.models.auth.AccessToken
import com.campsite1191.cove.media.googlecommon.common.models.auth.UserCode
import retrofit2.Call

class OAuth2Service private constructor() {
    private val mOAuth2Api: OAuth2Api = RetrofitHelper.create(OAuth2Api::class.java)

    /**
     * Returns user code that user should apply on the page<br></br>
     * <a href=https://youtube.com/activate>https://youtube.com/activate</a>
     * @return response with user code and device code
     */
    fun getUserCode(): UserCode? {
        val wrapper: Call<UserCode> = mOAuth2Api.getUserCode(getClientId(), OAuth2ApiHelper.DRIVE_SCOPE)
        return RetrofitHelper.get(wrapper)
    }

    /**
     * Note, before calling this method user should apply the 'user code' on the page<br></br>
     * <a href=https://youtube.com/activate>https://youtube.com/activate</a>
     * @param deviceCode the code contained inside the response of the method [.getUserCode]
     * @return refresh token that should be stored inside the app registry for future use
     */
    private fun getAccessToken(deviceCode: String?): AccessToken? {
        val wrapper: Call<AccessToken> =
            mOAuth2Api.getAccessToken(getClientId(), getClientSecret(), deviceCode, OAuth2ApiHelper.GRANT_TYPE)
        return RetrofitHelper.get(wrapper)
    }

    /**
     * Returns temporal access token that should be refreshed after some period of time
     * @param refreshToken token obtained from previous method
     * @return temporal access token
     */
    fun updateAccessToken(refreshToken: String?): AccessToken? {
        val wrapper: Call<AccessToken> = mOAuth2Api.updateAccessToken(
            getClientId(),
            getClientSecret(),
            OAuth2ApiHelper.GRANT_TYPE_REFRESH,
            refreshToken
        )
        return RetrofitHelper.getWithErrors(wrapper)
    }

    @Throws(InterruptedException::class)
    fun getAccessTokenWait(deviceCode: String?): AccessToken {
        var tokenResult: AccessToken? = null

        for (i in 0 until REFRESH_TOKEN_ATTEMPTS) {
            Thread.sleep(REFRESH_TOKEN_ATTEMPT_INTERVAL_MS)

            tokenResult = getAccessToken(deviceCode)

            if (tokenResult?.getRefreshToken() != null) {
                break
            }
        }

        val result = tokenResult

        if (result?.getRefreshToken() != null) {
            return result
        }

        val msg = String.format(
            "Error. Refresh token is empty!\nDebug data: device code: %s, client id: %s, client secret: %s\nError msg: %s",
            deviceCode,
            null, // mAppService.getClientId()
            null, // mAppService.getClientSecret()
            result?.getError() ?: ""
        )

        Log.e(TAG, msg)
        throw IllegalStateException(msg)
    }

    // fun getAccounts(): List<AccountInt> {
    //    val wrapper: Call<AccountsList> = mOAuth2Api.getAccountsList(OAuth2ApiHelper.getAccountsListQuery())
    //
    //    val accountsList: AccountsList? = RetrofitHelper.get(wrapper)
    //
    //    return accountsList?.getAccounts()
    // }

    private fun getClientId(): String? = ConstantsService.constants?.clientId

    private fun getClientSecret(): String? = ConstantsService.constants?.clientSecret

    companion object {
        private val TAG = OAuth2Service::class.java.simpleName
        private var sInstance: OAuth2Service? = null
        private const val REFRESH_TOKEN_ATTEMPTS = 200
        private const val REFRESH_TOKEN_ATTEMPT_INTERVAL_MS = 5_000L

        fun instance(): OAuth2Service {
            if (sInstance == null) {
                sInstance = OAuth2Service()
            }

            return sInstance!!
        }
    }
}
