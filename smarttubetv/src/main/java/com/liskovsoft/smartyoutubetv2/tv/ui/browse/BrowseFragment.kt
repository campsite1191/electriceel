package com.liskovsoft.smartyoutubetv2.tv.ui.browse

import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.NonNull
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentTransaction
import androidx.leanback.app.BrowseSupportFragment
import androidx.leanback.app.HeadersSupportFragment
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.BrowseFrameLayout
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.ListRowPresenter
import androidx.leanback.widget.PageRow
import androidx.leanback.widget.Presenter
import androidx.leanback.widget.PresenterSelector
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsGroup
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.ErrorFragmentData
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SplashPresenter
import com.liskovsoft.smartyoutubetv2.common.app.views.BrowseView
import com.liskovsoft.smartyoutubetv2.common.misc.CrashRestorer
import com.liskovsoft.smartyoutubetv2.common.utils.SimpleEditDialog
import com.liskovsoft.smartyoutubetv2.common.utils.Utils
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.presenter.IconHeaderItemPresenter
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.dialog.ErrorDialogFragment
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.settings.SettingsGridFragment
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.MultiVideoGridFragment
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.headers.ExtendedHeadersSupportFragment
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.misc.ProgressBarManager
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.browse.NavigateTitleView
import java.util.HashMap

/*
 * Main class to show BrowseFragment with header and rows of videos
 */
open class BrowseFragment : BrowseSupportFragment(), BrowseView {
    private lateinit var sectionRowAdapter: ArrayObjectAdapter
    private lateinit var browsePresenter: BrowsePresenter

    // Made again on resume: its type changed while the state was saved (see recreateSection)
    private var pendingSection: BrowseSection? = null
    private lateinit var sections: HashMap<Int, BrowseSection>
    private var sectionFragmentFactory: BrowseSectionFragmentFactory? = null
    private lateinit var handler: Handler
    private lateinit var progressBarManager: ProgressBarManager
    private var isFragmentCreated = false
    private var focusOnContent = false
    private lateinit var crashRestorer: CrashRestorer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(null)

        val context = getContext()
        if (context == null) {
            return
        }

        crashRestorer = CrashRestorer(context, savedInstanceState)
        isFragmentCreated = true

        sections = HashMap()
        handler = Handler()
        browsePresenter = BrowsePresenter.instance(context)
        browsePresenter.setView(this)
        progressBarManager = ProgressBarManager()

        setupAdapter()
        setupFragmentFactory()
        setupUi()

        enableMainFragmentScaling(false)
    }

    override fun onSaveInstanceState(@NonNull outState: Bundle) {
        super.onSaveInstanceState(outState)

        // Called when the activity is paused
        crashRestorer.persistHeaderIndex(outState, getSelectedPosition())
        crashRestorer.persistVideo(outState, browsePresenter.getCurrentVideo())
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val root = super.onCreateView(inflater, container, savedInstanceState)!!

        progressBarManager.setRootView(root as ViewGroup)

        // Up goes to the title, hidden over the Settings section (see showTitle): there, nothing is above
        val browseFrame = root.findViewById<BrowseFrameLayout>(androidx.leanback.R.id.browse_frame)
        val onFocusSearch = browseFrame.getOnFocusSearchListener()
        browseFrame.setOnFocusSearchListener { focused, direction ->
            if (direction == View.FOCUS_UP && getMainFragment() is SettingsGridFragment) focused else onFocusSearch.onFocusSearch(
                focused,
                direction
            )
        }

        return root
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)

        setupEventListeners()

        prepareEntranceTransition()

        browsePresenter.onViewInitialized()

        // Restore state after crash
        crashRestorer.restoreHeader { idx, video ->
            selectSection(idx, true)
            selectSectionItem(video)
        }
        crashRestorer.restorePlayback()
    }

    override fun onCreateHeadersSupportFragment(): HeadersSupportFragment {
        return ExtendedHeadersSupportFragment()
    }

    private fun setupEventListeners() {
        getHeadersSupportFragment().setOnHeaderClickedListener { _, row ->
            val headerId = row.getHeaderItem().getId()
            val newPosition = indexOf(headerId)

            if (getHeadersSupportFragment().getSelectedPosition() != newPosition) {
                // touch screen support
                getHeadersSupportFragment().setSelectedPosition(newPosition)
            } else {
                // update section when clicked or pressed
                browsePresenter.onSectionFocused(headerId.toInt())
                startHeadersTransitionSafe(false)
            }
        }

        (getHeadersSupportFragment() as ExtendedHeadersSupportFragment).setOnHeaderLongPressedListener { _, row ->
            val headerId = row.getHeaderItem().getId()

            browsePresenter.onSectionLongPressed(headerId.toInt())
        }

        setOnSearchClickedListener { onSearchClicked() }
    }

    /**
     * The search button of the title searches the page shown, as the search box of the modern skins does (see
     * ModernBrowseFragment.showSearchKeyboard): inside History, Subscriptions, Watch later or My videos (see
     * BrowsePresenter.searchSection), the Channels page's channels by name while its filter field is shown (see
     * MultiVideoGridFragment.setChannelsFilter). YouTube otherwise, as the remote's search button always does.
     */
    private fun onSearchClicked() {
        val fragment = sectionFragmentFactory?.getCurrentFragment()

        if (fragment is MultiVideoGridFragment && fragment.isChannelsFilterShown()) {
            val channels = fragment
            // Empty: all the channels again
            SimpleEditDialog.showSearch(
                getContext(),
                getString(com.liskovsoft.smartyoutubetv2.common.R.string.search_box_channels),
                channels.getChannelsFilter(),
                { text ->
                    channels.setChannelsFilter(text)
                    true
                },
                true
            )
            return
        }

        val section = browsePresenter.getCurrentSection()
        val sectionId = section?.getId() ?: -1

        if (browsePresenter.isSearchable(sectionId)) {
            // The query of the results shown, to change it
            SimpleEditDialog.showSearch(
                getContext(), getString(BrowsePresenter.getSectionSearchName(sectionId)),
                browsePresenter.getSectionSearchQuery(),
                { query ->
                    if (!TextUtils.isEmpty(query)) {
                        browsePresenter.searchSection(query)
                    }
                    true
                }
            )
            return
        }

        SearchPresenter.instance(getContext()).startSearch(null)
    }

    private fun setupFragmentFactory() {
        sectionFragmentFactory = BrowseSectionFragmentFactory(
            { _ ->
                focusOnContentIfNeeded()
                browsePresenter.onSectionFocused(selectedHeaderId)
            }
        )

        getMainFragmentRegistry().registerFragment(PageRow::class.java, sectionFragmentFactory)
    }

    private fun indexOf(headerId: Long): Int {
        for (i in 0 until sectionRowAdapter.size()) {
            val row = sectionRowAdapter.get(i) as PageRow
            val header = row.getHeaderItem()
            if (header.getId() == headerId) {
                return i
            }
        }

        return 0
    }

    private fun setupAdapter() {
        // Map category results from the database to ListRow objects.
        // This Adapter is used to render the MainFragment sidebar labels.
        sectionRowAdapter = ArrayObjectAdapter(ListRowPresenter())
        setAdapter(sectionRowAdapter)
    }

    private fun setupUi() {
        val context = getContext() ?: return

        setHeadersState(HEADERS_ENABLED)
        setHeadersTransitionOnBackEnabled(true)

        val brandColorRes = Helpers.getThemeAttr(context, R.attr.brandColor)
        val brandAccentColorRes = Helpers.getThemeAttr(context, R.attr.brandAccentColor)

        updateBadge()

        // This title replaces badge in case one is null
        //setTitle(getString(R.string.browse_title));

        // Set fastLane (or headers) background color
        setBrandColor(ContextCompat.getColor(context, brandColorRes))

        // Set search icon color.
        setSearchAffordanceColor(ContextCompat.getColor(context, brandAccentColorRes))

        setHeaderPresenterSelector(object : PresenterSelector() {
            private val presenterMap = HashMap<Int, Presenter>()

            override fun getPresenter(o: Any): Presenter {
                var presenter = presenterMap[o.hashCode()]

                if (presenter == null) {
                    presenter = IconHeaderItemPresenter(getHeaderResId(o), getIconUrl(o))
                    presenterMap[o.hashCode()] = presenter
                }

                return presenter
            }

            private fun getHeaderResId(o: Any): Int {
                if (o is PageRow) {
                    return (o.getHeaderItem() as SectionHeaderItem).getResId()
                }

                return -1
            }

            private fun getIconUrl(o: Any): String? {
                if (o is PageRow) {
                    return (o.getHeaderItem() as SectionHeaderItem).getIconUrl()
                }

                return null
            }
        })
    }

    private val selectedHeaderId: Int
        get() {
            if (getSelectedPosition() >= sectionRowAdapter.size()) {
                return -1
            }

            return (sectionRowAdapter.get(getSelectedPosition()) as PageRow).getHeaderItem().getId().toInt()
        }

    fun updateErrorIfEmpty(data: ErrorFragmentData) {
        handler.postDelayed({ showErrorIfEmpty(data) }, 500) // need delay because header may be not updated
    }

    override fun showError(data: ErrorFragmentData) {
        replaceMainFragment(ErrorDialogFragment(data))
    }

    private fun showErrorIfEmpty(data: ErrorFragmentData) {
        if (isEmpty()) {
            replaceMainFragment(ErrorDialogFragment(data))
        }
    }

    private fun replaceMainFragment(fragment: Fragment?) {
        //Object mainFragment = Helpers.getField(this,"mMainFragment");
        val mainFragment = getMainFragment()

        if (mainFragment != null && fragment != null && mainFragment !== fragment) {
            Helpers.setField(this, "mMainFragment", fragment)

            val ft: FragmentTransaction = childFragmentManager.beginTransaction()
            ft.replace(androidx.leanback.R.id.scale_frame, fragment)
            //mFocusOnContent = !isShowingHeaders(); // Fix focus lost when error fragment shown and sidebar is hidden
            focusOnContent = hasFocus() // Maintain focus
            ft.runOnCommit { focusOnContentIfNeeded() }
            ft.commitAllowingStateLoss() // FIX: "Can not perform this action after onSaveInstanceState"
        }
    }

    override fun addSection(index: Int, section: BrowseSection?) {
        if (section == null) {
            return
        }

        if (sections[section.getId()] != null && (index == -1 || indexOf(section.getId().toLong()) == index)) {
            return
        }

        removeSection(section)

        sections[section.getId()] = section
        createHeader(index, section)
    }

    override fun removeSection(section: BrowseSection?) {
        if (section == null) {
            return
        }

        sections.remove(section.getId())
        removeHeader(section)
    }

    override fun removeAllSections() {
        sections.clear()
        sectionRowAdapter.clear()
    }

    override fun updateSection(group: VideoGroup) {
        restoreMainFragment()

        sectionFragmentFactory!!.updateCurrentFragment(group)

        fixInvisibleSearchOrb()
    }

    override fun updateSection(group: SettingsGroup) {
        restoreMainFragment()

        sectionFragmentFactory!!.updateCurrentFragment(group)
    }

    override fun selectSection(index: Int, focusOnContent: Boolean) {
        if (index >= 0 && sectionRowAdapter.size() > 0) {
            this.focusOnContent = focusOnContent // focus after header transition

            // Fix refresh current section
            if (getSelectedPosition() == index) {
                // update section manually
                // headers transition event not fired on the same index
                focusOnContentIfNeeded()
                browsePresenter.onSectionFocused(selectedHeaderId)
            }

            // Need select again if current header is removed previously (can't check for it right now)
            // Fallback to the last section if index above size
            setSelectedPosition(if (index < sectionRowAdapter.size()) index else sectionRowAdapter.size() - 1, false)
        }
    }

    override fun focusOnContent() {
        startHeadersTransitionSafe(false)
        val mainFragment = getMainFragment()
        if (mainFragment != null && mainFragment.getView() != null) {
            mainFragment.getView()!!.requestFocus()
        }
    }

    /**
     * Usually called after header transition or fragment transaction
     */
    private fun focusOnContentIfNeeded() {
        if (focusOnContent) {
            focusOnContent()
            focusOnContent = false
        }
    }

    private fun hasFocus(): Boolean {
        val mainFragment = getMainFragment()
        if (mainFragment == null || mainFragment.getView() == null) {
            return false
        }

        return mainFragment.getView()!!.hasFocus()
    }

    override fun selectSectionItem(index: Int) {
        if (index >= 0) {
            sectionFragmentFactory!!.setCurrentFragmentItemIndex(index)
        }
    }

    override fun selectSectionItem(item: Video?) {
        if (item != null) {
            sectionFragmentFactory!!.selectCurrentFragmentItem(item)
        }
    }

    /**
     * Fix: IllegalStateException: "Can not perform this action after onSaveInstanceState"
     */
    private fun startHeadersTransitionSafe(withHeaders: Boolean) {
        // Fix: IllegalStateException: "Can not perform this action after onSaveInstanceState"
        if (!Utils.checkActivity(getActivity())) {
            return
        }

        try {
            startHeadersTransition(withHeaders)
        } catch (e: IllegalStateException) {
            // NOP
        }
    }

    /**
     * Restore after the error fragment
     */
    private fun restoreMainFragment() {
        val currentFragment = sectionFragmentFactory!!.getCurrentFragment()

        if (currentFragment != null) {
            replaceMainFragment(currentFragment)
        }
    }

    private fun createHeader(index: Int, header: BrowseSection) {
        val headerItem: HeaderItem = SectionHeaderItem(header)

        val pageRow = PageRow(headerItem)
        if (index == -1 || sectionRowAdapter.size() < index) {
            sectionRowAdapter.add(pageRow) // add to the end
        } else {
            sectionRowAdapter.add(index, pageRow)
        }
    }

    private fun removeHeader(header: BrowseSection) {
        var foundHeader: Any? = null

        for (item in sectionRowAdapter.unmodifiableList<Any>()) {
            if ((item as PageRow).getHeaderItem().getId() == header.getId().toLong()) {
                foundHeader = item
                break
            }
        }

        if (foundHeader != null) {
            sectionRowAdapter.remove(foundHeader!!)
        }
    }

    override fun clearSection(section: BrowseSection?) {
        sectionFragmentFactory!!.clearCurrentFragment()
    }

    override fun onDestroyView() {
        sectionFragmentFactory?.cleanup()

        super.onDestroyView()
    }

    override fun onDestroy() {
        super.onDestroy()
        // The activity of another skin may have taken its place already (see Skins)
        if (!browsePresenter.isReplacedView(this)) {
            browsePresenter.onViewDestroyed()
        }
    }

    override fun onPause() {
        super.onPause()

        if (!isFragmentCreated) {
            browsePresenter.onViewPaused()
        }
    }

    override fun onResume() {
        super.onResume()

        if (!isFragmentCreated) {
            browsePresenter.onViewResumed()
        }

        isFragmentCreated = false

        // Asked for while the state was saved (see recreateSection)
        val pendingSection = pendingSection
        if (pendingSection != null) {
            recreateSection(pendingSection)
        }
    }

    /**
     * Never over the Settings section: no search, account, quick toggle, clock or logo there. It has its own title, like the
     * settings sections on their own screens (see SettingsGridFragment).
     */
    override fun showTitle(show: Boolean) {
        super.showTitle(show && getMainFragment() !is SettingsGridFragment)
    }

    /**
     * Over the Settings section the title only hides. Its buttons aren't shown first (e.g. the account, when the section is
     * the first one of the sidebar), they'd appear while it slides out.
     */
    override fun showTitle(flags: Int) {
        if (getMainFragment() is SettingsGridFragment) {
            showTitle(false)
            return
        }

        super.showTitle(flags)
    }

    /**
     * Fix suddenly invisible search orb<br></br>
     * Could happen on topmost category when the page partially scrolled<br></br>
     * More info: [androidx.leanback.widget.TitleHelper]
     */
    private fun fixInvisibleSearchOrb() {
        val titleView = getTitleView()
        if (isShowingTitle() && titleView != null && titleView.getVisibility() != View.VISIBLE) {
            titleView.setVisibility(View.VISIBLE)
        }
    }

    override fun showProgressBar(show: Boolean) {
        val callback: Runnable

        if (show) {
            callback = Runnable { progressBarManager.show() }
        } else {
            callback = Runnable { progressBarManager.hide() }
        }

        // Essential. Need to run on the main thread.
        Handler(Looper.getMainLooper()).post(callback)
    }

    override fun isProgressBarShowing(): Boolean {
        return progressBarManager.isShowing()
    }

    override fun isEmpty(): Boolean {
        return sectionFragmentFactory == null || sectionFragmentFactory!!.isEmpty()
    }

    override fun updateBadge() {
        val context = getContext() ?: return

        val splashPresenter = SplashPresenter.instance(context) ?: return

        val appLogoRes = Helpers.getThemeAttr(context, R.attr.appLogo)

        val bridgeIcon: Drawable? = Utils.getDrawable(context, splashPresenter.getBridgePackageName(), "app_icon")

        // Top right corner logo
        setBadgeDrawable(
            bridgeIcon ?: if (appLogoRes > 0) ContextCompat.getDrawable(context, appLogoRes) else null
        )
    }

    /**
     * No search box of History, Subscriptions, Watch later or My videos here: the search is the search button of the title (see
     * onSearchClicked) and the Search history (or subscriptions, My videos; Search in playlist) item of its cards' menu (see
     * VideoMenuPresenter). The keyboard of both shows the query of the results.
     */
    override fun setSectionSearchQuery(query: String?) {
        // NOP
    }

    /**
     * The fragment of the section's type in place of the one shown (e.g. the grid of shorts of the Videos/Shorts toggle), which loads
     * it (see BrowseSectionFragmentFactory.createFragment). Its row is a new one: the browse fragment makes its fragment again as it
     * does for another section (see BrowseSupportFragment.createMainFragment), with the host that hides the title as it scrolls.
     * Not while the state is saved (e.g. the settings are on top): its transaction can't commit then, it's made on resume.
     */
    override fun recreateSection(section: BrowseSection?) {
        if (isStateSaved) {
            pendingSection = section
            return
        }

        pendingSection = null
        val position = getSelectedPosition()

        if (section == null || position < 0 || position >= sectionRowAdapter.size()) {
            return
        }

        val row = sectionRowAdapter.get(position)

        if (row !is PageRow || row.getHeaderItem().getId() != section.getId().toLong()) {
            return
        }

        sectionRowAdapter.replace(position, PageRow(row.getHeaderItem()))
        setSelectedPosition(position, false)
    }

    /**
     * The orb right of the account button (see NavigateTitleView.setKindToggle)
     */
    override fun updateKindToggle() {
        val titleView = getTitleView()
        if (titleView !is NavigateTitleView) {
            return
        }

        val section = browsePresenter.getCurrentSection()
        val sectionId = section?.getId() ?: -1

        titleView.setKindToggle(
            browsePresenter.hasKindToggle(sectionId),
            browsePresenter.isShortsShown(sectionId)
        )
    }
}
