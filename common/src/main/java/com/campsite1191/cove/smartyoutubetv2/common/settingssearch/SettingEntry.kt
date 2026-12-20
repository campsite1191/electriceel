package com.campsite1191.cove.smartyoutubetv2.common.settingssearch

import android.text.TextUtils
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionCategory
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import java.util.Collections

/**
 * A setting the settings search finds: a card, or a row of a settings panel (a switch, a list of choices, a checkbox of a list, a
 * button). In the language of the app, as it's shown.
 */
class SettingEntry internal constructor(
    @JvmField val kind: Int,
    @JvmField val title: String,
    pathParts: List<String>,
    choicesList: List<String>,
    @JvmField val cards: IntArray,
    @JvmField val isRow: Boolean,
    @JvmField val categoryTitle: String?,
    @JvmField val itemTitle: String?,
    @JvmField val menuCategoryTitle: String?,
    @JvmField val menuItemTitle: String?,
    englishNames: SettingsEnglishNames?
) {
    @JvmField
    val path: List<String> = Collections.unmodifiableList(pathParts)

    @JvmField
    val choices: List<String> = Collections.unmodifiableList(choicesList)

    /**
     * The title and the choices as they're searched (see SettingsSearch.normalize): made once, not on each letter typed
     */
    @JvmField
    val searchTitle: String = SettingsSearch.normalize(title)

    @JvmField
    val searchChoices: List<String> = Collections.unmodifiableList(choices.map { SettingsSearch.normalize(it) })

    /**
     * Its title, choices and place as they're searched, with their words
     */
    @JvmField
    val texts: SettingsSearch.Texts = SettingsSearch.Texts(
        Collections.singletonList(searchTitle), searchChoices, path.map { SettingsSearch.normalize(it) }
    )

    /**
     * Their English names, when the app isn't in English and one of them has another English name: null otherwise
     */
    @JvmField
    val english: SettingsSearch.Texts? =
        englishNames?.let { SettingsSearch.Texts.of(it.get(texts.titles), it.get(texts.choices), it.get(texts.paths)) }

    /**
     * Both: null without English names
     */
    @JvmField
    val withEnglish: SettingsSearch.Texts? = english?.let { texts.plus(it) }

    /**
     * The same for the same setting listed twice (see SettingsSearch.getSameKey)
     */
    @JvmField
    val sameKey: String = SettingsSearch.getSameKey(searchTitle, path)

    /**
     * The row of the panel that opens the menu it's in
     */
    fun matchesMenu(category: OptionCategory, item: OptionItem): Boolean =
        menuItemTitle != null && item.isMenu() && sameText(category.title, menuCategoryTitle) &&
            sameText(item.getTitle(), menuItemTitle)

    /**
     * Its row in the panel shown: the list it's in and its title. Any row of a list of choices.
     */
    fun matches(category: OptionCategory, item: OptionItem): Boolean =
        isRow && sameText(category.title, categoryTitle) && (itemTitle == null || sameText(item.getTitle(), itemTitle))

    override fun toString(): String = TextUtils.join(" › ", path) + " › " + title

    companion object {
        /**
         * A card that opens more cards (e.g. Player)
         */
        const val KIND_SECTION = 0

        /**
         * A card that opens a settings panel (e.g. Player - Video)
         */
        const val KIND_CARD = 1

        /**
         * A list of choices, one of them picked (e.g. Video buffer)
         */
        const val KIND_CHOICE = 2

        /**
         * A switch, or a checkbox of a list: on or off
         */
        const val KIND_TOGGLE = 3

        /**
         * A row that does something or opens something else (e.g. Video speed, Check for updates)
         */
        const val KIND_BUTTON = 4

        private fun sameText(text1: CharSequence?, text2: CharSequence?): Boolean =
            if (text1 == null || text2 == null) text1 == text2 else TextUtils.equals(text1.toString(), text2.toString())
    }
}
