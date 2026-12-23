package com.campsite1191.cove.media.youtubeapi.app

import android.Manifest
import android.text.TextUtils
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.youtubeapi.app.playerdata.WebPlayerDataExtractor
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppConstants
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Note: Robolectric doesn't support loading native libraries (*.so)
 */
class AppServiceTest {
    private lateinit var mAppService: AppService

    @get:Rule
    val mInternetPermissionRule: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.INTERNET)

    @Before
    fun setUp() {
        GlobalPreferencesEntryPoint.from(InstrumentationRegistry.getInstrumentation().context)
        mAppService = AppService.instance()
    }

    /**
     * Note: Robolectric doesn't support loading native libraries (*.so)
     */
    @Test
    fun testThatItemsDecipheredCorrectly() {
        val ciphered = ArrayList<String>()
        val cipher = "NJAJEij0EwRgIhAI0KExTgjfPk-MPM9MAdzyyPRt=BM8-XO5tm5hlMCSVpAiEAv7eP3CURqZNSPow8BXXAoazVoXgeMP7gH9BdylHCwgw=gwzz"
        ciphered.add(cipher)
        ciphered.add(cipher)
        ciphered.add(cipher)

        val deciphered = mAppService.extractSig(ciphered)

        assertNotNull("Deciphered not null", deciphered)
        val result = deciphered!!
        assertFalse("Deciphered not empty", result.isEmpty())

        for (decipher in result) {
            assertNotEquals("Cipher and decipher not the same", cipher, decipher)
        }
    }

    @Test
    fun testThatItemsDecipheredCorrectly2() {
        val ciphered = ArrayList<String>()
        val cipher = "NJAJEij0EwRgIhAI0KExTgjfPk-MPM9MAdzyyPRt=BM8-XO5tm5hlMCSVpAiEAv7eP3CURqZNSPow8BXXAoazVoXgeMP7gH9BdylHCwgw=gwzz"
        ciphered.add(cipher)
        ciphered.add(cipher)
        ciphered.add(cipher)

        val extractor = WebPlayerDataExtractor(AppConstants.playerUrls[0])

        val deciphered = extractor.extractSig(ciphered)

        assertNotNull("Deciphered not null", deciphered)
        val result = deciphered!!
        assertFalse("Deciphered not empty", result.isEmpty())

        for (decipher in result) {
            assertNotEquals("Cipher and decipher not the same", cipher, decipher)
        }
    }

    // @Ignore("Removed in the newer versions")
    // @Test
    // fun testCipherExtractor() {
    //    for (url in AppConstants.playerUrls) {
    //        val dataExtractor = PlayerDataExtractor(url)
    //
    //        assertNotNull("Cipher found for url: " + url, dataExtractor.extractCipher())
    //    }
    // }

    @Test
    fun testPlaybackNonce() {
        val playbackNonce = mAppService.getClientPlaybackNonce()

        assertTrue("Playback nonce not empty", playbackNonce != null && !playbackNonce.isEmpty())
    }

    @Test
    fun testThrottleFunction() {
        val throttled = ArrayList<String>()
        val throttleSignature = "ADBVCGD2934FBBBBBDDDFFF"
        throttled.add(throttleSignature)
        throttled.add(throttleSignature)
        throttled.add(throttleSignature)
        val normalized = mAppService.extractNSig(throttled)

        assertNotNull("Normalized not null", normalized)
        val result = normalized!!
        assertFalse("Normalized not empty", result.isEmpty())
        assertFalse("Normalized not empty", TextUtils.isEmpty(result[0]))
        assertNotEquals("Throttled not equals", throttled[0], result[0])
    }
}
