package com.campsite1191.cove.config.settingssearch

import android.content.Context
import android.text.TextUtils
import android.util.Log
import androidx.core.view.isNotEmpty
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.di.SettingsCardsEntryPoint
import com.campsite1191.cove.manager.AppDataSourceManager
import com.campsite1191.cove.model.SettingsItem
import com.campsite1191.cove.model.SettingsPanel
import com.campsite1191.cove.playback.models.ui.OptionCategory
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.SettingsCardsPresenter
import com.campsite1191.cove.util.Utils

private val TAG = SettingsCatalog::class.java.simpleName

/**
 * Sections opened in sections, e.g. Settings, System, General: more than that is a card that opens its own section again
 */
private const val MAX_DEPTH = 6

/**
 * The search index of the settings: the cards of the Settings section, the cards of their sections, and the rows of the settings
 * panels they open. Read from what each of them declares, the way Android indexes its settings screens: a section its cards
 * (SettingsItem.getCards), a panel its rows (SettingsItem.getPanel, see SettingsPanel), a row that opens a menu the rows of the menu
 * (OptionItem.getPanel), one level down. Nothing is opened, shown or run to make it: the panels show the same rows.<br></br>
 * A row that opens a menu without declaring it (e.g. a list loaded in the background) is found, not the rows of its menu.
 */
class SettingsCatalog private constructor(entriesList: List<SettingEntry>) {
    /**
     * Each card and row once, in the order of the cards (as made, not as sorted on the screen) and of the rows of their panels
     */
    val entries: List<SettingEntry> = entriesList.toList()

    companion object {
        private var catalogCache: SettingsCatalog? = null
        private var cachedLocale: String? = null

        /**
         * Built on the first search, then kept, as the search index of most apps: built again after [clearCache] (the settings
         * may have changed meanwhile, and some panels have other rows then, e.g. Storage sync once it's on) and when the
         * language of the app changes (the names are in it). A setting that isn't there anymore is reported as it's opened (see
         * [open]). On the main thread.
         */
        fun get(context: Context): SettingsCatalog {
            val locale = context.resources.configuration.locale.toString()
            val cached = catalogCache

            if (cached != null && locale == cachedLocale) {
                return cached
            }

            val start = System.currentTimeMillis()
            val built = build(context)
            catalogCache = built
            cachedLocale = locale
            Log.d(TAG, "Settings listed: ${built.entries.size} in ${System.currentTimeMillis() - start} ms")
            return built
        }

        /**
         * As the settings show: what the search reads once per language (the English names of the settings), in the background
         */
        fun prefetch(context: Context) {
            SettingsEnglishNames.prefetch(context)
        }

        /**
         * Built again on the next search
         */
        fun clearCache() {
            catalogCache = null
            cachedLocale = null
        }

        /**
         * On the main thread: the rows of the panels are made there. With their English names when the app is in another
         * language.
         */
        fun build(context: Context): SettingsCatalog {
            val builder = Builder(context, SettingsEnglishNames.create(context))
            val cards = AppDataSourceManager.instance().getSettingItems(context)

            for (i in cards.indices) {
                builder.addCard(cards[i], intArrayOf(i), ArrayList())
            }

            return SettingsCatalog(builder.builderEntries)
        }

        /**
         * Opens it as its card would, the settings password asked before as for a card (see the caller).<br></br>
         * A section: on its own screen, the sections before it under it.<br></br>
         * A card or a row of its panel: the panel, titled as from its section (e.g. "Player - Video", "Updates - Release
         * notes"), the row focused. A row of a menu: the menu over it.<br></br>
         * The cards are found again by their place: they're made in the same order each time.
         *
         * @return false when it isn't there anymore (e.g. the settings changed since they were listed), or the menu it's in is
         * greyed out: nothing opened
         */
        fun open(context: Context, entry: SettingEntry): Boolean = try {
            openCard(context, entry)
        } catch (e: RuntimeException) {
            Log.e(TAG, "Can't open $entry: $e")
            false
        }
    }
}

private fun openCard(context: Context, entry: SettingEntry): Boolean {
    var cards = AppDataSourceManager.instance().getSettingItems(context)
    val sections = ArrayList<SettingsCardsPresenter.Cards>()
    val openers = ArrayList<Int>()
    var card: SettingsItem? = null

    for (level in entry.cards.indices) {
        val index = entry.cards[level]

        if (index >= cards.size || !TextUtils.equals(cards[index].title, getCardTitle(entry, level))) {
            return false
        }

        card = cards[index]

        if (level == entry.cards.size - 1) {
            break
        }

        val section = card.cards ?: return false

        if (sections.isNotEmpty()) {
            openers.add(index)
        }

        sections.add(section)
        cards = section.getItems(context)
    }

    val openedCard = card ?: return false

    if (entry.kind == SettingEntry.KIND_SECTION) {
        val section = openedCard.cards ?: return false

        if (sections.isNotEmpty()) {
            openers.add(entry.cards[entry.cards.size - 1])
        }

        sections.add(section)
        SettingsCardsEntryPoint.from(context).showPath(sections, openers, -1)
        return true
    }

    if (entry.isRow && !hasRow(openedCard, entry)) {
        return false
    }

    val dialog = AppDialogEntryPoint.from(context)

    if (entry.menuItemTitle != null) {
        // The panel with the row of the menu focused, then the menu over it, once the panel is shown (Back goes to it)
        dialog.setFocusedItemMatcher { category, item -> entry.matchesMenu(category, item) }
        dialog.setOnStart {
            Utils.post {
                val menu = dialog.focusedItem

                if (menu == null || !menu.isMenu() || isDisabled(menu)) {
                    return@post
                }

                if (entry.isRow) {
                    dialog.setFocusedItemMatcher { category, item -> entry.matches(category, item) }
                }

                menu.onSelect(isPressedSelected(dialog.getCategories(), menu))
            }
        }
    } else if (entry.isRow) {
        dialog.setFocusedItemMatcher { category, item -> entry.matches(category, item) }
    }

    // Titled as the card opens it: "<Section> - <Card>" in a section (see SettingsCardsFragment), its lists "<Parent> - <List>"
    // (see SettingsGridFragment)
    dialog.titlePrefix = if (sections.isEmpty()) null else sections[sections.size - 1].getTitle(context)
    dialog.enableNestedTitles(true)
    // Where it is, for a page (see DialogPageView): "Settings - <Sections> - <Card>"
    dialog.titlePath = SettingsCardsPresenter.getPath(context, sections, openedCard.title)
    // As its card opens it: built again unseen when settings change under it (see SettingsItem.markRebuildable)
    dialog.setRebuild(if (openedCard.isRebuildable) openedCard.onClick else null)

    try {
        openedCard.onClick.run()
    } finally {
        // Only the panel opened right away
        dialog.titlePrefix = null
        dialog.titlePath = null
        dialog.enableNestedTitles(false)
        // Kept by the panel shown (see AppDialogPresenter.showDialog): never another dialog's
        dialog.setRebuild(null)
    }

    return true
}

/**
 * Its row is in the panel of the card, and in the menu of the row it's in, the menu not greyed out: as they are now
 */
private fun hasRow(card: SettingsItem, entry: SettingEntry): Boolean {
    val cardPanel = card.panel ?: return false
    val panel = SettingsPanel.collect(cardPanel)

    if (entry.menuItemTitle == null) {
        return AppDialogPresenter.findItem(panel) { category, item -> entry.matches(category, item) } != null
    }

    val menu = AppDialogPresenter.findItem(panel) { category, item -> entry.matchesMenu(category, item) }

    if (menu == null || isDisabled(menu)) {
        return false
    }

    val menuPanel = menu.getPanel() ?: return false

    return !entry.isRow || AppDialogPresenter.findItem(SettingsPanel.collect(menuPanel)) { category, item ->
        entry.matches(category, item)
    } != null
}

/**
 * Greyed out in the panel: it can't be clicked (e.g. Categories, without a key of the Data API)
 */
private fun isDisabled(item: OptionItem): Boolean {
    val disabledBy = item.getDisabledBy()

    return !item.isEnabled() || (disabledBy != null && disabledBy.isSelected())
}

/**
 * Of the card at the level: the titles of the cards are at the start of the path, a card's own is its title
 */
private fun getCardTitle(entry: SettingEntry, level: Int): String {
    val isCard = entry.kind == SettingEntry.KIND_SECTION || entry.kind == SettingEntry.KIND_CARD

    return if (isCard && level == entry.cards.size - 1) entry.title else entry.path[level]
}

/**
 * As the row is pressed on the screen (see AppPreferenceManager): a button selected, a menu of a list not
 */
private fun isPressedSelected(categories: List<OptionCategory>?, item: OptionItem): Boolean {
    if (categories != null) {
        for (category in categories) {
            val options = category.options

            if (options != null && options.contains(item)) {
                return category.type == OptionCategory.TYPE_SINGLE_BUTTON
            }
        }
    }

    return false
}

/**
 * @return trimmed, without the icons of the text (e.g. of an account), null when nothing is left
 */
private fun toText(text: CharSequence?): String? {
    if (text == null) {
        return null
    }

    val result = text.toString().replace("￼", "").trim()

    return if (result.isEmpty()) null else result
}

private class Builder(private val context: Context, private val english: SettingsEnglishNames?) {
    val builderEntries: MutableList<SettingEntry> = ArrayList()

    /**
     * While a menu of a panel is looked through: the row that opens it
     */
    private var menuCategoryTitle: String? = null
    private var builderMenuItemTitle: String? = null

    /**
     * The rows of the menus looked through: a menu of the same rows (e.g. Sections, of each filter) isn't listed again
     */
    private val menus: MutableList<Set<String>> = ArrayList()

    fun addCard(card: SettingsItem, cards: IntArray, path: List<String>) {
        val title = toText(card.title) ?: return
        val section = card.cards
        add(
            if (section != null) SettingEntry.KIND_SECTION else SettingEntry.KIND_CARD,
            title,
            path,
            emptyList(),
            cards,
            false,
            null,
            null
        )
        val inside = plus(path, title)

        if (section != null && cards.size < MAX_DEPTH) {
            val items = try {
                section.getItems(context)
            } catch (e: RuntimeException) {
                Log.e(TAG, "Can't get the cards of $title: $e")
                return
            }

            for (i in items.indices) {
                addCard(items[i], plus(cards, i), inside)
            }
        } else {
            val cardPanel = card.panel

            if (cardPanel != null) {
                val panel = collect(cardPanel, title)

                if (panel != null) {
                    addPanel(panel, cards, inside)
                }
            }
        }
    }

    /**
     * @return null when it failed
     */
    private fun collect(panel: SettingsPanel, title: CharSequence?): List<OptionCategory>? = try {
        SettingsPanel.collect(panel)
    } catch (e: RuntimeException) {
        Log.e(TAG, "Can't get the rows of $title: $e")
        null
    }

    private fun addPanel(categories: List<OptionCategory>, cards: IntArray, path: List<String>) {
        for (category in categories) {
            val options = category.options ?: continue
            val categoryTitle = toText(category.title)

            when (category.type) {
                OptionCategory.TYPE_RADIO_LIST -> addChoices(category, categoryTitle, cards, path)

                OptionCategory.TYPE_CHECKBOX_LIST -> addChecks(category, categoryTitle, cards, path)

                OptionCategory.TYPE_SINGLE_SWITCH, OptionCategory.TYPE_SINGLE_BUTTON -> {
                    for (item in options) {
                        val title = toText(item.getTitle()) ?: continue

                        if (item.isNote()) {
                            continue
                        }

                        val isSwitch = category.type == OptionCategory.TYPE_SINGLE_SWITCH
                        // A button that opens a list (e.g. Order of the sidebar, Set-up sections), unless it's greyed out
                        val opened = if (!isSwitch) collectMenu(item) else null
                        // To put in order: its items, as its choices
                        val items = if (opened != null) getOrderItems(opened) else emptyList()
                        add(
                            if (isSwitch) SettingEntry.KIND_TOGGLE else SettingEntry.KIND_BUTTON,
                            title,
                            path,
                            items,
                            cards,
                            true,
                            categoryTitle,
                            title
                        )

                        // Otherwise its rows, under it
                        if (opened != null && items.isEmpty()) {
                            addMenuRows(opened, categoryTitle, title, cards, plusOther(path, title))
                        }
                    }
                }

                OptionCategory.TYPE_STRING_LIST, OptionCategory.TYPE_REORDER_LIST, OptionCategory.TYPE_LONG_TEXT -> {
                    // A row that opens a list or a text: the items of a list, as its choices
                    if (categoryTitle != null) {
                        val items = ArrayList<String>()

                        if (category.type != OptionCategory.TYPE_LONG_TEXT) {
                            for (item in options) {
                                val title = toText(item.getTitle())

                                if (title != null) {
                                    items.add(title)
                                }
                            }
                        }

                        add(SettingEntry.KIND_BUTTON, categoryTitle, path, items, cards, true, categoryTitle, null)
                    }
                }

                // QR codes, chat, comments: nothing to set
                else -> {}
            }
        }
    }

    private fun addChoices(
        category: OptionCategory,
        categoryTitle: String?,
        cards: IntArray,
        path: List<String>
    ) {
        val choices = ArrayList<String>()

        for (item in category.options.orEmpty()) {
            val title = toText(item.getTitle())

            if (title == null || item.isNote() || item.isLabel() || item.isSeparator()) {
                continue
            }

            choices.add(title)
        }

        // Untitled: the only list of the panel, named as its card
        val title = categoryTitle ?: path[path.size - 1]
        add(SettingEntry.KIND_CHOICE, title, path, choices, cards, true, categoryTitle, null)
    }

    /**
     * Each checkbox under the title of its list, and under its label in the list when it has one
     */
    private fun addChecks(category: OptionCategory, categoryTitle: String?, cards: IntArray, path: List<String>) {
        // Not named twice when the list is named as its panel (e.g. Hide content, Hide content)
        val inside = if (categoryTitle != null) plusOther(path, categoryTitle) else path
        var label: String? = null

        for (item in category.options.orEmpty()) {
            val title = toText(item.getTitle())

            if (title == null || item.isSeparator() || item.isNote()) {
                continue
            }

            if (item.isLabel()) {
                label = title
                continue
            }

            val isMenu = item.isMenu()
            val itemPath = if (label != null) plus(inside, label) else inside
            add(
                if (isMenu) SettingEntry.KIND_BUTTON else SettingEntry.KIND_TOGGLE,
                title,
                itemPath,
                emptyList(),
                cards,
                true,
                categoryTitle,
                title
            )

            // Not what a greyed out one opens (e.g. Categories, without a key of the Data API): it can't be opened
            val menu = if (isMenu) collectMenu(item) else null

            if (menu != null) {
                addMenuRows(menu, categoryTitle, title, cards, plusOther(itemPath, title))
            }
        }
    }

    /**
     * The rows of the menu the row opens: null when it opens none, declares none, is greyed out (e.g. Categories, without a
     * key of the Data API: it can't be opened), or is in a menu itself (one level down only)
     */
    private fun collectMenu(item: OptionItem): List<OptionCategory>? {
        val panel = item.getPanel()

        if (!item.isMenu() || panel == null || isDisabled(item) || builderMenuItemTitle != null) {
            return null
        }

        return collect(panel, item.getTitle())
    }

    /**
     * The items of its lists to put in order
     */
    private fun getOrderItems(panel: List<OptionCategory>): List<String> {
        val result = ArrayList<String>()

        for (category in panel) {
            val options = category.options

            if (category.type != OptionCategory.TYPE_REORDER_LIST || options == null) {
                continue
            }

            for (listItem in options) {
                val title = toText(listItem.getTitle())

                if (title != null) {
                    result.add(title)
                }
            }
        }

        return result
    }

    private fun addMenuRows(
        panel: List<OptionCategory>,
        categoryTitle: String?,
        title: String,
        cards: IntArray,
        path: List<String>
    ) {
        if (isListed(getRowTitles(panel))) {
            return
        }

        menuCategoryTitle = categoryTitle
        builderMenuItemTitle = title

        try {
            addPanel(panel, cards, path)
        } finally {
            menuCategoryTitle = null
            builderMenuItemTitle = null
        }
    }

    private fun add(
        kind: Int,
        title: String,
        path: List<String>,
        choices: List<String>,
        cards: IntArray,
        isRow: Boolean,
        categoryTitle: String?,
        itemTitle: String?
    ) {
        builderEntries.add(
            SettingEntry(
                kind, title, path, choices, cards, isRow, categoryTitle, itemTitle, menuCategoryTitle,
                builderMenuItemTitle, english
            )
        )
    }

    /**
     * Mostly the same rows as a menu looked through already (e.g. the Sections of each filter, a row more or less): only
     * the row that opens it is listed. Otherwise it's kept, as listed.
     */
    private fun isListed(titles: Set<String>): Boolean {
        for (menu in menus) {
            var same = 0

            for (title in titles) {
                if (menu.contains(title)) {
                    same++
                }
            }

            if (same.toFloat() >= 0.8f * minOf(menu.size, titles.size) && same >= 3) {
                return true
            }
        }

        menus.add(titles)
        return false
    }

    private fun getRowTitles(categories: List<OptionCategory>): Set<String> {
        val titles = HashSet<String>()

        for (category in categories) {
            val options = category.options ?: continue

            for (item in options) {
                val title = item.getTitle()

                if (title != null) {
                    titles.add(title.toString())
                }
            }
        }

        return titles
    }

    /**
     * Plus the item, unless it's the last one already
     */
    private fun plusOther(list: List<String>, item: String): List<String> = if (list.isNotEmpty() && list[list.size - 1] == item) list else plus(list, item)

    private fun plus(list: List<String>, item: String): List<String> {
        val result = ArrayList<String>(list)
        result.add(item)
        return result
    }

    private fun plus(array: IntArray, item: Int): IntArray {
        val result = array.copyOf(array.size + 1)
        result[array.size] = item
        return result
    }
}
