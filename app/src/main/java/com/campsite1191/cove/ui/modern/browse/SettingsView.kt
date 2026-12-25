package com.campsite1191.cove.ui.modern.browse

import android.annotation.SuppressLint
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isNotEmpty
import com.campsite1191.cove.R
import com.campsite1191.cove.config.ui.settingscards.SettingsSearchBar
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.model.SettingsGroup
import com.campsite1191.cove.model.SettingsItem
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.presenter.SettingsCardsPresenter
import com.campsite1191.cove.ui.modern.common.CoveIcons
import com.campsite1191.cove.ui.modern.common.SearchColumns
import com.campsite1191.cove.ui.modern.common.Theme
import com.campsite1191.cove.ui.modern.common.sentenceCase
import com.campsite1191.cove.ui.modern.dialogs.DialogActivity

/**
 * Settings page: title, list of categories on the start side, preview of the focused category on the end side.<br></br>
 * Opening a category shows its full SmartTube options in the side panel.<br></br>
 * The search bar of the classic Settings under the title (see SettingsSearchBar): Up from the first category.
 */
@SuppressLint("ViewConstructor") // created from code with its presenter, never inflated from a layout
class SettingsView(context: Context, title: CharSequence) :
    FrameLayout(context),
    Section {
    private val list: LinearLayout
    private val previewIcon: ImageView
    private val previewTitle: TextView
    private val previewDescription: TextView
    private val preview: View
    private val items = ArrayList<SettingsItem>()
    private val offsetTop: Int
    private val titleView: TextView
    private var lastIndex = 0
    private var searchBar: SettingsSearchBar? = null

    init {
        LayoutInflater.from(context).inflate(R.layout.settings_page, this, true)

        // Content starts below the top bar: compensate the browse content offset
        offsetTop = resources.getDimensionPixelSize(R.dimen.first_shelf_y)
        translationY = -offsetTop.toFloat()

        titleView = findViewById(R.id.modern_settings_title)
        titleView.text = title.sentenceCase()
        list = findViewById(R.id.modern_settings_list)
        preview = findViewById(R.id.modern_settings_preview)
        previewIcon = findViewById(R.id.modern_settings_preview_icon)
        previewTitle = findViewById(R.id.modern_settings_preview_title)
        previewDescription = findViewById(R.id.modern_settings_preview_description)
        // The columns and the search bar as on the pages (see DialogPageView)
        SearchColumns.attach(this, titleView, findViewById(R.id.modern_settings_divider), preview)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // Its listeners are on the window's views
        // A setting found opens as a page, as from its card
        searchBar = SettingsSearchBar.attach(this, titleView) { open ->
            DialogActivity.requestPage()
            open.run()
        }
    }

    override fun onDetachedFromWindow() {
        searchBar?.detach()
        searchBar = null

        super.onDetachedFromWindow()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // Reach the bottom of the screen despite the translation
        val height = MeasureSpec.getSize(heightMeasureSpec) + offsetTop
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
    }

    fun update(group: SettingsGroup?) {
        val groupItems = group?.items ?: return

        val hadFocus = list.hasFocus()
        items.clear()
        items.addAll(groupItems)
        list.removeAllViews()

        for (item in items) {
            list.addView(createRow(item))
        }

        // Up from the first category: the search bar
        if (list.isNotEmpty()) {
            list.getChildAt(0).nextFocusUpId = R.id.settings_search_field
        }

        if (hadFocus && list.isNotEmpty()) {
            focusContent()
        } else if (items.isNotEmpty()) {
            showPreview(items[clampIndex(lastIndex)])
        }
    }

    private fun createRow(item: SettingsItem): View {
        val row = LayoutInflater.from(context).inflate(R.layout.settings_row, list, false)
        val text = row.findViewById<TextView>(R.id.modern_settings_row_text)
        text.text = item.title.sentenceCase()
        row.setOnClickListener {
            if (item.onClick != null) {
                openItem(item)
            }
        }
        row.setOnFocusChangeListener { v, hasFocus ->
            if (hasFocus) {
                lastIndex = list.indexOfChild(v)
                showPreview(item)
            }
        }
        return row
    }

    private fun openItem(item: SettingsItem) {
        openItem(item, item.onClick)
    }

    /**
     * @param open what the item opens: its category, its panel, or the panel of its addresses
     */
    private fun openItem(item: SettingsItem, open: Runnable) {
        // A category opens its cards (SettingsCardsView), their panels as the classic ones: every kind of option works there.
        // The lists inside a panel are titled "<Parent> - <List>", e.g. "About - Changelog", as in the classic grid and from the
        // search (see SettingsGridFragment, SettingsCatalog.open)
        val dialogPresenter = AppDialogEntryPoint.from(context)
        dialogPresenter.enableNestedTitles(true)
        // Where it is, for a page: e.g. "Settings - About"
        val path = SettingsCardsPresenter.getPath(context, emptyList(), item.title)
        dialogPresenter.titlePath = path
        try {
            // As a page, when it opens a panel (see DialogPageView), where it is even when shown later (e.g. Accounts)
            DialogActivity.requestPage(path)
            open.run()
        } finally {
            dialogPresenter.enableNestedTitles(false)
            dialogPresenter.titlePath = null
        }
    }

    private fun showPreview(item: SettingsItem) {
        previewTitle.text = item.title.sentenceCase()
        // Emptied for a category without one: its place stays
        previewDescription.text = item.description
        var icon = CoveIcons.forSettings(item.imageResId)
        // A category of Electric Eel without a modern icon: its own (white, like the modern ones)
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

    private fun clampIndex(index: Int): Int = maxOf(0, minOf(index, list.childCount - 1))

    override val view: View get() = this

    override fun update(group: VideoGroup?) {
        // NOP
    }

    override fun clear() {
        items.clear()
        list.removeAllViews()
    }

    override fun isEmpty(): Boolean = items.isEmpty()

    override val positionValue: Int get() = lastIndex

    override fun updatePosition(index: Int) {
        lastIndex = index
        if (index >= 0 && index < list.childCount) {
            list.getChildAt(index).requestFocus()
        }
    }

    override fun selectItem(item: Video?) {
        // NOP
    }

    override fun focusContent(): Boolean {
        // Back to the last opened category, like the reference
        return list.isNotEmpty() && list.getChildAt(clampIndex(lastIndex)).requestFocus()
    }
}
