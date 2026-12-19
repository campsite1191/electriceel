package com.liskovsoft.smartyoutubetv2.tv.ui.modern.browse

import android.annotation.SuppressLint
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsGroup
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsItem
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SettingsCardsPresenter
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernIcons
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernSearchColumns
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernText
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTheme
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.dialogs.ModernDialogActivity
import com.liskovsoft.smartyoutubetv2.tv.ui.settingscards.SettingsSearchBar

/**
 * Settings page: title, list of categories on the start side, preview of the focused category on the end side.<br></br>
 * Opening a category shows its full SmartTube options in the side panel.<br></br>
 * The search bar of the classic Settings under the title (see SettingsSearchBar): Up from the first category.
 */
@SuppressLint("ViewConstructor") // created from code with its presenter, never inflated from a layout
class ModernSettingsView(context: Context, title: CharSequence) : FrameLayout(context), ModernSection {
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
        LayoutInflater.from(context).inflate(R.layout.modern_settings_page, this, true)

        // Content starts below the top bar: compensate the browse content offset
        offsetTop = resources.getDimensionPixelSize(R.dimen.modern_first_shelf_y)
        translationY = -offsetTop.toFloat()

        titleView = findViewById(R.id.modern_settings_title)
        titleView.text = ModernText.sentenceCase(title)
        list = findViewById(R.id.modern_settings_list)
        preview = findViewById(R.id.modern_settings_preview)
        previewIcon = findViewById(R.id.modern_settings_preview_icon)
        previewTitle = findViewById(R.id.modern_settings_preview_title)
        previewDescription = findViewById(R.id.modern_settings_preview_description)
        // The columns and the search bar as on the pages (see ModernDialogPageView)
        ModernSearchColumns.attach(this, titleView, findViewById(R.id.modern_settings_divider), preview)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // Its listeners are on the window's views
        // A setting found opens as a page, as from its card
        searchBar = SettingsSearchBar.attach(this, titleView) { open ->
            ModernDialogActivity.requestPage()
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
        if (group?.items == null) {
            return
        }

        val hadFocus = list.hasFocus()
        items.clear()
        items.addAll(group.items)
        list.removeAllViews()

        for (item in items) {
            list.addView(createRow(item))
        }

        // Up from the first category: the search bar
        if (list.childCount > 0) {
            list.getChildAt(0).nextFocusUpId = R.id.settings_search_field
        }

        if (hadFocus && list.childCount > 0) {
            focusContent()
        } else if (items.isNotEmpty()) {
            showPreview(items[clampIndex(lastIndex)])
        }
    }

    private fun createRow(item: SettingsItem): View {
        val row = LayoutInflater.from(context).inflate(R.layout.modern_settings_row, list, false)
        val text = row.findViewById<TextView>(R.id.modern_settings_row_text)
        text.text = ModernText.sentenceCase(item.title)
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
        val dialogPresenter = AppDialogPresenter.instance(context)
        dialogPresenter.enableNestedTitles(true)
        // Where it is, for a page: e.g. "Settings - About"
        val path = SettingsCardsPresenter.getPath(context, emptyList(), item.title)
        dialogPresenter.titlePath = path
        try {
            // As a page, when it opens a panel (see ModernDialogPageView), where it is even when shown later (e.g. Accounts)
            ModernDialogActivity.requestPage(path)
            open.run()
        } finally {
            dialogPresenter.enableNestedTitles(false)
            dialogPresenter.titlePath = null
        }
    }

    private fun showPreview(item: SettingsItem) {
        previewTitle.text = ModernText.sentenceCase(item.title)
        // Emptied for a category without one: its place stays
        previewDescription.text = item.description
        var icon = ModernIcons.forSettings(item.imageResId)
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
        preview.animate().alpha(1f).duration = ModernTheme.ANIM_FAST_MS.toLong()
    }

    private fun clampIndex(index: Int): Int {
        return maxOf(0, minOf(index, list.childCount - 1))
    }

    override fun getView(): View = this

    override fun update(group: VideoGroup?) {
        // NOP
    }

    override fun clear() {
        items.clear()
        list.removeAllViews()
    }

    override fun isEmpty(): Boolean = items.isEmpty()

    override fun getPosition(): Int = lastIndex

    override fun setPosition(index: Int) {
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
        return list.childCount > 0 && list.getChildAt(clampIndex(lastIndex)).requestFocus()
    }
}
