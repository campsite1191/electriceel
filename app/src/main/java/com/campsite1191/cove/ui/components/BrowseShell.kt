@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.campsite1191.cove.ui.components

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.focus.focusProperties
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.campsite1191.cove.R
import com.campsite1191.cove.R as CommonR
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.ui.components.CoveIcons
import com.campsite1191.cove.ui.components.sentenceCase
import com.campsite1191.cove.ui.widgets.time.CornerClocksUpdater
import com.campsite1191.cove.ui.widgets.time.TitleClocks
import kotlinx.coroutines.delay

private const val FOCUSED_CONTROL_SCALE = 1.06f

data class ShellSection(val id: Int, val title: String)

/**
 * State of the Compose Cove shell, updated by the host (BrowseController or SearchViewHost)
 * as its sections, Search state and top-bar buttons change.
 */
class ShellState {
    var sections by mutableStateOf<List<ShellSection>>(emptyList())
    var selectedId by mutableIntStateOf(-1)
    var activeShelfTitle by mutableStateOf<String?>(null)
    var accountName by mutableStateOf("")
    var accountVisible by mutableStateOf(true)
    var searchGroupVisible by mutableStateOf(true)
    var searchEnabled by mutableStateOf(true)
    var channelsFilterVisible by mutableStateOf(false)
    var channelsFilterActive by mutableStateOf(false)
    var showClock by mutableStateOf(false)
    var quickToggleVisible by mutableStateOf(false)
    var quickToggleDescription by mutableStateOf("")
    var backgroundVideoTitle by mutableStateOf<String?>(null)
    var kindToggleVisible by mutableStateOf(false)
    var kindToggleShorts by mutableStateOf(false)

    /** The Search destination is the one shown: its rail entry is selected and content edges go to its field. */
    var searchActive by mutableStateOf(false)
    var ambientColor by mutableStateOf(Color.Transparent)
}

/**
 * Callbacks from the shell to its host (BrowseController or SearchViewHost).
 */
interface ShellHost {
    fun onSectionFocused(sectionId: Int)
    fun onSectionClicked(sectionId: Int)
    fun onSectionLongPressed(sectionId: Int)
    fun onAccountClicked()
    fun onAccountLongClicked()
    fun onSearchClicked()
    fun onChannelsFilterClicked() {}
    fun onQuickToggleClicked()
    fun onBackgroundVideoClicked()
    fun onKindToggleClicked()
    fun onExpandChanged(fraction: Float)
    fun onFocusContent()

    /**
     * Focus returns to the Search field (the Search top bar slot); Browse hosts keep [onFocusContent].
     */
    fun onSearchFieldFocusRequested() {
        onFocusContent()
    }
}

/**
 * Imperative hooks of the shell for the View layer: focus the rail/selected section and the
 * top bar, and tell whether the rail has the focus.
 */
class ShellController {
    internal val sectionRequesters = mutableMapOf<Int, FocusRequester>()
    internal var topBarRequester: FocusRequester? = null
    internal var contentRequester: FocusRequester? = null
    internal var searchRequester: FocusRequester? = null
    internal var railFocused = false

    fun focusSelected(sectionId: Int) {
        val requester = sectionRequesters[sectionId] ?: sectionRequesters.values.firstOrNull() ?: return
        try {
            requester.requestFocus()
        } catch (e: IllegalStateException) {
            // Not attached yet
        }
    }

    /**
     * The Search entry of the rail.
     */
    fun focusSearch() {
        try {
            searchRequester?.requestFocus()
        } catch (e: IllegalStateException) {
            // Not attached yet
        }
    }

    fun focusTopBar() {
        try {
            topBarRequester?.requestFocus()
        } catch (e: IllegalStateException) {
            // Not attached yet
        }
    }

    fun focusContent() {
        try {
            contentRequester?.requestFocus()
        } catch (e: IllegalStateException) {
            // Not attached yet
        }
    }

    fun isRailFocused(): Boolean = railFocused
}

@Composable
fun rememberShellController(): ShellController = remember { ShellController() }

/**
 * The Cove browse shell in Material 3 Expressive: the navigation rail at the start (the end in RTL),
 * the top bar, and the content under them. Sizes follow the Cove skin's tokens; colors, shapes,
 * typography and motion come from the Material 3 Expressive theme.
 */
@Composable
fun BrowseShell(
    controller: ShellController,
    state: ShellState,
    host: ShellHost,
    clock: @Composable () -> Unit = {},
    content: (@Composable BoxScope.() -> Unit)? = null,
    leadingTopBar: (@Composable () -> Unit)? = null,
    requestContentFocus: Boolean = true,
    handleContentEdgeKeys: Boolean = true
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val motionScheme = MaterialTheme.motionScheme

    // Which rail entry has focus: null while the focus is in the content or the top bar
    var focusedRailKey by remember { mutableStateOf<String?>(null) }
    val animatedExpandFraction by animateFloatAsState(
        targetValue = if (focusedRailKey != null) 1f else 0f,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "railExpand"
    )
    val expandFraction = animatedExpandFraction.coerceIn(0f, 1f)

    LaunchedEffect(focusedRailKey) {
        controller.railFocused = focusedRailKey != null
    }

    LaunchedEffect(expandFraction) {
        host.onExpandChanged(expandFraction)
    }

    // Debounced section change of the rail: 300 ms after focus lands on a section (see NavRail)
    LaunchedEffect(focusedRailKey) {
        val key = focusedRailKey ?: return@LaunchedEffect
        delay(300)

        if (key == "account") {
            val top = state.sections.firstOrNull()
            if (top != null && top.id != state.selectedId) {
                host.onSectionFocused(top.id)
            }
        } else if (key.startsWith("s:")) {
            val sectionId = key.substringAfter("s:").toIntOrNull() ?: return@LaunchedEffect
            if (sectionId != state.selectedId) {
                host.onSectionFocused(sectionId)
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .then(if (content != null) Modifier.ambientBackdropGlow(state.ambientColor) else Modifier)
    ) {
        val shift = Tokens.Rail.expandShift.value * density * expandFraction
        val signedShift = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -shift else shift

        if (content != null) {
            val contentRequester = remember { FocusRequester() }

            LaunchedEffect(Unit) {
                controller.contentRequester = contentRequester
                if (requestContentFocus) {
                    contentRequester.requestFocus()
                }
            }

            Box(
                Modifier
                    .fillMaxSize()
                    .padding(top = Tokens.TopBar.contentTop)
                    .graphicsLayer { translationX = signedShift }
                    .focusRequester(contentRequester)
                    .then(
                        if (handleContentEdgeKeys) {
                            Modifier.onKeyEvent { event ->
                                if (event.type != KeyEventType.KeyDown) {
                                    return@onKeyEvent false
                                }

                                when (event.key) {
                                    Key.DirectionLeft -> {
                                        if (state.searchActive) {
                                            controller.focusSearch()
                                        } else {
                                            controller.focusSelected(state.selectedId)
                                        }
                                        true
                                    }

                                    Key.DirectionUp -> {
                                        if (state.searchActive) {
                                            host.onSearchFieldFocusRequested()
                                        } else if (state.searchGroupVisible &&
                                            (state.kindToggleVisible || state.channelsFilterVisible || state.quickToggleVisible ||
                                                state.backgroundVideoTitle != null)
                                        ) {
                                            controller.focusTopBar()
                                        }
                                        true
                                    }

                                    else -> false
                                }
                            }
                        } else {
                            Modifier
                        }
                    )
                    .then(if (requestContentFocus) Modifier.focusable() else Modifier)
            ) {
                content()
            }
        }

        TopBar(
            context = context,
            state = state,
            controller = controller,
            host = host,
            clock = clock,
            expandFraction = expandFraction,
            leadingTopBar = leadingTopBar
        )

        Rail(
            context = context,
            controller = controller,
            state = state,
            host = host,
            expandFraction = expandFraction,
            focusedKey = focusedRailKey,
            onFocusedKey = { focusedRailKey = it }
        )
    }
}

@Composable
private fun TopBar(
    context: Context,
    state: ShellState,
    controller: ShellController,
    host: ShellHost,
    clock: @Composable () -> Unit,
    expandFraction: Float,
    leadingTopBar: (@Composable () -> Unit)?
) {
    val firstRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        controller.topBarRequester = firstRequester
    }

    // The first shown control takes the focus of the up key from the content
    val kindVisible = state.kindToggleVisible
    val filterVisible = state.channelsFilterVisible
    val quickVisible = state.quickToggleVisible
    val backgroundTitle = state.backgroundVideoTitle
    val kindFirst = kindVisible
    val filterFirst = !kindVisible && filterVisible
    val quickFirst = !kindVisible && !filterVisible && quickVisible
    val backgroundFirst = !kindVisible && !filterVisible && !quickVisible && backgroundTitle != null
    val selectedTitle = state.activeShelfTitle
        ?.takeIf { it.isNotEmpty() }
        ?.sentenceCase()
        ?: state.sections.firstOrNull { it.id == state.selectedId }?.title?.sentenceCase()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                top = Tokens.TopBar.top,
                start = Tokens.TopBar.start + Tokens.Rail.expandShift * expandFraction,
                end = Tokens.TopBar.end
            )
            .heightIn(min = Tokens.TopBar.barHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Tokens.Control.gap)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .alpha(if (state.searchGroupVisible) 1f else 0f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Tokens.Control.gap)
        ) {
            if (leadingTopBar != null) {
                leadingTopBar()
            } else {
                val motionScheme = MaterialTheme.motionScheme
                AnimatedContent(
                    targetState = selectedTitle,
                    modifier = Modifier.weight(1f, fill = false),
                    transitionSpec = {
                        (fadeIn(motionScheme.fastEffectsSpec()) + slideInVertically(motionScheme.fastSpatialSpec()) { it / 3 }) togetherWith
                            (fadeOut(motionScheme.fastEffectsSpec()) + slideOutVertically(motionScheme.fastSpatialSpec()) { -it / 3 })
                    },
                    label = "topBarTitle"
                ) { title ->
                    if (!title.isNullOrEmpty()) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (kindVisible) {
                    TopBarCircle(
                        iconRes = if (state.kindToggleShorts) R.drawable.ic_shorts else R.drawable.ic_smart_display,
                        description = context.getString(if (state.kindToggleShorts) CommonR.string.header_shorts else CommonR.string.context_menu_videos),
                        enabled = state.searchGroupVisible,
                        onClick = host::onKindToggleClicked,
                        onDown = host::onFocusContent,
                        requester = firstRequester.takeIf { kindFirst }
                    )
                }

                if (filterVisible) {
                    TopBarCircle(
                        iconRes = R.drawable.ic_search,
                        description = context.getString(CommonR.string.search_box_channels),
                        enabled = state.searchGroupVisible,
                        active = state.channelsFilterActive,
                        onClick = host::onChannelsFilterClicked,
                        onDown = host::onFocusContent,
                        requester = firstRequester.takeIf { filterFirst }
                    )
                }

                if (quickVisible) {
                    TopBarCircle(
                        iconRes = R.drawable.browse_title_quick_toggles,
                        description = state.quickToggleDescription,
                        enabled = state.searchGroupVisible,
                        onClick = host::onQuickToggleClicked,
                        onDown = host::onFocusContent,
                        requester = firstRequester.takeIf { quickFirst }
                    )
                }

                if (backgroundTitle != null) {
                    BackgroundVideoPill(
                        title = backgroundTitle,
                        enabled = state.searchGroupVisible,
                        onClick = host::onBackgroundVideoClicked,
                        onDown = host::onFocusContent,
                        requester = firstRequester.takeIf { backgroundFirst }
                    )
                }
            }
        }

        if (state.showClock) {
            clock()
        }
    }
}

@Composable
private fun TopBarCircle(
    iconRes: Int,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
    onDown: () -> Unit,
    requester: FocusRequester? = null,
    active: Boolean = false
) {
    val colorScheme = MaterialTheme.colorScheme
    CoveIconButton(
        onClick = onClick,
        modifier = Modifier
            .size(Tokens.Control.height)
            .then(if (requester != null) Modifier.focusRequester(requester) else Modifier)
            .onKeyEvent { event ->
                if (!enabled || event.type != KeyEventType.KeyDown) {
                    return@onKeyEvent false
                }
                if (event.key == Key.DirectionDown) {
                    onDown()
                    true
                } else {
                    false
                }
            },
        enabled = enabled,
        shape = MaterialShapes.Circle.toShape(),
        containerColor = if (active) colorScheme.secondaryContainer else colorScheme.surfaceContainerHigh,
        contentColor = if (active) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant,
        focusedContainerColor = colorScheme.inverseSurface,
        focusedContentColor = colorScheme.inverseOnSurface,
        focusedScale = FOCUSED_CONTROL_SCALE
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = description,
            modifier = Modifier.size(Tokens.Icon.inline)
        )
    }
}

@Composable
private fun BackgroundVideoPill(
    title: String,
    enabled: Boolean,
    onClick: () -> Unit,
    onDown: () -> Unit,
    requester: FocusRequester? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    CovePillButton(
        onClick = onClick,
        modifier = Modifier
            .heightIn(min = Tokens.Control.height)
            .widthIn(max = Tokens.Control.maxWidth)
            .then(if (requester != null) Modifier.focusRequester(requester) else Modifier)
            .onKeyEvent { event ->
                if (!enabled || event.type != KeyEventType.KeyDown) {
                    return@onKeyEvent false
                }
                if (event.key == Key.DirectionDown) {
                    onDown()
                    true
                } else {
                    false
                }
            },
        enabled = enabled,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = colorScheme.surfaceContainerHigh,
        contentColor = colorScheme.onSurfaceVariant,
        focusedContainerColor = colorScheme.inverseSurface,
        focusedContentColor = colorScheme.inverseOnSurface,
        focusedScale = 1.04f,
        contentPadding = PaddingValues(horizontal = Tokens.Control.padding, vertical = Tokens.Control.textInset)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Tokens.Control.iconGap)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_picture_in_picture),
                contentDescription = null,
                modifier = Modifier.size(Tokens.Icon.inline)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * NavigationRail/WideNavigationRail don't animate the label overlay, rail shift and per-section focus requesters;
 * the entries themselves use TV Material's selectable Surface.
 */
@Composable
private fun Rail(
    context: Context,
    controller: ShellController,
    state: ShellState,
    host: ShellHost,
    expandFraction: Float,
    focusedKey: String?,
    onFocusedKey: (String?) -> Unit
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val startKey = if (rtl) Key.DirectionRight else Key.DirectionLeft
    val endKey = if (rtl) Key.DirectionLeft else Key.DirectionRight
    val searchVisible = state.searchEnabled
    val searchRequester = remember { FocusRequester() }
    val leaveRail: () -> Unit = {
        if (state.searchActive) host.onSearchFieldFocusRequested() else host.onFocusContent()
    }

    LaunchedEffect(Unit) {
        controller.searchRequester = searchRequester
    }

    DisposableEffect(Unit) {
        onDispose {
            if (controller.searchRequester === searchRequester) {
                controller.searchRequester = null
            }
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val isOled = LocalIsOledScheme.current
    val scrimColor = if (isOled) Color.Black.copy(alpha = 0.92f * expandFraction) else colorScheme.surfaceContainerLow.copy(alpha = 0.94f * expandFraction)

    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(Tokens.Rail.width)
    ) {
        if (expandFraction > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0f to scrimColor,
                            0.72f to scrimColor.copy(alpha = scrimColor.alpha * 0.7f),
                            1f to Color.Transparent
                        )
                    )
            )
        }

        // Account item: avatar 36dp at rail top, name beside it
        if (state.accountVisible) {
            RailItem(
                iconRes = R.drawable.ic_account_circle,
                iconSize = Tokens.Icon.avatar,
                iconStart = Tokens.Rail.avatarStart,
                label = state.accountName,
                expanded = expandFraction > 0f,
                focused = focusedKey == "account",
                pill = focusedKey == "account" && expandFraction > 0f,
                filled = false,
                expandFraction = expandFraction,
                onFocusChanged = {
                    val newKey = if (it) "account" else null
                    if (newKey != focusedKey) {
                        onFocusedKey(newKey)
                    }
                },
                onClick = host::onAccountClicked,
                first = true,
                last = state.sections.isEmpty() && !searchVisible,
                startKey = startKey,
                endKey = endKey,
                onLeaveRail = leaveRail,
                modifier = Modifier
                    .padding(start = Tokens.Rail.itemStart, top = Tokens.Rail.avatarTop)
                    .width(Tokens.Rail.avatarWidth)
                    .heightIn(min = Tokens.Rail.itemHeight)
            )
        }

        // Sections list: 78dp expanded, 97.5dp collapsed (see rail_first_item_y_*)
        val listTop = Tokens.Rail.listTop + Tokens.Rail.listCollapsedExtra * (1 - expandFraction)
        val (utilitySections, primarySections) = remember(state.sections) {
            state.sections.partition { it.id == MediaGroup.TYPE_SETTINGS }
        }
        val sectionIds = remember(state.sections) { state.sections.map { it.id } }
        val sectionRequesters = remember(sectionIds) { sectionIds.associateWith { FocusRequester() } }
        val accountRequester = remember { FocusRequester() }
        val firstUtilityRequester = utilitySections.firstOrNull()?.let { sectionRequesters[it.id] }
        val lastPrimaryRequester = primarySections.lastOrNull()?.let { sectionRequesters[it.id] }
            ?: searchRequester.takeIf { searchVisible }
            ?: accountRequester.takeIf { state.accountVisible }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = Tokens.Rail.itemStart,
                    end = Tokens.Rail.itemStart,
                    top = listTop,
                    bottom = Tokens.Rail.bottomPadding
                )
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                if (searchVisible) {
                    val key = "search"
                    val focused = focusedKey == key

                    RailItem(
                        iconRes = if (state.searchActive) R.drawable.ic_search_filled else R.drawable.ic_search,
                        iconSize = Tokens.Icon.inline,
                        iconStart = Tokens.Rail.iconStart,
                        label = context.getString(CommonR.string.title_search).sentenceCase() ?: "",
                        expanded = expandFraction > 0f,
                        focused = focused,
                        pill = focused && expandFraction > 0f,
                        filled = state.searchActive,
                        expandFraction = expandFraction,
                        onFocusChanged = {
                            val newKey = if (it) key else null
                            if (newKey != focusedKey) {
                                onFocusedKey(newKey)
                            }
                        },
                        onClick = host::onSearchClicked,
                        first = !state.accountVisible,
                        last = primarySections.isEmpty() && utilitySections.isEmpty(),
                        startKey = startKey,
                        endKey = endKey,
                        onLeaveRail = leaveRail,
                        requester = searchRequester,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Tokens.Rail.itemHeight)
                            .then(
                                if (primarySections.isEmpty() && firstUtilityRequester != null) {
                                    Modifier.focusProperties { down = firstUtilityRequester }
                                } else {
                                    Modifier
                                }
                            )
                    )
                }

                primarySections.forEachIndexed { index, section ->
                    val key = "s:${section.id}"
                    val focused = focusedKey == key
                    val filled = (focused && expandFraction > 0f) || section.id == state.selectedId
                    val pill = focused && expandFraction > 0f
                    val isLastPrimary = index == primarySections.lastIndex
                    val requester = sectionRequesters.getValue(section.id)

                    LaunchedEffect(section.id) {
                        controller.sectionRequesters[section.id] = requester
                    }

                    DisposableEffect(section.id) {
                        onDispose { controller.sectionRequesters.remove(section.id) }
                    }

                    RailItem(
                        iconRes = CoveIcons.forSection(section.id, filled),
                        iconSize = Tokens.Icon.inline,
                        iconStart = Tokens.Rail.iconStart,
                        label = section.title.sentenceCase() ?: "",
                        expanded = expandFraction > 0f,
                        focused = focused,
                        pill = pill,
                        filled = filled,
                        expandFraction = expandFraction,
                        onFocusChanged = {
                            val newKey = if (it) key else null
                            if (newKey != focusedKey) {
                                onFocusedKey(newKey)
                            }
                        },
                        onClick = { host.onSectionClicked(section.id) },
                        first = !state.accountVisible && !searchVisible && index == 0,
                        last = isLastPrimary && utilitySections.isEmpty(),
                        startKey = startKey,
                        endKey = endKey,
                        onLeaveRail = leaveRail,
                        requester = requester,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Tokens.Rail.itemHeight)
                            .then(
                                if (isLastPrimary && firstUtilityRequester != null) {
                                    Modifier.focusProperties { down = firstUtilityRequester }
                                } else {
                                    Modifier
                                }
                            )
                    )
                }
            }

            if (utilitySections.isNotEmpty()) {
                val collapsedDividerWidth = Tokens.Icon.inline + 20.dp
                val expandedDividerWidth = Tokens.Rail.width - Tokens.Rail.itemStart * 2
                val collapsedDividerStart = (Tokens.Rail.iconStart - 10.dp).coerceAtLeast(0.dp)
                HorizontalDivider(
                    modifier = Modifier
                        .padding(
                            top = 8.dp,
                            bottom = 8.dp,
                            start = lerp(collapsedDividerStart, 0.dp, expandFraction)
                        )
                        .width(lerp(collapsedDividerWidth, expandedDividerWidth, expandFraction)),
                    color = colorScheme.outlineVariant.copy(alpha = 0.4f)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    utilitySections.forEachIndexed { index, section ->
                        val key = "s:${section.id}"
                        val focused = focusedKey == key
                        val filled = (focused && expandFraction > 0f) || section.id == state.selectedId
                        val pill = focused && expandFraction > 0f
                        val isFirstUtility = index == 0
                        val requester = sectionRequesters.getValue(section.id)

                        LaunchedEffect(section.id) {
                            controller.sectionRequesters[section.id] = requester
                        }

                        DisposableEffect(section.id) {
                            onDispose { controller.sectionRequesters.remove(section.id) }
                        }

                        RailItem(
                            iconRes = CoveIcons.forSection(section.id, filled),
                            iconSize = Tokens.Icon.inline,
                            iconStart = Tokens.Rail.iconStart,
                            label = section.title.sentenceCase() ?: "",
                            expanded = expandFraction > 0f,
                            focused = focused,
                            pill = pill,
                            filled = filled,
                            expandFraction = expandFraction,
                            onFocusChanged = {
                                val newKey = if (it) key else null
                                if (newKey != focusedKey) {
                                    onFocusedKey(newKey)
                                }
                            },
                            onClick = { host.onSectionClicked(section.id) },
                            first = !state.accountVisible && !searchVisible && primarySections.isEmpty() && index == 0,
                            last = index == utilitySections.lastIndex,
                            startKey = startKey,
                            endKey = endKey,
                            onLeaveRail = leaveRail,
                            requester = requester,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Tokens.Rail.itemHeight)
                                .then(
                                    if (isFirstUtility && lastPrimaryRequester != null) {
                                        Modifier.focusProperties { up = lastPrimaryRequester }
                                    } else {
                                        Modifier
                                    }
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RailItem(
    iconRes: Int,
    iconSize: Dp,
    iconStart: Dp,
    label: String,
    expanded: Boolean,
    focused: Boolean,
    pill: Boolean,
    filled: Boolean,
    expandFraction: Float,
    onFocusChanged: (Boolean) -> Unit,
    onClick: () -> Unit,
    first: Boolean,
    last: Boolean,
    startKey: Key,
    endKey: Key,
    onLeaveRail: () -> Unit,
    modifier: Modifier = Modifier,
    requester: FocusRequester? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    val collapsedSelected = !expanded && filled
    val baseContent = when {
        pill -> colorScheme.inverseOnSurface
        filled -> colorScheme.onSecondaryContainer
        expanded -> colorScheme.onSurface
        else -> colorScheme.onSurfaceVariant
    }
    val targetContainer = when {
        pill -> colorScheme.inverseSurface
        expanded && filled -> colorScheme.secondaryContainer.copy(alpha = 0.72f)
        else -> Color.Transparent
    }
    val containerColor by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "railItemContainer"
    )
    val collapsedPillAlpha by animateFloatAsState(
        targetValue = if (collapsedSelected) 1f else 0f,
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "railCollapsedPill"
    )
    val scale by animateFloatAsState(
        targetValue = if (pill) 1.02f else 1f,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "railItemScale"
    )

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(if (requester != null) Modifier.focusRequester(requester) else Modifier)
            .onFocusChanged { onFocusChanged(it.isFocused) }
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) {
                    return@onKeyEvent false
                }

                when (event.key) {
                    startKey -> true

                    endKey -> {
                        onLeaveRail()
                        true
                    }

                    Key.DirectionUp -> first

                    Key.DirectionDown -> last

                    else -> false
                }
            }
            .selectable(
                selected = filled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        shape = CircleShape,
        color = containerColor,
        contentColor = baseContent
    ) {
        Box(modifier = Modifier.fillMaxWidth().heightIn(min = Tokens.Rail.itemHeight)) {
            if (collapsedPillAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = (iconStart - 10.dp).coerceAtLeast(0.dp))
                        .size(width = iconSize + 20.dp, height = 36.dp)
                        .clip(CircleShape)
                        .background(colorScheme.secondaryContainer.copy(alpha = collapsedPillAlpha))
                )
            }
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = iconStart)
                    .size(iconSize)
                    .then(
                        if (iconSize == Tokens.Icon.avatar) {
                            Modifier.clip(if (focused) CircleShape else MaterialShapes.Cookie12Sided.toShape())
                        } else {
                            Modifier
                        }
                    )
            )

            Text(
                text = label,
                style = if (pill || filled) {
                    MaterialTheme.typography.labelLargeEmphasized
                } else {
                    MaterialTheme.typography.labelLarge
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = Tokens.Rail.labelStart, end = Tokens.Rail.labelEnd)
                    .alpha(expandFraction)
            )
        }
    }
}
