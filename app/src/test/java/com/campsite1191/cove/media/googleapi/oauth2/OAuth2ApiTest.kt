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

@org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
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
            clientId,
            clientSecret,
            OAuth2ApiHelper.GRANT_TYPE_REFRESH,
            TestHelpers.driveRefreshToken
        )

        val token = RetrofitHelper.getWithErrors(wrapper)!!

        assertEquals("Auth type Bearer", "Bearer", token.tokenTypeValue)
        assertTrue("Token not null", token.accessTokenValue!!.length > 50)
    }

    @Test
    fun testThatUserCodeFieldsNotEmpty() {
        val code = userCodeValue!!

        assertTrue(notEmpty(code.userCodeValue))
        assertTrue(notEmpty(code.deviceCodeValue))
        assertTrue(notEmpty(code.verificationUrlValue))
        assertTrue(code.intervalValue > 0)
        assertTrue(code.expiresInValue > 0)
    }

    @Test
    fun testThatUserStillNotSignedIn() {
        try {
            accessTokenValue
            assertTrue("This part shouldn't be executed", true)
        } catch (e: IllegalStateException) {
            assertTrue("Waiting till the user enter the code...", Helpers.contains(e.message, "authorization_pending"))
        }
    }

    private fun notEmpty(userCode: String?): Boolean {
        println("Important code is: $userCode")
        return userCode != null && userCode.length > 5
    }

    private val userCodeValue: UserCode? get() {
        val userCode: Call<UserCode> = service.getUserCode(clientId, OAuth2ApiHelper.DRIVE_SCOPE)
        val response: Response<UserCode> = userCode.execute()
        return response.body()
    }

    private val accessTokenValue: AccessToken? get() {
        val userCode = userCodeValue!!
        println("The user code is: ${userCode.userCodeValue}")

        val token: Call<AccessToken> =
            service.getAccessToken(clientId, clientSecret, userCode.deviceCodeValue, OAuth2ApiHelper.GRANT_TYPE)
        return RetrofitHelper.getWithErrors(token)
    }

    private val clientId: String? get() = ConstantsService.constants?.clientId

    private val clientSecret: String? get() = ConstantsService.constants?.clientSecret
}
