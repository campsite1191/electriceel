package com.campsite1191.cove.media.youtubeapi.channelgroups.importing.pockettube

import androidx.core.view.isNotEmpty
import com.campsite1191.cove.util.TestHelpers
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
class PocketTubeApiTest {
    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")
        ShadowLog.stream = System.out // catch Log class output
    }

    @Test
    fun testResult() {
        val pocketTubeContent = TestHelpers.readResource("channelgroups/pockettube.json")

        // Find group names
        val groupNames: List<String> = (Json.parseToJsonElement(pocketTubeContent).jsonObject["ysc_collection"] as JsonObject).keys.toList()

        assertTrue("Group names not empty", groupNames.isNotEmpty())

        for (groupName in groupNames) {
            // Get groups content
            val channelIds = (Json.parseToJsonElement(pocketTubeContent).jsonObject[groupName] as kotlinx.serialization.json.JsonArray).map { (it as kotlinx.serialization.json.JsonPrimitive).content }

            assertTrue("Channel ids not empty", channelIds.isNotEmpty())
        }
    }

    @Test
    fun testWrongResult() {
        val pocketTubeContent = TestHelpers.readResource("channelgroups/pockettube.json")

        // Find group names
        val groupNames: List<String> = (Json.parseToJsonElement(pocketTubeContent).jsonObject["ysc_collection"] as JsonObject).keys.toList()

        assertTrue("Group names not empty", groupNames.isNotEmpty())

        for (groupName in groupNames) {
            // Get groups content
            val channelIds = (Json.parseToJsonElement(pocketTubeContent).jsonObject[groupName] as kotlinx.serialization.json.JsonArray).map { (it as kotlinx.serialization.json.JsonPrimitive).content }

            assertTrue("Channel ids not empty", channelIds.isNotEmpty())
        }
    }
}
