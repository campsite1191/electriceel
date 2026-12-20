package com.campsite1191.cove.ui.settingscards

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.OnItemViewClickedListener
import androidx.leanback.widget.Presenter
import androidx.leanback.widget.Row
import androidx.leanback.widget.RowPresenter
import androidx.leanback.widget.VerticalGridPresenter
import com.campsite1191.cove.R
import com.campsite1191.cove.presenter.SettingsCardPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SettingsCardsPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.views.SettingsCardsView
import com.campsite1191.cove.smartyoutubetv2.common.prefs.MainUIData
import com.campsite1191.cove.ui.browse.video.GridFragmentHelper
import com.campsite1191.cove.ui.mod.fragments.GridFragment
import com.campsite1191.cove.util.ViewUtil

/**
 * A settings section on its own screen: the Settings cards under the section title, in rows like the Settings section, and the
 * same search bar (see SettingsSearchBar)
 */
class SettingsCardsFragment : GridFragment(), SettingsCardsView {
    private lateinit var presenter: SettingsCardsPresenter
    private lateinit var cardsAdapter: ArrayObjectAdapter
    private var titleText: String? = null
    private var cardsLayout: SettingsCardsLayout? = null
    private var searchBar: SettingsSearchBar? = null

    override fun onCreate(@Nullable savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        presenter = SettingsCardsPresenter.instance(requireContext())
        presenter.setView(this)

        // The same grid as the Settings section (see SettingsGridFragment)
        val gridPresenter = VerticalGridPresenter(ViewUtil.FOCUS_ZOOM_FACTOR, ViewUtil.FOCUS_DIMMER_ENABLED)
        gridPresenter.enableChildRoundedCorners(MainUIData.instance(requireContext()).isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS))
        gridPresenter.numberOfColumns = GridFragmentHelper.getMaxColsNum(requireContext(), R.dimen.settings_card_width)
        setGridPresenter(gridPresenter)

        val cardPresenter = SettingsCardPresenter()
        cardsAdapter = ArrayObjectAdapter(cardPresenter)
        setAdapter(cardsAdapter)

        setOnItemViewClickedListener(object : OnItemViewClickedListener {
            override fun onItemClicked(
                itemViewHolder: Presenter.ViewHolder?,
                item: Any?,
                rowViewHolder: RowPresenter.ViewHolder?,
                row: Row?
            ) {
                if (item is SettingsItem) {
                    openWithTitles(item.onClick, item.isRebuildable())
                }
            }
        })

        setOnItemViewSelectedListener { _, item, _, _ ->
            cardsLayout?.setDescription(item)
        }
    }

    /**
     * The panel of the card is titled "<Section> - <Card>", e.g. "Player - Video". The card stays "Video".
     * The lists inside it "<Parent> - <List>", e.g. "General - Playback mode".
     *
     * @return true, for the long press: it was used
     */
    private fun openWithTitles(open: Runnable?): Boolean {
        return openWithTitles(open, false)
    }

    /**
     * @param isRebuildable the card's action only builds its panel: it's run again, unseen, to show settings changed under it
     *                      (see SettingsItem.setRebuildable)
     */
    private fun openWithTitles(open: Runnable?, isRebuildable: Boolean): Boolean {
        if (open == null) {
            return false
        }

        val dialogPresenter = AppDialogPresenter.instance(context)
        dialogPresenter.titlePrefix = titleText
        dialogPresenter.enableNestedTitles(true)
        dialogPresenter.setRebuild(if (isRebuildable) open else null)
        try {
            open.run()
        } finally {
            // Only the panel opened right away
            dialogPresenter.titlePrefix = null
            dialogPresenter.enableNestedTitles(false)
            // Kept by the panel shown (see AppDialogPresenter.showDialog): never another dialog's
            dialogPresenter.setRebuild(null)
        }

        return true
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return SettingsCardsLayout.wrap(inflater, container, super.onCreateView(inflater, container, savedInstanceState))
    }

    override fun onViewCreated(@NonNull view: View, @Nullable savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val columns = gridPresenter.numberOfColumns
        // Up from the first row goes to the search bar, as in the Settings section
        GridFragmentHelper.enableDownToShorterRow(getBrowseGrid(), columns) { event ->
            searchBar?.onGridKey(event, getBrowseGrid().selectedPosition < columns) == true
        }
        // The presenter focuses the card again when the screen is recreated (see SettingsCardsPresenter.onViewSaved). The grid would
        // restore the position it had, where another card can be: the cards are sorted in the language of the app, which can change.
        getBrowseGrid().setSaveEnabled(false)
        cardsLayout = SettingsCardsLayout.attach(view, getBrowseGrid())
        // A setting the search finds can be anywhere
        searchBar = SettingsSearchBar.attach(view, view.findViewById(R.id.settings_cards_title)) { open ->
            open.run()
        }
    }

    override fun onDestroyView() {
        cardsLayout?.detach()
        cardsLayout = null
        searchBar?.detach()
        searchBar = null

        super.onDestroyView()
    }

    override fun onActivityCreated(@Nullable savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)

        presenter.onViewInitialized()
    }

    override fun onSaveInstanceState(@NonNull outState: Bundle) {
        super.onSaveInstanceState(outState)

        presenter.onViewSaved(getSelectedPosition())
    }

    override fun update(title: String, cardsTitle: String, items: List<SettingsItem>, selectedPosition: Int) {
        titleText = cardsTitle
        cardsLayout?.setTitle(title)
        cardsAdapter.clear()

        for (item in items) {
            cardsAdapter.add(item)
        }

        // getSelectedPosition() of the grid tells the card back
        val position = 0.coerceAtLeast(selectedPosition.coerceAtMost(items.size - 1))
        setSelectedPosition(position)

        // The grid tells the selection after its layout, if the card at the position changed at all
        cardsLayout?.setDescription(if (items.isEmpty()) null else items[position])
    }

    override fun finish() {
        activity?.finish()
    }

    /**
     * The activity of another skin takes the place of this one (see SettingsCardsActivity.onReplaced)
     */
    fun saveSelectedPosition() {
        presenter.onViewSaved(getSelectedPosition())
    }

    /**
     * @return went back to the section before, the screen stays
     */
    fun goBack(): Boolean {
        return presenter.goBack()
    }
}
