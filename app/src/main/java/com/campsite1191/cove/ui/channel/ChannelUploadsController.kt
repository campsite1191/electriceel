package com.campsite1191.cove.ui.channel

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.campsite1191.cove.R
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.presenter.ChannelUploadsPresenter
import com.campsite1191.cove.ui.browse.GridView
import com.campsite1191.cove.ui.common.ScreenController
import com.campsite1191.cove.ui.search.VoiceSearch
import com.campsite1191.cove.util.SimpleEditDialog
import com.campsite1191.cove.view.ChannelUploadsView

/**
 * Uploads of a channel opened from the channels section, or a playlist: grid of tiles in pure Compose.
 */
class ChannelUploadsController(context: Context) :
    ScreenController(context),
    ChannelUploadsView {
    private var presenterBacking: ChannelUploadsPresenter? = null
    var presenter: ChannelUploadsPresenter
        get() = requireNotNull(presenterBacking)
        set(value) { presenterBacking = value }

    private val handler = Handler.createAsync(Looper.getMainLooper())
    private var gridState by mutableStateOf<GridView?>(null)
    var grid: GridView
        get() = requireNotNull(gridState)
        private set(value) { gridState = value }
    var isLoading by mutableStateOf(false)
        private set
    var searchEnabled by mutableStateOf(false)
        private set
    var searchText by mutableStateOf(context.getString(R.string.search_box_playlists))
        private set
    var listening by mutableStateOf(false)
        private set
    var hasKindToggle by mutableStateOf(false)
        private set
    var isShorts by mutableStateOf(false)
        private set
    var searchFocusGen by mutableIntStateOf(0)
        private set
    var searchBarFocused by mutableStateOf(false)
    var kindToggleFocused by mutableStateOf(false)

    private var isShortsGrid = false
    private var isFragmentCreated = false
    private var restoredItemIndex = -1
    private val voice = VoiceSearch(
        context,
        object : VoiceSearch.Callback {
            override fun onListening(listening: Boolean) {
                this@ChannelUploadsController.listening = listening
                if (listening) {
                    searchText = getString(R.string.search_speak_now)
                } else {
                    updateSearchQuery(presenter.searchQuery)
                }
            }

            override fun onPartialResult(text: String) {
                searchText = text
            }

            override fun onResult(text: String) {
                if (!TextUtils.isEmpty(text)) {
                    presenter.onSearchSubmit(text)
                }
            }

            override fun onUnavailable() {
                showSearchKeyboard()
            }
        }
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        restoredItemIndex = savedInstanceState?.getInt(SELECTED_ITEM_INDEX, -1) ?: -1
        isFragmentCreated = true
        presenter.view = this
        grid = createGrid(false)
    }

    fun onStartUi() {
        presenter.onViewInitialized()
        grid.updatePosition(restoredItemIndex)
        restoredItemIndex = -1
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(SELECTED_ITEM_INDEX, grid.positionValue)
    }

    override fun onResume() {
        super.onResume()
        if (!isFragmentCreated) {
            presenter.onViewResumed()
        }
        isFragmentCreated = false
    }

    override fun onPause() {
        super.onPause()
        voice.stop()
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        grid.dispose()
        if (!presenter.isReplacedView(this)) {
            presenter.onViewDestroyed()
        }
    }

    fun onFinish() {
        presenter.onFinish()
    }

    fun onUpKey(): Boolean {
        if (!searchEnabled || !grid.isFocusInFirstRow()) {
            return false
        }
        searchFocusGen++
        return true
    }

    fun onBackPressed(): Boolean = presenter.onBack()

    fun onVoiceClicked() {
        voice.start()
    }

    fun onSearchClicked() {
        showSearchKeyboard()
    }

    fun onKindToggleClicked() {
        presenter.toggleKind()
    }

    override fun update(videoGroup: VideoGroup) {
        grid.update(videoGroup)
        if (!grid.hasGridFocus && !kindToggleFocused && (!searchBarFocused || videoGroup.action == VideoGroup.ACTION_REPLACE)) {
            grid.focusContent()
        }
    }

    override fun showProgressBar(show: Boolean) {
        isLoading = show
    }

    override fun clear() {
        grid.clear()
    }

    override val position: Int
        get() = grid.positionValue

    override fun updatePosition(index: Int) {
        handler.post { grid.updatePosition(index) }
    }

    override fun updateSearchEnabled(enabled: Boolean) {
        if (!enabled && searchBarFocused) {
            grid.focusContent()
        }
        searchEnabled = enabled
    }

    override fun updateSearchQuery(query: String?) {
        searchText = query ?: getString(R.string.search_box_playlists)
    }

    override fun setKind(hasToggle: Boolean, isShorts: Boolean) {
        this.hasKindToggle = hasToggle
        this.isShorts = isShorts
        if (!hasToggle && kindToggleFocused) {
            grid.focusContent()
        }
        val isShortsGrid = hasToggle && isShorts
        if (isShortsGrid != this.isShortsGrid) {
            grid.dispose()
            grid = createGrid(isShortsGrid)
        }
    }

    private fun createGrid(isShorts: Boolean): GridView = GridView(context, presenter).apply {
        updateShorts(isShorts)
        this@ChannelUploadsController.isShortsGrid = isShorts
    }

    private fun showSearchKeyboard() {
        SimpleEditDialog.showSearch(context, getString(R.string.search_in_playlist), presenter.searchQuery) { query ->
            if (!TextUtils.isEmpty(query)) {
                presenter.onSearchSubmit(query)
            }
            true
        }
    }

    private companion object {
        private const val SELECTED_ITEM_INDEX = "SelectedItemIndex"
    }
}
