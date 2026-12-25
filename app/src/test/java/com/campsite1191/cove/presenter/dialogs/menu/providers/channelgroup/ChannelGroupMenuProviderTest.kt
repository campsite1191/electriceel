package com.campsite1191.cove.presenter.dialogs.menu.providers.channelgroup

import android.content.Context
import com.campsite1191.cove.di.ChannelGroupServiceWrapperEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.manager.SubscriptionsManagerTesting
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaItem
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.util.Utils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The name a channel is added to a group under: its own, not the "X and Y" of the collaboration it's added from
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class ChannelGroupMenuProviderTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private lateinit var provider: ChannelGroupMenuProvider

    @Before
    fun setUp() {
        GlobalPreferencesEntryPoint.from(context)
        SubscriptionsManagerTesting.reset(context)
        provider = ChannelGroupMenuProvider(context, 0, ChannelGroupServiceWrapperEntryPoint.from(context))
    }

    @After
    fun tearDown() {
        SubscriptionsManagerTesting.reset(context)
        Utils.mainHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun channelOfOneCardHasTheCardsName() {
        assertEquals("Forgotten Weapons", provider.getChannelName(createVideo("UCfw", "Forgotten Weapons")))
    }

    /**
     * The video's metadata tells the channels of a collaboration (see Video.sync)
     */
    @Test
    fun collaborationHasTheNameOfTheChannelOfTheId() {
        val video = createVideo("UCjc", COLLABORATION)
        video.collaborators = listOf(createChannel("UCfw", "Forgotten Weapons"), createChannel("UCjc", "Jackson Crawford"))

        assertEquals("Jackson Crawford", provider.getChannelName(video))
    }

    /**
     * Or the subscribed channel of the id
     */
    @Test
    fun collaborationHasTheNameOfTheSubscribedChannel() {
        SubscriptionsManagerTesting.setChannels(context, mapOf("UCfw" to "Forgotten Weapons"))

        assertEquals("Forgotten Weapons", provider.getChannelName(createVideo("UCfw", COLLABORATION)))
    }

    /**
     * Unknown: the metadata is read first (see showGroupDialogAndFetchChannel)
     */
    @Test
    fun collaborationOfAnUnknownChannelHasNoNameYet() {
        assertNull(provider.getChannelName(createVideo("UCfw", COLLABORATION)))
    }

    private fun createVideo(channelId: String, author: String): Video {
        val video = Video()
        video.itemType = MediaItem.TYPE_VIDEO
        video.videoId = "video1"
        video.title = "Video"
        video.channelId = channelId
        video.author = author
        return video
    }

    private fun createChannel(channelId: String, name: String): Video {
        val channel = Video()
        channel.channelId = channelId
        channel.title = name
        channel.author = name
        return channel
    }

    companion object {
        private const val COLLABORATION = "Forgotten Weapons and Jackson Crawford"
    }
}
