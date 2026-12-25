package com.campsite1191.cove.ui.modern.browse

import android.app.Activity
import android.app.Application
import com.campsite1191.cove.R
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.presenter.interfaces.VideoGroupPresenter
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
class ComposeRowsSectionTest {
    private class RecordingPresenter : VideoGroupPresenter {
        val selected = mutableListOf<String?>()
        val clicked = mutableListOf<String?>()
        val longClicked = mutableListOf<String?>()

        override fun onVideoItemSelected(item: Video) {
            selected.add(item?.videoId)
        }

        override fun onVideoItemClicked(item: Video) {
            clicked.add(item?.videoId)
        }

        override fun onVideoItemLongClicked(item: Video) {
            longClicked.add(item?.videoId)
        }

        override fun onScrollEnd(item: Video) = Unit
        override fun hasPendingActions(): Boolean = false
    }

    private fun section(presenter: VideoGroupPresenter): ComposeRowsSection {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        activity.setTheme(R.style.Theme_Modern)
        // Not attached: the section's state holder and flows are exercised without the Compose window.
        return ComposeRowsSection(
            activity,
            presenter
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
    fun updateAndClear_notifiesTopBarShelfTitleChanges() {
        val titles = mutableListOf<String?>()
        val section = section(RecordingPresenter()).apply {
            onActiveShelfTitleChanged = titles::add
        }

        section.update(group(1, "Subscriptions", "a"))
        section.clear()

        assertEquals(listOf("Subscriptions", null), titles)
    }

    @Test
    fun topBarShelfTitle_tracksVisibleShelf() {
        val titles = mutableListOf<String?>()
        val section = section(RecordingPresenter()).apply {
            shelfHeaderInTopBar = true
            onActiveShelfTitleChanged = titles::add
        }

        section.update(group(1, "Subscriptions", "a"))
        section.update(group(2, "Recommended", "b"))
        section.onVisibleShelfChanged(1)

        assertEquals("Recommended", titles.last())
    }

    @Test
    fun tileSizeScale_scalesRowDimensions() {
        val section = section(RecordingPresenter())

        assertEquals(264, section.scaleTileSize(264))

        section.tileSizeScale = 1.1f

        assertEquals(290, section.scaleTileSize(264))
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

        section.updatePosition(1)
        assertEquals(1, section.positionValue)
        assertFalse(section.isAtTopEdge())

        section.updatePosition(0)
        assertTrue(section.isAtTopEdge())
    }
}
