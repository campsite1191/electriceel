package com.campsite1191.cove.util

import android.content.Intent
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Links other apps and browsers open the app with: vnd.youtube videos and the tabs of a channel's @handle page
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class IntentExtractorLinksTest {
    /**
     * The form other apps hand YouTube's videos over in (e.g. trailers): no host, the id is all there is
     */
    @Test
    fun aVndLinkWithoutSlashesIsAVideo() {
        val intent = view("vnd.youtube:9bZkp7q19f0")

        assertEquals("9bZkp7q19f0", IntentExtractor.extractVideoId(intent))
        // The processors before the video's one leave it (see SplashPresenter.initIntentChain)
        assertNull(IntentExtractor.extractSearchText(intent))
        assertNull(IntentExtractor.extractChannelId(intent))
        assertNull(IntentExtractor.extractPlaylistId(intent))
    }

    @Test
    fun aVndLinkWithSlashesIsStillAVideo() {
        assertEquals("9bZkp7q19f0", IntentExtractor.extractVideoId(view("vnd.youtube://9bZkp7q19f0")))
    }

    @Test
    fun aVndLinkWithoutSlashesKeepsItsTime() {
        val intent = view("vnd.youtube:9bZkp7q19f0?t=30")

        assertEquals("9bZkp7q19f0", IntentExtractor.extractVideoId(intent))
        assertEquals(30_000L, IntentExtractor.extractVideoTimeMs(intent))
    }

    @Test
    fun aVndLinkWithSlashesKeepsItsTime() {
        val intent = view("vnd.youtube://9bZkp7q19f0?t=1m5s")

        assertEquals("9bZkp7q19f0", IntentExtractor.extractVideoId(intent))
        assertEquals(65_000L, IntentExtractor.extractVideoTimeMs(intent))
    }

    @Test
    fun aChannelPageIsTheChannel() {
        assertEquals("@LofiGirl", IntentExtractor.extractChannelId(view("https://www.youtube.com/@LofiGirl")))
    }

    @Test
    fun aTabOfAChannelIsTheChannel() {
        assertEquals("@LofiGirl", IntentExtractor.extractChannelId(view("https://www.youtube.com/@LofiGirl/live")))
        assertEquals("@LofiGirl", IntentExtractor.extractChannelId(view("https://www.youtube.com/@LofiGirl/videos")))
        assertEquals("@LofiGirl", IntentExtractor.extractChannelId(view("https://m.youtube.com/@LofiGirl/streams")))
        assertNull(IntentExtractor.extractVideoId(view("https://www.youtube.com/@LofiGirl/live")))
    }

    /**
     * The channel's processor goes before the video's one (see SplashPresenter.initIntentChain): a video of the channel isn't the channel
     */
    @Test
    fun aShortOfAChannelIsAVideo() {
        val intent = view("https://www.youtube.com/@LofiGirl/shorts/jfKfPfyJRdk")

        assertNull(IntentExtractor.extractChannelId(intent))
        assertEquals("jfKfPfyJRdk", IntentExtractor.extractVideoId(intent))
    }

    @Test
    fun aWatchLinkIsAVideo() {
        val intent = view("https://www.youtube.com/watch?v=dQw4w9WgXcQ")

        assertNull(IntentExtractor.extractChannelId(intent))
        assertEquals("dQw4w9WgXcQ", IntentExtractor.extractVideoId(intent))
    }

    @Test
    fun aShareLinkIsAVideo() {
        val intent = view("https://youtu.be/lBeMDqcWTG8")

        assertNull(IntentExtractor.extractChannelId(intent))
        assertEquals("lBeMDqcWTG8", IntentExtractor.extractVideoId(intent))
    }

    private fun view(url: String): Intent {
        return Intent(Intent.ACTION_VIEW, Uri.parse(url))
    }
}
