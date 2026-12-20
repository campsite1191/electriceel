package com.campsite1191.cove.ui.modern.browse

import android.app.Application
import androidx.leanback.widget.Presenter
import androidx.leanback.widget.PresenterSelector
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import java.util.ArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], application = Application::class)
// The app's Conscrypt has no native library here, and no TLS is used
@ConscryptMode(ConscryptMode.Mode.OFF)
class ShelfListModelTest {
    private fun video(id: String): Video {
        val video = Video()
        video.videoId = id
        return video
    }

    private fun group(id: Int, position: Int, vararg videoIds: String): VideoGroup {
        val videos = ArrayList<Video>()
        for (videoId in videoIds) {
            videos.add(video(videoId))
        }
        val group = VideoGroup.from(videos, null, position)
        group.setId(id)
        group.setTitle("g$id")
        return group
    }

    private class RecordingListener : ShelfListModel.Listener {
        val events = ArrayList<String>()

        override fun onShelfInserted(position: Int) {
            events.add("ins$position")
        }

        override fun onShelfRemoved(position: Int) {
            events.add("rem$position")
        }

        override fun onShelvesCleared() {
            events.add("clear")
        }
    }

    @Test
    fun newGroups_appendAsShelves() {
        val listener = RecordingListener()
        val model = ShelfListModel(noPresenter, listener)

        model.apply(group(1, -1, "a", "b"))
        model.apply(group(2, -1, "c"))

        assertEquals(2, model.size())
        assertEquals("g1", model.get(0).title)
        assertEquals(2, model.get(0).adapter.size())
        assertEquals(listOf("ins0", "ins1"), listener.events)
    }

    @Test
    fun sameGroupId_continuesExistingShelf() {
        val model = ShelfListModel(noPresenter, RecordingListener())
        model.apply(group(1, -1, "a", "b"))
        model.apply(group(1, -1, "c"))

        assertEquals(1, model.size())
        assertEquals(3, model.get(0).adapter.size())
    }

    @Test
    fun emptyGroup_isIgnored() {
        val model = ShelfListModel(noPresenter, RecordingListener())
        model.apply(group(1, -1))

        assertEquals(0, model.size())
    }

    @Test
    fun groupWithPosition_insertsAtPosition() {
        val model = ShelfListModel(noPresenter, RecordingListener())
        model.apply(group(1, -1, "a"))
        model.apply(group(2, -1, "b"))
        model.apply(group(3, 1, "c"))

        assertEquals("g3", model.get(1).title)
    }

    @Test
    fun replaceWithoutPosition_clearsAll() {
        val listener = RecordingListener()
        val model = ShelfListModel(noPresenter, listener)
        model.apply(group(1, -1, "a"))

        val replace = group(2, -1, "b")
        replace.setAction(VideoGroup.ACTION_REPLACE)
        model.apply(replace)

        assertEquals(1, model.size())
        assertEquals("g2", model.get(0).title)
        assertEquals(listOf("ins0", "clear", "ins0"), listener.events)
    }

    @Test
    fun replaceWithPosition_replacesOnlyThatShelf() {
        val model = ShelfListModel(noPresenter, RecordingListener())
        model.apply(group(1, -1, "a"))
        model.apply(group(2, -1, "b"))

        val replace = group(1, 0, "x", "y")
        replace.setAction(VideoGroup.ACTION_REPLACE)
        model.apply(replace)

        assertEquals(2, model.size())
        assertEquals(2, model.get(0).adapter.size())
        assertEquals("g2", model.get(1).title)
    }

    @Test
    fun remove_removesVideosFromShelf() {
        val model = ShelfListModel(noPresenter, RecordingListener())
        val first = group(1, -1, "a", "b")
        model.apply(first)

        val remove = VideoGroup.from(listOf(first.get(0)!!), null, -1)
        remove.setId(1)
        remove.setAction(VideoGroup.ACTION_REMOVE)
        model.apply(remove)

        assertEquals(1, model.get(0).adapter.size())
    }

    @Test
    fun nearEnd_followsContinueThreshold() {
        val model = ShelfListModel(noPresenter, RecordingListener())
        model.apply(group(1, -1, "a", "b", "c", "d", "e", "f", "g", "h", "i", "j"))

        assertEquals(false, model.isNearEnd(0, 0))
        assertEquals(true, model.isNearEnd(0, 9))
    }

    @Test
    fun verticalThumbnails_makeShortsShelf() {
        val shorts = group(1, -1, "a", "b")
        shorts.videos[0].cardImageUrl = "https://i.ytimg.com/vi/a/oardefault.jpg?sqp=x"
        shorts.videos[1].cardImageUrl = "https://i.ytimg.com/vi/b/oar2.jpg"
        assertTrue(ShelfListModel.isShorts(shorts))

        val mixed = group(2, -1, "c", "d")
        mixed.videos[0].cardImageUrl = "https://i.ytimg.com/vi/c/sardefault.jpg"
        mixed.videos[1].cardImageUrl = "https://i.ytimg.com/vi/d/hq720.jpg"
        assertFalse(ShelfListModel.isShorts(mixed))
    }

    companion object {
        private val noPresenter = object : PresenterSelector() {
            override fun getPresenter(item: Any?): Presenter? {
                return null
            }
        }
    }
}
