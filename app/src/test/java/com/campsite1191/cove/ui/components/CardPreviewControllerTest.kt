package com.campsite1191.cove.ui.components

import com.campsite1191.cove.model.Video
import com.campsite1191.cove.presenter.PlaybackPresenter
import com.campsite1191.cove.view.PlaybackView
import com.campsite1191.cove.view.ViewManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class CardPreviewControllerTest {
    @Test
    fun canOpenReflectsPlaybackAndTopViewState() {
        val context = RuntimeEnvironment.getApplication()
        val presenter = mock(PlaybackPresenter::class.java)
        val viewManager = mock(ViewManager::class.java)
        val controller = CardPreviewController(
            context = context,
            playbackPresenterLazy = dagger.Lazy { presenter },
            viewManagerLazy = dagger.Lazy { viewManager }
        )

        `when`(presenter.view).thenReturn(null)
        `when`(presenter.isEngineInitialized()).thenReturn(false)
        `when`(viewManager.topView).thenReturn(null)
        assertTrue(controller.canOpen())

        `when`(presenter.view).thenReturn(controller)
        assertTrue(controller.canOpen())

        val mainView = mock(PlaybackView::class.java)
        `when`(presenter.view).thenReturn(mainView)
        `when`(presenter.isEngineInitialized()).thenReturn(true)
        assertFalse(controller.canOpen())

        `when`(presenter.isEngineInitialized()).thenReturn(false)
        `when`(viewManager.topView).thenReturn(PlaybackView::class.java)
        assertFalse(controller.canOpen())
    }

    @Test
    fun stopPreviewWithStaleVideoIdDoesNotClearActiveOrRelease() {
        val context = RuntimeEnvironment.getApplication()
        val presenter = mock(PlaybackPresenter::class.java)
        val viewManager = mock(ViewManager::class.java)
        val controller = CardPreviewController(
            context = context,
            playbackPresenterLazy = dagger.Lazy { presenter },
            viewManagerLazy = dagger.Lazy { viewManager }
        )

        controller.stopPreview("non-existent-id")
        assertNull(controller.activeVideoId.value)
        controller.releaseNow()
        assertNull(controller.activePlayer.value)
        assertTrue(Video.from("abc").videoId == "abc")
    }
}
