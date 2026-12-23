package com.campsite1191.cove.media.youtubeapi.service.internal

import com.campsite1191.cove.media.youtubeapi.app.PoTokenGate
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import com.campsite1191.cove.media.youtubeapi.videoinfo.V2.VideoInfoService

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A switch of the client tells what it did (see FormatInfoWrapper#switchNextFormat): not forced, it may only make the client's poToken
 * again, and the error fixer's action read as a switch when the reload stayed on TV (WVE7ZKDD #2)
 */
@RunWith(RobolectricTestRunner::class)
class SwitchNextFormatTest {
    @Before
    fun setUp() {
        VideoInfoService.instance().resetClient()
        setField(VideoInfoService.instance(), "mIsUnplayable", false)
        setStatic(FormatInfoWrapper::class.java, "mTryInnertubeFirst", false)
        setStatic(PoTokenGate::class.java, "mTvPotRejected", false)
    }

    @After
    fun tearDown() {
        VideoInfoService.instance().resetClient()
        setStatic(PoTokenGate::class.java, "mTvCacheResetTimeMs", -1L)
    }

    /**
     * The order's first, TV, gets its poToken made again: it stays the client, and the switch says so
     */
    @Test
    fun aPoTokenMadeAgainKeepsTheClient() {
        assumeTrue(AppClient.valueOf(getOrder()[0]).isTvPotRequired)
        setStatic(PoTokenGate::class.java, "mTvCacheResetTimeMs", -1L)
        val before = FormatInfoWrapper.getClientName()

        assertNull(YouTubeServiceManager.instance().switchNextClientOrPoToken())
        assertEquals(before, FormatInfoWrapper.getClientName())
    }

    /**
     * Its poToken was made again lately (see PoTokenGate#resetCache): the next client, named
     */
    @Test
    fun aSwitchNamesTheNextClient() {
        setStatic(PoTokenGate::class.java, "mTvCacheResetTimeMs", Long.MAX_VALUE)

        assertEquals(getOrder()[1], YouTubeServiceManager.instance().switchNextClientOrPoToken())
        assertEquals(getOrder()[1], FormatInfoWrapper.getClientName())
    }

    /**
     * Forced, the poToken isn't made again first
     */
    @Test
    fun aForcedSwitchNamesTheNextClient() {
        setStatic(PoTokenGate::class.java, "mTvCacheResetTimeMs", -1L)

        assertEquals(getOrder()[1], FormatInfoWrapper.switchNextFormat(true))
    }

    private fun getOrder(): List<String> = MediaServiceData.instance().getClientOrder()

    private fun setField(target: Any, name: String, value: Any?) {
        val field = target.javaClass.getDeclaredField(name)
        field.isAccessible = true
        field.set(target, value)
    }

    /**
     * Of a Kotlin object: its properties are the class's static fields
     */
    private fun setStatic(type: Class<*>, name: String, value: Any?) {
        val field = type.getDeclaredField(name)
        field.isAccessible = true
        field.set(null, value)
    }
}
