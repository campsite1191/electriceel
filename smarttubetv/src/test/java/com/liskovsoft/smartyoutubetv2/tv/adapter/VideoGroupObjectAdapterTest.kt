package com.liskovsoft.smartyoutubetv2.tv.adapter

import android.app.Application
import androidx.leanback.widget.Presenter
import androidx.leanback.widget.PresenterSelector
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import java.util.ArrayList

/**
 * A grid's next page is added to the group it already shows (see VideoGroup.from(VideoGroup, MediaGroup)): only its new videos are
 * added, and the ones taken out of the grid don't come back with it
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], application = Application::class)
// The app's Conscrypt has no native library here, and no TLS is used
@ConscryptMode(ConscryptMode.Mode.OFF)
class VideoGroupObjectAdapterTest {
    /**
     * Removed by a copy of its video (see Video#copy), whose group is another: out of the grid, not out of its group. By position, the
     * next page was added from the number of cards on, and the last video of the first page came back at the end.
     */
    @Test
    fun aVideoRemovedOnlyFromTheGridDoesntComeBack() {
        val videos = videos("a", "b", "c", "d")
        val group = group(videos)
        val adapter = VideoGroupObjectAdapter(group, noPresenter)

        adapter.remove(otherGroup(video("d")))

        nextPage(group, videos, "e", "f")
        adapter.add(group)

        assertEquals(listOf("a", "b", "c", "e", "f"), ids(adapter))
    }

    /**
     * YouTube gives a video again on the next page that was removed from the grid a moment ago (e.g. from Watch later)
     */
    @Test
    fun aRemovedVideoGivenAgainDoesntComeBack() {
        val videos = videos("a", "b", "c", "d")
        val group = group(videos)
        val adapter = VideoGroupObjectAdapter(group, noPresenter)

        adapter.remove(otherGroup(videos[1]))

        nextPage(group, videos, "b", "e")
        adapter.add(group)

        assertEquals(listOf("a", "c", "d", "e"), ids(adapter))
    }

    /**
     * A playlist card equals its first video (see Video#equals): the video on the next page isn't the playlist removed
     */
    @Test
    fun aRemovedPlaylistLeavesItsFirstVideo() {
        val videos = videos("a", "b")
        videos[0].playlistId = "PLplaylist"
        val group = group(videos)
        val adapter = VideoGroupObjectAdapter(group, noPresenter)

        adapter.remove(otherGroup(videos[0]))

        nextPage(group, videos, "a")
        adapter.add(group)

        assertEquals(listOf("b", "a"), ids(adapter))
        assertNull(adapter.getAll()[1].playlistId)
    }

    /**
     * Put before the cards: its new videos, wherever the group has them
     */
    @Test
    fun aPrependedPageAddsItsNewVideosFirst() {
        val videos = videos("a", "b")
        val group = group(videos)
        val adapter = VideoGroupObjectAdapter(group, noPresenter)

        val next = video("z")
        next.setGroup(group)
        videos.add(0, next)
        group.setAction(VideoGroup.ACTION_PREPEND)
        adapter.add(group)

        assertEquals(listOf("z", "a", "b"), ids(adapter))
    }

    /**
     * Loaded again from the start (e.g. the section refreshed): what was removed before is shown if it's there
     */
    @Test
    fun clearForgetsTheRemovedVideos() {
        val adapter = VideoGroupObjectAdapter(group(videos("a", "b")), noPresenter)

        adapter.remove(otherGroup(video("b")))
        adapter.clear()

        val videos = videos("a")
        val group = group(videos)
        adapter.add(group)
        nextPage(group, videos, "b")
        adapter.add(group)

        assertEquals(listOf("a", "b"), ids(adapter))
    }

    private fun video(id: String): Video {
        val video = Video()
        video.videoId = id
        return video
    }

    private fun videos(vararg ids: String): MutableList<Video> {
        val result = ArrayList<Video>()

        for (id in ids) {
            result.add(video(id))
        }

        return result
    }

    private fun group(videos: List<Video>): VideoGroup {
        val group = VideoGroup.from(videos)
        group.setId(GROUP_ID)
        return group
    }

    /**
     * The group the cards are removed with: the video's own, or a temporary one of its copy (see VideoGroup.from(Video))
     */
    private fun otherGroup(video: Video): VideoGroup {
        if (video.getGroup() == null) {
            // A copy's: an empty one of its own, as Video#copy gives it
            video.setGroup(VideoGroup.from(ArrayList<Video>()))
        }

        val group = VideoGroup.from(listOf(video))
        group.setId(OTHER_GROUP_ID)
        return group
    }

    /**
     * Added to the group itself, as VideoGroup.from(VideoGroup, MediaGroup) does
     */
    private fun nextPage(group: VideoGroup, videos: MutableList<Video>, vararg ids: String) {
        for (id in ids) {
            val video = video(id)
            video.setGroup(group)
            videos.add(video)
        }
    }

    private fun ids(adapter: VideoGroupObjectAdapter): List<String> {
        val result = ArrayList<String>()

        for (video in adapter.getAll()) {
            result.add(video.videoId!!)
        }

        return result
    }

    companion object {
        // Apart from other adapters' groups: a removal is passed on to the adapter whose last group has the id (see notifyOtherAdapters)
        private const val GROUP_ID = 0x7e57_0001
        private const val OTHER_GROUP_ID = 0x7e57_0002

        private val noPresenter = object : PresenterSelector() {
            override fun getPresenter(item: Any?): Presenter? {
                return null
            }
        }
    }
}
