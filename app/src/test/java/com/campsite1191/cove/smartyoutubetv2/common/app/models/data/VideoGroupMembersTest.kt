package com.campsite1191.cove.model

import android.content.Context
import com.campsite1191.cove.config.prefs.MembersData
import com.campsite1191.cove.config.prefs.SectionFilterData
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.MembersDataEntryPoint
import com.campsite1191.cove.manager.MembersVideos
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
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

/**
 * The Member videos setting in the groups (see MembersData): hidden by default, also where no section is (the player's suggestions)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class VideoGroupMembersTest {
    private lateinit var mContext: Context
    private lateinit var mData: MembersData

    @Before
    fun setUp() {
        mContext = RuntimeEnvironment.getApplication()
        // Reaches this test application's graph: the legacy static helpers keep its context.
        GlobalPreferencesEntryPoint.from(mContext)
        mData = MembersDataEntryPoint.from(mContext)
        mData.setMode(SectionFilterData.MODE_HIDE)
        MembersVideos.resetForTesting()
    }

    @After
    fun tearDown() {
        // The defaults
        mData.setMode(SectionFilterData.MODE_HIDE)
        MembersVideos.resetForTesting()
        Utils.sHandler.removeCallbacksAndMessages(null)
    }

    @Test
    fun hiddenByDefault() {
        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createMembersVideo("members1", "Members only"))
        home.add(createVideo("video1"))

        assertEquals(1, home.getSize())
        assertEquals("video1", home.get(0)!!.videoId)
    }

    /**
     * Not only in the sections: a hidden one is never played next, so the player's suggestions leave it out too
     */
    @Test
    fun hiddenFromThePlayersSuggestions() {
        val suggestions = VideoGroup.from(ArrayList())
        suggestions.setType(MediaGroup.TYPE_SUGGESTIONS)
        suggestions.add(createMembersVideo("members1", "Members first"))
        suggestions.add(createVideo("video1"))

        assertEquals(1, suggestions.getSize())
        assertEquals("video1", suggestions.get(0)!!.videoId)
    }

    @Test
    fun markedWithTheirLabelInMarkMode() {
        mData.setMode(SectionFilterData.MODE_MARK)

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createMembersVideo("members1", "Members first"))
        home.add(createVideo("video1"))
        val suggestions = VideoGroup.from(ArrayList())
        suggestions.setType(MediaGroup.TYPE_SUGGESTIONS)
        suggestions.add(createMembersVideo("members2", "Members only"))

        assertEquals(2, home.getSize())
        assertTrue(home.get(0)!!.isMembersMarked)
        assertEquals("Members first", home.get(0)!!.membersLabel)
        assertFalse(home.get(1)!!.isMembersMarked)
        assertTrue(suggestions.get(0)!!.isMembersMarked)
    }

    @Test
    fun showModeLeavesThemAlone() {
        mData.setMode(SectionFilterData.MODE_SHOW)

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createMembersVideo("members1", "Members only"))

        assertEquals(1, home.getSize())
        assertFalse(home.get(0)!!.isMembersMarked)
    }

    /**
     * A section set to Show shows them as they are
     */
    @Test
    fun sectionSetToShowShowsThem() {
        mData.setMode(MediaGroup.TYPE_GAMING, SectionFilterData.MODE_SHOW)

        val gaming = createGroup(MediaGroup.TYPE_GAMING)
        gaming.add(createMembersVideo("members1", "Members only"))

        assertEquals(1, gaming.getSize())
        assertFalse(gaming.get(0)!!.isMembersMarked)
    }

    /**
     * Hidden or not, each one is remembered: YouTube's next video of autoplay is only an id (see SuggestionsController.getNext)
     */
    @Test
    fun eachOneIsRemembered() {
        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createMembersVideo("members1", "Members only"))
        home.add(createVideo("video1"))

        assertTrue(MembersVideos.contains("members1"))
        assertFalse(MembersVideos.contains("video1"))
        assertTrue(MembersVideos.isHidden(mContext, Video.from("members1")))
        assertFalse(MembersVideos.isHidden(mContext, Video.from("video1")))

        mData.setMode(SectionFilterData.MODE_MARK)

        assertFalse(MembersVideos.isHidden(mContext, Video.from("members1")))
    }

    @Test
    fun markIsKeptByTheCopy() {
        mData.setMode(SectionFilterData.MODE_MARK)

        val home = createGroup(MediaGroup.TYPE_HOME)
        home.add(createMembersVideo("members1", "Members only"))

        val videoCopy = Video.from(home.get(0)!!)

        assertEquals("Members only", videoCopy.membersLabel)
        assertTrue(videoCopy.isMembersMarked)
    }

    private fun createGroup(type: Int): VideoGroup {
        return VideoGroup.from(BrowseSection(type, "Section", BrowseSection.TYPE_GRID, 0))
    }

    private fun createMembersVideo(videoId: String, label: String): Video {
        val video = createVideo(videoId)
        video.membersLabel = label
        return video
    }

    private fun createVideo(videoId: String): Video {
        val video = Video()
        video.videoId = videoId
        video.title = "Video $videoId"
        video.author = "Channel"
        video.secondTitle = "Channel • 5K views • 3 weeks ago"
        return video
    }
}
