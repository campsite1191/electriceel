package com.campsite1191.cove.ui.browse

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.ScrollView
import android.widget.RelativeLayout
import android.view.Gravity
import android.util.TypedValue
import androidx.appcompat.widget.AppCompatImageView
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import android.content.res.ColorStateList
import com.campsite1191.cove.config.ui.settingscards.createSettingsSearchBar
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
import com.campsite1191.cove.ui.components.ColorScheme
import com.campsite1191.cove.ui.components.CoveIcons
import com.campsite1191.cove.ui.components.SearchColumns
import com.campsite1191.cove.ui.components.Theme
import com.campsite1191.cove.ui.components.sentenceCase
import com.campsite1191.cove.ui.dialogs.DialogPageRequest

/**
 * Settings page: title, list of categories on the start side, preview of the focused category on the end side.<br></br>
 * Opening a category shows its full SmartTube options in the side panel.<br></br>
 * The search bar of the legacy Settings under the title (see SettingsSearchBar): Up from the first category.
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
        val res = resources
        val context = context
        offsetTop = res.getDimensionPixelSize(R.dimen.first_shelf_y)
        translationY = -offsetTop.toFloat()

        titleView = TextView(context).apply {
            id = R.id.settings_title
            includeFontPadding = false
            setTextColor(ColorScheme.textPrimary(context))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.settings_title_size))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            text = title.sentenceCase()
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
                marginStart = res.getDimensionPixelSize(R.dimen.settings_title_text_x)
                topMargin = res.getDimensionPixelSize(R.dimen.settings_title_top)
            }
        }
        addView(titleView)

        val scroll = ScrollView(context).apply {
            id = R.id.settings_scroll
            isVerticalFadingEdgeEnabled = true
            setFadingEdgeLength(res.getDimensionPixelSize(R.dimen.settings_row_height))
            isVerticalScrollBarEnabled = false
            layoutParams = FrameLayout.LayoutParams(res.getDimensionPixelSize(R.dimen.dialog_page_list_width), FrameLayout.LayoutParams.MATCH_PARENT).apply {
                marginStart = res.getDimensionPixelSize(R.dimen.settings_title_x)
                topMargin = res.getDimensionPixelSize(R.dimen.settings_list_top_under_search)
            }
        }
        list = LinearLayout(context).apply {
            id = R.id.settings_list
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, res.getDimensionPixelSize(R.dimen.settings_list_top))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        }
        scroll.addView(list)
        addView(scroll)

        val divider = View(context).apply {
            id = R.id.settings_divider
            setBackgroundColor(ContextCompat.getColor(context, R.color.white_10))
            layoutParams = FrameLayout.LayoutParams(res.getDimensionPixelSize(R.dimen.rail_divider), FrameLayout.LayoutParams.MATCH_PARENT).apply {
                marginStart = res.getDimensionPixelSize(R.dimen.dialog_page_divider_x)
                topMargin = res.getDimensionPixelSize(R.dimen.settings_list_top_under_search)
            }
        }
        addView(divider)

        val preview = LinearLayout(context).apply {
            id = R.id.settings_preview
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT).apply {
                marginStart = res.getDimensionPixelSize(R.dimen.dialog_page_divider_x)
            }
        }
        val circle = FrameLayout(context).apply {
            id = R.id.settings_preview_circle
            val size = res.getDimensionPixelSize(R.dimen.settings_preview_circle)
            layoutParams = LinearLayout.LayoutParams(size, size)
            setBackgroundResource(R.drawable.settings_preview_circle)
        }
        previewIcon = AppCompatImageView(context).apply {
            id = R.id.settings_preview_icon
            val size = res.getDimensionPixelSize(R.dimen.settings_preview_icon)
            layoutParams = FrameLayout.LayoutParams(size, size, Gravity.CENTER)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            scaleType = ImageView.ScaleType.FIT_CENTER
            ImageViewCompat.setImageTintList(this, ColorStateList.valueOf(ColorScheme.textPrimary(context)))
        }
        circle.addView(previewIcon)
        preview.addView(circle)
        previewTitle = TextView(context).apply {
            id = R.id.settings_preview_title
            gravity = Gravity.CENTER
            includeFontPadding = false
            setTextColor(ColorScheme.textPrimary(context))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.settings_preview_title))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = res.getDimensionPixelSize(R.dimen.signin_list_top)
            }
        }
        preview.addView(previewTitle)
        previewDescription = TextView(context).apply {
            id = R.id.settings_preview_description
            gravity = Gravity.CENTER
            minLines = 3
            setTextColor(ColorScheme.textSecondary(context))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.dialog_page_preview_summary_size))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                val m = res.getDimensionPixelSize(R.dimen.settings_title_x)
                marginStart = m
                marginEnd = m
                topMargin = res.getDimensionPixelSize(R.dimen.settings_preview_description_top)
            }
        }
        preview.addView(previewDescription)
        addView(preview)
        this.preview = preview
        SearchColumns.attach(this, titleView, divider, preview)

        addView(createSettingsSearchBar(context), FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START))
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // Its listeners are on the window's views
        // A setting found opens as a page, as from its card
        searchBar = SettingsSearchBar.attach(this, titleView) { open ->
            DialogPageRequest.requestPage()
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
        val res = resources
        val row = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = res.getDimensionPixelSize(R.dimen.settings_row_gap)
            }
            minimumHeight = res.getDimensionPixelSize(R.dimen.settings_row_height)
            setBackgroundResource(R.drawable.settings_row_bg)
            isFocusable = true
            isFocusableInTouchMode = true
            val p = res.getDimensionPixelSize(R.dimen.settings_row_padding)
            setPadding(p, p, p, p)
        }
        val text = TextView(context).apply {
            id = R.id.settings_row_text
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL or Gravity.START)
            isDuplicateParentStateEnabled = true
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            includeFontPadding = false
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            setTextColor(ContextCompat.getColor(context, R.color.pill_text))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.rail_label_size))
            text = item.title.sentenceCase()
        }
        row.addView(text)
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
        // A category opens its cards (SettingsCardsView), their panels as the legacy ones: every kind of option works there.
        // The lists inside a panel are titled "<Parent> - <List>", e.g. "About - Changelog", as in the legacy grid and from the
        // search (see SettingsGridFragment, SettingsCatalog.open)
        val dialogPresenter = AppDialogEntryPoint.from(context)
        dialogPresenter.enableNestedTitles(true)
        // Where it is, for a page: e.g. "Settings - About"
        val path = SettingsCardsPresenter.getPath(context, emptyList(), item.title)
        dialogPresenter.titlePath = path
        try {
            // As a page, when it opens a panel (see DialogPageView), where it is even when shown later (e.g. Accounts)
            DialogPageRequest.requestPage(path)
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
        // A category of Electric Eel without a Cove icon: its own (white, like the Cove ones)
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
