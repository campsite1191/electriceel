package com.campsite1191.cove.ui.modern.compose

import android.content.Context
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.campsite1191.cove.R
import com.campsite1191.cove.R as CommonR
import com.campsite1191.cove.ui.modern.common.ColorScheme
import com.campsite1191.cove.ui.modern.common.CoveIcons
import com.campsite1191.cove.ui.modern.common.Theme
import com.campsite1191.cove.ui.modern.common.sentenceCase
import com.campsite1191.cove.ui.widgets.time.CornerClocksUpdater
import com.campsite1191.cove.ui.widgets.time.TitleClocks
import kotlinx.coroutines.delay

data class ShellSection(val id: Int, val title: String)

/**
 * State of the Compose modern shell, updated by the host (BrowseFragment) as its sections,
 * search box and top-bar buttons change.
 */
class ShellState {
    var sections by mutableStateOf<List<ShellSection>>(emptyList())
    var selectedId by mutableStateOf(-1)
    var accountName by mutableStateOf("")
    var accountVisible by mutableStateOf(true)
    var searchGroupVisible by mutableStateOf(true)
    var searchEnabled by mutableStateOf(true)
    var searchText by mutableStateOf("")
    var showClock by mutableStateOf(false)
    var logoResId by mutableStateOf(0)
    var quickToggleVisible by mutableStateOf(false)
    var quickToggleDescription by mutableStateOf("")
    var backgroundVideoTitle by mutableStateOf<String?>(null)
    var kindToggleVisible by mutableStateOf(false)
    var kindToggleShorts by mutableStateOf(false)

    /** The Search destination is the one shown: its rail entry is selected and content edges go to its field. */
    var searchActive by mutableStateOf(false)
}

/**
 * Callbacks from the shell to the host (BrowseFragment).
 */
interface ShellHost {
    fun onSectionFocused(sectionId: Int)
    fun onSectionClicked(sectionId: Int)
    fun onSectionLongPressed(sectionId: Int)
    fun onAccountClicked()
    fun onAccountLongClicked()
    fun onSearchClicked()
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
 * Hosts the Compose browse shell over the existing Leanback content views (BrowseFragment):
 * the navigation rail and the top bar become Compose, the content stays where it is.
 */
fun ComposeView.setBrowseShellContent(
    controller: ShellController,
    state: ShellState,
    host: ShellHost,
    clockUpdater: CornerClocksUpdater
) {
    setContent {
        val context = LocalContext.current

        CoveTheme {
            BrowseShell(
                controller = controller,
                state = state,
                host = host,
                clock = { TitleClocks(clockUpdater, Color(ColorScheme.textPrimary(context))) }
            )
        }
    }
}

/**
 * The modern browse shell: the navigation rail at the start (the end in RTL), the top bar, and the
 * content under them. Sizes, colors and motion follow the modern skin's XML views (see
 * NavRail, modern_top_bar, modern_browse).
 */
@Composable
fun BrowseShell(
    controller: ShellController,
    state: ShellState,
    host: ShellHost,
    clock: @Composable () -> Unit = {},
    content: (@Composable BoxScope.() -> Unit)? = null,
    leadingTopBar: (@Composable () -> Unit)? = null,
    requestContentFocus: Boolean = true
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density

    val primary = Color(ColorScheme.textPrimary(context))
    val secondary = Color(ColorScheme.textSecondary(context))
    val inactive = Color(ColorScheme.iconInactive(context))
    val focusedPill = Color(ColorScheme.focusedPill(context))
    val onFocusedPill = Color(ColorScheme.onFocusedPill(context))
    val surface10 = Color(ColorScheme.surface10(context))

    // Which rail entry has focus: null while the focus is in the content or the top bar
    var focusedRailKey by remember { mutableStateOf<String?>(null) }
    val expandFraction by animateFloatAsState(
        targetValue = if (focusedRailKey != null) 1f else 0f,
        animationSpec = tween(Theme.ANIM_FAST_MS, easing = LinearEasing),
        label = "railExpand"
    )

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

    Box(Modifier.fillMaxSize()) {
        val shift = Tokens.Rail.expandShift.value * density * expandFraction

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
                    .graphicsLayer { translationX = shift }
                    .focusRequester(contentRequester)
                    .onKeyEvent { event ->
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
                                    (state.kindToggleVisible || state.quickToggleVisible || state.backgroundVideoTitle != null)
                                ) {
                                    controller.focusTopBar()
                                }
                                true
                            }

                            else -> false
                        }
                    }
                    .focusable()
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
            shift = shift,
            secondary = secondary,
            inactive = inactive,
            focusedPill = focusedPill,
            onFocusedPill = onFocusedPill,
            surface10 = surface10,
            leadingTopBar = leadingTopBar
        )

        Rail(
            context = context,
            controller = controller,
            state = state,
            host = host,
            expandFraction = expandFraction,
            primary = primary,
            inactive = inactive,
            focusedPill = focusedPill,
            onFocusedPill = onFocusedPill,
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
    shift: Float,
    secondary: Color,
    inactive: Color,
    focusedPill: Color,
    onFocusedPill: Color,
    surface10: Color,
    leadingTopBar: (@Composable () -> Unit)?
) {
    val firstRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        controller.topBarRequester = firstRequester
    }

    // The first shown control takes the focus of the up key from the content
    val kindVisible = state.kindToggleVisible
    val quickVisible = state.quickToggleVisible
    val backgroundTitle = state.backgroundVideoTitle
    val kindFirst = kindVisible
    val quickFirst = !kindVisible && quickVisible
    val backgroundFirst = !kindVisible && !quickVisible && backgroundTitle != null

    Box(Modifier.fillMaxWidth().padding(top = Tokens.TopBar.top)) {
        Row(
            modifier = Modifier
                .offset { androidx.compose.ui.unit.IntOffset(shift.toInt(), 0) }
                .padding(start = Tokens.TopBar.start)
                .heightIn(min = Tokens.Control.height)
                .alpha(if (state.searchGroupVisible) 1f else 0f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Tokens.Control.gap)
        ) {
            if (leadingTopBar != null) {
                leadingTopBar()
            } else {
                if (kindVisible) {
                    TopBarCircle(
                        context = context,
                        iconRes = if (state.kindToggleShorts) R.drawable.ic_shorts else R.drawable.ic_smart_display,
                        description = context.getString(if (state.kindToggleShorts) CommonR.string.header_shorts else CommonR.string.context_menu_videos),
                        enabled = state.searchGroupVisible,
                        inactive = inactive,
                        focusedPill = focusedPill,
                        onFocusedPill = onFocusedPill,
                        surface10 = surface10,
                        onClick = host::onKindToggleClicked,
                        onDown = host::onFocusContent,
                        requester = firstRequester.takeIf { kindFirst }
                    )
                }

                if (quickVisible) {
                    TopBarCircle(
                        context = context,
                        iconRes = R.drawable.browse_title_quick_toggles,
                        description = state.quickToggleDescription,
                        enabled = state.searchGroupVisible,
                        inactive = inactive,
                        focusedPill = focusedPill,
                        onFocusedPill = onFocusedPill,
                        surface10 = surface10,
                        onClick = host::onQuickToggleClicked,
                        onDown = host::onFocusContent,
                        requester = firstRequester.takeIf { quickFirst }
                    )
                }

                if (backgroundTitle != null) {
                    BackgroundVideoPill(
                        context = context,
                        title = backgroundTitle,
                        enabled = state.searchGroupVisible,
                        secondary = secondary,
                        focusedPill = focusedPill,
                        onFocusedPill = onFocusedPill,
                        surface10 = surface10,
                        onClick = host::onBackgroundVideoClicked,
                        onDown = host::onFocusContent,
                        requester = firstRequester.takeIf { backgroundFirst }
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = Tokens.TopBar.end),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Tokens.TopBar.itemGap)
        ) {
            if (state.showClock) {
                clock()
            }

            if (state.logoResId != 0) {
                Image(
                    painter = painterResource(state.logoResId),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.height(Tokens.TopBar.logoHeight)
                )
            }
        }
    }
}

@Composable
private fun TopBarCircle(
    context: Context,
    iconRes: Int,
    description: String,
    enabled: Boolean,
    inactive: Color,
    focusedPill: Color,
    onFocusedPill: Color,
    surface10: Color,
    onClick: () -> Unit,
    onDown: () -> Unit,
    requester: FocusRequester? = null
) {
    var focused by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .size(Tokens.Control.height)
            .clip(CircleShape)
            .background(if (focused) focusedPill else surface10)
            .then(if (requester != null) Modifier.focusRequester(requester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .onKeyEvent { event ->
                if (!enabled || event.type != KeyEventType.KeyDown) {
                    return@onKeyEvent false
                }

                when (event.key) {
                    Key.DirectionDown -> {
                        onDown()
                        true
                    }

                    else -> false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = description,
            colorFilter = ColorFilter.tint(if (focused) onFocusedPill else inactive),
            modifier = Modifier.size(Tokens.Icon.inline)
        )
    }
}

@Composable
private fun BackgroundVideoPill(
    context: Context,
    title: String,
    enabled: Boolean,
    secondary: Color,
    focusedPill: Color,
    onFocusedPill: Color,
    surface10: Color,
    onClick: () -> Unit,
    onDown: () -> Unit,
    requester: FocusRequester? = null
) {
    var focused by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .heightIn(min = Tokens.Control.height)
            .widthIn(max = Tokens.Control.maxWidth)
            .clip(RoundedCornerShape(Tokens.Control.radius))
            .background(if (focused) focusedPill else surface10)
            .then(if (requester != null) Modifier.focusRequester(requester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .onKeyEvent { event ->
                if (!enabled || event.type != KeyEventType.KeyDown) {
                    return@onKeyEvent false
                }

                when (event.key) {
                    Key.DirectionDown -> {
                        onDown()
                        true
                    }

                    else -> false
                }
            }
            .padding(horizontal = Tokens.Control.padding, vertical = Tokens.Control.textInset),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Tokens.Control.iconGap)
    ) {
        Image(
            painter = painterResource(R.drawable.ic_picture_in_picture),
            contentDescription = null,
            colorFilter = ColorFilter.tint(if (focused) onFocusedPill else secondary),
            modifier = Modifier.size(Tokens.Icon.inline)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = if (focused) onFocusedPill else secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun Rail(
    context: Context,
    controller: ShellController,
    state: ShellState,
    host: ShellHost,
    expandFraction: Float,
    primary: Color,
    inactive: Color,
    focusedPill: Color,
    onFocusedPill: Color,
    focusedKey: String?,
    onFocusedKey: (String?) -> Unit
) {
    val density = LocalDensity.current.density
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val startKey = if (rtl) Key.DirectionRight else Key.DirectionLeft
    val endKey = if (rtl) Key.DirectionLeft else Key.DirectionRight
    val searchVisible = state.searchGroupVisible && state.searchEnabled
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

    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(Tokens.Rail.width)
    ) {
        // The rail background: transparent collapsed, the brand color expanded
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = expandFraction }
                .background(Color(ColorScheme.brand(context)))
        )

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
                primary = primary,
                inactive = inactive,
                focusedPill = focusedPill,
                onFocusedPill = onFocusedPill,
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

        // Sections list: 78dp expanded, 97.5dp collapsed (see modern_rail_first_item_y_*)
        val listTop = Tokens.Rail.listTop + Tokens.Rail.listCollapsedExtra * (1 - expandFraction)
        Column(
            modifier = Modifier
                .padding(
                    start = Tokens.Rail.itemStart,
                    end = Tokens.Rail.itemStart,
                    top = listTop
                )
                .verticalScroll(rememberScrollState())
        ) {
            if (searchVisible) {
                val key = "search"
                val focused = focusedKey == key

                RailItem(
                    iconRes = if (state.searchActive) R.drawable.ic_search_filled else R.drawable.ic_search,
                    iconSize = Tokens.Icon.inline,
                    iconStart = Tokens.Rail.iconStart,
                    label = state.searchText.ifEmpty { context.getString(CommonR.string.title_search) }.sentenceCase() ?: "",
                    expanded = expandFraction > 0f,
                    focused = focused,
                    pill = focused && expandFraction > 0f,
                    filled = state.searchActive,
                    primary = primary,
                    inactive = inactive,
                    focusedPill = focusedPill,
                    onFocusedPill = onFocusedPill,
                    expandFraction = expandFraction,
                    onFocusChanged = {
                        val newKey = if (it) key else null
                        if (newKey != focusedKey) {
                            onFocusedKey(newKey)
                        }
                    },
                    onClick = host::onSearchClicked,
                    first = !state.accountVisible,
                    last = state.sections.isEmpty(),
                    startKey = startKey,
                    endKey = endKey,
                    onLeaveRail = leaveRail,
                    requester = searchRequester,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Tokens.Rail.itemHeight)
                )
            }

            state.sections.forEachIndexed { index, section ->
                val key = "s:${section.id}"
                val focused = focusedKey == key
                val filled = (focused && expandFraction > 0f) || section.id == state.selectedId
                val pill = focused && expandFraction > 0f
                val requester = remember(section.id) { FocusRequester() }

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
                    primary = primary,
                    inactive = inactive,
                    focusedPill = focusedPill,
                    onFocusedPill = onFocusedPill,
                    expandFraction = expandFraction,
                    onFocusChanged = {
                        val newKey = if (it) key else null
                        if (newKey != focusedKey) {
                            onFocusedKey(newKey)
                        }
                    },
                    onClick = { host.onSectionClicked(section.id) },
                    first = !state.accountVisible && !searchVisible && index == 0,
                    last = index == state.sections.lastIndex,
                    startKey = startKey,
                    endKey = endKey,
                    onLeaveRail = leaveRail,
                    requester = requester,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Tokens.Rail.itemHeight)
                )
            }
        }
    }
}

@Composable
private fun RailItem(
    iconRes: Int,
    iconSize: androidx.compose.ui.unit.Dp,
    iconStart: androidx.compose.ui.unit.Dp,
    label: String,
    expanded: Boolean,
    focused: Boolean,
    pill: Boolean,
    filled: Boolean,
    primary: Color,
    inactive: Color,
    focusedPill: Color,
    onFocusedPill: Color,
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
    val tint = if (pill) {
        onFocusedPill
    } else if (expanded || filled) {
        primary
    } else {
        inactive
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(Tokens.Rail.itemRadius))
            .background(if (pill) focusedPill else Color.Transparent)
            .then(if (requester != null) Modifier.focusRequester(requester) else Modifier)
            .onFocusChanged { onFocusChanged(it.isFocused) }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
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
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = null,
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = iconStart)
                .size(iconSize)
        )

        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (pill) onFocusedPill else LocalContentColor.current,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = Tokens.Rail.labelStart, end = Tokens.Rail.labelEnd)
                .alpha(expandFraction)
        )
    }
}
