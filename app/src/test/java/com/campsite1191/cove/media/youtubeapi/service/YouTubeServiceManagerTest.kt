package com.campsite1191.cove.media.youtubeapi.service

import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.helpers.tests.TestHelpers
import com.campsite1191.cove.media.mediaserviceinterfaces.ServiceManager
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@org.junit.experimental.categories.Category(com.campsite1191.cove.testing.LiveNetworkTest::class)
@RunWith(RobolectricTestRunner::class)
class YouTubeServiceManagerTest {
    private lateinit var mService: ServiceManager

    @Before
    fun setUp() {
        // fix issue: No password supplied for PKCS#12 KeyStore
        // https://github.com/robolectric/robolectric/issues/5115
        System.setProperty("javax.net.ssl.trustStoreType", "JKS")

        mService = YouTubeServiceManager.instance
        RetrofitOkHttpHelper.authHeaders["Authorization"] = TestHelpers.authorizationValue
    }

    /**
     * [More info about concurrent utils...](https://www.ibm.com/developerworks/ru/library/j-5things5/index.html)
     */
    @Test
    fun testThatSearchNotEmpty() {
        val mediaGroup = mService.contentService.getSearch("hello world")!!

        val list = ArrayList<MediaItem>()

        val mediaItem = mediaGroup[0].mediaItems!![0]!!
        list.add(mediaItem)
        assertNotNull(mediaItem)

        assertTrue("Has media items", list.size > 0)
    }

    @Test
    fun testThatRecommendedNotEmpty() {
        val mediaGroup = mService.contentService.recommended!!

        assertTrue("Has media items", !mediaGroup.isEmpty())

        val list = ArrayList<MediaItem>()

        val mediaItem = mediaGroup.mediaItems!![0]!!
        list.add(mediaItem)
        assertNotNull(mediaItem)

        assertTrue("Has media items", list.size > 0)
    }
}
