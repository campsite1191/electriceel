package com.campsite1191.cove.media.youtubeapi.auth.V2

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.googlecommon.common.models.auth.AccessToken
import com.campsite1191.cove.media.googlecommon.common.models.auth.UserCode
import com.campsite1191.cove.media.googlecommon.common.models.auth.info.AccountInt
import com.campsite1191.cove.media.googlecommon.common.models.auth.info.AccountsList
import com.campsite1191.cove.media.youtubeapi.app.AppService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog
import retrofit2.Call
import retrofit2.Response

@RunWith(RobolectricTestRunner::class)
class AuthApiTest {
    private lateinit var mService: AuthApi
    private lateinit var mAppService: AppService

    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")

        ShadowLog.stream = System.out // catch Log class output

        mService = RetrofitHelper.create(AuthApi::class.java)
        mAppService = AppService.instance()

        RetrofitOkHttpHelper.authHeaders["Authorization"] = TestHelpers.getAuthorization()
    }

    @Test
    fun testThatUserIsAuthenticated() {
        val wrapper: Call<AccessToken> = mService.updateAccessToken(AuthApiHelper.getAccessTokenQuery(REFRESH_TOKEN, CLIENT_ID, CLIENT_SECRET))

        val execute: Response<AccessToken> = wrapper.execute()

        val token = execute.body()!!

        assertEquals("Auth type Bearer", "Bearer", token.getTokenType())
        assertTrue("Token not null", token.getAccessToken()!!.length > 50)
    }

    @Test
    fun testThatUserCanRefreshToken() {
        val wrapper: Call<AccessToken> = mService.updateAccessToken(
                AuthApiHelper.getAccessTokenQuery(REFRESH_TOKEN, CLIENT_ID, CLIENT_SECRET)
        )

        val execute: Response<AccessToken> = wrapper.execute()

        val token = execute.body()!!

        assertEquals("Auth type Bearer", "Bearer", token.getTokenType())
        assertTrue("Token not null", token.getAccessToken()!!.length > 50)
    }

    @Test
    fun testThatUserCodeFieldsNotEmpty() {
        val code = getUserCode()
        assertTrue(notEmpty(code.getUserCode()))
        assertTrue(notEmpty(code.getDeviceCode()))
    }

    @Test
    fun testThatUserStillNotSignedIn() {
        val token = getAccessToken()
        assertEquals("authorization_pending", token.getError())
    }

    @Test
    fun testThatAccountsListNotEmpty() {
        val wrapper: Call<AccountsList> = mService.getAccountsList(AuthApiHelper.getAccountsListQuery())

        val accountsList = RetrofitHelper.get(wrapper)!!

        var selectedAccount: AccountInt? = null

        for (account in accountsList.getAccounts()!!) {
            if (account.isSelected()) {
                selectedAccount = account
                break
            }
        }

        assertNotNull("Account not null", selectedAccount)
        assertNotNull("Account contains Name", selectedAccount!!.getName())
        assertNotNull("Account contains Thumbnails", selectedAccount.getThumbnails())
    }

    private fun notEmpty(userCode: String?): Boolean {
        System.out.println("Important code is: $userCode")
        return userCode != null && userCode.length > 5
    }

    private fun getUserCode(): UserCode {
        val userCode: Call<UserCode> = mService.getUserCode(AuthApiHelper.getUserCodeQuery(mAppService.getClientId()))
        val response: Response<UserCode> = userCode.execute()
        return response.body()!!
    }

    private fun getAccessToken(): AccessToken {
        val userCode = getUserCode()
        System.out.println("The user code is: " + userCode.getUserCode())

        val token: Call<AccessToken> = mService.getAccessToken(AuthApiHelper.getRefreshTokenQuery(userCode.getDeviceCode(), mAppService.getClientId(), mAppService.getClientSecret()))
        val response: Response<AccessToken> = token.execute()
        return response.body()!!
    }

    companion object {
        private const val CLIENT_ID = "861556708454-d6dlm3lh05idd8npek18k6be8ba3oc68.apps.googleusercontent.com"
        private const val CLIENT_SECRET = "SboVhoG9s0rNafixCSGGKXAT"
        private const val REFRESH_TOKEN = "1//0cXvGwadlFQ4ZCgYIARAAGAwSNwF-L9IrTZKtg_17mTcwUBMsJiSHXTnjWiW6A9Fddq9sHGfKZRIbKSh-7KgJ22ChDOTDtkbsmvU"
    }
}
