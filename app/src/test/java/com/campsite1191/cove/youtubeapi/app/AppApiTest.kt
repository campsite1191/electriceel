package com.campsite1191.cove.media.youtubeapi.app

import com.campsite1191.cove.media.youtubeapi.app.models.ClientData
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
@RunWith(RobolectricTestRunner::class)
class AppApiTest {
    private lateinit var mAppServiceCore: TestAppServiceCore

    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")

        ShadowLog.stream = System.out // catch Log class output

        mAppServiceCore = TestAppServiceCore()
    }

    @Test
    fun testThatAppInfoContainsAllRequiredFields() {
        val playerUrl = mAppServiceCore.playerUrlProp
        assertTrue("Player url should ends with js", playerUrl!!.endsWith(".js"))
    }

    @Ignore("Robolectric doesn't support loading native libraries (*.so)")
    @Test
    fun testThatDecipherFunctionIsValid() {
        val playerUrl = mAppServiceCore.playerUrlProp

        mAppServiceCore.getPlayerDataExtractor(playerUrl)!!.validate()
    }

    @Test
    fun testThatClientIdAndSecretNotEmpty() {
        val clientData = clientDataProp

        assertNotNull("Client id not empty", clientData.clientId)
        assertNotNull("Client secret not empty", clientData.clientSecret)
    }

    private val baseUrlProp: String? get() {
        val baseUrl = mAppServiceCore.clientUrlProp

        assertNotNull("Base url not null", baseUrl)

        return baseUrl
    }

    private val clientDataProp: ClientData get() {
        val baseUrl = baseUrlProp

        val clientData = mAppServiceCore.getClientData(baseUrl)

        assertNotNull("Base data not null", clientData)
        return clientData!!
    }

    /**
     * AppServiceCore keeps getClientData protected: the test reads it as it did from the same package in Java
     */
    private class TestAppServiceCore : AppServiceCore() {
        public override fun getClientData(clientUrl: String?): ClientData? = super.getClientData(clientUrl)
    }
}
