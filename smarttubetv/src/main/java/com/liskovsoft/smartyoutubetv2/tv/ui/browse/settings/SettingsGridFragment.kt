package com.liskovsoft.smartyoutubetv2.tv.ui.browse.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.annotation.Nullable
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.OnItemViewClickedListener
import androidx.leanback.widget.Presenter
import androidx.leanback.widget.Row
import androidx.leanback.widget.RowPresenter
import androidx.leanback.widget.VerticalGridPresenter
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsGroup
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsItem
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.presenter.SettingsCardPresenter
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.interfaces.SettingsSection
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.GridFragmentHelper
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.fragments.GridFragment
import com.liskovsoft.smartyoutubetv2.tv.ui.settingscards.SettingsCardsLayout
import com.liskovsoft.smartyoutubetv2.tv.ui.settingscards.SettingsSearchBar
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil
import java.util.ArrayList

/**
 * The Settings section: its cards under its title, like a settings section on its own screen (see SettingsCardsLayout), and a
 * search bar under the title (see SettingsSearchBar).
 * The title of Browse is hidden over it (see BrowseFragment).
 */
class SettingsGridFragment : GridFragment(), SettingsSection {
    private var settingsAdapter: ArrayObjectAdapter? = null
    private val pendingUpdates = ArrayList<SettingsGroup>()
    private var cardsLayout: SettingsCardsLayout? = null
    private var searchBar: SettingsSearchBar? = null
    private var title: String? = null

    override fun onCreate(@Nullable savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setupAdapter()
        setupEventListeners()
        applyPendingUpdates()

        if (getMainFragmentAdapter().getFragmentHost() != null) {
            getMainFragmentAdapter().getFragmentHost().notifyDataReady(getMainFragmentAdapter())
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return SettingsCardsLayout.wrap(inflater, container, super.onCreateView(inflater, container, savedInstanceState))
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        cardsLayout = SettingsCardsLayout.attach(view, getBrowseGrid())
        cardsLayout!!.setTitle(title)
        searchBar = SettingsSearchBar.attach(
            view, view.findViewById(R.id.settings_cards_title)
        ) { open -> open.run() }
        val columns = getGridPresenter().getNumberOfColumns()
        // Up from the first row goes to the search bar
        GridFragmentHelper.enableDownToShorterRow(
            getBrowseGrid(), columns
        ) { event ->
            searchBar != null && searchBar!!.onGridKey(event, getBrowseGrid().getSelectedPosition() < columns)
        }
    }

    override fun onDestroyView() {
        cardsLayout?.detach()
        cardsLayout = null

        searchBar?.detach()
        searchBar = null

        super.onDestroyView()
    }

    override fun showOrHideTitle() {
        // NOP. The Browse title is hidden over the section (see BrowseFragment.showTitle)
    }

    private fun applyPendingUpdates() {
        for (group in pendingUpdates) {
            update(group)
        }

        pendingUpdates.clear()
    }

    private fun setupEventListeners() {
        setOnItemViewClickedListener(ItemViewClickedListener())
        setOnItemViewSelectedListener { _, item, _, _ ->
            cardsLayout?.setDescription(item)
        }
    }

    private fun setupAdapter() {
        val presenter = VerticalGridPresenter(ViewUtil.FOCUS_ZOOM_FACTOR, ViewUtil.FOCUS_DIMMER_ENABLED)
        presenter.enableChildRoundedCorners(getMainUIData().isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS))
        presenter.setNumberOfColumns(GridFragmentHelper.getMaxColsNum(requireContext(), R.dimen.settings_card_width))
        setGridPresenter(presenter)

        if (settingsAdapter == null) {
            val gridPresenter = SettingsCardPresenter()
            settingsAdapter = ArrayObjectAdapter(gridPresenter)
            setAdapter(settingsAdapter)
        }
    }

    override fun clear() {
        settingsAdapter?.clear()
    }

    override fun isEmpty(): Boolean {
        val settingsAdapter = settingsAdapter
        if (settingsAdapter == null) {
            return pendingUpdates.isEmpty()
        }

        return settingsAdapter.size() == 0
    }

    override fun update(group: SettingsGroup) {
        val settingsAdapter = settingsAdapter
        if (settingsAdapter == null) {
            pendingUpdates.add(group)
            return
        }

        // Always clear (continuation not supported)
        clear()

        // Before the view is made too (see mPendingUpdates)
        title = group.getTitle()

        cardsLayout?.setTitle(title)

        for (item in group.items.orEmpty()) {
            settingsAdapter.add(item)
        }
    }

    private fun getMainUIData(): MainUIData {
        return MainUIData.instance(getContext())
    }

    private inner class ItemViewClickedListener : OnItemViewClickedListener {
        override fun onItemClicked(
            itemViewHolder: Presenter.ViewHolder?,
            item: Any?,
            rowViewHolder: RowPresenter.ViewHolder?,
            row: Row?
        ) {
            if (item is SettingsItem) {
                // The lists inside the panel are titled "<Parent> - <List>", e.g. "About - Changelog"
                val dialogPresenter = AppDialogPresenter.instance(getContext())
                dialogPresenter.enableNestedTitles(true)
                try {
                    item.onClick.run()
                } finally {
                    dialogPresenter.enableNestedTitles(false)
                }

                // Close PIP inside Settings section
                //if (PlaybackPresenter.instance(getContext()).isInPipMode()) {
                //    PlaybackPresenter.instance(getContext()).forceFinish();
                //}
            } else {
                Toast.makeText(getContext(), item.toString(), Toast.LENGTH_SHORT).show()
            }
        }
    }
}
