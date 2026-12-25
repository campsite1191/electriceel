@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.campsite1191.cove.ui.dialogs

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.campsite1191.cove.R
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.playback.models.ui.OptionCategory
import com.campsite1191.cove.playback.models.ui.OptionItem
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.ExpressiveSegmentedRow
import com.campsite1191.cove.ui.components.SegmentedPosition
import com.campsite1191.cove.ui.components.partitionSegmentedGroups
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
class ComposeDialogView(private val presenter: com.campsite1191.cove.presenter.AppDialogPresenter, override val hostActivity: android.app.Activity?) : AppDialogView, HostActivityView {
    var pages by mutableStateOf<List<PageState>>(emptyList())
        private set
    var title by mutableStateOf<CharSequence?>(null)
        private set
    private var transparent by mutableStateOf(false)
    private var overlay by mutableStateOf(false)
    var paused: Boolean = false
    private var dialogId = 0
    private var revision by mutableIntStateOf(0)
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
        if (!item.isEnabled() || (item.disabledBy != null && requireNotNull(item.disabledBy).isSelected())) return
        val selected = !item.isSelected()
        val radioGroup = item.radio
        if (radioGroup != null) {
            for (other in radioGroup) {
                if (other !== item) other.onSelect(false)
            }
        }
        item.onSelect(selected)
        val all = item.selectAll
        if (all != null) {
            for (other in all) other.onSelect(selected)
        } else {
            val selectAll = items.firstOrNull { it.selectAll?.contains(item) == true }
            if (selectAll != null) {
                selectAll.updateSelected(false)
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
    val fullTitle = dialogTitle(view, page)
    val parts = fullTitle.split(" - ").filter { it.isNotBlank() }
    val leafTitle = parts.lastOrNull() ?: fullTitle
    val breadcrumb = if (parts.size > 1) parts.dropLast(1).joinToString(" • ") else null
    val isCompactPlaybackNotice = isCompactPlaybackNotice(view, page)
    val actionTitle = page.categories.singleOrNull()?.options?.singleOrNull()?.titleProp?.toString()?.trim()
    val showTitle = fullTitle.isNotBlank() &&
        (!isCompactPlaybackNotice || !fullTitle.trim().equals(actionTitle, ignoreCase = true))
    val isSideSheet = !isCompactPlaybackNotice && (view.isOverlay || view.isTransparent)

    CoveTheme {
        val colorScheme = MaterialTheme.colorScheme
        val motionScheme = MaterialTheme.motionScheme
        var shown by remember { mutableStateOf(false) }
        val scrimAlpha by animateFloatAsState(
            targetValue = if (shown && !view.isTransparent) 0.72f else 0f,
            animationSpec = motionScheme.defaultEffectsSpec(),
            label = "dialogScrimAlpha"
        )
        val sheetAlpha by animateFloatAsState(
            targetValue = if (shown) 1f else 0f,
            animationSpec = motionScheme.defaultEffectsSpec(),
            label = "dialogSheetAlpha"
        )
        val sheetScale by animateFloatAsState(
            targetValue = if (shown) 1f else 0.94f,
            animationSpec = motionScheme.defaultSpatialSpec(),
            label = "dialogSheetScale"
        )

        LaunchedEffect(Unit) {
            shown = true
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .onPreviewKeyEvent { event ->
                    if (!view.isOverlay || event.type != KeyEventType.KeyDown) {
                        false
                    } else {
                        when (event.key) {
                            Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight -> {
                                view.finish()
                                true
                            }
                            else -> false
                        }
                    }
                }
                .background(colorScheme.scrim.copy(alpha = scrimAlpha))
                .padding(24.dp)
        ) {
            val sheetModifier = when {
                isCompactPlaybackNotice -> Modifier
                    .align(Alignment.TopEnd)
                    .width(minOf(480.dp, maxWidth * 0.5f))
                    .heightIn(max = 180.dp)
                isSideSheet -> Modifier
                    .align(Alignment.CenterEnd)
                    .width(minOf(560.dp, maxWidth * 0.62f))
                    .fillMaxHeight()
                else -> Modifier
                    .align(Alignment.Center)
                    .width(minOf(760.dp, maxWidth * 0.82f))
                    .heightIn(max = maxHeight * 0.9f)
            }

            Surface(
                modifier = sheetModifier.graphicsLayer {
                    alpha = sheetAlpha
                    if (!isSideSheet) {
                        scaleX = sheetScale
                        scaleY = sheetScale
                    }
                },
                shape = MaterialTheme.shapes.extraLarge,
                color = colorScheme.surfaceContainerLow,
                contentColor = colorScheme.onSurface,
                border = BorderStroke(1.dp, colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = if (isCompactPlaybackNotice) 16.dp else 28.dp,
                        vertical = if (isCompactPlaybackNotice) 12.dp else 24.dp
                    )
                ) {
                    if (showTitle) {
                        if (!breadcrumb.isNullOrEmpty()) {
                            Text(
                                text = breadcrumb,
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                        Text(
                            text = leafTitle,
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                            color = colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val list = page.list
                    if (list?.type == OptionCategory.TYPE_LONG_TEXT) {
                        val item = list.options?.firstOrNull()
                        Text(
                            text = (item?.description ?: item?.titleProp ?: "").toString(),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 18.dp)
                        )
                    } else {
                        val rows = pageRows(view, page)
                        val segments = remember(rows) {
                            partitionSegmentedGroups(rows) { entry ->
                                entry is RowEntry.ItemRow && entry.role in setOf(RowRole.SEPARATOR, RowRole.LABEL, RowRole.NOTE, RowRole.TEXT)
                            }
                        }
                        val initialIndex = remember(rows, revision) {
                            rows.indexOfFirst { entry ->
                                entry is RowEntry.MenuCategoryRow || (entry is RowEntry.ItemRow && entry.role !in setOf(RowRole.SEPARATOR, RowRole.LABEL, RowRole.NOTE, RowRole.TEXT) && entry.item.isSelected())
                            }.takeIf { it >= 0 } ?: rows.indexOfFirst { entry ->
                                entry is RowEntry.MenuCategoryRow || (entry is RowEntry.ItemRow && entry.role !in setOf(RowRole.SEPARATOR, RowRole.LABEL, RowRole.NOTE, RowRole.TEXT))
                            }
                        }
                        val initialRequester = remember(page) { FocusRequester() }
                        var initialFocused by remember(page) { mutableStateOf(false) }

                        LaunchedEffect(page, initialIndex) {
                            if (initialIndex < 0) return@LaunchedEffect
                            repeat(20) {
                                withFrameNanos { }
                                if (initialFocused) return@LaunchedEffect
                                try {
                                    initialRequester.requestFocus()
                                } catch (_: IllegalStateException) {
                                }
                            }
                        }

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = if (isCompactPlaybackNotice) 0.dp else 18.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            itemsIndexed(rows) { index, entry ->
                                DialogRow(
                                    view = view,
                                    entry = entry,
                                    segment = segments[index],
                                    revision = revision,
                                    requester = if (index == initialIndex) initialRequester else null,
                                    onFocused = if (index == initialIndex) { { if (it) initialFocused = true } } else null
                                )
                            }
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

/** A single transparent playback action is a notification, not a full-height settings sheet. */
private fun isCompactPlaybackNotice(view: ComposeDialogView, page: PageState): Boolean =
    view.isTransparent && view.isOverlay && page.list == null &&
        page.categories.singleOrNull()?.let { category ->
            category.type == OptionCategory.TYPE_SINGLE_BUTTON && category.options?.size == 1
        } == true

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
                item.radio != null -> RowEntry.ItemRow(list, item, RowRole.RADIO)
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
    category.title?.toString()?.trim().orEmpty().ifEmpty { category.options?.firstOrNull()?.titleProp?.toString().orEmpty() }.sentenceCase().orEmpty()

private fun categorySummary(category: OptionCategory): String? =
    category.options?.firstOrNull { it.isSelected() }?.titleProp?.toString()
        ?: category.options?.firstOrNull()?.description?.toString()

@Composable
private fun DialogRow(
    view: ComposeDialogView,
    entry: RowEntry,
    segment: SegmentedPosition?,
    revision: Int,
    requester: FocusRequester? = null,
    onFocused: ((Boolean) -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val pos = segment ?: SegmentedPosition(0, 1)

    when (entry) {
        is RowEntry.MenuCategoryRow -> {
            val derivedTitle = categoryTitle(entry.category)
            val derivedSummary = categorySummary(entry.category)
            ExpressiveSegmentedRow(
                title = derivedTitle,
                summary = derivedSummary,
                indexInGroup = pos.indexInGroup,
                groupSize = pos.groupSize,
                focusRequester = requester,
                onFocused = onFocused,
                onClick = { view.openList(entry.category) },
                trailingContent = { focused ->
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_right),
                        contentDescription = null,
                        tint = if (focused) colorScheme.inverseOnSurface else colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            )
        }

        is RowEntry.ItemRow -> {
            val item = entry.item
            val disabled = !item.isEnabled() || (item.disabledBy != null && requireNotNull(item.disabledBy).isSelected())
            val title = item.titleProp?.toString().orEmpty()
            val summary = item.description?.toString()
            val checked = remember(revision, entry.role, item) {
                when (entry.role) {
                    RowRole.RADIO -> if (entry.category.type == OptionCategory.TYPE_RADIO_LIST) {
                        view.radioSelected(entry.category) === item
                    } else {
                        item.isSelected()
                    }
                    RowRole.CHECKBOX, RowRole.SWITCH -> item.isSelected()
                    else -> false
                }
            }

            when (entry.role) {
                RowRole.SEPARATOR -> {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = colorScheme.outlineVariant.copy(alpha = 0.55f)
                    )
                }

                RowRole.LABEL -> {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        color = colorScheme.primary,
                        modifier = Modifier.padding(start = 6.dp, top = 12.dp, bottom = 4.dp)
                    )
                }

                RowRole.NOTE, RowRole.TEXT -> {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                        if (title.isNotEmpty()) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = if (entry.role == RowRole.NOTE) FontStyle.Italic else FontStyle.Normal,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                        if (!summary.isNullOrEmpty()) {
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                }

                else -> {
                    ExpressiveSegmentedRow(
                        title = title,
                        summary = summary,
                        indexInGroup = pos.indexInGroup,
                        groupSize = pos.groupSize,
                        selected = checked,
                        enabled = !disabled,
                        focusRequester = requester,
                        onFocused = onFocused,
                        onClick = {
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
                        },
                        leadingContent = when (entry.role) {
                            RowRole.RADIO -> { focused ->
                                RadioButton(
                                    selected = checked,
                                    onClick = null,
                                    enabled = !disabled,
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = if (focused) colorScheme.inverseOnSurface else colorScheme.primary,
                                        unselectedColor = if (focused) colorScheme.inverseOnSurface.copy(alpha = 0.7f) else colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                            RowRole.CHECKBOX -> { focused ->
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = null,
                                    enabled = !disabled,
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = if (focused) colorScheme.inverseOnSurface else colorScheme.primary,
                                        uncheckedColor = if (focused) colorScheme.inverseOnSurface.copy(alpha = 0.7f) else colorScheme.onSurfaceVariant,
                                        checkmarkColor = if (focused) colorScheme.inverseSurface else colorScheme.onPrimary
                                    )
                                )
                            }
                            else -> null
                        },
                        trailingContent = when (entry.role) {
                            RowRole.SWITCH -> { focused ->
                                Switch(
                                    checked = checked,
                                    onCheckedChange = null,
                                    enabled = !disabled,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = if (focused) colorScheme.inverseSurface else colorScheme.onPrimary,
                                        checkedTrackColor = if (focused) colorScheme.inverseOnSurface else colorScheme.primary,
                                        uncheckedThumbColor = if (focused) colorScheme.inverseOnSurface else colorScheme.outline,
                                        uncheckedTrackColor = if (focused) colorScheme.inverseOnSurface.copy(alpha = 0.25f) else colorScheme.surfaceContainerHighest
                                    )
                                )
                            }
                            RowRole.MENU -> { focused ->
                                Icon(
                                    painter = painterResource(R.drawable.ic_chevron_right),
                                    contentDescription = null,
                                    tint = if (focused) colorScheme.inverseOnSurface else colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            else -> null
                        }
                    )
                }
            }
        }
    }
}
