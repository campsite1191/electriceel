package com.liskovsoft.smartyoutubetv2.tv.ui.modern.channel

import android.content.res.Resources
import android.graphics.drawable.Drawable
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
import androidx.fragment.app.Fragment
import androidx.leanback.widget.SinglePresenterSelector
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import com.liskovsoft.smartyoutubetv2.common.app.presenters.ChannelUploadsPresenter
import com.liskovsoft.smartyoutubetv2.common.app.views.ChannelUploadsView
import com.liskovsoft.smartyoutubetv2.common.utils.SimpleEditDialog
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.presenter.CardHold
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.browse.ModernGridView
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernKindToggle
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernSpinner
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.search.ModernVoiceMic
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.search.ModernVoiceSearch
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets.ModernCardPresenter

/**
 * Uploads of a channel opened from the channels section, or a playlist: grid of tiles. A playlist has the mic and the search box of
 * the main screen, on the same pixels as in its top bar (modern_top_bar), searching inside it (see ChannelUploadsPresenter): the
 * results take the place of its tiles, Back brings them back. After them, its Videos/Shorts toggle, as Watch later's (see
 * ChannelUploadsPresenter.toggleKind).
 */
class ModernChannelUploadsFragment : Fragment(), ChannelUploadsView {
    private lateinit var presenter: ChannelUploadsPresenter
    private lateinit var grid: ModernGridView
    private var progress: View? = null
    private var searchGroup: View? = null
    private var searchBox: TextView? = null
    // The Videos/Shorts toggle of a playlist (see setKind), and the kind of the cards of the grid
    private var kindToggle: ImageView? = null
    private var isShortsGrid = false
    private lateinit var voiceMic: ModernVoiceMic
    private lateinit var voice: ModernVoiceSearch
    private var isFragmentCreated = false
    private var restoredItemIndex = -1

    override fun onCreate(@Nullable savedInstanceState: Bundle?) {
        super.onCreate(null)
        restoredItemIndex = savedInstanceState?.getInt(SELECTED_ITEM_INDEX, -1) ?: -1
        isFragmentCreated = true
        presenter = ChannelUploadsPresenter.instance(context)
        presenter.setView(this)
    }

    @Nullable
    override fun onCreateView(
        @NonNull inflater: LayoutInflater,
        @Nullable container: ViewGroup?,
        @Nullable savedInstanceState: Bundle?
    ): View {
        val root = FrameLayout(requireContext())
        // Not clipping: the mic throbs past its edges while it listens (see ModernVoiceMic). The grid clips itself.
        root.clipChildren = false
        // A gradient color scheme shows its gradient, as behind the other screens
        val gradient: Drawable? = ModernColorScheme.backgroundDrawable(requireContext())

        if (gradient != null) {
            root.background = gradient
        } else {
            root.setBackgroundColor(ModernColorScheme.shelfBackground(requireContext()))
        }

        val res = resources
        grid = createGrid(false)
        val params = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        params.topMargin = res.getDimensionPixelSize(R.dimen.modern_first_shelf_y)
        root.addView(grid, params)

        addSearchGroup(inflater, root)

        val progress = ModernSpinner.create(requireContext())
        progress.visibility = View.GONE
        val spinnerSize = res.getDimensionPixelSize(R.dimen.modern_spinner_size)
        root.addView(progress, FrameLayout.LayoutParams(spinnerSize, spinnerSize, Gravity.CENTER))
        this.progress = progress

        return root
    }

    /**
     * The grid of the playlist's cards: its videos, or its shorts as the Shorts section shows them (see setKind)
     */
    private fun createGrid(isShorts: Boolean): ModernGridView {
        val cardPresenter = ModernCardPresenter()
        // As the classic screens: the cards bound together show together, with their images (see CardHold)
        cardPresenter.enableImageHold(CardHold())
        cardPresenter.setOnItemViewLongPressedListener { _, item ->
            if (item is Video) {
                presenter.onVideoItemLongClicked(item)
            }
        }
        val grid = ModernGridView(requireContext(), presenter, SinglePresenterSelector(cardPresenter))
        grid.setShorts(isShorts)
        isShortsGrid = isShorts

        return grid
    }

    /**
     * The mic, the search box and the Videos/Shorts toggle, as on the main screen (modern_top_bar). Above the grid, which starts below
     * them: shown or not, nothing else moves. Hidden until a playlist that can be searched is shown (see setSearchEnabled).
     */
    private fun addSearchGroup(inflater: LayoutInflater, root: FrameLayout) {
        val res = resources
        val searchGroup = LinearLayout(requireContext())
        searchGroup.orientation = LinearLayout.HORIZONTAL
        searchGroup.clipChildren = false
        inflater.inflate(R.layout.modern_search_box, searchGroup, true)
        // After the search box, as on the main screen
        kindToggle = inflater.inflate(R.layout.modern_kind_toggle, searchGroup, false) as ImageView
        searchGroup.addView(kindToggle)
        kindToggle!!.setOnClickListener { presenter.toggleKind() }
        searchGroup.visibility = View.INVISIBLE

        val params = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            res.getDimensionPixelSize(R.dimen.modern_search_box_height)
        )
        params.marginStart = res.getDimensionPixelSize(R.dimen.modern_content_left)
        params.topMargin = res.getDimensionPixelSize(R.dimen.modern_topbar_top)
        root.addView(searchGroup, params)
        this.searchGroup = searchGroup

        searchBox = searchGroup.findViewById(R.id.modern_top_bar_search)
        // Before a query: what it searches, not the main screen's Search (see setSearchQuery)
        searchBox!!.setText(com.liskovsoft.smartyoutubetv2.common.R.string.search_box_playlists)
        searchBox!!.setOnClickListener { showSearchKeyboard() }
        val mic = searchGroup.findViewById<ImageView>(R.id.modern_top_bar_mic)
        // Listening in the accent of the scheme and throbbing, as the mic of the search screen
        voiceMic = ModernVoiceMic(mic)
        mic.setOnClickListener { voice.start() }
        voice = ModernVoiceSearch(requireContext(), object : ModernVoiceSearch.Callback {
            override fun onListening(listening: Boolean) {
                voiceMic.setListening(listening)

                if (listening) {
                    searchBox!!.setText(androidx.leanback.R.string.lb_search_bar_hint_speech)
                } else {
                    setSearchQuery(presenter.searchQuery)
                }
            }

            override fun onPartialResult(text: String) {
                searchBox!!.text = text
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
        })
    }

    override fun onViewCreated(@NonNull view: View, @Nullable savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        presenter.onViewInitialized()
        grid.setPosition(restoredItemIndex)
        restoredItemIndex = -1
    }

    override fun onSaveInstanceState(@NonNull outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(SELECTED_ITEM_INDEX, grid.getPosition())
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
        if (this::voice.isInitialized) voice.stop()
    }

    override fun onDestroy() {
        super.onDestroy()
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

        if (!this::grid.isInitialized || searchGroup.visibility != View.VISIBLE || !grid.isFocusInFirstRow()) {
            return false
        }

        return searchBox!!.requestFocus()
    }

    /**
     * @return true if consumed: the results of a search close, the playlist is back
     */
    fun onBackPressed(): Boolean {
        return presenter.onBack()
    }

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

    override fun getPosition(): Int {
        return grid.getPosition()
    }

    override fun setPosition(index: Int) {
        // Once the cards just added are laid out (the post runs after the layout they asked for). Selected before, a card past the
        // first column of the first row lays its row out from itself, and the grid never adds the cards before it: the playlist
        // came back from the results with its first card missing.
        grid.post { grid.setPosition(index) }
    }

    override fun setSearchEnabled(enabled: Boolean) {
        val searchGroup = searchGroup ?: return

        // Kept in place when hidden (e.g. the uploads of a channel, a mix): the screen is the same either way
        if (!enabled && searchGroup.hasFocus()) {
            grid.focusContent()
        }

        searchGroup.visibility = if (enabled) View.VISIBLE else View.INVISIBLE
    }

    override fun setSearchQuery(@Nullable query: String?) {
        val searchBox = searchBox ?: return

        if (query != null) {
            searchBox.text = query
        } else {
            searchBox.setText(com.liskovsoft.smartyoutubetv2.common.R.string.search_box_playlists)
        }
    }

    /**
     * The toggle shows the kind, gone without one, as on the main screen. The grid is made again for the cards of the other kind,
     * empty: the presenter shows them (see ChannelUploadsPresenter.toggleKind).
     */
    override fun setKind(hasToggle: Boolean, isShorts: Boolean) {
        val kindToggle = kindToggle

        if (kindToggle != null) {
            ModernKindToggle.show(kindToggle, isShorts)

            if (!hasToggle && kindToggle.hasFocus()) {
                grid.focusContent()
            }

            kindToggle.visibility = if (hasToggle) View.VISIBLE else View.GONE
        }

        val isShortsGrid = hasToggle && isShorts

        if (this::grid.isInitialized && isShortsGrid != this.isShortsGrid) {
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
        SimpleEditDialog.showSearch(context, getString(com.liskovsoft.smartyoutubetv2.common.R.string.search_in_playlist), presenter.searchQuery) { query ->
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
