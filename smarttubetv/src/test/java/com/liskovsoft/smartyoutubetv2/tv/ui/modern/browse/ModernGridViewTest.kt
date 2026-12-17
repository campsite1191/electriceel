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
class ModernGridViewTest {
    private class NoOpPresenter : VideoGroupPresenter {
        override fun onVideoItemSelected(item: Video?) = Unit
        override fun onVideoItemClicked(item: Video?) = Unit
        override fun onVideoItemLongClicked(item: Video?) = Unit
        override fun onScrollEnd(item: Video?) = Unit
        override fun hasPendingActions(): Boolean = false
    }

    private fun grid(): ModernGridView {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        activity.setTheme(R.style.Theme_Modern)
        return ModernGridView(activity, NoOpPresenter(), SinglePresenterSelector(ModernCardPresenter()))
    }

    private fun group(id: Int, vararg ids: String, action: Int = VideoGroup.ACTION_APPEND): VideoGroup {
        val videos = ids.map { videoId ->
            Video().apply {
                this.videoId = videoId
                title = "Video $videoId"
                cardImageUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
            }
        }
        return VideoGroup.from(videos).apply {
            this.id = id
            this.action = action
        }
    }

    @Test
    fun update_publishesVideosAndPosition() {
        val grid = grid()
        assertTrue(grid.isEmpty())
        assertFalse(grid.focusContent())

        grid.update(group(1, "a", "b", "c", "d"))

        assertEquals(listOf("a", "b", "c", "d"), grid.state.value.videos.map { it.videoId })
        assertEquals(1L, grid.state.value.revision)
        assertFalse(grid.isEmpty())
        assertTrue(grid.focusContent())
    }

    @Test
    fun position_tracksRowsAndColumns() {
        val grid = grid()
        grid.update(group(1, "a", "b", "c", "d", "e", "f"))

        grid.setPosition(2)
        assertTrue(grid.isAtTopEdge())
        assertFalse(grid.isAtStartEdge())

        grid.setPosition(3)
        assertFalse(grid.isAtTopEdge())
        assertTrue(grid.isAtStartEdge())

        grid.setPosition(5)
        assertFalse(grid.isAtTopEdge())
        assertFalse(grid.isAtStartEdge())
    }

    @Test
    fun softReplace_keepsTilesDimmedUntilReplacedOrFinished() {
        val grid = grid()
        grid.setSoftReplace(true)
        grid.update(group(1, "a", "b"))
        assertFalse(grid.stale)

        // The replace request arrives empty while the next page loads: the old tiles stay, dimmed.
        grid.update(group(2, action = VideoGroup.ACTION_REPLACE))
        assertTrue(grid.stale)
        assertEquals(listOf("a", "b"), grid.state.value.videos.map { it.videoId })

        grid.update(group(2, "c", "d"))
        assertFalse(grid.stale)
        assertEquals(listOf("c", "d"), grid.state.value.videos.map { it.videoId })
    }

    @Test
    fun softReplace_onLoadFinishedDropsUnreplacedTiles() {
        val grid = grid()
        grid.setSoftReplace(true)
        grid.update(group(1, "a", "b"))
        grid.update(group(2, action = VideoGroup.ACTION_REPLACE))
        assertTrue(grid.stale)

        grid.onLoadFinished()
        assertFalse(grid.stale)
        assertTrue(grid.isEmpty())
    }

    @Test
    fun replaceWithSoftDisabled_clearsAndShowsNewTiles() {
        val grid = grid()
        grid.update(group(1, "a", "b"))

        grid.update(group(2, "c", action = VideoGroup.ACTION_REPLACE))

        assertEquals(listOf("c"), grid.state.value.videos.map { it.videoId })
        assertFalse(grid.stale)
    }

    @Test
    fun shorts_changesColumnsWidth() {
        val grid = grid()
        val rowWidth = grid.getColumnsWidth()
        grid.setShorts(true)
        val shortsWidth = grid.getColumnsWidth()

        assertTrue(rowWidth > 0)
        assertTrue(shortsWidth > 0)
        assertTrue(shortsWidth != rowWidth)
    }

    @Test
    fun selectItem_restoresMatchingVideoPosition() {
        val grid = grid()
        grid.update(group(1, "a", "b", "c"))
        val target = grid.state.value.videos[1]

        grid.selectItem(target)
        assertEquals(1, grid.getPosition())
    }
}
