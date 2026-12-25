@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.tv.material3.ExperimentalTvMaterial3Api::class
)

package com.campsite1191.cove.ui.browse

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon as TvIcon
import androidx.tv.material3.IconButton as TvIconButton
import androidx.tv.material3.IconButtonDefaults as TvIconButtonDefaults
import com.campsite1191.cove.R
import com.campsite1191.cove.config.settingssearch.SettingEntry
import com.campsite1191.cove.config.settingssearch.SettingsCatalog
import com.campsite1191.cove.config.settingssearch.SettingsSearch
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.di.SettingsSearchHistoryEntryPoint
import com.campsite1191.cove.model.SettingsGroup
import com.campsite1191.cove.model.SettingsItem
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.presenter.SettingsCardsPresenter
import com.campsite1191.cove.ui.components.CoveIcons
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.ExpressiveSegmentedRow
import com.campsite1191.cove.ui.components.sentenceCase
import com.campsite1191.cove.ui.dialogs.DialogPageRequest
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Settings page in Compose M3 Expressive: title, search pill with fuzzy catalog search & history,
 * segmented category list on the start side, and MaterialShapes.Cookie9Sided preview card on the end side.
 */
@SuppressLint("ViewConstructor")
class SettingsView(context: Context, title: CharSequence) :
    FrameLayout(context),
    Section {
    private val titleText = title.sentenceCase()?.toString() ?: ""
    private var items by mutableStateOf<List<SettingsItem>>(emptyList())
    private var lastIndex by mutableIntStateOf(0)
    private var focusRequestGen by mutableIntStateOf(0)
    private val offsetTop = resources.getDimensionPixelSize(R.dimen.first_shelf_y)

    init {
        val composeView = ComposeView(context).apply {
            setContent {
                CoveTheme {
                    SettingsSectionContent(
                        title = titleText,
                        items = items,
                        selectedIndex = lastIndex,
                        focusRequestGen = focusRequestGen,
                        onSelectedIndexChanged = { lastIndex = it },
                        onOpenItem = { openItem(it) }
                    )
                }
            }
        }
        addView(composeView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val height = MeasureSpec.getSize(heightMeasureSpec) + offsetTop
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
    }

    fun update(group: SettingsGroup?) {
        val groupItems = group?.items ?: return
        items = groupItems.toList()
        if (lastIndex >= items.size) {
            lastIndex = (items.size - 1).coerceAtLeast(0)
        }
    }

    private fun openItem(item: SettingsItem) {
        val onClick = item.onClick ?: return
        val dialogPresenter = AppDialogEntryPoint.from(context)
        dialogPresenter.enableNestedTitles(true)
        val path = SettingsCardsPresenter.getPath(context, emptyList(), item.title)
        dialogPresenter.titlePath = path
        try {
            DialogPageRequest.requestPage(path)
            onClick.run()
        } finally {
            dialogPresenter.enableNestedTitles(false)
            dialogPresenter.titlePath = null
        }
    }

    override val view: View get() = this

    override fun update(group: VideoGroup?) = Unit

    override fun clear() {
        items = emptyList()
    }

    override fun isEmpty(): Boolean = items.isEmpty()

    override val positionValue: Int get() = lastIndex

    override fun updatePosition(index: Int) {
        lastIndex = index.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        focusRequestGen++
    }

    override fun selectItem(item: Video?) = Unit

    override fun focusContent(): Boolean {
        if (items.isEmpty()) return false
        focusRequestGen++
        return true
    }
}

@Composable
private fun SettingsSectionContent(
    title: String,
    items: List<SettingsItem>,
    selectedIndex: Int,
    focusRequestGen: Int,
    onSelectedIndexChanged: (Int) -> Unit,
    onOpenItem: (SettingsItem) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val resources = LocalResources.current
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    val contentOffset = with(density) { -resources.getDimension(R.dimen.first_shelf_y).toDp() }
    val startPad = with(density) { resources.getDimension(R.dimen.settings_title_x).toDp() }
    val topPad = with(density) { resources.getDimension(R.dimen.settings_title_top).toDp() }

    var searchQuery by remember { mutableStateOf("") }
    var showHistory by remember { mutableStateOf(false) }
    val searchHistory = remember(context) { SettingsSearchHistoryEntryPoint.from(context) }
    val catalog = remember(context) { SettingsCatalog.get(context) }
    val searchResults: List<SettingEntry> = remember(searchQuery, catalog) {
        if (searchQuery.isBlank()) emptyList() else SettingsSearch.find(catalog.entries, searchQuery, 20)
    }
    val historyItems: List<String> = remember(showHistory, searchQuery) {
        if (showHistory && searchQuery.isBlank()) searchHistory.get() else emptyList()
    }

    val searchFieldRequester = remember { FocusRequester() }
    val firstResultRequester = remember { FocusRequester() }
    val itemRequesters = remember(items.size) { List(items.size) { FocusRequester() } }

    LaunchedEffect(focusRequestGen) {
        if (focusRequestGen <= 0 || items.isEmpty()) return@LaunchedEffect
        val target = itemRequesters.getOrNull(selectedIndex.coerceIn(0, items.lastIndex)) ?: return@LaunchedEffect
        repeat(15) {
            withFrameNanos { }
            try {
                if (target.requestFocus()) return@LaunchedEffect
            } catch (_: IllegalStateException) {
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .offset(y = contentOffset)
            .padding(start = startPad, end = 48.dp, top = topPad)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMediumEmphasized,
            color = colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(12.dp))

        SettingsSearchRow(
            query = searchQuery,
            onQueryChanged = {
                searchQuery = it
                if (it.isNotEmpty()) showHistory = false
            },
            onToggleHistory = {
                if (searchQuery.isBlank()) showHistory = !showHistory
            },
            requester = searchFieldRequester,
            onDown = {
                val target = when {
                    searchQuery.isNotBlank() && searchResults.isNotEmpty() -> firstResultRequester
                    showHistory && historyItems.isNotEmpty() -> firstResultRequester
                    else -> itemRequesters.getOrNull(selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
                }
                try {
                    target?.requestFocus()
                } catch (_: IllegalStateException) {
                }
            }
        )

        Spacer(Modifier.height(16.dp))

        when {
            searchQuery.isNotBlank() -> {
                if (searchResults.isEmpty()) {
                    Text(
                        text = stringResource(R.string.search_no_results),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        contentPadding = PaddingValues(bottom = 36.dp)
                    ) {
                        itemsIndexed(searchResults) { index, entry ->
                            ExpressiveSegmentedRow(
                                title = entry.title ?: "",
                                summary = entry.path.takeIf { it.isNotEmpty() }?.joinToString(" • "),
                                indexInGroup = index,
                                groupSize = searchResults.size,
                                focusRequester = if (index == 0) firstResultRequester else null,
                                modifier = Modifier.onPreviewKeyEvent { event ->
                                    if (index == 0 && event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp) {
                                        try { searchFieldRequester.requestFocus() } catch (_: IllegalStateException) { }
                                        true
                                    } else {
                                        false
                                    }
                                },
                                onClick = {
                                    searchHistory.add(searchQuery.trim())
                                    DialogPageRequest.requestPage()
                                    SettingsCatalog.open(context, entry)
                                }
                            )
                        }
                    }
                }
            }

            showHistory && historyItems.isNotEmpty() -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    contentPadding = PaddingValues(bottom = 36.dp)
                ) {
                    itemsIndexed(historyItems) { index, historyQuery ->
                        ExpressiveSegmentedRow(
                            title = historyQuery,
                            indexInGroup = index,
                            groupSize = historyItems.size,
                            focusRequester = if (index == 0) firstResultRequester else null,
                            modifier = Modifier.onPreviewKeyEvent { event ->
                                if (index == 0 && event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp) {
                                    try { searchFieldRequester.requestFocus() } catch (_: IllegalStateException) { }
                                    true
                                } else {
                                    false
                                }
                            },
                            onClick = {
                                showHistory = false
                                searchQuery = historyQuery
                            }
                        )
                    }
                }
            }

            else -> {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(32.dp)
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        contentPadding = PaddingValues(bottom = 36.dp)
                    ) {
                        itemsIndexed(items) { index, item ->
                            val icon = CoveIcons.forSettings(item.imageResId).let { if (it == 0) item.imageResId else it }
                            ExpressiveSegmentedRow(
                                title = item.title.sentenceCase() ?: item.title,
                                indexInGroup = index,
                                groupSize = items.size,
                                selected = index == selectedIndex,
                                focusRequester = itemRequesters[index],
                                modifier = Modifier.onPreviewKeyEvent { event ->
                                    if (index == 0 && event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp) {
                                        try { searchFieldRequester.requestFocus() } catch (_: IllegalStateException) { }
                                        true
                                    } else {
                                        false
                                    }
                                },
                                onFocused = { if (it) onSelectedIndexChanged(index) },
                                onClick = { onOpenItem(item) },
                                leadingContent = if (icon > 0) {
                                    { focused ->
                                        Icon(
                                            painter = painterResource(icon),
                                            contentDescription = null,
                                            tint = if (focused) colorScheme.inverseOnSurface else colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                } else {
                                    null
                                }
                            )
                        }
                    }

                    val focusedItem = items.getOrNull(selectedIndex)
                    Surface(
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight()
                            .padding(bottom = 36.dp),
                        shape = MaterialTheme.shapes.extraLarge,
                        color = colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, colorScheme.outlineVariant)
                    ) {
                        AnimatedContent(
                            targetState = focusedItem,
                            transitionSpec = {
                                (fadeIn(motionScheme.fastEffectsSpec()) + scaleIn(initialScale = 0.94f, animationSpec = motionScheme.fastSpatialSpec())) togetherWith
                                    fadeOut(motionScheme.fastEffectsSpec())
                            },
                            label = "settingsSectionPreview"
                        ) { item ->
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(36.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (item != null) {
                                    val icon = CoveIcons.forSettings(item.imageResId).let { if (it == 0) item.imageResId else it }
                                    if (icon > 0) {
                                        Surface(
                                            shape = MaterialShapes.Cookie9Sided.toShape(),
                                            color = colorScheme.primaryContainer,
                                            contentColor = colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(128.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    painter = painterResource(icon),
                                                    contentDescription = null,
                                                    tint = colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(56.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = item.title.sentenceCase() ?: item.title,
                                        style = MaterialTheme.typography.headlineSmallEmphasized,
                                        modifier = Modifier.padding(top = 24.dp),
                                        color = colorScheme.onSurface,
                                        textAlign = TextAlign.Center
                                    )
                                    val description = item.description
                                    if (!description.isNullOrEmpty()) {
                                        Text(
                                            text = description,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(top = 10.dp),
                                            color = colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSearchRow(
    query: String,
    onQueryChanged: (String) -> Unit,
    onToggleHistory: () -> Unit,
    requester: FocusRequester,
    onDown: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    val fieldState = rememberTextFieldState(query)
    var focused by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        if (fieldState.text.toString() != query) {
            fieldState.setTextAndPlaceCursorAtEnd(query)
        }
    }

    LaunchedEffect(fieldState) {
        snapshotFlow { fieldState.text.toString() }.distinctUntilChanged().collect { text ->
            if (text != query) {
                onQueryChanged(text)
            }
        }
    }

    val bg by animateColorAsState(
        targetValue = if (focused) colorScheme.inverseSurface else colorScheme.surfaceContainerHigh,
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "settingsSearchBg"
    )
    val fg by animateColorAsState(
        targetValue = if (focused) colorScheme.inverseOnSurface else colorScheme.onSurface,
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "settingsSearchFg"
    )
    val hint by animateColorAsState(
        targetValue = if (focused) colorScheme.inverseOnSurface.copy(alpha = 0.55f) else colorScheme.onSurfaceVariant,
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "settingsSearchHint"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TextField(
            state = fieldState,
            modifier = Modifier
                .width(340.dp)
                .height(38.dp)
                .focusRequester(requester)
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                        onDown()
                        true
                    } else {
                        false
                    }
                },
            textStyle = MaterialTheme.typography.titleMediumEmphasized.copy(color = fg),
            placeholder = if (query.isEmpty()) {
                {
                    Text(
                        text = stringResource(R.string.settings_search),
                        style = MaterialTheme.typography.titleMedium,
                        color = hint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            lineLimits = TextFieldLineLimits.SingleLine,
            shape = MaterialTheme.shapes.extraLargeIncreased,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = bg,
                unfocusedContainerColor = bg,
                focusedTextColor = fg,
                unfocusedTextColor = fg,
                focusedPlaceholderColor = hint,
                unfocusedPlaceholderColor = hint,
                cursorColor = colorScheme.primary,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent
            ),
            contentPadding = PaddingValues(horizontal = 16.dp)
        )

        TvIconButton(
            onClick = onToggleHistory,
            modifier = Modifier
                .size(38.dp)
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                        onDown()
                        true
                    } else {
                        false
                    }
                },
            shape = TvIconButtonDefaults.shape(shape = CircleShape),
            colors = TvIconButtonDefaults.colors(
                containerColor = colorScheme.surfaceContainerHigh,
                contentColor = colorScheme.onSurfaceVariant,
                focusedContainerColor = colorScheme.inverseSurface,
                focusedContentColor = colorScheme.inverseOnSurface
            ),
            scale = TvIconButtonDefaults.scale(focusedScale = 1.06f)
        ) {
            TvIcon(
                painter = painterResource(R.drawable.ic_history),
                contentDescription = stringResource(R.string.search_recent_searches),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
