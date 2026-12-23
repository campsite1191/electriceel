package com.campsite1191.cove.model

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItemMetadata
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class VideoTest {
    /**
     * Loaded by the same API as Home, so their videos get the Home feedback ("Not interested", "Don't recommend channel")
     */
    @Test
    fun sectionsLoadedLikeHomeAreHomeLike() {
        val types = intArrayOf(
            MediaGroup.TYPE_HOME,
            MediaGroup.TYPE_GAMING,
            MediaGroup.TYPE_MUSIC,
            MediaGroup.TYPE_NEWS,
            MediaGroup.TYPE_SPORTS,
            MediaGroup.TYPE_LIVE,
            MediaGroup.TYPE_MOVIES
        )

        for (type in types) {
            val group = createGroup(type)
            assertTrue("type $type", createVideo(group).belongsToHomeLikeSection())
        }
    }

    /**
     * Not loaded like Home. Their own feedback, if any, is another action (e.g. History: "Remove from watch history", Subscriptions: "Hide")
     */
    @Test
    fun otherSectionsAreNotHomeLike() {
        val types = intArrayOf(
            MediaGroup.TYPE_SHORTS, MediaGroup.TYPE_SUBSCRIPTIONS, MediaGroup.TYPE_HISTORY, MediaGroup.TYPE_SEARCH,
            MediaGroup.TYPE_SUGGESTIONS, MediaGroup.TYPE_KIDS_HOME, MediaGroup.TYPE_CHANNEL,
            MediaGroup.TYPE_CHANNEL_UPLOADS, MediaGroup.TYPE_USER_PLAYLISTS, MediaGroup.TYPE_NOTIFICATIONS, MediaGroup.TYPE_MY_VIDEOS
        )

        for (type in types) {
            val group = createGroup(type)
            assertFalse("type $type", createVideo(group).belongsToHomeLikeSection())
        }
    }

    @Test
    fun videoWithoutGroupIsNotHomeLike() {
        assertFalse(Video().belongsToHomeLikeSection())
    }

    @Test
    fun playlistIdFoundFromItsOwn() {
        val video = Video()
        video.videoId = "video"
        video.playlistId = "PLplaylist"
        video.channelId = "UCchannel"

        assertEquals("PLplaylist", video.findPlaylistId())
    }

    /**
     * A card of the Playlists section is the playlist opened as a channel
     */
    @Test
    fun playlistIdFoundFromPlaylistOpenedAsChannel() {
        val video = Video()
        video.channelId = "VLPLplaylist"

        assertEquals("PLplaylist", video.findPlaylistId())
    }

    @Test
    fun noPlaylistIdForChannel() {
        val channel = Video()
        channel.channelId = "UCchannel"
        val prefixOnly = Video()
        prefixOnly.channelId = "VL"

        assertNull(channel.findPlaylistId())
        assertNull(prefixOnly.findPlaylistId())
        assertNull(Video().findPlaylistId())
    }

    /**
     * The playability reason is the title of an unplayable video: the metadata that comes after (see SuggestionsController) keeps it
     */
    @Test
    fun unplayableVideoKeepsItsReasonAsTitle() {
        val video = createVideo(createGroup(MediaGroup.TYPE_HOME))
        video.title = "Video"

        video.sync(formatInfo(true, "Video unavailable"))
        video.sync(metadata("Title of the video"))

        assertEquals("Video unavailable", video.getTitleFull())
    }

    @Test
    fun playableVideoTakesTheTitleOfItsMetadata() {
        val video = createVideo(createGroup(MediaGroup.TYPE_HOME))
        video.title = "Video"

        video.sync(formatInfo(false, null))
        video.sync(metadata("Title of the video"))

        assertEquals("Title of the video", video.getTitleFull())
    }

    /**
     * Unplayable without a reason: nothing to keep
     */
    @Test
    fun unplayableVideoWithoutReasonTakesTheTitleOfItsMetadata() {
        val video = createVideo(createGroup(MediaGroup.TYPE_HOME))
        video.title = "Video"

        video.sync(formatInfo(true, null))
        video.sync(metadata("Title of the video"))

        assertEquals("Title of the video", video.getTitleFull())
    }

    /**
     * Unlocalized titles (see UnlocalizedTitleProcessor): the title as its channel wrote it, also in the player over the translated one
     * of the metadata
     */
    @Test
    fun unlocalizedTitleGoesBeforeTheTranslatedOne() {
        val video = createVideo(createGroup(MediaGroup.TYPE_HOME))
        video.title = "Titre traduit"
        video.unlocalizedTitle = "Original title"

        video.sync(formatInfo(false, null))
        video.sync(metadata("Titre traduit du lecteur"))

        assertEquals("Original title", video.displayTitle())
        assertEquals("Original title", video.getTitleFull())
    }

    /**
     * Both on: DeArrow's title, its replacement of a clickbait title, goes first. Without one the original title is kept.
     */
    @Test
    fun deArrowTitleGoesBeforeTheUnlocalizedOne() {
        val video = createVideo(createGroup(MediaGroup.TYPE_HOME))
        video.title = "Titre traduit"
        video.unlocalizedTitle = "Original title"

        assertEquals("Original title", video.displayTitle())

        video.deArrowTitle = "Community title"

        assertEquals("Community title", video.displayTitle())
        assertEquals("Community title", video.getTitleFull())
    }

    /**
     * Opened by its id alone (e.g. a link), it has no card: it takes the title of its metadata, and is kept in the history played
     * here with it (see VideoStateService)
     */
    @Test
    fun videoOpenedByIdTakesTheTitlesOfItsMetadata() {
        val video = Video.from("video")

        video.sync(metadata("Title of the video", "Channel · 1K views"))
        val kept = Video.fromString(video.toString())!!

        assertEquals("Title of the video", video.displayTitle())
        assertEquals("Channel · 1K views", video.secondTitle.toString())
        assertEquals("Title of the video", kept.displayTitle())
        assertEquals("Channel · 1K views", kept.secondTitle.toString())
    }

    /**
     * The card's own titles stay on the card: the metadata's are the player's (see getTitleFull)
     */
    @Test
    fun cardKeepsItsTitlesOverTheMetadatas() {
        val video = createVideo(createGroup(MediaGroup.TYPE_HOME))
        video.title = "Video"
        video.secondTitle = "Channel"

        video.sync(metadata("Title of the video", "Channel · 1K views"))

        assertEquals("Video", video.displayTitle())
        assertEquals("Channel", video.secondTitle.toString())
        assertEquals("Title of the video", video.getTitleFull())
    }

    private fun formatInfo(isUnplayable: Boolean, reason: String?): MediaItemFormatInfo {
        val values = HashMap<String, Any?>()
        values["isUnplayable"] = isUnplayable
        values["getPlayabilityReason"] = reason

        return stub(MediaItemFormatInfo::class.java, values)
    }

    private fun metadata(title: String, secondTitle: CharSequence? = null): MediaItemMetadata {
        val values = HashMap<String, Any?>()
        values["getTitle"] = title
        values["getSecondTitle"] = secondTitle

        return stub(MediaItemMetadata::class.java, values)
    }

    /**
     * By method name; the defaults (false, 0, null) for the others
     */
    private fun <T> stub(type: Class<T>, values: Map<String, Any?>): T = type.cast(
        Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, _ ->
            if (values.containsKey(method.name)) {
                values[method.name]
            } else {
                val returned = method.returnType

                if (returned == Boolean::class.javaPrimitiveType) {
                    false
                } else if (returned == Int::class.javaPrimitiveType) {
                    0
                } else if (returned == Long::class.javaPrimitiveType) {
                    0L
                } else if (returned == Float::class.javaPrimitiveType) {
                    0f
                } else {
                    null
                }
            }
        }
    )

    private fun createGroup(type: Int): VideoGroup {
        val group = VideoGroup.from(ArrayList())
        group.setType(type)
        return group
    }

    private fun createVideo(group: VideoGroup): Video {
        val video = Video()
        video.videoId = "video"
        video.setGroup(group)
        return video
    }
}
