package com.campsite1191.cove.manager

import android.content.Context
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.NotInterestedManagerEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.model.BrowseSection
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.util.Utils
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

private const val ACCOUNT = "one@example.com"
private const val OTHER_ACCOUNT = "two@example.com"

/**
 * "Not interested" and "Don't recommend channel" in every row (see VideoGroup#isNotInterested)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class NotInterestedManagerTest {
    private lateinit var manager: NotInterestedManager
    private var account = ACCOUNT

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(context)
        manager = NotInterestedManagerEntryPoint.from(context)
        manager.resetForTesting { account }
    }

    @After
    fun tearDown() {
        manager.resetForTesting { null }
        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    /**
     * The rows already loaded have it too: they remove it (see VideoGroupObjectAdapter#removeNotInterested)
     */
    @Test
    fun videoIsNotInterestedInTheOtherRows() {
        val recommended = createGroup(MediaGroup.TYPE_HOME)
        recommended.add(createVideo("video1", "UC1", "Channel"))
        val topic = createGroup(MediaGroup.TYPE_HOME)
        topic.add(createVideo("video1", "UC1", "Channel"))
        topic.add(createVideo("video2", "UC1", "Channel"))

        manager.addVideo(recommended.get(0))

        assertTrue(topic.isNotInterested(topic.get(0)!!))
        assertFalse(topic.isNotInterested(topic.get(1)!!))
    }

    @Test
    fun videoIsHiddenInTheRowsLoadedLater() {
        manager.addVideo(createVideo("video1", "UC1", "Channel"))

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createVideo("video1", "UC1", "Channel"))
        home.add(createVideo("video2", "UC1", "Channel"))

        assertEquals(1, home.getSize())
        assertEquals("video2", home.get(0)!!.videoId)
    }

    @Test
    fun hiddenOnlyWhereItsOffered() {
        manager.addVideo(createVideo("video1", "UC1", "Channel"))

        val hiding = intArrayOf(
            MediaGroup.TYPE_HOME, MediaGroup.TYPE_GAMING, MediaGroup.TYPE_MUSIC, MediaGroup.TYPE_NEWS, MediaGroup.TYPE_SPORTS,
            MediaGroup.TYPE_LIVE, MediaGroup.TYPE_MOVIES, MediaGroup.TYPE_SHORTS, MediaGroup.TYPE_SUGGESTIONS, MediaGroup.TYPE_KIDS_HOME
        )

        for (type in hiding) {
            val group = createGroup(type)
            group.add(createVideo("video1", "UC1", "Channel"))
            assertTrue("type $type", group.isEmpty())
        }

        val showing = intArrayOf(
            MediaGroup.TYPE_SUBSCRIPTIONS,
            MediaGroup.TYPE_HISTORY,
            MediaGroup.TYPE_SEARCH,
            MediaGroup.TYPE_CHANNEL,
            MediaGroup.TYPE_CHANNEL_UPLOADS,
            MediaGroup.TYPE_USER_PLAYLISTS
        )

        for (type in showing) {
            val group = createGroup(type)
            group.add(createVideo("video1", "UC1", "Channel"))
            assertEquals("type $type", 1, group.getSize())
        }
    }

    /**
     * The user's own list, not a recommendation
     */
    @Test
    fun playlistThatPlaysKeepsIt() {
        manager.addVideo(createVideo("video1", "UC1", "Channel"))

        val inPlaylist = createVideo("video1", "UC1", "Channel")
        inPlaylist.playlistId = "PL1"
        val suggestions = createGroup(MediaGroup.TYPE_SUGGESTIONS)
        suggestions.add(inPlaylist)

        assertEquals(1, suggestions.getSize())
    }

    /**
     * A playlist card has the video id of its first video
     */
    @Test
    fun playlistCardIsNotItsFirstVideo() {
        manager.addVideo(createVideo("video1", "UC1", "Channel"))

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createPlaylist("video1"))

        assertEquals(1, home.getSize())

        // Nor the other way round
        manager.resetForTesting { account }
        manager.addVideo(createPlaylist("video2"))

        val gaming = createGroup(MediaGroup.TYPE_GAMING)
        gaming.add(createVideo("video2", "UC1", "Channel"))

        assertEquals(1, gaming.getSize())
    }

    @Test
    fun channelIsHiddenInEveryRow() {
        manager.addChannel(createVideo("video1", "UC1", "Channel"))

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createVideo("video2", "UC1", "Channel"))
        home.add(createVideo("video3", null, "Channel")) // most TV cards have only the name
        home.add(createPlaylist("video4"))
        home.add(createVideo("video5", "UC2", "Channel")) // another channel, the same name
        home.add(createVideo("video6", "UC3", "Other"))
        home.add(createChannel("UC1", "Channel"))

        assertEquals(3, home.getSize())
        assertEquals("video5", home.get(0)!!.videoId)
        assertEquals("video6", home.get(1)!!.videoId)
        assertEquals("UC1", home.get(2)!!.channelId)
    }

    @Test
    fun otherAccountDoesntHideThem() {
        manager.addVideo(createVideo("video1", "UC1", "Channel"))
        manager.addChannel(createVideo("video2", "UC2", "Channel 2"))

        account = OTHER_ACCOUNT

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createVideo("video1", "UC1", "Channel"))
        home.add(createVideo("video3", "UC2", "Channel 2"))

        assertEquals(2, home.getSize())

        // Marked with it: the ones before are forgotten
        manager.addVideo(createVideo("video4", "UC4", "Channel 4"))
        account = ACCOUNT

        val gaming = createGroup(MediaGroup.TYPE_GAMING)
        gaming.add(createVideo("video1", "UC1", "Channel"))

        assertEquals(1, gaming.getSize())
    }

    @Test
    fun chapterIsNotHidden() {
        val video = createVideo("video1", "UC1", "Channel")
        manager.addVideo(video)

        val chapter = createVideo("video1", "UC1", "Channel")
        chapter.isChapter = true

        assertTrue(manager.isHidden(video))
        assertFalse(manager.isHidden(chapter))
    }

    private fun createGroup(type: Int): VideoGroup = VideoGroup.from(BrowseSection(type, "Section", BrowseSection.TYPE_GRID, 0))

    private fun createVideo(videoId: String?, channelId: String?, author: String?): Video {
        val video = Video()
        video.videoId = videoId
        video.itemType = MediaItem.TYPE_VIDEO
        video.channelId = channelId
        video.title = "Video $videoId"
        video.author = author
        video.secondTitle = "$author • 5K views • 3 weeks ago"
        return video
    }

    private fun createPlaylist(firstVideoId: String): Video {
        val video = createVideo(firstVideoId, "UC1", "Channel")
        video.itemType = MediaItem.TYPE_PLAYLIST
        video.playlistId = "PL$firstVideoId"
        return video
    }

    private fun createChannel(channelId: String?, author: String?): Video {
        val video = Video()
        video.itemType = MediaItem.TYPE_CHANNEL
        video.channelId = channelId
        video.title = author
        video.author = author
        return video
    }
}
