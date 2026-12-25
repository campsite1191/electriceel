package com.campsite1191.cove.media.googleapi.oauth2

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
@RunWith(RobolectricTestRunner::class)
class OAuth2ServiceTest {
    private lateinit var mService: OAuth2Service

    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")

        ShadowLog.stream = System.out // catch Log class output

        mService = OAuth2Service.instance
        RetrofitOkHttpHelper.disableCompression = true
        RetrofitOkHttpHelper.authHeaders.clear()
    }

    @Test
    fun testThatUserCodeNotEmpty() {
        val code = mService.userCodeValue!!
        assertTrue(notEmpty(code.userCodeValue))
        assertTrue(notEmpty(code.deviceCodeValue))
        assertTrue(notEmpty(code.verificationUrlValue))
        assertTrue(code.intervalValue > 0)
        assertTrue(code.expiresInValue > 0)
    }

    private fun notEmpty(userCode: String?): Boolean {
        println("Important code is: $userCode")
        return userCode != null && userCode.length > 5
    }
}
