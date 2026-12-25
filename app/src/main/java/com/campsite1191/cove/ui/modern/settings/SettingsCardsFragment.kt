package com.campsite1191.cove.ui.modern.settings

import android.os.Bundle
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.fragment.app.Fragment
import com.campsite1191.cove.R
import com.campsite1191.cove.config.ui.settingscards.SettingsSearchBar
import com.campsite1191.cove.model.SettingsItem
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.SettingsCardsPresenter
import com.campsite1191.cove.ui.modern.common.CoveIcons
import com.campsite1191.cove.ui.modern.common.SearchColumns
import com.campsite1191.cove.ui.modern.common.Theme
import com.campsite1191.cove.ui.modern.common.sentenceCase
import com.campsite1191.cove.ui.modern.dialogs.DialogActivity
import com.campsite1191.cove.view.SettingsCardsView
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.properties.Delegates

/**
 * A settings section on its own screen, like the Settings page of the modern skin: the cards as a list on the start side, the
 * focused one on the end side. A card opens its panel, as in the classic skin (see SettingsCardsFragment). The search bar of
 * the Settings page under the title (see SettingsSearchBar): Up from the first card.
 */
@AndroidEntryPoint
class SettingsCardsFragment :
    Fragment(),
    SettingsCardsView {
    @JvmField @Inject var presenterBacking: SettingsCardsPresenter? = null
    private val presenter: SettingsCardsPresenter get() = requireNotNull(presenterBacking)

    @JvmField @Inject var appDialogPresenterBacking: AppDialogPresenter? = null
    private val appDialogPresenter: AppDialogPresenter get() = requireNotNull(appDialogPresenterBacking)
    private var searchBar: SettingsSearchBar? = null
    private val items = ArrayList<SettingsItem>()
    private var title: TextView by Delegates.notNull()
    private var listBacking: LinearLayout? = null
    private var list: LinearLayout
        get() = requireNotNull(listBacking)
        set(value) { listBacking = value }
    private var preview: View by Delegates.notNull()
    private var previewIcon: ImageView by Delegates.notNull()
    private var previewTitle: TextView by Delegates.notNull()
    private var previewDescription: TextView by Delegates.notNull()
    private var cardsTitle: String? = null
    override var selectedPosition = 0

    /** Where to go when the screen can't show anything: the activity finishes, a destination pops. */
    var finishAction: (() -> Unit)? = null

    /** The path the destination was opened on, when the presenter has none (e.g. restored). */
    private val routePath: String? get() = arguments?.getString(ARG_PATH)

    override fun onCreate(@Nullable savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        presenter.view = this
    }

    @Nullable
    override fun onCreateView(
        @NonNull inflater: LayoutInflater,
        @Nullable container: ViewGroup?,
        @Nullable savedInstanceState: Bundle?
    ): View {
        val root = FrameLayout(requireContext())
        inflater.inflate(R.layout.settings_page, root, true)
        title = root.findViewById(R.id.modern_settings_title)
        list = root.findViewById(R.id.modern_settings_list)
        preview = root.findViewById(R.id.modern_settings_preview)
        previewIcon = root.findViewById(R.id.modern_settings_preview_icon)
        previewTitle = root.findViewById(R.id.modern_settings_preview_title)
        previewDescription = root.findViewById(R.id.modern_settings_preview_description)
        // The columns and the search bar as on the pages (see DialogPageView)
        SearchColumns.attach(root, title, root.findViewById(R.id.modern_settings_divider), preview)
        return root
    }

    override fun onViewCreated(@NonNull view: View, @Nullable savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // A setting found opens as a page, as from its card
        searchBar = SettingsSearchBar.attach(view, title) { open ->
            DialogActivity.requestPage()
            open.run()
        }
        presenter.onViewInitialized()
    }

    override fun onDestroyView() {
        searchBar?.detach()
        searchBar = null

        super.onDestroyView()
    }

    override fun onSaveInstanceState(@NonNull outState: Bundle) {
        super.onSaveInstanceState(outState)

        presenter.onViewSaved(selectedPosition)
    }

    override fun update(title: String, cardsTitle: String, items: List<SettingsItem>, selectedPosition: Int) {
        if (!(listBacking != null)) {
            return
        }

        this.cardsTitle = cardsTitle
        val path = presenter.path ?: routePath
        this.title.text = if (path != null) sectionsTitle(path) else title
        this.items.clear()
        this.items.addAll(items)
        list.removeAllViews()

        for (item in this.items) {
            list.addView(createRow(item))
        }

        this.selectedPosition = 0.coerceAtLeast(selectedPosition.coerceAtMost(this.items.size - 1))

        if (list.childCount > 0) {
            // Up from the first card: the search bar
            list.getChildAt(0).nextFocusUpId = R.id.settings_search_field
            list.getChildAt(this.selectedPosition).requestFocus()
            showPreview(this.items[this.selectedPosition])
        }
    }

    /**
     * The whole way to it, as the pages under it are titled (see DialogPageView.titleSections): "Settings - System", not
     * "System"
     */
    private fun sectionsTitle(path: String): String {
        val sections = ArrayList<String?>()

        for (section in path.split(SECTION_SEPARATOR)) {
            sections.add(section.sentenceCase())
        }

        return TextUtils.join(SECTION_SEPARATOR, sections)
    }

    override fun finish() {
        val action = finishAction
        if (action != null) action() else activity?.finish()
    }

    /**
     * The activity of another skin takes the place of this one (see SettingsCardsActivity.onReplaced)
     */
    fun saveSelectedPosition() {
        presenter.onViewSaved(selectedPosition)
    }

    /**
     * @return went back to the section before, the screen stays
     */
    fun goBack(): Boolean = presenter.goBack()

    private fun createRow(item: SettingsItem): View {
        val row = LayoutInflater.from(context).inflate(R.layout.settings_row, list, false)
        val text = row.findViewById<TextView>(R.id.modern_settings_row_text)
        text.text = item.title
        row.setOnClickListener { open(item) }
        row.setOnFocusChangeListener { v, hasFocus ->
            if (hasFocus) {
                selectedPosition = list.indexOfChild(v)
                showPreview(item)
            }
        }
        return row
    }

    private fun open(item: SettingsItem) {
        val onClick = item.onClick ?: return

        openWithTitles(onClick, item.isRebuildable, item.title)
    }

    /**
     * As the classic cards: the panel of the card is titled "<Section> - <Card>", the lists inside it "<Parent> - <List>"
     *
     * @return true, for the long press: it was used
     */
    private fun openWithTitles(open: Runnable, card: CharSequence): Boolean = openWithTitles(open, false, card)

    /**
     * @param isRebuildable the card's action only builds its panel: it's run again, unseen, to show settings changed under it
     *                      (see SettingsItem.setRebuildable)
     */
    private fun openWithTitles(open: Runnable, isRebuildable: Boolean, card: CharSequence): Boolean {
        val dialogPresenter = appDialogPresenter.also { it.context = context }
        dialogPresenter.titlePrefix = cardsTitle
        // Where it is, the card included, for a page (see DialogPageView)
        val path = presenter.getPath(card)
        dialogPresenter.titlePath = path
        dialogPresenter.enableNestedTitles(true)
        dialogPresenter.updateRebuild(if (isRebuildable) open else null)
        try {
            // As a page (see DialogPageView), where it is even when shown later (e.g. once its data is loaded)
            DialogActivity.requestPage(path)
            open.run()
        } finally {
            // Only the panel opened right away
            dialogPresenter.titlePrefix = null
            dialogPresenter.titlePath = null
            dialogPresenter.enableNestedTitles(false)
            // Kept by the panel shown (see AppDialogPresenter.showDialog): never another dialog's
            dialogPresenter.updateRebuild(null)
        }

        return true
    }

    private fun showPreview(item: SettingsItem) {
        previewTitle.text = item.title.sentenceCase()
        // Emptied for a card without one: its place stays
        previewDescription.text = item.description
        var icon = CoveIcons.forSettings(item.imageResId)

        if (icon == 0) {
            icon = item.imageResId
        }

        if (icon > 0) {
            previewIcon.setImageResource(icon)
            previewIcon.visibility = View.VISIBLE
        } else {
            previewIcon.visibility = View.GONE
        }

        preview.alpha = 0.6f
        preview.animate().alpha(1f).duration = Theme.ANIM_FAST_MS.toLong()
    }

    companion object {
        /**
         * Between the sections of the title, as SettingsCardsPresenter.getPath joins them
         */
        private const val SECTION_SEPARATOR = " - "

        private const val ARG_PATH = "path"

        /**
         * @param path the settings path shown, as the presenter opened it: kept with the destination
         *             so its route restores what it was opened on
         */
        fun newInstance(path: String?): SettingsCardsFragment = SettingsCardsFragment().apply {
            arguments = Bundle().apply { putString(ARG_PATH, path) }
        }
    }
}
