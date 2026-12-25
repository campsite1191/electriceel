package com.campsite1191.cove.ui.channel

import android.content.Context
import android.content.res.Resources
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import com.campsite1191.cove.R
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.presenter.ChannelUploadsPresenter
import com.campsite1191.cove.ui.browse.GridView
import com.campsite1191.cove.ui.components.ColorScheme
import com.campsite1191.cove.ui.components.KindToggle
import com.campsite1191.cove.ui.components.Spinner
import com.campsite1191.cove.ui.common.ScreenController
import com.campsite1191.cove.ui.components.SearchBoxViews
import com.campsite1191.cove.ui.search.VoiceMic
import com.campsite1191.cove.ui.search.VoiceSearch
import com.campsite1191.cove.util.SimpleEditDialog
import com.campsite1191.cove.view.ChannelUploadsView
import kotlin.properties.Delegates

/**
 * Uploads of a channel opened from the channels section, or a playlist: grid of tiles. A playlist has the mic and the search box of
 * the main screen, on the same pixels as in its top bar (top_bar), searching inside it (see ChannelUploadsPresenter): the
 * results take the place of its tiles, Back brings them back. After them, its Videos/Shorts toggle, as Watch later's (see
 * ChannelUploadsPresenter.toggleKind).
 */
class ChannelUploadsController(context: Context) :
    ScreenController(context),
    ChannelUploadsView {
    private var presenterBacking: ChannelUploadsPresenter? = null
    var presenter: ChannelUploadsPresenter
        get() = requireNotNull(presenterBacking)
        set(value) { presenterBacking = value }
    private var gridBacking: GridView? = null
    private var grid: GridView
        get() = requireNotNull(gridBacking)
        set(value) { gridBacking = value }
    private var progress: View? = null
    private var searchGroup: View? = null
    private var searchBox: TextView? = null

    // The Videos/Shorts toggle of a playlist (see setKind), and the kind of the cards of the grid
    private var kindToggle: ImageView? = null
    private var isShortsGrid = false
    private var voiceMic: VoiceMic by Delegates.notNull()
    private var voiceBacking: VoiceSearch? = null
    private var voice: VoiceSearch
        get() = requireNotNull(voiceBacking)
        set(value) { voiceBacking = value }
    private var isFragmentCreated = false
    private var restoredItemIndex = -1

    override fun onCreate(@Nullable savedInstanceState: Bundle?) {
        restoredItemIndex = savedInstanceState?.getInt(SELECTED_ITEM_INDEX, -1) ?: -1
        isFragmentCreated = true
        presenter.view = this
    }

    @Nullable
    override fun onCreateView(savedInstanceState: Bundle?): View {
        val root = FrameLayout(requireContext())
        // Not clipping: the mic throbs past its edges while it listens (see VoiceMic). The grid clips itself.
        root.clipChildren = false
        root.setBackgroundColor(ColorScheme.shelfBackground(requireContext()))

        val res = resources
        grid = createGrid(false)
        val params = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        params.topMargin = res.getDimensionPixelSize(R.dimen.first_shelf_y)
        root.addView(grid, params)

        addSearchGroup(root)

        val progress = Spinner.create(requireContext())
        progress.visibility = View.GONE
        val spinnerSize = res.getDimensionPixelSize(R.dimen.spinner_size)
        root.addView(progress, FrameLayout.LayoutParams(spinnerSize, spinnerSize, Gravity.CENTER))
        this.progress = progress
        rootView = root
        return root
    }

    /**
     * The grid of the playlist's cards: its videos, or its shorts as the Shorts section shows them (see setKind)
     */
    private fun createGrid(isShorts: Boolean): GridView {
        // The cards are Compose (see GridView): clicks and long presses go to the presenter from there.
        val grid = GridView(requireContext(), presenter)
        grid.updateShorts(isShorts)
        isShortsGrid = isShorts

        return grid
    }

    /**
     * The mic, the search box and the Videos/Shorts toggle, as on the main screen (top_bar). Above the grid, which starts below
     * them: shown or not, nothing else moves. Hidden until a playlist that can be searched is shown (see setSearchEnabled).
     */
    private fun addSearchGroup(root: FrameLayout) {
        val res = resources
        val searchGroup = LinearLayout(requireContext())
        searchGroup.orientation = LinearLayout.HORIZONTAL
        searchGroup.clipChildren = false
        searchGroup.addView(SearchBoxViews.createMic(requireContext()))
        searchGroup.addView(SearchBoxViews.createSearchField(requireContext()))
        kindToggle = SearchBoxViews.createKindToggle(requireContext())
        searchGroup.addView(kindToggle)
        requireNotNull(kindToggle).setOnClickListener { presenter.toggleKind() }
        searchGroup.visibility = View.INVISIBLE

        val params = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            res.getDimensionPixelSize(R.dimen.search_box_height)
        )
        params.marginStart = res.getDimensionPixelSize(R.dimen.content_left)
        params.topMargin = res.getDimensionPixelSize(R.dimen.topbar_top)
        root.addView(searchGroup, params)
        this.searchGroup = searchGroup

        searchBox = searchGroup.findViewById(R.id.top_bar_search)
        // Before a query: what it searches, not the main screen's Search (see setSearchQuery)
        requireNotNull(searchBox).setText(com.campsite1191.cove.R.string.search_box_playlists)
        requireNotNull(searchBox).setOnClickListener { showSearchKeyboard() }
        val mic = searchGroup.findViewById<ImageView>(R.id.top_bar_mic)
        // Listening in the accent of the scheme and throbbing, as the mic of the search screen
        voiceMic = VoiceMic(mic)
        mic.setOnClickListener { voice.start() }
        voice = VoiceSearch(
            requireContext(),
            object : VoiceSearch.Callback {
                override fun onListening(listening: Boolean) {
                    voiceMic.updateListening(listening)

                    if (listening) {
                        requireNotNull(searchBox).setText(com.campsite1191.cove.R.string.search_speak_now)
                    } else {
                        updateSearchQuery(presenter.searchQuery)
                    }
                }

                override fun onPartialResult(text: String) {
                    requireNotNull(searchBox).text = text
                }

                override fun onResult(text: String) {
                    if (!TextUtils.isEmpty(text)) {
                        presenter.onSearchSubmit(text)
                    }
                }

                override fun onUnavailable() {
                    // As the search screen: the keyboard, with its own voice input where it has one
                    showSearchKeyboard()
                }
            }
        )
    }

    override fun onViewCreated(@NonNull view: View, @Nullable savedInstanceState: Bundle?) {
        presenter.onViewInitialized()
        grid.updatePosition(restoredItemIndex)
        restoredItemIndex = -1
    }

    override fun onSaveInstanceState(@NonNull outState: Bundle) {
        outState.putInt(SELECTED_ITEM_INDEX, grid.positionValue)
    }

    override fun onResume() {
        if (!isFragmentCreated) {
            presenter.onViewResumed()
        }
        isFragmentCreated = false
    }

    override fun onPause() {
        if ((voiceBacking != null)) voice.stop()
    }

    override fun onDestroy() {
        // The activity of another skin may have taken its place already (see Skins)
        if (!presenter.isReplacedView(this)) {
            presenter.onViewDestroyed()
        }
    }

    fun onFinish() {
        presenter.onFinish()
    }

    /**
     * Up from the first row goes to the search box (the grid doesn't let the focus out by itself), as on the main screen
     * @return true if consumed
     */
    fun onUpKey(): Boolean {
        val searchGroup = searchGroup ?: return false

        if (!(gridBacking != null) || searchGroup.visibility != View.VISIBLE || !grid.isFocusInFirstRow()) {
            return false
        }

        return requireNotNull(searchBox).requestFocus()
    }

    /**
     * @return true if consumed: the results of a search close, the playlist is back
     */
    fun onBackPressed(): Boolean = presenter.onBack()

    override fun update(videoGroup: VideoGroup) {
        grid.update(videoGroup)
        // On the search box, only the cards that take the place of the ones shown (the results, or the playlist back) take the focus,
        // not the next page or a card changed meanwhile. Not from the Videos/Shorts toggle: it can be pressed again.
        val isSearchFocused = searchGroup?.hasFocus() == true
        val isToggleFocused = kindToggle?.hasFocus() == true
        if (!grid.hasFocus() && !isToggleFocused && (!isSearchFocused || videoGroup.action == VideoGroup.ACTION_REPLACE)) {
            grid.focusContent()
        }
    }

    override fun showProgressBar(show: Boolean) {
        progress?.visibility = if (show) View.VISIBLE else View.GONE
    }

    override fun clear() {
        grid.clear()
    }

    override val position: Int
        get() = grid.positionValue

    override fun updatePosition(index: Int) {
        // Once the cards just added are laid out (the post runs after the layout they asked for). Selected before, a card past the
        // first column of the first row lays its row out from itself, and the grid never adds the cards before it: the playlist
        // came back from the results with its first card missing.
        grid.post { grid.updatePosition(index) }
    }

    override fun updateSearchEnabled(enabled: Boolean) {
        val searchGroup = searchGroup ?: return

        // Kept in place when hidden (e.g. the uploads of a channel, a mix): the screen is the same either way
        if (!enabled && searchGroup.hasFocus()) {
            grid.focusContent()
        }

        searchGroup.visibility = if (enabled) View.VISIBLE else View.INVISIBLE
    }

    override fun updateSearchQuery(@Nullable query: String?) {
        val searchBox = searchBox ?: return

        if (query != null) {
            searchBox.text = query
        } else {
            searchBox.setText(com.campsite1191.cove.R.string.search_box_playlists)
        }
    }

    /**
     * The toggle shows the kind, gone without one, as on the main screen. The grid is made again for the cards of the other kind,
     * empty: the presenter shows them (see ChannelUploadsPresenter.toggleKind).
     */
    override fun setKind(hasToggle: Boolean, isShorts: Boolean) {
        val kindToggle = kindToggle

        if (kindToggle != null) {
            KindToggle.show(kindToggle, isShorts)

            if (!hasToggle && kindToggle.hasFocus()) {
                grid.focusContent()
            }

            kindToggle.visibility = if (hasToggle) View.VISIBLE else View.GONE
        }

        val isShortsGrid = hasToggle && isShorts

        if ((gridBacking != null) && isShortsGrid != this.isShortsGrid) {
            replaceGrid(isShortsGrid)
        }
    }

    private fun replaceGrid(isShorts: Boolean) {
        val parent = grid.parent as? ViewGroup

        if (parent == null) {
            grid = createGrid(isShorts)
            return
        }

        val index = parent.indexOfChild(grid)
        val params = grid.layoutParams
        parent.removeView(grid)
        grid = createGrid(isShorts)
        parent.addView(grid, index, params)
    }

    private fun showSearchKeyboard() {
        SimpleEditDialog.showSearch(context, getString(com.campsite1191.cove.R.string.search_in_playlist), presenter.searchQuery) { query ->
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
