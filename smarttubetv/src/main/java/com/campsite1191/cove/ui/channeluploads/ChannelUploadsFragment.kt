package com.campsite1191.cove.ui.channeluploads

import android.app.Activity
import android.os.Bundle
import android.text.TextUtils
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.leanback.widget.SearchOrbView
import androidx.leanback.widget.VerticalGridView
import com.campsite1191.cove.R
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.ChannelUploadsPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SearchPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.views.ChannelUploadsView
import com.campsite1191.cove.smartyoutubetv2.common.utils.SimpleEditDialog
import com.campsite1191.cove.ui.browse.video.VideoGridFragment
import com.campsite1191.cove.ui.mod.leanback.misc.ProgressBarManager

/**
 * A channel's uploads or a playlist, as a grid. Over it, the buttons of the classic title (see fragment_channel_uploads): the search
 * button, and a playlist's Videos/Shorts toggle (see ChannelUploadsPresenter.toggleKind) right after it.
 */
class ChannelUploadsFragment : VideoGridFragment(), ChannelUploadsView {
    private companion object {
        private const val SELECTED_ITEM_INDEX = "SelectedItemIndex"
    }

    private lateinit var mProgressBarManager: ProgressBarManager
    private lateinit var mChannelUploadsPresenter: ChannelUploadsPresenter
    private var mIsFragmentCreated = false
    private var mRestoredItemIndex = -1

    // The buttons of the title (see setupTitle), and the Videos/Shorts toggle of the playlist shown (see setKind)
    private var mTitle: View? = null
    private var mSearchOrb: SearchOrbView? = null
    private var mKindOrb: SearchOrbView? = null
    private var mHasKindToggle = false
    private var mIsShortsKind = false

    // The orb shows them (see updateKindOrb)
    private var mIsKindOrbShown = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(null) // Real restore takes place in the presenter

        mRestoredItemIndex = savedInstanceState?.getInt(SELECTED_ITEM_INDEX, -1) ?: -1
        mIsFragmentCreated = true
        mChannelUploadsPresenter = ChannelUploadsPresenter.instance(context)
        mChannelUploadsPresenter.view = this

        mProgressBarManager = ProgressBarManager()
    }

    override fun getMainPresenter(): VideoGroupPresenter {
        return ChannelUploadsPresenter.instance(context)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        // Not robust. Because tab content often changed after reloading.
        outState.putInt(SELECTED_ITEM_INDEX, getPosition())
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)

        // Don't move to onCreateView
        mProgressBarManager.setRootView(
            activity!!.findViewById<View>(android.R.id.content).rootView as ViewGroup
        )

        setupTitle()

        mChannelUploadsPresenter.onViewInitialized()

        // Restore state after crash
        setPosition(mRestoredItemIndex)
        mRestoredItemIndex = -1
    }

    /**
     * Up from the first row goes to the search button of the title (the grid doesn't let the focus out by itself), as on the main screen.
     * The title shows while the first row is selected (see showOrHideTitle).
     * @return true if consumed
     */
    fun onUpKey(): Boolean {
        val grid: VerticalGridView? = getBrowseGrid()
        val title = mTitle
        val searchOrb = mSearchOrb

        if (grid == null || title == null || searchOrb == null || !grid.hasFocus() || title.visibility != View.VISIBLE) {
            return false
        }

        return searchOrb.requestFocus()
    }

    /**
     * The buttons of the title, as the browse title has them: the search button in its colors, the Videos/Shorts toggle in the colors of
     * the others
     */
    private fun setupTitle() {
        val activity: Activity = activity ?: return

        val title = activity.findViewById<View>(R.id.channel_uploads_title)
        val searchOrb = activity.findViewById<SearchOrbView>(R.id.channel_uploads_search_orb)
        val kindOrb = activity.findViewById<SearchOrbView>(R.id.channel_uploads_kind_orb)

        mTitle = title
        mSearchOrb = searchOrb
        mKindOrb = kindOrb

        if (title == null || searchOrb == null || kindOrb == null) {
            return
        }

        // As the browse title's search button (see BrowseFragment.setupUi)
        val accentColorRes = Helpers.getThemeAttr(activity, R.attr.brandAccentColor)
        searchOrb.setOrbColors(SearchOrbView.Colors(ContextCompat.getColor(activity, accentColorRes)))
        searchOrb.setOnOrbClickedListener { onSearchClicked() }
        kindOrb.setOnOrbClickedListener { mChannelUploadsPresenter.toggleKind() }
        updateKindOrb()
    }

    /**
     * Inside the playlist shown, as Search in playlist of its cards' menu does (see ChannelUploadsPresenter.onSearchSubmit), the query
     * of its results shown to change it. YouTube's search otherwise (e.g. the uploads of a channel, a mix), as the browse title's.
     */
    private fun onSearchClicked() {
        if (!mChannelUploadsPresenter.canSearch()) {
            SearchPresenter.instance(context).startSearch(null)
            return
        }

        SimpleEditDialog.showSearch(
            context,
            getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.search_in_playlist),
            mChannelUploadsPresenter.getSearchQuery()
        ) { query ->
            if (!TextUtils.isEmpty(query)) {
                mChannelUploadsPresenter.onSearchSubmit(query)
            }
            true
        }
    }

    /**
     * The kind the playlist shows, by its icon. Right after the search button, spaced as the browse title's buttons; gone without the
     * toggle (e.g. the uploads of a channel).
     */
    private fun updateKindOrb() {
        val kindOrb = mKindOrb
        val context = context
        if (kindOrb == null || context == null) {
            return
        }

        val searchOrb = mSearchOrb
        if (!mHasKindToggle && kindOrb.hasFocus() && searchOrb != null) {
            searchOrb.requestFocus()
        }

        kindOrb.visibility = if (mHasKindToggle) View.VISIBLE else View.GONE
        kindOrb.setOrbIcon(
            ContextCompat.getDrawable(
                context,
                if (mIsShortsKind) R.drawable.modern_ic_shorts else R.drawable.modern_ic_smart_display
            )
        )
        // By its icon alone, no tooltip. Its name only for what reads the screen aloud.
        kindOrb.contentDescription = getString(
            if (mIsShortsKind) com.campsite1191.cove.smartyoutubetv2.common.R.string.header_shorts
            else com.campsite1191.cove.smartyoutubetv2.common.R.string.context_menu_videos
        )
        mIsKindOrbShown = true
    }

    /**
     * The buttons of the title go with the first row, as the browse title does (see GridFragment.showOrHideTitle): the rows below it
     * scroll through their place
     */
    override fun showOrHideTitle() {
        super.showOrHideTitle()

        val grid: VerticalGridView? = getBrowseGrid()
        val position = getSelectedPosition()
        val title = mTitle

        if (title == null || grid == null || grid.findViewHolderForAdapterPosition(position) == null) {
            return
        }

        title.visibility = if (grid.hasPreviousViewInSameRow(position)) View.INVISIBLE else View.VISIBLE
    }

    /**
     * The first cards, and the ones that take the place of the cards shown (the results of a search, the playlist back), take the
     * focus from the search button, as the modern skins' search box gives it. Not from the Videos/Shorts toggle: it can be pressed
     * again.
     */
    override fun update(group: VideoGroup) {
        val wasEmpty = isEmpty()

        super.update(group)

        val grid: VerticalGridView? = getBrowseGrid()
        val kindOrb = mKindOrb

        if (grid != null && !grid.hasFocus() && !isEmpty() && (wasEmpty || group.getAction() == VideoGroup.ACTION_REPLACE) &&
            (kindOrb == null || !kindOrb.hasFocus())
        ) {
            grid.requestFocus()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // The activity of another skin may have taken its place already (see Skins)
        if (!mChannelUploadsPresenter.isReplacedView(this)) {
            mChannelUploadsPresenter.onViewDestroyed()
        }
    }

    fun onFinish() {
        mChannelUploadsPresenter.onFinish()
    }

    /**
     * @return true if consumed: the results of a search close, the playlist is back
     */
    fun onBackPressed(): Boolean {
        return mChannelUploadsPresenter.onBack()
    }

    /**
     * No search box here: the search is the search button of the title (see onSearchClicked) and the Search in playlist item of the
     * cards' menu (see VideoMenuPresenter)
     */
    override fun setSearchEnabled(enabled: Boolean) {
        // NOP
    }

    override fun setSearchQuery(query: String?) {
        // NOP
    }

    /**
     * The toggle shows the kind. The grid is made again for the cards of the other kind, empty: the presenter shows them (see
     * ChannelUploadsPresenter.toggleKind).
     */
    override fun setKind(hasToggle: Boolean, isShorts: Boolean) {
        val isShortsKind = hasToggle && isShorts
        // Told again with each page: its tooltip isn't set again then
        val isChanged = !mIsKindOrbShown || hasToggle != mHasKindToggle || isShortsKind != mIsShortsKind
        mHasKindToggle = hasToggle
        mIsShortsKind = isShortsKind

        if (isChanged) {
            updateKindOrb()
        }

        setShortsCards(isShortsKind)
    }

    override fun onResume() {
        super.onResume()

        if (!mIsFragmentCreated) {
            mChannelUploadsPresenter.onViewResumed()
        }

        mIsFragmentCreated = false
    }

    override fun showProgressBar(show: Boolean) {
        if (show) {
            mProgressBarManager.show()
        } else {
            mProgressBarManager.hide()
        }
    }
}
