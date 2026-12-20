package com.liskovsoft.smartyoutubetv2.tv.ui.modern.dialogs

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.NonNull
import androidx.core.content.ContextCompat
import androidx.core.view.OneShotPreDrawListener
import androidx.core.view.ViewCompat
import androidx.core.widget.ImageViewCompat
import androidx.leanback.widget.BaseGridView
import androidx.leanback.widget.VerticalGridView
import androidx.recyclerview.widget.RecyclerView
import com.liskovsoft.sharedutils.helpers.MessageHelpers
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.BusyState
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionCategory
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SettingsCardsPresenter
import com.liskovsoft.smartyoutubetv2.common.app.views.AppDialogView
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernRtl
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernSearchColumns
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernText
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTheme
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets.ModernOptionRow
import com.liskovsoft.smartyoutubetv2.tv.ui.settingscards.SettingsSearchBar
import java.util.Arrays
import java.util.Collections
import java.util.HashMap
import java.util.function.IntConsumer
import kotlin.math.max
import kotlin.math.min

/**
 * Settings rendered as a page: its rows in the end column, beside the search bar of the start one, in their order: switches,
 * buttons, notes, menus, and a row for each list, with its value, that opens the list as a page of its own (see openList). A
 * list's page has its choices there. A page of menus only (rows that open something) has them in the start column, as a screen of
 * the settings' cards (e.g. Settings - Player - General): there's nothing for the end column. Nested dialogs are pushed as new
 * pages.
 */
@SuppressLint("ViewConstructor") // created from code with its presenter, never inflated from a layout
class ModernDialogPageView(
    private val activity: Activity,
    val requestedPath: CharSequence?
) : FrameLayout(activity), AppDialogView {
    private val presenter: AppDialogPresenter = AppDialogPresenter.instance(activity)
    private val pages = ArrayList<Page>()
    private val titleView: TextView
    /**
     * The title's size as laid out: it's made smaller only to fit (see fitTitle)
     */
    private val titleSize: Float
    /**
     * The start column (a page's menus, see isMenus): under the search bar, as far under it as on a one line title's page
     */
    private val startColumn = ArrayList<View>()
    private val startColumnTop: Int
    /**
     * The end column (its long text, the divider; its rows, see fitOptions): beside the search bar, the start column's, from
     * its top
     */
    private val endColumn = ArrayList<View>()
    private val endColumnTop: Int
    /**
     * A page's rows when they're all menus (see isMenus)
     */
    private val menus: VerticalGridView
    private val menusAdapter = RowAdapter(true)
    /**
     * Beside a page's menus: the focused one's title and value, as the focused card's on a settings screen (modern_settings_preview)
     */
    private val menuPreview: View
    private val menuPreviewCircle: View
    private val menuPreviewTitle: TextView
    private val menuPreviewDescription: TextView
    /**
     * The page's rows
     */
    private val options: VerticalGridView
    private val preview: View
    private val divider: View
    /**
     * A long text's page: its text, scrolled with Up and Down, in place of the rows
     */
    private val text: ScrollView
    private val textContent: TextView
    private val optionsAdapter = RowAdapter(false)
    // Radio lists keep their selection here: the items themselves are never unselected (no callbacks)
    private val radioSelection = HashMap<OptionCategory, OptionItem>()
    // Reorder lists in their order as moved, and the item picked up to move (see ReorderListPreferenceDialogFragment)
    private val reorderItems = HashMap<OptionCategory, List<OptionItem>>()
    /**
     * Held here: the states of the buttons' work hold it weakly (see BusyState#addListener)
     */
    private val onBusyChange = Runnable { onBusyChange() }
    private var reorderPicked: OptionItem? = null
    /**
     * The search bar of the settings screens, under the title (see SettingsSearchBar): while the page is on the window
     */
    private var searchBar: SettingsSearchBar? = null
    private var isTransparent = false
    private var isOverlay = false
    private var isPaused = false
    /**
     * The page's options are color scheme tiles (see #isSwatchList, #fitOptions)
     */
    private var isSwatchList = false
    private var isSwatchPreviewed = false
    /**
     * The tone of the page (light or dark): the one of the scheme previewed while its tile is focused (see #applyTone)
     */
    private var previewLight: Boolean
    /**
     * The tone of the activity's theme, the one its layouts take their colors in
     */
    private val themeLight: Boolean
    /**
     * The theme of the other tone, while a tile of a scheme of it is focused (see #toneContext)
     */
    private var otherTone: Context? = null
    private var id = 0

    /**
     * What a page shows, for the same page made again in another theme (see ModernDialogActivity.onThemePickedHere): its pages,
     * focused where they were, and the choices made on it
     */
    class State internal constructor(page: ModernDialogPageView) {
        internal val pages: List<Page> = ArrayList(page.pages)
        internal val radioSelection: Map<OptionCategory, OptionItem> = HashMap(page.radioSelection)
        internal val reorderItems: Map<OptionCategory, List<OptionItem>> = HashMap(page.reorderItems)
        internal val isTransparent: Boolean = page.isTransparent
        internal val isOverlay: Boolean = page.isOverlay
        internal val id: Int = page.id
    }

    fun saveState(): State {
        saveFocus()
        return State(this)
    }

    /**
     * Shows what the same page showed (see saveState), instead of the presenter's dialog
     */
    fun restoreState(state: State) {
        pages.clear()
        pages.addAll(state.pages)
        radioSelection.clear()
        radioSelection.putAll(state.radioSelection)
        reorderItems.clear()
        reorderItems.putAll(state.reorderItems)

        isTransparent = state.isTransparent
        isOverlay = state.isOverlay
        id = state.id
        render()
    }

    internal class Page(
        val title: CharSequence?,
        /**
         * A dialog's categories, a row each (see createRows), or the one list it shows
         */
        val categories: List<OptionCategory>,
        /**
         * The one list it shows, its choices as its rows (a list's row opened, or a dialog of a single expandable list), null for
         * a page of categories
         */
        val list: OptionCategory?,
        /**
         * Opened here from a list's row (see openList), not by the presenter: Back closes it here
         */
        val isOwn: Boolean,
        /**
         * Where it was opened from (e.g. "Settings - Player - General"), null when it was opened from the page under it
         */
        val path: CharSequence?
    ) {
        /**
         * The row to focus as it's first shown (e.g. a setting found by the search bar, see AppDialogPresenter.setFocusedItem),
         * null for none. Taken once.
         */
        var focusedItem: OptionItem? = null
        /**
         * Its row focused as it was left (see saveFocus), -1 for none yet
         */
        var focused = -1
        /**
         * The top of that row in its column as it was left (see saveFocus), NO_TOP for none: shown again on the same pixels
         */
        var focusedTop = NO_TOP
        /**
         * Its rows are menus only, in the start column (see isMenus), as last shown
         */
        var isMenus = false
    }

    private class Row {
        var title: CharSequence? = null
        var summary: CharSequence? = null
        /**
         * Opens something (a list's page, a menu, a QR code): its chevron
         */
        var opens = false
        /**
         * An icon (e.g. the radio item's check, the chevron), 0 for none. A switch or a checkbox is drawn from the role instead.
         */
        var indicator = 0
        /**
         * Null if the row isn't a switch, a checkbox or a radio item.
         */
        var checked: Boolean? = null
        var role = ModernOptionRow.ROLE_NONE
        var onClick: Runnable? = null
        var category: OptionCategory? = null
        /**
         * Its item: the one of a single switch or button, a list's choice. Null for a list's row.
         */
        var item: OptionItem? = null
        /**
         * Only a line of text (see OptionItem#isNote): it can't be focused or chosen
         */
        var note = false
        /**
         * A color scheme shown as a tile of its colors (OptionItem#getSwatchId), -1: a row
         */
        var swatchId = -1
        /**
         * A heading of the rows under it (see OptionItem#isLabel): a note, in bold
         */
        var label = false
        /**
         * A line between two groups of rows (see OptionItem#isSeparator): a note without text
         */
        var separator = false
        /**
         * Greyed out, can't be chosen (see OptionItem#isEnabled, OptionItem#getDisabledBy), as in the side panel
         */
        var disabled = false
        /**
         * Of the item of a reorder list picked up: moves it a row up (-1) or down (1). Null for the others.
         */
        var onMove: IntConsumer? = null
        /**
         * A button's work running (see OptionItem#getBusyState, e.g. Check for updates), or a radio choice tentative while it runs
         * (e.g. "Subtitles disabled" while subtitles are looked for): a spinner in the place of its icon, or of its check
         */
        var busy = false
    }

    /**
     * @param requestedPath where it was opened from (see ModernDialogActivity.requestPage), for a first dialog shown without one
     */
    init {
        themeLight = ModernColorScheme.isLight(activity)
        previewLight = themeLight
        applyPageBackground()
        LayoutInflater.from(activity).inflate(R.layout.modern_dialog_page, this, true)

        titleView = findViewById(R.id.modern_dialog_page_title)
        menus = findViewById(R.id.modern_dialog_page_menus)
        menuPreview = findViewById(R.id.modern_settings_preview)
        menuPreviewCircle = findViewById(R.id.modern_settings_preview_circle)
        menuPreviewTitle = findViewById(R.id.modern_settings_preview_title)
        menuPreviewDescription = findViewById(R.id.modern_settings_preview_description)
        options = findViewById(R.id.modern_dialog_page_options)
        divider = findViewById(R.id.modern_dialog_page_divider)
        preview = findViewById(R.id.modern_dialog_page_preview)
        text = findViewById(R.id.modern_dialog_page_text)
        textContent = findViewById(R.id.modern_dialog_page_text_content)
        titleSize = titleView.textSize
        // A line made smaller (see fitTitle) keeps the height of a line at its size, its text at the bottom: the search bar under
        // it stays on the same pixels on every page
        titleView.minHeight = ModernSearchColumns.lineHeight(titleView)
        titleView.gravity = Gravity.BOTTOM or Gravity.START
        // Its height as laid out: the content follows it after this layout
        titleView.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top != oldBottom - oldTop) {
                post { followTitle() }
            }
        }
        // Where the search bar starts: under the title, as far as the bar is (see SettingsSearchBar.alignWithTitle)
        startColumnTop = resources.getDimensionPixelSize(R.dimen.modern_settings_list_top_under_search)
        startColumn.add(menus)
        endColumnTop = ModernSearchColumns.endColumnTop(titleView)
        endColumn.add(findViewById(R.id.modern_dialog_page_divider))
        endColumn.add(text)

        // The search bar as on every settings screen: in the start column, as wide as its own while it's in use, over the end one
        ModernSearchColumns(
            this, Arrays.asList(
                findViewById(R.id.modern_dialog_page_divider), options, preview, text, menuPreview
            )
        )
        // Up from its top: the search bar, as from a first row. Left and Right go nowhere, as from a row.
        text.setOnKeyListener { _, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP && !text.canScrollVertically(-1)) {
                return@setOnKeyListener searchBar != null && searchBar!!.onGridKey(event, true)
            }
            keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
        }
        followTitle()

        setupGrid(menus, menusAdapter)
        // As a settings screen's cards: they overlap by their own gap (modern_settings_row_gap)
        menus.verticalSpacing = 0
        setupGrid(options, optionsAdapter)
    }

    /**
     * Down from the search bar: to the rows, beside it
     */
    override fun focusSearch(focused: View, direction: Int): View {
        if (direction == FOCUS_DOWN && isInSearchBar(focused)) {
            if (text.visibility == View.VISIBLE) {
                return text
            }

            if (hasFocusable(adapter())) {
                return grid()
            }
        }

        return super.focusSearch(focused, direction)
    }

    private fun isInSearchBar(view: View): Boolean {
        var current: View? = view
        while (current != null && current != this) {
            if (current.id == R.id.settings_search_field || current.id == R.id.settings_search_history_button) {
                return true
            }
            current = current.parent as? View
        }

        return false
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // Its listeners are on the window's views
        searchBar = SettingsSearchBar.attach(this, titleView) { open ->
            val pageCount = pages.size
            val section = SettingsCardsPresenter.instance(activity).path
            open.run()

            // A section of cards opened on the settings screen under the page: that screen shows. Not when nothing opened (e.g.
            // the setting is gone, the bar tells it).
            if (pages.size == pageCount && !TextUtils.equals(section, SettingsCardsPresenter.instance(activity).path)) {
                finish()
            }
        }
        // In the page's tone, as its title: the bar takes the one of the scheme in use as it's attached
        searchBar!!.applyTone(toneContext(previewLight), previewLight)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        // Its width is known now: fitted after this layout. Not over a focused tile's name (see previewSwatch), e.g. on a page made
        // again in the theme picked on it, whose size comes after its tile is focused: fitted as the preview ends
        post {
            if (!isSwatchPreviewed) {
                fitTitle()
            }
        }
    }

    /**
     * The title in one line, its text smaller until it fits. Two lines only when one would be too small (e.g. the deepest pages
     * in Armenian), broken between its sections (" - "), never inside one; never cut. The search bar follows its last line (see
     * SettingsSearchBar), and the content follows the bar.
     */
    private fun fitTitle() {
        val params = titleView.layoutParams as MarginLayoutParams
        val width = width - params.marginStart - params.marginEnd
        val sections = titleSections()

        if (width <= 0 || sections.isEmpty()) {
            return
        }

        // In one line: a pixel smaller at a time until it fits, to two thirds of its size at the least
        var size = titleSize
        var lines = titleLines(sections, size, width)

        while ((lines == null || lines.size > 1) && size > titleSize * 2 / 3) {
            size--
            lines = titleLines(sections, size, width)
        }

        // Too long for one even then (e.g. the deepest pages in Armenian): two lines broken between sections, smaller from there
        // until they fit, to half its size at the least
        while (lines == null && size > titleSize / 2) {
            size--
            lines = titleLines(sections, size, width)
        }

        // Even then too long: as it wraps, in more lines
        val text = if (lines != null) TextUtils.join("\n", lines) else TextUtils.join(TITLE_SEPARATOR, sections)

        if (!TextUtils.equals(titleView.text, text)) {
            titleView.text = text
        }

        if (titleView.textSize != size) {
            titleView.setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
        }
    }

    /**
     * The title as laid out taller than a line (two lines): the content goes down as much as the search bar does
     */
    private fun followTitle() {
        setTop(startColumn, startColumnTop + titleExtra())
        setTop(endColumn, endColumnTop + titleExtra())
        fitOptions()
    }

    private fun titleExtra(): Int {
        return max(0, titleView.height - titleView.minHeight)
    }

    /**
     * The rows in the end column, from its top, as wide as the rows of a settings screen. The color scheme tiles (see
     * isSwatchList) cover all of the end column instead, to the title's margin at its end (as a QR code's page): in a grid
     * larger than them by some room on each side (out of sight, they're where the rows would be), for the focused one, larger,
     * and the check of the one picked, out of its corner (see SwatchHolder). The grid's edges cut what's out of it.
     */
    private fun fitOptions() {
        val room = if (isSwatchList) resources.getDimensionPixelSize(R.dimen.modern_swatch_room) else 0
        val width = if (isSwatchList) ViewGroup.LayoutParams.MATCH_PARENT else resources.getDimensionPixelSize(R.dimen.modern_dialog_page_options_width)
        val start = resources.getDimensionPixelSize(R.dimen.modern_dialog_page_details_x) - room
        val end = if (isSwatchList) resources.getDimensionPixelSize(R.dimen.modern_settings_title_x) - room else 0
        val top = endColumnTop + titleExtra() - room
        val params = options.layoutParams as MarginLayoutParams

        if (params.width != width || params.marginStart != start || params.marginEnd != end || params.topMargin != top) {
            params.width = width
            params.marginStart = start
            params.marginEnd = end
            params.topMargin = top
            options.layoutParams = params
        }

        options.setPaddingRelative(room, room, room, options.paddingBottom)
        // The check stands out of its tile: not cut at the tile's edges (rows draw in theirs)
        options.clipChildren = !isSwatchList
    }

    /**
     * @return the lines of the title at this size, a section never cut between two (the line before ends with the separator),
     * null when they aren't two at most
     */
    private fun titleLines(sections: List<CharSequence>, size: Float, width: Int): List<CharSequence>? {
        val lines = ArrayList<CharSequence>()
        var line: String? = null

        for (section in sections) {
            if (line == null) {
                line = section.toString()
                continue
            }

            val joined = line + TITLE_SEPARATOR + section

            if (titleLayout(joined, size, width).lineCount == 1) {
                line = joined
            } else {
                lines.add(line + TITLE_SEPARATOR.substring(0, TITLE_SEPARATOR.length - 1))
                line = section.toString()
            }
        }

        lines.add(line!!)

        // Each one on one line, as the title lays them out
        return if (lines.size <= 2 && titleLayout(TextUtils.join("\n", lines), size, width).lineCount == lines.size) lines else null
    }

    /**
     * As the title lays out its text: same breaks, same padding
     */
    private fun titleLayout(text: CharSequence, size: Float, width: Int): StaticLayout {
        val paint = TextPaint(titleView.paint)
        paint.textSize = size

        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setBreakStrategy(titleView.breakStrategy)
            .setHyphenationFrequency(titleView.hyphenationFrequency)
            .setLineSpacing(titleView.lineSpacingExtra, titleView.lineSpacingMultiplier)
            .setIncludePad(titleView.includeFontPadding)
            .build()
    }

    override fun onDetachedFromWindow() {
        searchBar?.detach()
        searchBar = null

        super.onDetachedFromWindow()
    }

    /**
     * Up from the first row of a list: to the search bar
     *
     * @return taken
     */
    private fun toSearchBar(event: KeyEvent, adapter: RowAdapter, position: Int): Boolean {
        return searchBar != null && position == focusable(adapter, 0) && searchBar!!.onGridKey(event, true)
    }

    // AppDialogView

    override fun show(
        categories: List<OptionCategory>?,
        title: CharSequence?,
        isExpandable: Boolean,
        isTransparent: Boolean,
        isOverlay: Boolean,
        id: Int
    ) {
        this.isTransparent = isTransparent
        this.isOverlay = isOverlay
        this.id = id
        val categories = categories ?: Collections.emptyList()
        val flat = isExpandable && categories.size == 1

        // Same as the side panel: an expandable single button runs at once
        if (flat && categories[0].type == OptionCategory.TYPE_SINGLE_BUTTON) {
            val first = categories[0].options
            if (first != null && first.isNotEmpty()) {
                first[0].onSelect(true)
            }
            if (pages.isEmpty()) {
                finish()
            }
            return
        }

        var path = presenter.titlePath

        // Shown later than its opener set where it is (e.g. Accounts, once the accounts are loaded): where the page was asked from
        if (path == null && pages.isEmpty()) {
            path = requestedPath
        }

        saveFocus()
        // The page it replaces, and the lists opened on it (see openList): opened again on the new one, focused where they were
        var replaced: Page? = null
        val reopened = ArrayList<Page>()

        // As the side panel: a list built again (e.g. after a change in it) takes the place of the pages shown, Back's included,
        // where they were opened from too
        if (!flat && presenter.isReplaceEnabled && pages.isNotEmpty()) {
            if (path == null) {
                path = pages[0].path
            }

            var i = pages.size - 1

            while (i >= 0 && pages[i].isOwn) {
                reopened.add(0, pages[i])
                i--
            }

            replaced = if (i >= 0) pages[i] else null
            pages.clear()
        }

        val pageTitle = if (flat && categories[0].title != null) categories[0].title else title
        // A single list: its choices are the page's
        val list = if (flat && opensPage(categories[0])) categories[0] else null
        val page = Page(pageTitle, categories, list, false, path)

        if (replaced != null) {
            page.focused = replaced.focused
            page.focusedTop = replaced.focusedTop
        }

        pages.add(page)

        if (!reopen(page, reopened)) {
            focus(page, presenter.focusedItem)
        }

        render()
    }

    /**
     * The lists opened on the page replaced, opened again on the new one: the ones of the same title, with their rows focused
     *
     * @return any opened
     */
    private fun reopen(page: Page, reopened: List<Page>): Boolean {
        var under = page

        for (old in reopened) {
            val list = findList(under, old.list) ?: break
            val listPage = listPage(list)
            listPage.focused = old.focused
            listPage.focusedTop = old.focusedTop
            pages.add(listPage)
            under = listPage
        }

        return under != page
    }

    /**
     * The row asked for focused as the page shows: a choice of one of its lists on that list's page, opened over it
     */
    private fun focus(page: Page, item: OptionItem?) {
        if (item == null) {
            return
        }

        if (page.list == null) {
            for (category in page.categories) {
                val items = category.options
                if (opensPage(category) && items != null && items.contains(item)) {
                    val listPage = listPage(category)
                    listPage.focusedItem = item
                    pages.add(listPage)
                    return
                }
            }
        }

        page.focusedItem = item
    }

    /**
     * A list's own page, over the page of its row: its title is the list's (e.g. "Settings - System - DNS - DNS server")
     */
    private fun openList(list: OptionCategory) {
        saveFocus()
        pages.add(listPage(list))
        render()
    }

    /**
     * Where the page shown is focused: shown again the same (see openList, Back)
     */
    private fun saveFocus() {
        val page = top() ?: return
        val grid = grid()

        page.focused = grid.selectedPosition
        val holder = grid.findViewHolderForAdapterPosition(page.focused)
        page.focusedTop = holder?.itemView?.top ?: NO_TOP
    }

    /**
     * The column of the page shown: the start one for menus only (see isMenus)
     */
    private fun grid(): VerticalGridView {
        val page = top()
        return if (page != null && page.isMenus) menus else options
    }

    private fun adapter(): RowAdapter {
        val page = top()
        return if (page != null && page.isMenus) menusAdapter else optionsAdapter
    }

    override fun finish() {
        activity.finish()
    }

    /**
     * The presenter's dialog shown closes, with the lists opened on it here
     */
    override fun goBack() {
        endSwatchPreview()
        while (pages.isNotEmpty() && top()!!.isOwn) {
            pages.removeAt(pages.size - 1)
        }

        if (pages.size > 1) {
            pages.removeAt(pages.size - 1)
            render()
        } else {
            finish()
        }
    }

    override fun clearBackstack() {
        // The presenter's dialog shown and the lists opened on it stay
        var last = pages.size - 1

        while (last > 0 && pages[last].isOwn) {
            last--
        }

        for (i in 0 until last) {
            pages.removeAt(0)
        }
    }

    /**
     * A presenter's dialog under the one shown (the lists opened here are closed here, see onBackKey)
     */
    override fun canGoBack(): Boolean {
        var dialogs = 0

        for (page in pages) {
            if (!page.isOwn) {
                dialogs++
            }
        }

        return dialogs > 1
    }

    override fun isShown(): Boolean {
        return ViewCompat.isAttachedToWindow(this) && visibility == View.VISIBLE
    }

    override fun isTransparent(): Boolean {
        return isTransparent
    }

    override fun isOverlay(): Boolean {
        return isOverlay
    }

    override fun isPaused(): Boolean {
        return isPaused
    }

    override fun isPage(): Boolean {
        return true
    }

    override fun getViewId(): Int {
        return id
    }

    /**
     * The items' states changed under the rows (see AppDialogPresenter.onSettingsSynced): the rows of the page shown take them,
     * in place. The pages under it take them when they're shown again.
     */
    override fun refreshStates() {
        // The radio choices made here: the items have the newer states now (see radioSelected)
        radioSelection.clear()
        refresh()
    }

    fun setPaused(paused: Boolean) {
        isPaused = paused
    }

    /**
     * Back from a list's page opened here (see openList) returns to the page of its row. The presenter's dialogs are left to it.
     * @return true if consumed
     */
    fun onBackKey(event: KeyEvent): Boolean {
        val page = top()

        if (page == null || !page.isOwn) {
            return false
        }

        if (event.action == KeyEvent.ACTION_DOWN) {
            endSwatchPreview()
            pages.removeAt(pages.size - 1)
            render()
        }

        return true
    }

    override fun isListShown(category: OptionCategory?): Boolean {
        val page = top()

        return page != null && page.list == category
    }

    // Rendering

    private fun top(): Page? {
        return if (pages.isEmpty()) null else pages[pages.size - 1]
    }

    private fun render() {
        val page = top() ?: return
        titleView.text = TextUtils.join(TITLE_SEPARATOR, titleSections())
        fitTitle()
        val rows = createRows(page)
        page.isMenus = isMenus(rows)
        menusAdapter.setRows(if (page.isMenus) rows else Collections.emptyList())
        menuPreview.visibility = if (page.isMenus) View.VISIBLE else View.GONE
        val swatchList = !page.isMenus && page.list != null && isSwatchList(page.list)
        isSwatchList = swatchList
        fitOptions()
        options.setNumColumns(if (swatchList) SWATCH_COLUMNS else 1)
        options.horizontalSpacing = if (swatchList) resources.getDimensionPixelSize(R.dimen.modern_swatch_gap) else 0
        options.verticalSpacing = resources.getDimensionPixelSize(if (swatchList) R.dimen.modern_swatch_gap else R.dimen.modern_dialog_page_row_gap)
        if (!swatchList) {
            endSwatchPreview()
        }
        optionsAdapter.setRows(if (page.isMenus) Collections.emptyList() else rows)

        if (showText(page)) {
            return
        }

        // The row asked for, else the one focused as it was left, else the first (its choice on a list's page)
        val found = if (page.focusedItem != null) findRow(rows, page.focusedItem) else -1
        page.focusedItem = null
        val position: Int

        if (found >= 0) {
            position = found
        } else if (page.focused >= 0) {
            position = page.focused
        } else {
            position = if (page.list != null && page.list.options != null) max(0, findRow(rows, firstSelectedItem(page.list))) else 0
        }

        // None (e.g. a QR code's page): the history button, not the field, whose focus widens the bar over the code (see ModernSearchColumns)
        val grid = grid()
        val adapter = adapter()

        if (!hasFocusable(adapter)) {
            findViewById<View>(R.id.settings_search_history_button).requestFocus()
            return
        }

        val selected = focusable(adapter, clamp(position, adapter))
        // The row as it was left (not one asked for): on the same pixels, the column scrolled as it was (see restoreTop)
        val top = if (found < 0 && selected == page.focused) page.focusedTop else NO_TOP
        // A grid laid out anew (e.g. the page made again in a theme picked on it) starts from its top: a row out of sight from
        // there (e.g. a light scheme's tile) is never laid out, nor focused (FOCUS_SCROLL_ITEM, see setupGrid). Laid out from the
        // row then, aligned, and put where it was before the frame is drawn (see restoreTop).
        if (top != NO_TOP) {
            grid.focusScrollStrategy = BaseGridView.FOCUS_SCROLL_ALIGNED
        }
        // The row itself focused, once it's laid out: the focus given to the grid goes to its first row in sight instead, not to
        // the one selected (FOCUS_SCROLL_ITEM, see setupGrid), e.g. Theme when it opens again after a dialog of its own
        grid.setSelectedPosition(selected) { holder -> holder.itemView.requestFocus() }

        // Its row may take the focus before it's bound: the preview of a page of menus is filled now
        if (page.isMenus) {
            showMenuPreview(adapter.getRow(selected))
        }
        // Its rows are laid out before the next frame (none yet on a page shown as the activity starts): focused then
        OneShotPreDrawListener.add(grid) {
            // Laid out: only scrolled for a row out of sight from now on, as every page
            grid.focusScrollStrategy = BaseGridView.FOCUS_SCROLL_ITEM

            if (top() !== page) {
                return@add
            }

            restoreTop(grid, selected, top)

            if (!grid.hasFocus()) {
                grid.requestFocus()
            }
        }
    }

    /**
     * Scrolls the column so its row is where it was (see saveFocus): a page shown again (Back, a theme picked on it, its dialog
     * built again) isn't shown from where its column happens to be, e.g. from the top. The selection alone would only bring the
     * row into sight (FOCUS_SCROLL_ITEM, see setupGrid), which keeps the scroll from now on.
     */
    private fun restoreTop(grid: VerticalGridView, position: Int, top: Int) {
        if (top == NO_TOP) {
            return
        }

        val holder = grid.findViewHolderForAdapterPosition(position)

        if (holder != null && holder.itemView.top != top) {
            grid.scrollBy(0, holder.itemView.top - top)
        }
    }

    private fun clamp(position: Int, adapter: RowAdapter): Int {
        return max(0, min(position, adapter.itemCount - 1))
    }

    private fun findRow(rows: List<Row>, item: OptionItem?): Int {
        if (item == null) {
            return -1
        }

        for (i in rows.indices) {
            if (rows[i].item === item) {
                return i
            }
        }

        return -1
    }

    /**
     * The whole way to the page, e.g. "Settings - Player - General - Misc options": where the first page was opened from, then
     * the title of each page
     */
    private fun titleSections(): List<CharSequence> {
        // From the last page opened from elsewhere (e.g. a setting found by the search bar): the ones under it aren't on its way
        var first = 0

        for (i in pages.size - 1 downTo 0) {
            if (!TextUtils.isEmpty(pages[i].path)) {
                first = i
                break
            }
        }

        val titles = ArrayList<CharSequence>()

        if (first < pages.size && !TextUtils.isEmpty(pages[first].path)) {
            // E.g. "Settings - Player - General" (see SettingsCardsPresenter.getPath): a section each
            titles.addAll(Arrays.asList(*pages[first].path.toString().split(TITLE_SEPARATOR.toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()))
        }

        for (i in first until pages.size) {
            // Without the spaces around it: an icon's place (e.g. the account's avatar) is a space whose image the text drops
            val title = pages[i].title?.let { ModernText.sentenceCase(it.toString().trim()) }

            if (TextUtils.isEmpty(title)) {
                continue
            }

            val last = if (titles.isEmpty()) null else ModernText.sentenceCase(titles[titles.size - 1])

            if (last != null && title!!.equals(last, ignoreCase = true)) {
                // Not twice: a panel titled as its card (e.g. Misc options)
                continue
            }

            if (last != null && (startsWithIgnoreCase(title!!, last + TITLE_SEPARATOR) || startsWithIgnoreCase(title, last + " ("))) {
                // Titled as the row it's opened from, and more (e.g. "Android channels - <account>", "Country (Default - ...)"):
                // in its place. Not a row of its own named after it (e.g. Screen dimming amount, in Screen dimming).
                titles[titles.size - 1] = title
            } else {
                titles.add(title!!)
            }
        }

        return titles
    }

    /**
     * The page's rows, in their order. A list's page: its choices. A page of categories: a row each, a list's with its value,
     * opening the list's own page.
     */
    private fun createRows(page: Page): List<Row> {
        // A long text: its text, not rows (see showText)
        if (page.list != null && page.list.type == OptionCategory.TYPE_LONG_TEXT) {
            return ArrayList()
        }

        if (page.list != null) {
            return createOptionRows(page.list) { refresh() }
        }

        val rows = ArrayList<Row>()

        for (category in page.categories) {
            val items = category.options ?: continue
            val row = Row()
            row.category = category
            row.title = categoryTitle(category)

            if (opensPage(category)) {
                row.summary = summary(category)
                row.opens = true
                row.indicator = R.drawable.modern_ic_chevron_right
                row.onClick = Runnable { openList(category) }
            } else if (category.type == OptionCategory.TYPE_SINGLE_SWITCH && items.isNotEmpty()) {
                val item = items[0]
                row.item = item
                row.summary = item.getDescription()
                row.disabled = isDisabled(item)
                row.checked = item.isSelected()
                row.role = ModernOptionRow.ROLE_SWITCH
                row.onClick = Runnable {
                    item.onSelect(!item.isSelected())
                    onOptionsChanged { refresh() }
                }
            } else if (category.type == OptionCategory.TYPE_SINGLE_BUTTON && items.isNotEmpty()) {
                val item = items[0]
                row.item = item
                row.summary = item.getDescription()
                row.note = item.isNote()
                row.disabled = isDisabled(item)
                // Opens a menu (e.g. Order of the Home rows)
                row.opens = item.isMenu()
                row.indicator = if (item.isMenu()) R.drawable.modern_ic_chevron_right else 0
                row.onClick = if (item.isNote()) null else Runnable { item.onSelect(true) }
                // Its work running (e.g. Check for updates): the page is told when it starts and ends
                val busyState = item.getBusyState()

                if (busyState != null) {
                    busyState.addListener(onBusyChange)
                    row.busy = busyState.isBusy()
                }
            }

            rows.add(row)
        }

        return rows
    }

    private fun createOptionRows(category: OptionCategory, onChanged: Runnable): List<Row> {
        val rows = ArrayList<Row>()
        val categoryItems = category.options ?: return rows

        if (category.type == OptionCategory.TYPE_LONG_TEXT) {
            for (item in categoryItems) {
                val row = Row()
                row.item = item
                row.title = item.getTitle()
                rows.add(row)
            }
            return rows
        }

        val items = if (category.type == OptionCategory.TYPE_REORDER_LIST) reorderItems(category) else categoryItems

        for (item in items) {
            val row = Row()
            row.item = item
            row.title = item.getTitle()
            row.summary = item.getDescription()

            if (item.isNote()) {
                row.note = true
                rows.add(row)
                continue
            }

            if (item.isSeparator()) {
                row.title = null
                row.summary = null
                row.note = true
                row.separator = true
                rows.add(row)
                continue
            }

            if (item.isLabel()) {
                row.summary = null
                row.note = true
                row.label = true
                rows.add(row)
                continue
            }

            row.disabled = isDisabled(item)

            // Opens a menu of its own: never checked (see DependentListPreference.setMenu)
            if (item.isMenu()) {
                row.opens = true
                row.indicator = R.drawable.modern_ic_chevron_right
                row.onClick = Runnable { item.onSelect(false) }
                rows.add(row)
                continue
            }

            when (category.type) {
                OptionCategory.TYPE_RADIO_LIST -> {
                    row.indicator = if (item === radioSelected(category)) R.drawable.modern_ic_check else 0
                    row.checked = item === radioSelected(category)
                    row.role = ModernOptionRow.ROLE_RADIO
                    row.swatchId = item.getSwatchId()
                    // Tentative while it runs (e.g. "Subtitles disabled" while subtitles are looked for): the spinner in the place
                    // of its check
                    val radioBusy = item.getBusyState()

                    if (radioBusy != null) {
                        radioBusy.addListener(onBusyChange)
                        row.busy = radioBusy.isBusy()
                    }
                    row.onClick = Runnable {
                        radioSelection[category] = item
                        item.onSelect(true)
                        onOptionsChanged(onChanged)
                    }
                }
                OptionCategory.TYPE_CHECKBOX_LIST -> {
                    if (item.getRadio() != null) {
                        // One of a group in the list: checked, it unchecks the others (see toggle)
                        row.role = ModernOptionRow.ROLE_RADIO
                        row.indicator = if (item.isSelected()) R.drawable.modern_ic_check else 0
                    } else {
                        // An item that's a setting of its own is a switch (see OptionItem.setToggle)
                        row.role = if (item.isToggle()) ModernOptionRow.ROLE_SWITCH else ModernOptionRow.ROLE_CHECKBOX
                    }
                    row.checked = item.isSelected()
                    row.onClick = Runnable {
                        toggle(item, categoryItems)
                        onOptionsChanged(onChanged)
                    }
                }
                OptionCategory.TYPE_REORDER_LIST -> {
                    // Picked up with OK, moved with Up and Down, put down with OK
                    val isPicked = item === reorderPicked
                    row.indicator = if (isPicked) R.drawable.dialog_list_preference_item_reorder_move
                    else R.drawable.dialog_list_preference_item_reorder_handle
                    row.onClick = Runnable {
                        reorderPicked = if (isPicked) null else item
                        onOptionsChanged(onChanged)
                    }
                    row.onMove = if (isPicked) IntConsumer { step -> moveReordered(category, item, step, onChanged) } else null
                }
                else -> { // strings, buttons
                    row.onClick = Runnable {
                        toggle(item, categoryItems)
                        onOptionsChanged(onChanged)
                    }
                }
            }

            rows.add(row)
        }

        return rows
    }

    /**
     * Same rules as the side panel checkbox lists: required items warning, radio groups.
     */
    private fun toggle(item: OptionItem, options: List<OptionItem>?) {
        val selected = !item.isSelected()

        if (selected) {
            val requiredItems = item.getRequired()

            if (requiredItems != null) {
                for (requiredItem in requiredItems) {
                    if (!requiredItem.isSelected()) {
                        MessageHelpers.showMessage(context, context.getString(com.liskovsoft.smartyoutubetv2.common.R.string.require_checked, requiredItem.getTitle()))
                    }
                }
            }

            val radioItems = item.getRadio()

            if (radioItems != null) {
                for (radioItem in radioItems) {
                    radioItem.onSelect(false)
                }
            }
        }

        item.onSelect(selected)

        // An "All" row checks or unchecks its rows with it, and it's checked while they all are (see OptionItem.setSelectAll)
        val selectAll = item.getSelectAll()

        if (selectAll != null) {
            for (other in selectAll) {
                if (other.isSelected() != selected) {
                    other.onSelect(selected)
                }
            }
        } else if (options != null) {
            for (all in options) {
                val allItems = all.getSelectAll() ?: continue

                if (!Arrays.asList(*allItems).contains(item)) {
                    continue
                }

                var isAllSelected = true

                for (other in allItems) {
                    isAllSelected = isAllSelected and other.isSelected()
                }

                if (all.isSelected() != isAllSelected) {
                    all.onSelect(isAllSelected)
                }
            }
        }
    }

    /**
     * Greyed out as in the side panel: not enabled, or its master checked (see DependentListPreference.isDisabled)
     */
    private fun isDisabled(item: OptionItem): Boolean {
        return !item.isEnabled() || (item.getDisabledBy() != null && item.getDisabledBy()!!.isSelected())
    }

    /**
     * The items of a reorder list in their order as moved here
     */
    private fun reorderItems(category: OptionCategory): List<OptionItem> {
        return reorderItems.getOrPut(category) { ArrayList(category.options) }
    }

    /**
     * The item picked up a row up or down: the list is told of its new order at once, as the side panel's
     * (see ReorderListPreferenceDialogFragment), and the focus goes with it
     */
    private fun moveReordered(category: OptionCategory, item: OptionItem, step: Int, onChanged: Runnable) {
        val items = reorderItems(category)
        val from = items.indexOf(item)
        val to = from + step

        if (from < 0 || to < 0 || to >= items.size) {
            return
        }

        Collections.swap(items, from, to)

        category.onReorder?.onReorder(ArrayList(items))

        onOptionsChanged(onChanged)
        grid().setSelectedPosition(to)
    }

    private fun onOptionsChanged(onChanged: Runnable) {
        // A callback may have pushed or popped a page
        if (!ViewCompat.isAttachedToWindow(this)) {
            return
        }

        onChanged.run()
    }

    /**
     * The work of a button shown started or ended (see Row.busy): its row shows it, in place
     */
    private fun onBusyChange() {
        if (ViewCompat.isAttachedToWindow(this)) {
            refresh()
        }
    }

    /**
     * The rows of the page shown take their items' states, in place
     */
    private fun refresh() {
        val page = top() ?: return
        val rows = createRows(page)

        // Menus only no more, or now (e.g. a switch gone): laid out again, where the focus is
        if (isMenus(rows) != page.isMenus) {
            saveFocus()
            render()
            return
        }

        val adapter = adapter()

        if (rows.size == adapter.itemCount) {
            adapter.updateRows(rows)
        } else {
            adapter.setRows(rows)
        }
    }

    /**
     * The focused menu of a page of menus only: its title, and its value or what it's about, as a card's (see
     * ModernSettingsCardsFragment.showPreview). No icon: its place stays, the texts are where a card's are.
     */
    private fun showMenuPreview(row: Row?) {
        if (row == null) {
            return
        }

        menuPreviewCircle.visibility = View.INVISIBLE
        menuPreviewTitle.text = row.title?.let { ModernText.sentenceCase(it) }
        menuPreviewDescription.text = row.summary
        menuPreview.alpha = 0.6f
        menuPreview.animate().alpha(1f).setDuration(ModernTheme.ANIM_FAST_MS.toLong())
    }

    /**
     * A long text's page (e.g. Preview data): its text, in place of the rows, focused at its top
     *
     * @return it's one
     */
    private fun showText(page: Page): Boolean {
        val list = page.list
        val isText = list != null && list.type == OptionCategory.TYPE_LONG_TEXT && list.options != null
        text.visibility = if (isText) View.VISIBLE else View.GONE

        if (!isText) {
            textContent.text = null
            return false
        }

        val lines = ArrayList<CharSequence>()

        for (item in list!!.options!!) {
            item.getTitle()?.let { lines.add(it) }
        }

        textContent.text = joinLines(lines)
        text.scrollTo(0, 0)
        text.requestFocus()
        return true
    }

    /**
     * Behind the page: the color scheme's gradient or the hybrid shelf background
     */
    private fun applyPageBackground() {
        val gradient: Drawable? = ModernColorScheme.backgroundDrawable(activity)
        if (gradient != null) {
            background = gradient
        } else {
            // As the screens behind it: the classic background of the scheme in the hybrid skin (see ThemeOverlay.Modern.Hybrid)
            setBackgroundColor(ModernColorScheme.shelfBackground(activity))
        }
    }

    /**
     * The focused tile's scheme behind the page and its name in the title, until the tiles are left
     */
    private fun previewSwatch(row: Row) {
        isSwatchPreviewed = true
        background = ModernColorScheme.backgroundDrawable(activity, row.swatchId)
        titleView.text = row.title
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_PX, titleSize)
        applyTone(ModernColorScheme.isLight(activity, row.swatchId))
    }

    private fun endSwatchPreview() {
        if (!isSwatchPreviewed) {
            return
        }

        isSwatchPreviewed = false
        applyPageBackground()
        applyTone(ModernColorScheme.isLight(activity))

        if (top() != null) {
            titleView.text = TextUtils.join(TITLE_SEPARATOR, titleSections())
            fitTitle()
        }
    }

    /**
     * The page and its rows in the colors of a light or a dark scheme, as the scheme previewed (see #previewSwatch): the colors
     * of its layouts, from the theme of that tone
     */
    private fun applyTone(light: Boolean) {
        if (previewLight == light) {
            return
        }

        previewLight = light
        val tone = toneContext(light)
        val primary = ModernColorScheme.textPrimary(tone)
        val secondary = ModernColorScheme.textSecondary(tone)

        titleView.setTextColor(primary)
        menuPreviewTitle.setTextColor(primary)
        menuPreviewDescription.setTextColor(secondary)
        textContent.setTextColor(primary)
        divider.setBackgroundColor(ModernColorScheme.surface10(tone))

        searchBar?.applyTone(tone, light)

        applyToneToGrid(menus, light)
        applyToneToGrid(options, light)
    }

    /**
     * The colors of the light or the dark tone: the activity's own for the tone of its theme, a theme of the other one (see
     * ModernColorScheme.panelTone) while a tile of a scheme of that tone is focused
     */
    private fun toneContext(light: Boolean): Context {
        if (light == themeLight) {
            return activity
        }

        if (otherTone == null) {
            otherTone = ModernColorScheme.panelTone(activity, light)
        }

        return otherTone!!
    }

    private fun applyToneToGrid(grid: VerticalGridView, light: Boolean) {
        for (i in 0 until grid.childCount) {
            when (val holder = grid.getChildViewHolder(grid.getChildAt(i))) {
                is RowHolder -> holder.applyTone(light)
                is SwatchHolder -> holder.onToneChanged()
            }
        }
    }

    private fun radioSelected(category: OptionCategory): OptionItem? {
        radioSelection[category]?.let { return it }

        for (item in category.options!!) {
            if (item.isSelected()) {
                return item
            }
        }

        return null
    }

    private fun firstSelected(category: OptionCategory): Int {
        if (category.type == OptionCategory.TYPE_RADIO_LIST) {
            return category.options!!.indexOf(radioSelected(category))
        }

        val items = category.options!!
        for (i in items.indices) {
            if (items[i].isSelected()) {
                return i
            }
        }
        return -1
    }

    /**
     * The choice a list's page shows first: its radio choice, or its first item checked
     */
    private fun firstSelectedItem(category: OptionCategory): OptionItem? {
        val selected = if (category.options != null && category.options!!.isNotEmpty()) firstSelected(category) else -1
        return if (selected >= 0) category.options!![selected] else null
    }

    private fun summary(category: OptionCategory): CharSequence? {
        val items = category.options

        if (items == null || items.isEmpty()) {
            return null
        }

        return when (category.type) {
            OptionCategory.TYPE_RADIO_LIST -> {
                val selected = firstSelected(category)
                if (selected != -1) items[selected].getTitle() else null
            }
            OptionCategory.TYPE_CHECKBOX_LIST -> {
                // Of the rows with a check only: a list of menus (e.g. Hide content) has no value
                val titles = ArrayList<CharSequence>()
                var hasChecks = false
                for (item in items) {
                    if (item.isNote() || item.isSeparator() || item.isLabel() || item.isMenu()) {
                        continue
                    }
                    hasChecks = true
                    if (item.isSelected()) {
                        titles.add(item.getTitle()!!)
                    }
                }
                if (!hasChecks) null else if (titles.isEmpty()) context.getString(com.liskovsoft.smartyoutubetv2.common.R.string.modern_off) else TextUtils.join(", ", titles)
            }
            OptionCategory.TYPE_SINGLE_BUTTON -> // Its description under it, as in the side panel
                items[0].getDescription()
            else -> null
        }
    }

    // Rows

    private inner class RowAdapter(
        /**
         * Its rows are a settings screen's cards (modern_settings_row): a page's menus only
         */
        val isCard: Boolean
    ) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        val rows = ArrayList<Row>()

        @SuppressLint("NotifyDataSetChanged") // a new page: every row changes
        fun setRows(rows: List<Row>) {
            this.rows.clear()
            this.rows.addAll(rows)
            notifyDataSetChanged()
        }

        /**
         * Same items, new state: rebind in place so the focus stays.
         */
        fun updateRows(rows: List<Row>) {
            this.rows.clear()
            this.rows.addAll(rows)
            notifyItemRangeChanged(0, rows.size)
        }

        fun getRow(position: Int): Row? {
            return if (position in rows.indices) rows[position] else null
        }

        override fun getItemViewType(position: Int): Int {
            return if (rows[position].swatchId != -1) VIEW_TYPE_SWATCH else VIEW_TYPE_ROW
        }

        @NonNull
        override fun onCreateViewHolder(@NonNull parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            if (!isCard && viewType == VIEW_TYPE_SWATCH) {
                return SwatchHolder(SwatchTile(parent.context), this)
            }

            val layout = if (isCard) R.layout.modern_settings_row else R.layout.modern_dialog_page_row
            return RowHolder(LayoutInflater.from(parent.context).inflate(layout, parent, false), this)
        }

        override fun onBindViewHolder(@NonNull holder: RecyclerView.ViewHolder, position: Int) {
            if (holder is SwatchHolder) {
                holder.bind(rows[position])
            } else {
                (holder as RowHolder).bind(rows[position])
            }
        }

        override fun getItemCount(): Int {
            return rows.size
        }
    }

    private inner class RowHolder(view: View, adapter: RowAdapter) : RecyclerView.ViewHolder(view) {
        /**
         * A card (modern_settings_row): its title only, the other views null
         */
        private val isCard: Boolean = adapter.isCard
        private val rowTitle: TextView = view.findViewById(if (isCard) R.id.modern_settings_row_text else R.id.modern_dialog_page_row_title)
        private val titleTypeface: Typeface = rowTitle.typeface
        private val summaryView: TextView = view.findViewById(R.id.modern_dialog_page_row_summary)
        private val indicator: ImageView = view.findViewById(R.id.modern_dialog_page_row_indicator)
        private val busy: ProgressBar = view.findViewById(R.id.modern_dialog_page_row_busy)
        private val switchView: CompoundButton = view.findViewById(R.id.modern_dialog_page_row_switch)
        private val checkBoxView: CompoundButton = view.findViewById(R.id.modern_dialog_page_row_checkbox)
        private val separatorView: View = view.findViewById(R.id.modern_dialog_page_row_separator)
        private val mark: View = view.findViewById(R.id.modern_dialog_page_row_mark)
        private val minHeight: Int = view.minimumHeight
        /**
         * The tone its colors are of (see #applyTone): the theme's, as inflated
         */
        private var light: Boolean = themeLight

        init {
            ImageViewCompat.setImageTintList(indicator, ContextCompat.getColorStateList(view.context, R.color.modern_pill_text))
            // As the icon: dark on the white pill of the focused row
            busy.indeterminateTintList = ContextCompat.getColorStateList(view.context, R.color.modern_pill_text)

            // A card: its title and value beside, as a settings screen's focused card's
            if (isCard) {
                view.setOnFocusChangeListener { _, hasFocus ->
                    if (hasFocus) {
                        showMenuPreview(adapter.getRow(bindingAdapterPosition))
                    }
                }
            }

            view.setOnClickListener {
                val row = adapter.getRow(bindingAdapterPosition)
                if (row?.onClick != null && !row.disabled) {
                    row.onClick!!.run()
                }
            }

            // Up from the first row: the search bar. Left and Right go nowhere: the rows are the page's only column.
            view.setOnKeyListener { _, keyCode, event ->
                if (onReorderKey(adapter, keyCode, event)) {
                    return@setOnKeyListener true
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                    return@setOnKeyListener toSearchBar(event, adapter, bindingAdapterPosition)
                }
                keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
            }
        }

        /**
         * Up and Down move the item of a reorder list picked up (see Row.onMove)
         *
         * @return taken
         */
        private fun onReorderKey(adapter: RowAdapter, keyCode: Int, event: KeyEvent): Boolean {
            if (keyCode != KeyEvent.KEYCODE_DPAD_UP && keyCode != KeyEvent.KEYCODE_DPAD_DOWN) {
                return false
            }

            val row = adapter.getRow(bindingAdapterPosition)

            if (row?.onMove == null) {
                return false
            }

            if (event.action == KeyEvent.ACTION_DOWN) {
                row.onMove!!.accept(if (keyCode == KeyEvent.KEYCODE_DPAD_UP) -1 else 1)
            }

            return true
        }

        fun bind(row: Row) {
            if (isCard) {
                // Its title only, as a card's: its value is beside it (see showMenuPreview)
                itemView.isFocusable = !row.note
                itemView.isFocusableInTouchMode = !row.note
                itemView.alpha = if (row.disabled) DISABLED_ALPHA else 1f
                rowTitle.text = row.title
                return
            }

            (itemView as ModernOptionRow).setCheckedState(row.role, row.checked == true)
            // A note's in italics, as in the classic skin (see dialog_list_preference_item_note), and the D-pad goes past it
            itemView.isFocusable = !row.note
            itemView.isFocusableInTouchMode = !row.note
            val style = when {
                row.label -> Typeface.BOLD
                row.note -> Typeface.ITALIC
                else -> Typeface.NORMAL
            }
            rowTitle.setTypeface(titleTypeface, style)
            rowTitle.text = row.title
            rowTitle.visibility = if (row.separator) View.GONE else View.VISIBLE
            separatorView.visibility = if (row.separator) View.VISIBLE else View.GONE
            mark.visibility = if (row.separator) View.GONE else View.VISIBLE
            itemView.minimumHeight = if (row.separator) 0 else minHeight
            itemView.alpha = if (row.disabled) DISABLED_ALPHA else 1f
            summaryView.text = row.summary
            summaryView.visibility = if (TextUtils.isEmpty(row.summary)) View.GONE else View.VISIBLE
            // The switch and the checkbox of the panels (see dialog_list_preference_item_switch), the icon for the others. Hidden
            // ones keep their room: the slot is as wide in every row, so the titles wrap alike and the marks share one center.
            val isSwitch = row.role == ModernOptionRow.ROLE_SWITCH
            val isCheckBox = row.role == ModernOptionRow.ROLE_CHECKBOX
            val isChecked = row.checked == true
            switchView.isChecked = isSwitch && isChecked
            switchView.visibility = if (isSwitch) View.VISIBLE else View.INVISIBLE
            checkBoxView.isChecked = isCheckBox && isChecked
            checkBoxView.visibility = if (isCheckBox) View.VISIBLE else View.INVISIBLE
            // The spinner of a button's work in the icon's place while it runs
            val hasIcon = !isSwitch && !isCheckBox && row.indicator != 0 && !row.busy
            indicator.setImageResource(if (hasIcon) row.indicator else 0)
            indicator.visibility = if (hasIcon) View.VISIBLE else View.INVISIBLE
            busy.visibility = if (row.busy) View.VISIBLE else View.INVISIBLE
            applyTone(previewLight)
        }

        /**
         * In the colors of the light or the dark tone (see ModernDialogPageView#applyTone): its layout's, from the theme of that
         * tone. Only when the tone changes: a row of the theme's tone keeps the ones it was inflated with.
         */
        fun applyTone(light: Boolean) {
            if (this.light == light) {
                return
            }

            this.light = light
            val tone = toneContext(light)
            itemView.background = ContextCompat.getDrawable(
                tone,
                if (isCard) R.drawable.modern_settings_row_bg else R.drawable.modern_dialog_page_row_bg
            )
            val pillText = ContextCompat.getColorStateList(tone, R.color.modern_pill_text)
            rowTitle.setTextColor(pillText)
            ImageViewCompat.setImageTintList(indicator, pillText)
            busy.indeterminateTintList = pillText
            summaryView.setTextColor(ContextCompat.getColorStateList(tone, R.color.modern_pref_summary))
            separatorView.setBackgroundColor(ModernColorScheme.surface10(tone))
        }
    }

    /**
     * A color scheme's tile (see #isSwatchList): its colors with round corners, a ring in the accent of the scheme picked and
     * a check on it, white and larger while focused. Its scheme is behind the page while it's focused.
     */
    private inner class SwatchHolder(view: FrameLayout, adapter: RowAdapter) : RecyclerView.ViewHolder(view) {
        private val check: ImageView
        private val ring: View
        private var boundSwatchId = -1
        private var isChecked = false

        init {
            // As wide as a column of the grid, as tall (see SwatchTile). Not RecyclerView's params: the grid's layout manager
            // (leanback's) takes only its own, made from these (generateLayoutParams).
            view.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            view.isFocusable = true
            view.isFocusableInTouchMode = true

            ring = View(view.context)
            view.addView(ring, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

            val badge = resources.getDimensionPixelSize(R.dimen.modern_swatch_check_size)
            check = ImageView(view.context)
            check.setImageResource(R.drawable.modern_ic_check)
            ImageViewCompat.setImageTintList(check, ColorStateList.valueOf(Color.WHITE))
            val padding = badge / 6
            check.setPadding(padding, padding, padding, padding)
            val circle = GradientDrawable()
            circle.shape = GradientDrawable.OVAL
            circle.setColor(ModernColorScheme.accent(activity))
            check.background = circle
            val checkParams = FrameLayout.LayoutParams(badge, badge, Gravity.TOP or Gravity.END)
            val offset = -badge / 4
            checkParams.topMargin = offset
            checkParams.marginEnd = offset
            view.addView(check, checkParams)

            view.setOnClickListener {
                val row = adapter.getRow(bindingAdapterPosition)
                if (row?.onClick != null) {
                    row.onClick!!.run()
                }
            }

            view.setOnFocusChangeListener { v, hasFocus ->
                val scale = if (hasFocus) 1.08f else 1f
                v.animate().scaleX(scale).scaleY(scale).setDuration(120).start()
                updateRing(hasFocus, isChecked)

                val row = adapter.getRow(bindingAdapterPosition)
                if (hasFocus && row != null) {
                    previewSwatch(row)
                }
            }

            view.setOnKeyListener { v, keyCode, event ->
                val position = bindingAdapterPosition
                val column = position % SWATCH_COLUMNS

                if (keyCode == KeyEvent.KEYCODE_DPAD_UP && position < SWATCH_COLUMNS) {
                    if (searchBar != null && searchBar!!.onGridKey(event, true)) {
                        // As the focus goes up to the bar, on the key's down: its up also comes to a tile Up has just focused
                        // from the row under it (the bar swallows both), whose preview stays
                        if (event.action == KeyEvent.ACTION_DOWN) {
                            endSwatchPreview()
                        }
                        return@setOnKeyListener true
                    }
                    return@setOnKeyListener false
                }

                if (keyCode == ModernRtl.startKey(v) && column == 0) {
                    return@setOnKeyListener true
                }

                keyCode == ModernRtl.endKey(v) && (column == SWATCH_COLUMNS - 1 || position == adapter.itemCount - 1)
            }
        }

        fun bind(row: Row) {
            isChecked = row.checked == true
            val radius = resources.getDimension(R.dimen.modern_swatch_radius)

            if (row.swatchId != boundSwatchId) {
                boundSwatchId = row.swatchId
                itemView.background = ModernColorScheme.swatch(activity, row.swatchId, radius)
            }

            itemView.contentDescription = row.title
            check.visibility = if (isChecked) View.VISIBLE else View.GONE
            updateRing(itemView.hasFocus(), isChecked)
        }

        fun onToneChanged() {
            updateRing(itemView.hasFocus(), isChecked)
        }

        /**
         * The focused pill's color while focused (white, dark on a light page), the accent around the scheme picked, none otherwise
         */
        private fun updateRing(focused: Boolean, checked: Boolean) {
            if (!focused && !checked) {
                ring.setBackground(null)
                return
            }

            val background = GradientDrawable()
            background.cornerRadius = resources.getDimension(R.dimen.modern_swatch_radius)
            background.setColor(Color.TRANSPARENT)
            background.setStroke(
                resources.getDimensionPixelSize(R.dimen.modern_focus_ring_width),
                if (focused) ModernColorScheme.focusedPill(toneContext(previewLight)) else ModernColorScheme.accent(activity)
            )
            ring.background = background
        }
    }

    /**
     * A color scheme's tile: as tall as the grid makes it wide, its columns sharing the end column (see fitOptions)
     */
    private class SwatchTile(context: Context) : FrameLayout(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            super.onMeasure(widthMeasureSpec, widthMeasureSpec)
        }
    }

    private companion object {
        private const val TITLE_SEPARATOR = " - "
        /**
         * Of a greyed out row, as the side panel's (see LeanbackListPreferenceDialogFragment)
         */
        private const val DISABLED_ALPHA = 0.4f
        /**
         * No top saved for a page's focused row (see Page#focusedTop)
         */
        private const val NO_TOP = Int.MIN_VALUE
        /**
         * The color scheme tiles: in a row of the list of options (see #isSwatchList)
         */
        private const val SWATCH_COLUMNS = 5
        private const val VIEW_TYPE_ROW = 0
        private const val VIEW_TYPE_SWATCH = 1

        private fun setupGrid(grid: VerticalGridView, adapter: RowAdapter) {
            grid.adapter = adapter
            grid.itemAnimator = null
            grid.windowAlignment = BaseGridView.WINDOW_ALIGN_BOTH_EDGE
            grid.windowAlignmentOffsetPercent = 35f
            // Scrolled only for a row out of sight: every page opens with its first row at the top when its focused one is in sight
            // (e.g. 80% of Screen dimming amount), not with it cut off to bring the focused one to a third of the height
            grid.focusScrollStrategy = BaseGridView.FOCUS_SCROLL_ITEM
            grid.verticalSpacing = grid.resources.getDimensionPixelSize(R.dimen.modern_dialog_page_row_gap)
        }

        private fun findList(page: Page, old: OptionCategory?): OptionCategory? {
            if (old == null || page.list != null) {
                return null
            }

            for (category in page.categories) {
                if (category.type == old.type && opensPage(category)
                    && TextUtils.equals(categoryTitle(category).toString(), categoryTitle(old).toString())
                ) {
                    return category
                }
            }

            return null
        }

        private fun listPage(list: OptionCategory): Page {
            return Page(categoryTitle(list), Collections.singletonList(list), list, true, null)
        }

        /**
         * A list: shown on a page of its own, from its row
         */
        private fun opensPage(category: OptionCategory): Boolean {
            return hasOptionsList(category)
        }

        /**
         * Rows that all open something (menus, lists, QR codes), nothing else to choose there: in the start column, as the cards of a
         * section's screen (e.g. Settings - Player - General)
         */
        private fun isMenus(rows: List<Row>): Boolean {
            var hasMenu = false

            for (row in rows) {
                if (row.note) {
                    continue
                }

                if (!row.opens) {
                    return false
                }

                hasMenu = true
            }

            return hasMenu
        }

        private fun hasOptionsList(category: OptionCategory): Boolean {
            return category.type == OptionCategory.TYPE_RADIO_LIST ||
                    category.type == OptionCategory.TYPE_CHECKBOX_LIST ||
                    category.type == OptionCategory.TYPE_STRING_LIST ||
                    category.type == OptionCategory.TYPE_REORDER_LIST ||
                    category.type == OptionCategory.TYPE_LONG_TEXT
        }

        private fun categoryTitle(category: OptionCategory): CharSequence? {
            if (category.title != null) {
                return category.title
            }
            return if (category.options != null && category.options!!.isNotEmpty()) category.options!![0].getTitle() else null
        }

        private fun startsWithIgnoreCase(text: String, prefix: String): Boolean {
            return text.regionMatches(0, prefix, 0, prefix.length, true)
        }

        private fun setTop(views: List<View>, top: Int) {
            for (view in views) {
                val params = view.layoutParams as MarginLayoutParams

                if (params.topMargin != top) {
                    params.topMargin = top
                    view.layoutParams = params
                }
            }
        }

        private fun joinLines(lines: List<CharSequence>): CharSequence? {
            var text: CharSequence? = null

            for (line in lines) {
                text = if (text == null) line else TextUtils.concat(text, "\n", line)
            }

            return text
        }

        private fun hasFocusable(adapter: RowAdapter): Boolean {
            for (row in adapter.rows) {
                if (!row.note) {
                    return true
                }
            }

            return false
        }

        /**
         * The position, or the first one after it a row can be focused at: a note can't (e.g. the line above the video formats
         * when their HDR ones are hidden)
         */
        private fun focusable(adapter: RowAdapter, position: Int): Int {
            for (i in position until adapter.itemCount) {
                val row = adapter.getRow(i)

                if (row != null && !row.note) {
                    return i
                }
            }

            return position
        }

        /**
         * A radio list of color schemes (each with its swatch, see MainUISettingsPresenter): shown as tiles
         */
        private fun isSwatchList(category: OptionCategory): Boolean {
            val items = category.options

            if (category.type != OptionCategory.TYPE_RADIO_LIST || items == null || items.isEmpty()) {
                return false
            }

            for (item in items) {
                if (item.getSwatchId() == -1) {
                    return false
                }
            }

            return true
        }
    }
}
