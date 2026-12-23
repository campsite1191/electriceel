package com.campsite1191.cove.media.youtubeapi.channelgroups.importing.grayjay

import androidx.core.view.isNotEmpty
import com.campsite1191.cove.media.googlecommon.common.converters.json.APP_JSON
import com.campsite1191.cove.media.youtubeapi.channelgroups.importing.grayjay.gen.GrayJayGroup
import com.campsite1191.cove.util.TestHelpers
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
class GrayJayApiTest {
    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")
        ShadowLog.stream = System.out // catch Log class output
    }

    @Test
    fun testRawResponse() {
        val grayJayContent = TestHelpers.readResource("channelgroups/grayjay_subscription_groups")

        // replace:
        // "{ => {
        // }" => }
        // \" => "

        val grayJayContentFixed = grayJayContent
            ?.replace("\"{", "{")
            ?.replace("}\"", "}")
            ?.replace("\\\"", "\"")

        val response = APP_JSON.decodeFromString<List<GrayJayGroup>>(grayJayContentFixed!!)

        assertTrue("Response not empty", response.isNotEmpty())
    }

    @Test
    fun testWrongResponse() {
        val grayJayContent = TestHelpers.readResource("channelgroups/grayjay_subscription_groups")

        // replace:
        // "{ => {
        // }" => }
        // \" => "

        val grayJayContentFixed = grayJayContent
            ?.replace("\"{", "{")
            ?.replace("}\"", "}")
            ?.replace("\\\"", "\"")

        val response: List<GrayJayGroup> = try {
            APP_JSON.decodeFromString(grayJayContentFixed!!)
        } catch (e: SerializationException) {
            return
        }

        assertTrue("Response not empty", response.isNotEmpty())
    }
}
