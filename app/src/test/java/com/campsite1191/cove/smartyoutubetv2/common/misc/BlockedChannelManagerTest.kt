package com.campsite1191.cove.manager

import android.content.Context
import com.campsite1191.cove.config.prefs.BlockedChannelData
import com.campsite1191.cove.coroutines.TestFlows
import com.campsite1191.cove.di.AiSListEntryPoint
import com.campsite1191.cove.di.BlockedChannelDataEntryPoint
import com.campsite1191.cove.di.BlockedChannelManagerEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.util.Utils
import kotlinx.coroutines.flow.Flow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Collections

/**
 * The cards of Home have the channel name alone: the channel is found by the name, then by the video (see BlockedChannelManager)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class BlockedChannelManagerTest {
    private val mContext: Context = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(mContext)
        getData().clear()
        val aiSListManager = AiSListEntryPoint.from(mContext)
        aiSListManager.setListsForTesting(emptySet(), emptySet())
        aiSListManager.setHandleLookupForTesting(this::lookUp)
        BlockedChannelManagerEntryPoint.from(mContext).resetForTesting(this::lookUp)
    }

    @After
    fun tearDown() {
        getData().clear()
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun homeCardIsBlockedWithItsChannelId() {
        getManager().block(createVideo("news", "News"))

        assertEquals(Collections.singletonList(android.util.Pair(NEWS_ID, "News")), getData().getChannelIdsWithNames())
        assertFalse(getManager().isBlocked(createVideo("fake", "News", FAKE_NEWS_ID)))
    }

    @Test
    fun otherChannelOfTheSameNameIsNotBlocked() {
        getData().addChannel(NEWS_ID, "News")
        val fake = createVideo("fake", "News")
        val news = createVideo("news", "News")

        resolve(fake, news)

        assertFalse(getManager().isBlocked(fake))
        assertTrue(getManager().isBlocked(news))
    }

    @Test
    fun otherChannelOfTheSameNameCanBeBlockedToo() {
        getData().addChannel(NEWS_ID, "News")
        val fake = createVideo("fake", "News")

        resolve(fake)
        getManager().block(fake)

        assertEquals(2, getData().getChannelCount())
        assertTrue(getData().containsChannel(NEWS_ID, "News"))
        assertTrue(getData().containsChannel(FAKE_NEWS_ID, "News"))
    }

    @Test
    fun renamedChannelIsBlocked() {
        getData().addChannel(NEWS_ID, "News")
        val renamed = createVideo("renamed", "News Daily")

        resolve(renamed)

        assertTrue(getManager().isBlocked(renamed))
    }

    /**
     * The id its name was found to have tells
     */
    @Test
    fun renamedChannelIsBlockedWhenItsVideoIsNotFound() {
        getData().addChannel(NEWS_ID, "News")
        TestFlows.subscribe(AiSListEntryPoint.from(mContext).resolveHandles(Collections.singletonMap("News Daily", "renamed")))
        val unknown = createVideo("unknown", "News Daily")

        TestFlows.subscribe(getManager().resolve(Collections.singletonList(unknown)))

        assertTrue(getManager().isBlocked(unknown))
    }

    /**
     * As before the ids
     */
    @Test
    fun channelIsBlockedByNameWhenItsVideoIsNotFound() {
        getData().addChannel(NEWS_ID, "News")
        val unknown = createVideo("unknown", "News")

        resolve(unknown)

        assertTrue(getManager().isBlocked(unknown))
    }

    @Test
    fun renamedChannelIsUnblockedFromItsCard() {
        getData().addChannel(NEWS_ID, "News")
        val renamed = createVideo("renamed", "News Daily")

        resolve(renamed)
        getManager().unblock(renamed)

        assertTrue(getData().isEmpty)
    }

    /**
     * A playlist's video id is its first video's, maybe of another channel
     */
    @Test
    fun playlistIsMatchedByName() {
        getData().addChannel(NEWS_ID, "News")
        val playlist = createVideo("fake", "News")
        playlist.itemType = MediaItem.TYPE_PLAYLIST

        resolve(playlist)

        assertTrue(getManager().isBlocked(playlist))
    }

    /**
     * Blocked from the Collaborators panel: a collaboration goes by any of its channels, not only by the uploader
     */
    @Test
    fun collaborationIsBlockedByItsOtherChannel() {
        getData().addChannel(FREQUENSI_ID, "Frequensi")
        val collaboration = createVideo("collab", COLLABORATION)

        resolve(collaboration)

        assertTrue(getManager().isBlocked(collaboration))
    }

    /**
     * A card of search has its uploader's id (from its menu's Go to channel): its other channel blocks it too
     */
    @Test
    fun collaborationWithItsUploadersIdIsBlockedByItsOtherChannel() {
        getData().addChannel(FREQUENSI_ID, "Frequensi")
        val collaboration = createVideo("collab", COLLABORATION, FEXL_ID)

        resolve(collaboration)

        assertTrue(getManager().isBlocked(collaboration))
    }

    @Test
    fun collaborationIsBlockedByItsUploader() {
        getData().addChannel(FEXL_ID, "Fexl")
        val collaboration = createVideo("collab", COLLABORATION)

        resolve(collaboration)

        assertTrue(getManager().isBlocked(collaboration))
    }

    /**
     * The ids its name was found to have tell
     */
    @Test
    fun collaborationIsBlockedWhenItsVideoIsNotFound() {
        getData().addChannel(FREQUENSI_ID, "Frequensi")
        TestFlows.subscribe(AiSListEntryPoint.from(mContext).resolveHandles(Collections.singletonMap(COLLABORATION, "collab")))
        val unknown = createVideo("unknown", COLLABORATION)

        TestFlows.subscribe(getManager().resolve(Collections.singletonList(unknown)))

        assertTrue(getManager().isBlocked(unknown))
    }

    /**
     * The other channel of the collaboration is blocked, not the uploader
     */
    @Test
    fun uploaderStaysWhenItsCollaboratorIsBlocked() {
        getData().addChannel(FREQUENSI_ID, "Frequensi")
        val fexl = createVideo("fexl", "Fexl")

        resolve(fexl)

        assertFalse(getManager().isBlocked(fexl))
    }

    @Test
    fun collaborationIsUnblockedFromItsCard() {
        getData().addChannel(FREQUENSI_ID, "Frequensi")
        val collaboration = createVideo("collab", COLLABORATION)

        resolve(collaboration)
        getManager().unblock(collaboration)

        assertTrue(getData().isEmpty)
        assertFalse(getManager().isBlocked(collaboration))
    }

    /**
     * A channel of the Collaborators panel is blocked with its id and name
     */
    @Test
    fun collaboratorIsBlockedWithItsId() {
        val channel = Video()
        channel.channelId = FREQUENSI_ID
        channel.author = "Frequensi"

        getManager().block(channel)

        assertEquals(Collections.singletonList(android.util.Pair(FREQUENSI_ID, "Frequensi")), getData().getChannelIdsWithNames())
        assertTrue(getManager().isBlocked(channel))
    }

    /**
     * Each name once, then the cards that might be the blocked channel's by their video, as HiddenVideoResolver does
     */
    private fun resolve(vararg videos: Video) {
        val videoIdByKey = HashMap<String, String>()

        for (video in videos) {
            videoIdByKey.putIfAbsent(AiSListManager.getLookupKey(video)!!, video.videoId!!)
        }

        TestFlows.subscribe(AiSListEntryPoint.from(mContext).resolveHandles(videoIdByKey))
        TestFlows.subscribe(getManager().resolve(videos.toList()))
    }

    private fun lookUp(videoId: String?): Flow<Map<String, String>> {
        val handles = if (videoId != null) HANDLES[videoId] else null

        return if (handles != null) TestFlows.just(handles) else TestFlows.error(IllegalStateException("No handle"))
    }

    private fun getManager(): BlockedChannelManager = BlockedChannelManagerEntryPoint.from(mContext)

    private fun getData(): BlockedChannelData = BlockedChannelDataEntryPoint.from(mContext)

    /**
     * A card of Home: the channel name alone
     */
    private fun createVideo(videoId: String, author: String): Video = createVideo(videoId, author, null)

    private fun createVideo(videoId: String, author: String, channelId: String?): Video {
        val video = Video()
        video.videoId = videoId
        video.title = "Video $videoId"
        video.author = author
        video.channelId = channelId
        video.secondTitle = "$author • 5K views • 3 weeks ago"
        return video
    }

    private companion object {
        private const val NEWS_ID = "UCaaaaaaaaaaaaaaaaaaaaaa"
        private const val FAKE_NEWS_ID = "UCbbbbbbbbbbbbbbbbbbbbbb" // another channel named "News"
        private const val FEXL_ID = "UCcccccccccccccccccccccc"
        private const val FREQUENSI_ID = "UCdddddddddddddddddddddd"
        private const val COLLABORATION = "Fexl and Frequensi" // uploaded by Fexl

        // video id -> its owners' handles -> their channel ids
        private val HANDLES: Map<String, Map<String, String>> = mapOf(
            "news" to mapOf("@News" to NEWS_ID),
            "renamed" to mapOf("@News" to NEWS_ID), // the channel is now "News Daily"
            "fake" to mapOf("@FakeNews" to FAKE_NEWS_ID),
            // the uploader first
            "collab" to linkedMapOf("@fexl" to FEXL_ID, "@Frequensyt" to FREQUENSI_ID),
            "fexl" to mapOf("@fexl" to FEXL_ID)
        )
    }
}
