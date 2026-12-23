package com.campsite1191.cove.media.googleapi.oauth2

import com.campsite1191.cove.media.googlecommon.common.constants.ConstantsService
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.googlecommon.common.models.auth.AccessToken
import com.campsite1191.cove.media.googlecommon.common.models.auth.UserCode
import com.campsite1191.cove.util.helpers.Helpers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog
import retrofit2.Call
import retrofit2.Response

@RunWith(RobolectricTestRunner::class)
class OAuth2ApiTest {
    private lateinit var service: OAuth2Api

    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")

        ShadowLog.stream = System.out // catch Log class output

        service = RetrofitHelper.create(OAuth2Api::class.java)

        RetrofitOkHttpHelper.disableCompression = true
        RetrofitOkHttpHelper.authHeaders.clear()
    }

    @Test
    fun testThatUserCanUpdateAccessToken() {
        val wrapper: Call<AccessToken> = service.updateAccessToken(
            getClientId(),
            getClientSecret(),
            OAuth2ApiHelper.GRANT_TYPE_REFRESH,
            TestHelpers.getDriveRefreshToken()
        )

        val token = RetrofitHelper.getWithErrors(wrapper)!!

        assertEquals("Auth type Bearer", "Bearer", token.getTokenType())
        assertTrue("Token not null", token.getAccessToken()!!.length > 50)
    }

    @Test
    fun testThatUserCodeFieldsNotEmpty() {
        val code = getUserCode()!!

        assertTrue(notEmpty(code.getUserCode()))
        assertTrue(notEmpty(code.getDeviceCode()))
        assertTrue(notEmpty(code.getVerificationUrl()))
        assertTrue(code.getInterval() > 0)
        assertTrue(code.getExpiresIn() > 0)
    }

    @Test
    fun testThatUserStillNotSignedIn() {
        try {
            getAccessToken()
            assertTrue("This part shouldn't be executed", true)
        } catch (e: IllegalStateException) {
            assertTrue("Waiting till the user enter the code...", Helpers.contains(e.message, "authorization_pending"))
        }
    }

    private fun notEmpty(userCode: String?): Boolean {
        println("Important code is: $userCode")
        return userCode != null && userCode.length > 5
    }

    private fun getUserCode(): UserCode? {
        val userCode: Call<UserCode> = service.getUserCode(getClientId(), OAuth2ApiHelper.DRIVE_SCOPE)
        val response: Response<UserCode> = userCode.execute()
        return response.body()
    }

    private fun getAccessToken(): AccessToken? {
        val userCode = getUserCode()!!
        println("The user code is: ${userCode.getUserCode()}")

        val token: Call<AccessToken> =
            service.getAccessToken(getClientId(), getClientSecret(), userCode.getDeviceCode(), OAuth2ApiHelper.GRANT_TYPE)
        return RetrofitHelper.getWithErrors(token)
    }

    private fun getClientId(): String? = ConstantsService.constants?.clientId

    private fun getClientSecret(): String? = ConstantsService.constants?.clientSecret
}
