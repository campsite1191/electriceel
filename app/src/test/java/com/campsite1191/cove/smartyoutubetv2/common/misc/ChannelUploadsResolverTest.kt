package com.campsite1191.cove.manager

import com.campsite1191.cove.manager.ChannelUploadsResolver.Result
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.model.SimpleMediaItem
import com.campsite1191.cove.model.Video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val CHANNEL = "World of Drives"
private const val OTHER = "World of Drives Europe"
private const val COLLABORATION = "$OTHER and $CHANNEL"

/**
 * The channel of a card of the Channels section, told by the videos of its row of uploads (see ChannelUploadsResolver)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class ChannelUploadsResolverTest {
    /**
     * #147: the other channel's collaboration starts with the channel's name, its upload of the channel alone comes after
     */
    @Test
    fun aVideoOfTheChannelAloneIsPickedOverACollaborationThatStartsWithItsName() {
        val collaboration = item("spain", COLLABORATION)
        val own = item("saguaro", CHANNEL)

        assertSame(own, ChannelUploadsResolver.findVideo(listOf(collaboration, own), CHANNEL))
    }

    @Test
    fun theChannelAloneIsToldWithoutCaseAndSpaces() {
        val collaboration = item("spain", COLLABORATION)
        val own = item("saguaro", " world of drives ")

        assertSame(own, ChannelUploadsResolver.findVideo(listOf(collaboration, own), CHANNEL))
    }

    @Test
    fun aCollaborationTheChannelIsInIsPickedWhenItHasNoVideoAlone() {
        val unrelated = item("first", "Somebody Else")
        val collaboration = item("spain", COLLABORATION)

        assertSame(collaboration, ChannelUploadsResolver.findVideo(listOf(unrelated, collaboration), CHANNEL))
    }

    @Test
    fun aChannelLikeTheNameIsNotTheChannelOfACollaboration() {
        val first = item("first", "Somebody Else")
        val like = item("like", "World of Drives Europe and Somebody Else")

        assertSame(first, ChannelUploadsResolver.findVideo(listOf(first, like), CHANNEL))
    }

    @Test
    fun theFirstVideoIsPickedWhenNoneHasTheName() {
        val first = item("first", "Somebody Else")
        val second = item("second", "Another One")

        assertSame(first, ChannelUploadsResolver.findVideo(listOf(null, first, second), CHANNEL))
        assertSame(first, ChannelUploadsResolver.findVideo(listOf(first, second), null))
    }

    @Test
    fun noVideoIsPickedFromAnEmptyRow() {
        assertNull(ChannelUploadsResolver.findVideo(null, CHANNEL))
        assertNull(ChannelUploadsResolver.findVideo(emptyList(), CHANNEL))
    }

    @Test
    fun theUploaderIsTheChannelOfAVideoOfOneChannel() {
        val result: Result = ChannelUploadsResolver.toResult(emptyList(), "UCown", CHANNEL)

        assertEquals("UCown", result.channelId)
        assertTrue(result.collaborators.isEmpty())
    }

    /**
     * The collaboration was uploaded by the other channel: the channel is the collaborator of its name, not the uploader
     */
    @Test
    fun theCollaboratorOfTheNameIsTheChannelOfACollaboration() {
        val collaborators = listOf(channel("UCeurope", OTHER), channel("UCdrives", CHANNEL))

        val result: Result = ChannelUploadsResolver.toResult(collaborators, "UCeurope", CHANNEL)

        assertEquals("UCdrives", result.channelId)
        assertTrue(result.collaborators.isEmpty())
    }

    @Test
    fun theChannelsOfACollaborationArePickedFromWhenNoneHasTheName() {
        val collaborators = listOf(channel("UCeurope", OTHER), channel("UCelse", "Somebody Else"))

        val result: Result = ChannelUploadsResolver.toResult(collaborators, "UCeurope", "Renamed Drives")

        assertNull(result.channelId)
        assertEquals(collaborators, result.collaborators)
    }

    /**
     * Unsubscribe picks among the channels of the collaborations the channel is in: one video of each pair is read
     */
    @Test
    fun theCollaborationsTheChannelIsInAreReadOnceAPair() {
        val own = item("saguaro", CHANNEL)
        val spain = item("spain", COLLABORATION)
        val switzerland = item("switzerland", COLLABORATION.uppercase())
        val other = item("other", "Somebody Else and World of Drives")
        val unrelated = item("unrelated", "World of Drives Europe and Somebody Else")

        assertEquals(
            listOf(spain, other),
            ChannelUploadsResolver.findCollaborations(listOf(own, spain, null, switzerland, unrelated, other), CHANNEL)
        )
    }

    @Test
    fun noCollaborationIsReadWithoutAName() {
        assertTrue(ChannelUploadsResolver.findCollaborations(listOf(item("spain", COLLABORATION)), null).isEmpty())
        assertTrue(ChannelUploadsResolver.findCollaborations(null, CHANNEL).isEmpty())
    }

    @Test
    fun atMostFiveCollaborationsAreRead() {
        val videos = ArrayList<MediaItem>()

        for (i in 0 until 7) {
            videos.add(item("video$i", "Partner $i and $CHANNEL"))
        }

        assertEquals(videos.subList(0, 5), ChannelUploadsResolver.findCollaborations(videos, CHANNEL))
    }

    /**
     * The channel of the card first, then each other channel once, as the collaborations had them
     */
    @Test
    fun theChannelOfTheCardComesFirstAndEachChannelOnce() {
        val europe = channel("UCeurope", OTHER)
        val drives = channel("UCdrives", CHANNEL)
        val somebody = channel("UCelse", "Somebody Else")

        val channels = ChannelUploadsResolver.mergeChannels(
            listOf(
                listOf(europe, drives),
                listOf(channel("UCeurope", OTHER), channel("UCdrives", CHANNEL)),
                listOf(somebody, channel("UCdrives", CHANNEL))
            ),
            CHANNEL
        )

        assertEquals(listOf(drives, europe, somebody), channels)
    }

    @Test
    fun onlyTheOneSubscriptionOfTheNameTellsTheChannel() {
        assertEquals("UCdrives", ChannelUploadsResolver.findSubscribedId(setOf("UCdrives")))
        assertNull(ChannelUploadsResolver.findSubscribedId(emptySet()))
        assertNull(ChannelUploadsResolver.findSubscribedId(hashSetOf("UCone", "UCtwo")))
    }

    private fun item(videoId: String, author: String): MediaItem {
        val video = Video()
        video.videoId = videoId
        video.author = author
        return SimpleMediaItem.from(video)
    }

    private fun channel(channelId: String, name: String): Video {
        val video = Video()
        video.channelId = channelId
        video.title = name
        video.author = name
        return video
    }
}
