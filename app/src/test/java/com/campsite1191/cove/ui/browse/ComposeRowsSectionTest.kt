package com.campsite1191.cove.ui.browse

import android.app.Activity
import android.app.Application
import android.os.Looper
import android.view.KeyEvent
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import com.campsite1191.cove.R
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.presenter.interfaces.VideoGroupPresenter
import com.campsite1191.cove.ui.components.CoveTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [31], application = com.campsite1191.cove.ui.main.MainApplication::class, qualifiers = "w960dp-h540dp-mdpi")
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
        activity.setTheme(R.style.Theme_Cove)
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

    @Test
    fun focusItemInShelf_keepsFocusedShelfUnchangedAndClampsAtEnd() {
        val section = section(RecordingPresenter())
        section.update(group(1, "Recommended", "a", "b"))
        section.update(group(2, "Music", "c", "d"))

        assertTrue(section.focusAdjacentShelf(1))
        assertEquals(1, section.state.value.focusedShelf)

        assertTrue(section.focusItemInShelf(1, 1))
        assertEquals(1, section.state.value.focusedShelf)
        val shelf2Key = section.state.value.shelves[1].key
        assertEquals("$shelf2Key:1", section.focusRequests.value?.key)

        assertTrue(section.focusItemInShelf(1, 5))
        assertEquals(1, section.state.value.focusedShelf)
        assertEquals("$shelf2Key:1", section.focusRequests.value?.key)
    }

    @Test
    fun horizontalRightAtRowEnd_doesNotJumpUpToPreviousShelf() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setTheme(R.style.Theme_Cove)

        val titles = mutableListOf<String?>()
        val section = ComposeRowsSection(activity, RecordingPresenter()).apply {
            shelfHeaderInTopBar = true
            onActiveShelfTitleChanged = titles::add
        }
        section.update(group(1, "Recommended", "a", "b"))
        section.update(group(2, "Music", "c", "d"))

        val composeView = ComposeView(activity).apply {
            setContent { CoveTheme { section.Content() } }
        }
        activity.setContentView(composeView, ViewGroup.LayoutParams(960, 540))
        val root = activity.window.decorView
        root.measure(
            android.view.View.MeasureSpec.makeMeasureSpec(960, android.view.View.MeasureSpec.EXACTLY),
            android.view.View.MeasureSpec.makeMeasureSpec(540, android.view.View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, 960, 540)
        shadowOf(Looper.getMainLooper()).idle()

        assertTrue(section.focusAdjacentShelf(1))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, section.state.value.focusedShelf)
        assertEquals("Music", titles.last())

        repeat(3) {
            activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT))
            activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_RIGHT))
            shadowOf(Looper.getMainLooper()).idle()
        }

        assertEquals(1, section.state.value.focusedShelf)
        assertEquals("Music", titles.last())
    }
}
