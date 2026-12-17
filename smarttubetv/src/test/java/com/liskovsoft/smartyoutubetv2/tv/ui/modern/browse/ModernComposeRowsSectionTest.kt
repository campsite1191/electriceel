package com.liskovsoft.smartyoutubetv2.tv.ui.modern.browse

import android.app.Activity
import android.app.Application
import androidx.leanback.widget.SinglePresenterSelector
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets.ModernCardPresenter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], application = Application::class, qualifiers = "w960dp-h540dp-mdpi")
@ConscryptMode(ConscryptMode.Mode.OFF)
class ModernComposeRowsSectionTest {
    private class RecordingPresenter : VideoGroupPresenter {
        val selected = mutableListOf<String?>()
        val clicked = mutableListOf<String?>()
        val longClicked = mutableListOf<String?>()

        override fun onVideoItemSelected(item: Video?) {
            selected.add(item?.videoId)
        }

        override fun onVideoItemClicked(item: Video?) {
            clicked.add(item?.videoId)
        }

        override fun onVideoItemLongClicked(item: Video?) {
            longClicked.add(item?.videoId)
        }

        override fun onScrollEnd(item: Video?) = Unit
        override fun hasPendingActions(): Boolean = false
    }

    private fun section(presenter: VideoGroupPresenter): ModernComposeRowsSection {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        activity.setTheme(R.style.Theme_Modern)
        // Not attached: the section's state holder and flows are exercised without the Compose window.
        return ModernComposeRowsSection(
            activity,
            presenter,
            SinglePresenterSelector(ModernCardPresenter()),
        )
    }

    private fun group(id: Int, title: String, vararg ids: String): VideoGroup {
        val videos = ids.map { id ->
            Video().apply {
                videoId = id
                this.title = "Video $id"
                cardImageUrl = "https://i.ytimg.com/vi/$id/hqdefault.jpg"
            }
        }
        return VideoGroup.from(videos).apply {
            this.id = id
            this.title = title
        }
    }

    @Test
    fun update_publishesImmutableSnapshotsInTheStateFlow() {
        val section = section(RecordingPresenter())

        section.update(group(1, "Recommended", "a", "b"))
        section.update(group(2, "Music", "c"))

        val state = section.state.value
        assertEquals(2, state.shelves.size)
        assertEquals("Recommended", state.shelves[0].title)
        assertEquals(listOf("a", "b"), state.shelves[0].videos.map { it.videoId })
        assertEquals(2L, state.revision)

        section.clear()
        assertTrue(section.state.value.shelves.isEmpty())
        assertTrue(section.isEmpty())
    }

    @Test
    fun focusOnContent_marksPendingUntilShelvesArrive() {
        val section = section(RecordingPresenter())

        assertFalse(section.focusContent())

        section.update(group(1, "Recommended", "a", "b"))

        assertTrue(section.isAtStartEdge())
        assertTrue(section.isAtTopEdge())
        assertEquals(1, section.state.value.shelves.size)
    }

    @Test
    fun position_tracksShelfIndex() {
        val section = section(RecordingPresenter())
        section.update(group(1, "One", "a"))
        section.update(group(2, "Two", "b"))

        section.setPosition(1)
        assertEquals(1, section.getPosition())
        assertFalse(section.isAtTopEdge())

        section.setPosition(0)
        assertTrue(section.isAtTopEdge())
    }
}
