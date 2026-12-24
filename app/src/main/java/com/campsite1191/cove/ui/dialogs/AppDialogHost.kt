package com.campsite1191.cove.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.playback.models.ui.OptionCategory
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.sentenceCase
import com.campsite1191.cove.ui.navigation.CoveNavigationState
import com.campsite1191.cove.ui.navigation.DestinationHandle
import com.campsite1191.cove.view.AppDialogView
import com.campsite1191.cove.view.HostActivityView
import com.campsite1191.cove.util.Utils

data class PageState(
    val title: CharSequence?,
    val categories: List<OptionCategory>,
    val list: OptionCategory?,
    val isOwn: Boolean,
    val path: CharSequence?
)

/**
 * The Compose implementation of AppDialogView: renders the presenter's OptionCategory rows as a full
 * page over the NavHost, with nested list pages kept in its own back stack.
 */
class ComposeDialogView(private val presenter: com.campsite1191.cove.presenter.AppDialogPresenter, private val hostActivity: android.app.Activity?) : AppDialogView, HostActivityView {
    override fun getHostActivity(): android.app.Activity? = hostActivity
    var pages by mutableStateOf<List<PageState>>(emptyList())
        private set
    var title by mutableStateOf<CharSequence?>(null)
        private set
    private var transparent by mutableStateOf(false)
    private var overlay by mutableStateOf(false)
    var paused: Boolean = false
    private var dialogId = 0
    private var revision by mutableStateOf(0)
    private val radioSelections = HashMap<OptionCategory, OptionItem>()

    val isVisible: Boolean get() = pages.isNotEmpty()

    fun refresh() {
        revision++
    }

    override fun show(
        categories: List<OptionCategory>,
        title: CharSequence,
        isExpandable: Boolean,
        isTransparent: Boolean,
        isOverlay: Boolean,
        id: Int
    ) {
        this.transparent = isTransparent
        this.overlay = isOverlay
        dialogId = id
        val items = categories.filter { it.options != null }
        val flat = isExpandable && items.size == 1
        if (flat && items[0].type == OptionCategory.TYPE_SINGLE_BUTTON) {
            items[0].options?.firstOrNull()?.onSelect(true)
            if (pages.isEmpty()) finish()
            return
        }
        var path = presenter.titlePath
        if (path == null && pages.isEmpty()) path = DialogPageRequest.consume()
        val pageTitle = if (flat && items[0].title != null) items[0].title else title
        val list = if (flat && opensPage(items[0])) items[0] else null
        val page = PageState(pageTitle, items, list, false, path)
        pages = if (!flat && presenter.isReplaceEnabled && pages.isNotEmpty()) listOf(page) else pages + page
        radioSelections.clear()
        revision++
    }

    override fun finish() {
        pages = emptyList()
        title = null
        presenter.onFinish()
    }

    override fun goBack() {
        val current = pages.lastOrNull() ?: return finish()
        if (current.isOwn) {
            pages = pages.dropLast(1)
            revision++
        } else if (pages.size > 1) {
            pages = pages.dropLast(1)
            revision++
        } else {
            finish()
        }
    }

    override fun clearBackstack() {
        val firstPresenter = pages.indexOfFirst { !it.isOwn }.coerceAtLeast(0)
        pages = pages.drop(firstPresenter)
        revision++
    }

    override fun canGoBack(): Boolean = pages.count { !it.isOwn } > 1

    override fun isShown(): Boolean = isVisible

    override val isTransparent: Boolean get() = transparent
    override val isOverlay: Boolean get() = overlay
    override val isPaused: Boolean get() = paused
    override val isPage: Boolean get() = true
    override val viewId: Int get() = dialogId

    override fun refreshStates() {
        revision++
    }

    override fun isListShown(category: OptionCategory): Boolean = pages.lastOrNull()?.list === category || pages.lastOrNull()?.list === category

    fun currentRevision(): Int = revision
    fun isOpen(category: OptionCategory): Boolean = opensPage(category)
    fun listFor(category: OptionCategory): OptionCategory? = listPage(category)

    private fun opensPage(category: OptionCategory): Boolean = when (category.type) {
        OptionCategory.TYPE_RADIO_LIST,
        OptionCategory.TYPE_CHECKBOX_LIST,
        OptionCategory.TYPE_REORDER_LIST,
        OptionCategory.TYPE_STRING_LIST -> category.options != null && !isSingleOption(category)
        else -> false
    }

    private fun isSingleOption(category: OptionCategory): Boolean {
        val options = category.options ?: return true
        return options.size == 1 && options[0].isMenu()
    }

    private fun listPage(category: OptionCategory): OptionCategory = category

    fun openList(category: OptionCategory) {
        pages = pages + PageState(category.title, emptyList(), category, true, null)
        revision++
    }

    fun onChanged() {
        revision++
    }

    fun radioSelected(category: OptionCategory): OptionItem? =
        radioSelections[category] ?: category.options?.firstOrNull { it.isSelected() }

    fun selectRadio(category: OptionCategory, item: OptionItem) {
        radioSelections[category] = item
        item.onSelect(true)
        revision++
    }

    fun toggleItem(category: OptionCategory, item: OptionItem) {
        val items = category.options ?: return
        if (!item.isEnabled() || (item.getDisabledBy() != null && item.getDisabledBy()!!.isSelected())) return
        val selected = !item.isSelected()
        val radioGroup = item.getRadio()
        if (radioGroup != null) {
            for (other in radioGroup) {
                if (other !== item) other.onSelect(false)
            }
        }
        item.onSelect(selected)
        val all = item.getSelectAll()
        if (all != null) {
            for (other in all) other.onSelect(selected)
        } else {
            val selectAll = items.firstOrNull { it.getSelectAll()?.contains(item) == true }
            if (selectAll != null) {
                selectAll.setSelected(false)
            }
        }
        revision++
    }
}

@Composable
fun AppDialogHost(state: CoveNavigationState) {
    val context = LocalContext.current
    val presenter = remember { AppDialogEntryPoint.from(context) }
    val view = remember {
        ComposeDialogView(presenter, Utils.findActivity(context)).also { presenter.view = it }
    }
    DisposableEffect(view) {
        val handle = object : DestinationHandle {
            override fun onBackPressed(): Boolean {
                if (!view.isVisible) return false
                presenter.goBack()
                return true
            }
        }
        onDispose {
            if (state.dialogHandle === handle) state.dialogHandle = null
            if (!presenter.isReplacedView(view)) presenter.onViewDestroyed()
        }
    }
    val visible = view.isVisible
    if (visible) {
        state.dialogHandle = object : DestinationHandle {
            override fun onBackPressed(): Boolean {
                presenter.goBack()
                return true
            }
        }
        DialogPage(view)
    } else {
        state.dialogHandle = null
    }
}

@Composable
private fun DialogPage(view: ComposeDialogView) {
    val page = view.pages.lastOrNull() ?: return
    val revision = view.currentRevision()
    val titleText = dialogTitle(view, page)
    CoveTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (view.isTransparent) Color.Black.copy(alpha = 0.72f) else MaterialTheme.colorScheme.background)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 36.dp)) {
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val list = page.list
                if (list?.type == OptionCategory.TYPE_LONG_TEXT) {
                    val item = list.options?.firstOrNull()
                    Text(
                        text = (item?.getDescription() ?: item?.getTitle() ?: "").toString(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 24.dp)
                    )
                } else {
                    val rows = pageRows(view, page)
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(rows) { _, entry ->
                            DialogRow(view, page, entry, revision)
                        }
                    }
                }
            }
        }
    }
}

private sealed class RowEntry {
    data class ItemRow(
        val category: OptionCategory,
        val item: OptionItem,
        val role: RowRole,
        val opens: Boolean = false
    ) : RowEntry()
    data class MenuCategoryRow(
        val category: OptionCategory,
        val title: String,
        val summary: String?
    ) : RowEntry()
}

private enum class RowRole { CHECKBOX, RADIO, SWITCH, BUTTON, NOTE, LABEL, SEPARATOR, MENU, TEXT }

private fun dialogTitle(view: ComposeDialogView, page: PageState): String {
    val titles = ArrayList<String>()
    val basePath = page.path ?: view.pages.firstOrNull { it.path != null }?.path
    if (!basePath.isNullOrEmpty()) {
        titles.addAll(basePath.toString().split(" - ").map { it.sentenceCase() ?: it })
    }
    val title = page.title?.toString()?.trim()?.sentenceCase()
    if (!title.isNullOrEmpty() && titles.none { it.equals(title, true) }) {
        titles.add(title)
    }
    return titles.joinToString(" - ").ifEmpty { title ?: "" }
}

private fun pageRows(view: ComposeDialogView, page: PageState): List<RowEntry> {
    val list = page.list
    if (list != null) {
        return list.options.orEmpty().map { item ->
            when {
                item.isSeparator() -> RowEntry.ItemRow(list, item, RowRole.SEPARATOR)
                item.isLabel() -> RowEntry.ItemRow(list, item, RowRole.LABEL)
                item.isNote() -> RowEntry.ItemRow(list, item, RowRole.NOTE)
                item.isMenu() -> RowEntry.ItemRow(list, item, RowRole.MENU)
                item.getRadio() != null -> RowEntry.ItemRow(list, item, RowRole.RADIO)
                list.type == OptionCategory.TYPE_RADIO_LIST -> RowEntry.ItemRow(list, item, RowRole.RADIO)
                list.type == OptionCategory.TYPE_CHECKBOX_LIST && item.isToggle() -> RowEntry.ItemRow(list, item, RowRole.SWITCH)
                list.type == OptionCategory.TYPE_CHECKBOX_LIST -> RowEntry.ItemRow(list, item, RowRole.CHECKBOX)
                list.type == OptionCategory.TYPE_LONG_TEXT -> RowEntry.ItemRow(list, item, RowRole.TEXT)
                else -> RowEntry.ItemRow(list, item, RowRole.BUTTON)
            }
        }
    }

    val rows = ArrayList<RowEntry>()
    for (category in page.categories) {
        val items = category.options ?: continue
        when {
            view.isOpen(category) -> rows.add(
                RowEntry.MenuCategoryRow(category, categoryTitle(category), categorySummary(category))
            )
            category.type == OptionCategory.TYPE_SINGLE_SWITCH && items.isNotEmpty() -> {
                rows.add(RowEntry.ItemRow(category, items[0], RowRole.SWITCH))
            }
            category.type == OptionCategory.TYPE_SINGLE_BUTTON && items.isNotEmpty() -> {
                val item = items[0]
                rows.add(RowEntry.ItemRow(category, item, if (item.isNote()) RowRole.NOTE else if (item.isMenu()) RowRole.MENU else RowRole.BUTTON))
            }
            category.type == OptionCategory.TYPE_LONG_TEXT -> {
                items.forEach { rows.add(RowEntry.ItemRow(category, it, RowRole.TEXT)) }
            }
            else -> {
                items.forEach { item ->
                    when {
                        item.isSeparator() -> rows.add(RowEntry.ItemRow(category, item, RowRole.SEPARATOR))
                        item.isLabel() -> rows.add(RowEntry.ItemRow(category, item, RowRole.LABEL))
                        item.isNote() -> rows.add(RowEntry.ItemRow(category, item, RowRole.NOTE))
                        item.isMenu() -> rows.add(RowEntry.ItemRow(category, item, RowRole.MENU))
                        category.type == OptionCategory.TYPE_RADIO_LIST -> rows.add(RowEntry.ItemRow(category, item, RowRole.RADIO))
                        category.type == OptionCategory.TYPE_CHECKBOX_LIST && item.isToggle() -> rows.add(RowEntry.ItemRow(category, item, RowRole.SWITCH))
                        category.type == OptionCategory.TYPE_CHECKBOX_LIST -> rows.add(RowEntry.ItemRow(category, item, RowRole.CHECKBOX))
                        else -> rows.add(RowEntry.ItemRow(category, item, RowRole.BUTTON))
                    }
                }
            }
        }
    }
    return rows
}

private fun categoryTitle(category: OptionCategory): String =
    category.title?.toString()?.trim().orEmpty().ifEmpty { category.options?.firstOrNull()?.getTitle()?.toString().orEmpty() }.sentenceCase().orEmpty()

private fun categorySummary(category: OptionCategory): String? =
    category.options?.firstOrNull { it.isSelected() }?.getTitle()?.toString()
        ?: category.options?.firstOrNull()?.getDescription()?.toString()

@Composable
private fun DialogRow(view: ComposeDialogView, page: PageState, entry: RowEntry, revision: Int) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    val container = if (focused) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant

    when (entry) {
        is RowEntry.MenuCategoryRow -> {
            val derivedTitle = categoryTitle(entry.category)
            val derivedSummary = categorySummary(entry.category)
            DialogRowContent(
                title = derivedTitle,
                summary = derivedSummary,
                enabled = true,
                focusable = true,
                focused = focused,
                container = container,
                shape = shape,
                onFocused = { focused = it },
                onClick = { view.openList(entry.category) }
            )
        }
        is RowEntry.ItemRow -> {
            val item = entry.item
            val disabled = !item.isEnabled() || (item.getDisabledBy() != null && item.getDisabledBy()!!.isSelected())
            val title = item.getTitle()?.toString().orEmpty()
            val summary = item.getDescription()?.toString()
            val focusable = entry.role !in setOf(RowRole.NOTE, RowRole.LABEL, RowRole.SEPARATOR, RowRole.TEXT)
            val checked = when (entry.role) {
                RowRole.RADIO -> if (entry.category.type == OptionCategory.TYPE_RADIO_LIST) {
                    view.radioSelected(entry.category) === item
                } else item.isSelected()
                RowRole.CHECKBOX, RowRole.SWITCH -> item.isSelected()
                else -> false
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
                    .background(
                        color = if (focusable) container else Color.Transparent,
                        shape = shape
                    )
                    .then(if (focused) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
                    .then(
                        if (focusable) Modifier
                            .onFocusChanged { focused = it.isFocused }
                            .focusable(disabled.not())
                            .clickable(enabled = !disabled) {
                                when (entry.role) {
                                    RowRole.RADIO -> {
                                        if (entry.category.type == OptionCategory.TYPE_RADIO_LIST) {
                                            view.selectRadio(entry.category, item)
                                        } else {
                                            item.onSelect(true)
                                            view.onChanged()
                                        }
                                    }
                                    RowRole.CHECKBOX, RowRole.SWITCH -> view.toggleItem(entry.category, item)
                                    RowRole.MENU -> {
                                        item.onSelect(false)
                                        view.onChanged()
                                    }
                                    RowRole.BUTTON -> {
                                        item.onSelect(true)
                                        view.onChanged()
                                    }
                                    else -> Unit
                                }
                            } else Modifier
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (entry.role == RowRole.SEPARATOR) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)).padding(top = 1.dp))
                } else {
                    if (entry.role !in setOf(RowRole.NOTE, RowRole.LABEL, RowRole.TEXT)) {
                        when (entry.role) {
                            RowRole.SWITCH -> Switch(checked = checked, onCheckedChange = { view.toggleItem(entry.category, item) })
                            RowRole.RADIO, RowRole.CHECKBOX -> Text(if (checked) "◉" else if (entry.role == RowRole.RADIO) "○" else "☐", style = MaterialTheme.typography.titleMedium)
                            RowRole.MENU -> Text("›", style = MaterialTheme.typography.titleMedium)
                            else -> Text("▶", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        if (entry.role != RowRole.SEPARATOR) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (entry.role == RowRole.LABEL) FontWeight.Bold else FontWeight.Normal,
                                fontStyle = if (entry.role == RowRole.NOTE) FontStyle.Italic else FontStyle.Normal,
                                color = if (disabled) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f) else MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!summary.isNullOrEmpty()) {
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 2.dp),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogRowContent(
    title: String,
    summary: String?,
    enabled: Boolean,
    focusable: Boolean,
    focused: Boolean,
    container: Color,
    shape: RoundedCornerShape,
    onFocused: (Boolean) -> Unit,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .background(container, shape)
            .then(if (focused) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .onFocusChanged { onFocused(it.isFocused) }
            .focusable(enabled)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!summary.isNullOrEmpty()) {
                Text(text = summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Text("›", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
