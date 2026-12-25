package com.campsite1191.cove.media.googleapi.oauth2.impl

import com.campsite1191.cove.coroutines.TestFlows
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.SignInService
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
@RunWith(RobolectricTestRunner::class)
class GoogleSignInServiceTest {
    private lateinit var service: SignInService

    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")

        ShadowLog.stream = System.out // catch Log class output

        service = GoogleSignInService.instance
        RetrofitOkHttpHelper.disableCompression = true
    }

    @Test
    fun signInTest() {
        TestFlows.subscribe(
            service.signInObserve(),
            { signInCode ->
                println(
                    "Generated user code is ${signInCode.signInCode}, " +
                        "open this url to sign in ${signInCode.signInUrl}"
                )
            },
            { error -> fail("Sign in error: ${error.message}") },
            { println("Sign in success!") }
        )

        Thread.sleep(30_000)
    }
}
