package com.liskovsoft.smartyoutubetv2.tv.ui.modern.settings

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
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsItem
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SettingsCardsPresenter
import com.liskovsoft.smartyoutubetv2.common.app.views.SettingsCardsView
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernIcons
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernSearchColumns
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernText
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTheme
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.dialogs.ModernDialogActivity
import com.liskovsoft.smartyoutubetv2.tv.ui.settingscards.SettingsSearchBar
import java.util.ArrayList
import java.util.List

/**
 * A settings section on its own screen, like the Settings page of the modern skin: the cards as a list on the start side, the
 * focused one on the end side. A card opens its panel, as in the classic skin (see SettingsCardsFragment). The search bar of
 * the Settings page under the title (see SettingsSearchBar): Up from the first card.
 */
class ModernSettingsCardsFragment : Fragment(), SettingsCardsView {
    private lateinit var presenter: SettingsCardsPresenter
    private var searchBar: SettingsSearchBar? = null
    private val items = ArrayList<SettingsItem>()
    private lateinit var title: TextView
    private lateinit var list: LinearLayout
    private lateinit var preview: View
    private lateinit var previewIcon: ImageView
    private lateinit var previewTitle: TextView
    private lateinit var previewDescription: TextView
    private var cardsTitle: String? = null
    private var selectedPosition = 0

    override fun onCreate(@Nullable savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        presenter = SettingsCardsPresenter.instance(context)
        presenter.setView(this)
    }

    @Nullable
    override fun onCreateView(
        @NonNull inflater: LayoutInflater,
        @Nullable container: ViewGroup?,
        @Nullable savedInstanceState: Bundle?
    ): View {
        val root = FrameLayout(requireContext())
        inflater.inflate(R.layout.modern_settings_page, root, true)
        title = root.findViewById(R.id.modern_settings_title)
        list = root.findViewById(R.id.modern_settings_list)
        preview = root.findViewById(R.id.modern_settings_preview)
        previewIcon = root.findViewById(R.id.modern_settings_preview_icon)
        previewTitle = root.findViewById(R.id.modern_settings_preview_title)
        previewDescription = root.findViewById(R.id.modern_settings_preview_description)
        // The columns and the search bar as on the pages (see ModernDialogPageView)
        ModernSearchColumns.attach(root, title, root.findViewById(R.id.modern_settings_divider), preview)
        return root
    }

    override fun onViewCreated(@NonNull view: View, @Nullable savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // A setting found opens as a page, as from its card
        searchBar = SettingsSearchBar.attach(view, title) { open ->
            ModernDialogActivity.requestPage()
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

    override fun update(title: String, cardsTitle: String, items: MutableList<SettingsItem>, selectedPosition: Int) {
        if (!this::list.isInitialized) {
            return
        }

        this.cardsTitle = cardsTitle
        val path = context?.let { SettingsCardsPresenter.instance(it).path }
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
     * The whole way to it, as the pages under it are titled (see ModernDialogPageView.titleSections): "Settings - System", not
     * "System"
     */
    private fun sectionsTitle(path: String): String {
        val sections = ArrayList<String?>()

        for (section in path.split(SECTION_SEPARATOR)) {
            sections.add(ModernText.sentenceCase(section))
        }

        return TextUtils.join(SECTION_SEPARATOR, sections)
    }

    override fun getSelectedPosition(): Int {
        return selectedPosition
    }

    override fun finish() {
        activity?.finish()
    }

    /**
     * The activity of another skin takes the place of this one (see ModernSettingsCardsActivity.onReplaced)
     */
    fun saveSelectedPosition() {
        presenter.onViewSaved(selectedPosition)
    }

    /**
     * @return went back to the section before, the screen stays
     */
    fun goBack(): Boolean {
        return presenter.goBack()
    }

    private fun createRow(item: SettingsItem): View {
        val row = LayoutInflater.from(context).inflate(R.layout.modern_settings_row, list, false)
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

        openWithTitles(onClick, item.isRebuildable(), item.title)
    }

    /**
     * As the classic cards: the panel of the card is titled "<Section> - <Card>", the lists inside it "<Parent> - <List>"
     *
     * @return true, for the long press: it was used
     */
    private fun openWithTitles(open: Runnable, card: CharSequence): Boolean {
        return openWithTitles(open, false, card)
    }

    /**
     * @param isRebuildable the card's action only builds its panel: it's run again, unseen, to show settings changed under it
     *                      (see SettingsItem.setRebuildable)
     */
    private fun openWithTitles(open: Runnable, isRebuildable: Boolean, card: CharSequence): Boolean {
        val dialogPresenter = AppDialogPresenter.instance(context)
        dialogPresenter.titlePrefix = cardsTitle
        // Where it is, the card included, for a page (see ModernDialogPageView)
        val path = SettingsCardsPresenter.instance(context).getPath(card)
        dialogPresenter.titlePath = path
        dialogPresenter.enableNestedTitles(true)
        dialogPresenter.setRebuild(if (isRebuildable) open else null)
        try {
            // As a page (see ModernDialogPageView), where it is even when shown later (e.g. once its data is loaded)
            ModernDialogActivity.requestPage(path)
            open.run()
        } finally {
            // Only the panel opened right away
            dialogPresenter.titlePrefix = null
            dialogPresenter.titlePath = null
            dialogPresenter.enableNestedTitles(false)
            // Kept by the panel shown (see AppDialogPresenter.showDialog): never another dialog's
            dialogPresenter.setRebuild(null)
        }

        return true
    }

    private fun showPreview(item: SettingsItem) {
        previewTitle.text = ModernText.sentenceCase(item.title)
        // Emptied for a card without one: its place stays
        previewDescription.text = item.description
        var icon = ModernIcons.forSettings(item.imageResId)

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
        preview.animate().alpha(1f).duration = ModernTheme.ANIM_FAST_MS.toLong()
    }

    private companion object {
        /**
         * Between the sections of the title, as SettingsCardsPresenter.getPath joins them
         */
        private const val SECTION_SEPARATOR = " - "
    }
}
