package com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose

import android.content.Context
import android.view.View
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernIcons
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernText
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTheme
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.time.CornerClocksUpdater
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.time.TitleClocks
import kotlinx.coroutines.delay

data class ShellSection(val id: Int, val title: String)

/**
 * State of the Compose modern shell, updated by the host (ModernBrowseFragment) as its sections,
 * search box and top-bar buttons change.
 */
class ModernShellState {
    var sections by mutableStateOf<List<ShellSection>>(emptyList())
    var selectedId by mutableStateOf(-1)
    var accountName by mutableStateOf("")
    var accountVisible by mutableStateOf(true)
    var searchGroupVisible by mutableStateOf(true)
    var searchEnabled by mutableStateOf(true)
    var searchText by mutableStateOf("")
    var showClock by mutableStateOf(false)
    var logoResId by mutableStateOf(0)
    var languageVisible by mutableStateOf(false)
    var quickToggleVisible by mutableStateOf(false)
    var quickToggleDescription by mutableStateOf("")
    var backgroundVideoTitle by mutableStateOf<String?>(null)
    var kindToggleVisible by mutableStateOf(false)
    var kindToggleShorts by mutableStateOf(false)
    var micListening by mutableStateOf(false)
}

/**
 * Callbacks from the shell to the host (ModernBrowseFragment).
 */
interface ModernShellHost {
    fun onSectionFocused(sectionId: Int)
    fun onSectionClicked(sectionId: Int)
    fun onSectionLongPressed(sectionId: Int)
    fun onAccountClicked()
    fun onAccountLongClicked()
    fun onSearchClicked()
    fun onMicClicked()
    fun onLanguageClicked()
    fun onQuickToggleClicked()
    fun onBackgroundVideoClicked()
    fun onKindToggleClicked()
    fun onExpandChanged(fraction: Float)
    fun onFocusContent()
}

/**
 * Imperative hooks of the shell for the View layer: focus the rail/selected section and the
 * search box, and tell whether the rail has the focus.
 */
class ModernShellController {
    internal val sectionRequesters = mutableMapOf<Int, FocusRequester>()
    internal var searchRequester: FocusRequester? = null
    internal var contentRequester: FocusRequester? = null
    internal var railFocused = false

    fun focusSelected(sectionId: Int) {
        val requester = sectionRequesters[sectionId] ?: sectionRequesters.values.firstOrNull() ?: return
        try {
            requester.requestFocus()
        } catch (e: IllegalStateException) {
            // Not attached yet
        }
    }

    fun focusSearch() {
        try {
            searchRequester?.requestFocus()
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
fun rememberModernShellController(): ModernShellController = remember { ModernShellController() }

/**
 * Hosts the Compose browse shell over the existing Leanback content views (ModernBrowseFragment):
 * the navigation rail and the top bar become Compose, the content stays where it is.
 */
fun ComposeView.setModernBrowseShellContent(
    controller: ModernShellController,
    state: ModernShellState,
    host: ModernShellHost,
    clockUpdater: CornerClocksUpdater,
) {
    setContent {
        val context = LocalContext.current

        ModernBrowseShell(
            controller = controller,
            state = state,
            host = host,
            clock = { TitleClocks(clockUpdater, Color(ModernColorScheme.textPrimary(context))) },
        )
    }
}

/**
 * The modern browse shell: the navigation rail at the start (the end in RTL), the top bar, and the
 * content under them. Sizes, colors and motion follow the modern skin's XML views (see
 * ModernNavRail, modern_top_bar, modern_browse).
 */
@Composable
fun ModernBrowseShell(
    controller: ModernShellController,
    state: ModernShellState,
    host: ModernShellHost,
    clock: @Composable () -> Unit = {},
    content: (@Composable BoxScope.() -> Unit)? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density

    val primary = Color(ModernColorScheme.textPrimary(context))
    val secondary = Color(ModernColorScheme.textSecondary(context))
    val inactive = Color(ModernColorScheme.iconInactive(context))
    val focusedPill = Color(ModernColorScheme.focusedPill(context))
    val onFocusedPill = Color(ModernColorScheme.onFocusedPill(context))
    val surface10 = Color(ModernColorScheme.surface10(context))

    // Which rail entry has focus: null while the focus is in the content or the top bar
    var focusedRailKey by remember { mutableStateOf<String?>(null) }
    val expandFraction by animateFloatAsState(
        targetValue = if (focusedRailKey != null) 1f else 0f,
        animationSpec = tween(ModernTheme.ANIM_FAST_MS, easing = LinearEasing),
        label = "railExpand",
    )

    LaunchedEffect(focusedRailKey) {
        controller.railFocused = focusedRailKey != null
    }

    LaunchedEffect(expandFraction) {
        host.onExpandChanged(expandFraction)
    }

    // Debounced section change of the rail: 300 ms after focus lands on a section (see ModernNavRail)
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
        val shift = (189 * density) * expandFraction

        if (content != null) {
            val contentRequester = remember { FocusRequester() }

            LaunchedEffect(Unit) {
                controller.contentRequester = contentRequester
                contentRequester.requestFocus()
            }

            Box(
                Modifier
                    .fillMaxSize()
                    .padding(top = 81.dp)
                    .graphicsLayer { translationX = shift }
                    .focusRequester(contentRequester)
                    .onKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) {
                            return@onKeyEvent false
                        }

                        when (event.key) {
                            Key.DirectionLeft -> {
                                controller.focusSelected(state.selectedId)
                                true
                            }
                            Key.DirectionUp -> {
                                controller.focusSearch()
                                true
                            }
                            else -> false
                        }
                    }
                    .focusable(),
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
            onFocusedKey = { focusedRailKey = it },
        )
    }
}

@Composable
private fun TopBar(
    context: Context,
    state: ModernShellState,
    controller: ModernShellController,
    host: ModernShellHost,
    clock: @Composable () -> Unit,
    shift: Float,
    secondary: Color,
    inactive: Color,
    focusedPill: Color,
    onFocusedPill: Color,
    surface10: Color,
) {
    var micFocused by remember { mutableStateOf(false) }
    var searchFocused by remember { mutableStateOf(false) }
    val searchRequester = remember { FocusRequester() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val startKey = if (rtl) Key.DirectionRight else Key.DirectionLeft
    val endKey = if (rtl) Key.DirectionLeft else Key.DirectionRight

    LaunchedEffect(Unit) {
        controller.searchRequester = searchRequester
    }

    Box(Modifier.fillMaxWidth().padding(top = 33.dp)) {
        Row(
            modifier = Modifier
                .offset { androidx.compose.ui.unit.IntOffset(shift.toInt(), 0) }
                .padding(start = 78.dp)
                .height(36.dp)
                .alpha(if (state.searchGroupVisible) 1f else 0f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            if (state.searchEnabled) {
                // Mic: 36dp circle, 9dp padding (18dp glyph), surface10 / focused pill / accent while listening
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                micFocused -> focusedPill
                                state.micListening -> Color(ModernColorScheme.accent(context))
                                else -> surface10
                            }
                        )
                        .then(if (state.searchGroupVisible) Modifier else Modifier)
                        .onFocusChanged { micFocused = it.isFocused }
                        .then(if (state.searchGroupVisible) Modifier.focusable() else Modifier)
                        .onKeyEvent { event ->
                            if (!state.searchGroupVisible || event.type != KeyEventType.KeyDown) {
                                return@onKeyEvent false
                            }

                            when (event.key) {
                                Key.DirectionCenter, Key.Enter -> {
                                    host.onMicClicked()
                                    true
                                }
                                Key.DirectionDown -> {
                                    host.onFocusContent()
                                    true
                                }
                                startKey -> true
                                else -> false
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.modern_ic_mic),
                        contentDescription = context.getString(R.string.settings_search),
                        colorFilter = ColorFilter.tint(if (micFocused) onFocusedPill else inactive),
                        modifier = Modifier.size(18.dp),
                    )
                }

                // Search pill: 315x36dp, 18sp bold, surface10 / focused pill
                Box(
                    modifier = Modifier
                        .width(315.dp)
                        .height(36.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (searchFocused) focusedPill else surface10)
                        .onFocusChanged { searchFocused = it.isFocused }
                        .focusRequester(searchRequester)
                        .then(if (state.searchGroupVisible) Modifier.focusable() else Modifier)
                        .onKeyEvent { event ->
                            if (!state.searchGroupVisible || event.type != KeyEventType.KeyDown) {
                                return@onKeyEvent false
                            }

                            when (event.key) {
                                Key.DirectionCenter, Key.Enter -> {
                                    host.onSearchClicked()
                                    true
                                }
                                Key.DirectionDown -> {
                                    host.onFocusContent()
                                    true
                                }
                                startKey -> true
                                else -> false
                            }
                        },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    BasicText(
                        text = state.searchText,
                        style = TextStyle(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (searchFocused) onFocusedPill else secondary,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp),
                    )
                }
            }

            if (state.kindToggleVisible) {
                TopBarCircle(
                    context = context,
                    iconRes = if (state.kindToggleShorts) R.drawable.modern_ic_shorts else R.drawable.modern_ic_smart_display,
                    description = context.getString(if (state.kindToggleShorts) R.string.header_shorts else R.string.context_menu_videos),
                    enabled = state.searchGroupVisible,
                    inactive = inactive,
                    focusedPill = focusedPill,
                    onFocusedPill = onFocusedPill,
                    surface10 = surface10,
                    onClick = host::onKindToggleClicked,
                    onDown = host::onFocusContent,
                    endKey = endKey,
                )
            }

            if (state.languageVisible) {
                TopBarCircle(
                    context = context,
                    iconRes = R.drawable.modern_ic_language,
                    description = context.getString(R.string.settings_language_country),
                    enabled = state.searchGroupVisible,
                    inactive = inactive,
                    focusedPill = focusedPill,
                    onFocusedPill = onFocusedPill,
                    surface10 = surface10,
                    onClick = host::onLanguageClicked,
                    onDown = host::onFocusContent,
                    endKey = endKey,
                )
            }

            if (state.quickToggleVisible) {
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
                    endKey = endKey,
                )
            }

            val backgroundTitle = state.backgroundVideoTitle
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
                    endKey = endKey,
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 42.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.showClock) {
                clock()
            }

            if (state.logoResId != 0) {
                Image(
                    painter = painterResource(state.logoResId),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.height(43.dp),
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
    endKey: Key,
) {
    var focused by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (focused) focusedPill else surface10)
            .onFocusChanged { focused = it.isFocused }
            .then(if (enabled) Modifier.focusable() else Modifier)
            .onKeyEvent { event ->
                if (!enabled || event.type != KeyEventType.KeyDown) {
                    return@onKeyEvent false
                }

                when (event.key) {
                    Key.DirectionCenter, Key.Enter -> {
                        onClick()
                        true
                    }
                    Key.DirectionDown -> {
                        onDown()
                        true
                    }
                    endKey -> true
                    else -> false
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = description,
            colorFilter = ColorFilter.tint(if (focused) onFocusedPill else inactive),
            modifier = Modifier.size(18.dp),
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
    endKey: Key,
) {
    var focused by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .height(36.dp)
            .widthIn(max = 315.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (focused) focusedPill else surface10)
            .onFocusChanged { focused = it.isFocused }
            .then(if (enabled) Modifier.focusable() else Modifier)
            .onKeyEvent { event ->
                if (!enabled || event.type != KeyEventType.KeyDown) {
                    return@onKeyEvent false
                }

                when (event.key) {
                    Key.DirectionCenter, Key.Enter -> {
                        onClick()
                        true
                    }
                    Key.DirectionDown -> {
                        onDown()
                        true
                    }
                    endKey -> true
                    else -> false
                }
            }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.modern_ic_picture_in_picture),
            contentDescription = null,
            colorFilter = ColorFilter.tint(if (focused) onFocusedPill else secondary),
            modifier = Modifier.size(18.dp),
        )
        BasicText(
            text = title,
            style = TextStyle(
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = if (focused) onFocusedPill else secondary,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Rail(
    context: Context,
    controller: ModernShellController,
    state: ModernShellState,
    host: ModernShellHost,
    expandFraction: Float,
    primary: Color,
    inactive: Color,
    focusedPill: Color,
    onFocusedPill: Color,
    focusedKey: String?,
    onFocusedKey: (String?) -> Unit,
) {
    var isLayer by remember { mutableStateOf(false) }
    val density = LocalDensity.current.density
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val startKey = if (rtl) Key.DirectionRight else Key.DirectionLeft
    val endKey = if (rtl) Key.DirectionLeft else Key.DirectionRight

    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(255.dp),
    ) {
        // The rail background: transparent collapsed, the brand / gradient layer expanded
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = expandFraction },
        ) {
            AndroidView(
                factory = { ctx ->
                    View(ctx).also {
                        isLayer = ModernColorScheme.setLayerBackground(it, ModernColorScheme.Layer.HIGHER)
                        if (!isLayer) {
                            it.setBackgroundColor(ModernColorScheme.brand(ctx))
                        }
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (isLayer) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(1.dp)
                    .fillMaxHeight()
                    .graphicsLayer { alpha = expandFraction }
                    .background(Color(ModernColorScheme.borderSubtle(context))),
            )
        }

        // Account item: avatar 36dp at rail top, name beside it
        if (state.accountVisible) {
            RailItem(
                iconRes = R.drawable.modern_ic_account_circle,
                iconSize = 36.dp,
                iconStart = 4.5.dp,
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
                last = state.sections.isEmpty(),
                startKey = startKey,
                endKey = endKey,
                onLeaveRail = host::onFocusContent,
                modifier = Modifier
                    .offset(x = 16.5.dp, y = 31.5.dp)
                    .width(222.dp)
                    .height(39.dp),
            )
        }

        // Sections list: 78dp expanded, 97.5dp collapsed (see modern_rail_first_item_y_*)
        Column(
            modifier = Modifier
                .offset {
                    androidx.compose.ui.unit.IntOffset(
                        0,
                        ((78 + 19.5 * (1 - expandFraction)) * density).toInt(),
                    )
                }
                .padding(start = 16.5.dp, end = 16.5.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            state.sections.forEachIndexed { index, section ->
                val key = "s:${section.id}"
                val focused = focusedKey == key
                val filled = (focused && expandFraction > 0f) || section.id == state.selectedId
                val pill = focused && expandFraction > 0f
                val requester = remember(section.id) { FocusRequester() }

                LaunchedEffect(section.id) {
                    controller.sectionRequesters[section.id] = requester
                }

                RailItem(
                    iconRes = ModernIcons.forSection(section.id, filled),
                    iconSize = 18.dp,
                    iconStart = 13.5.dp,
                    label = ModernText.sentenceCase(section.title) ?: "",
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
                    first = !state.accountVisible && index == 0,
                    last = index == state.sections.lastIndex,
                    startKey = startKey,
                    endKey = endKey,
                    onLeaveRail = host::onFocusContent,
                    requester = requester,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(39.dp),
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
    requester: FocusRequester? = null,
) {
    val tint = if (pill) onFocusedPill else if (expanded || filled) primary else inactive

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (pill) focusedPill else Color.Transparent)
            .then(if (requester != null) Modifier.focusRequester(requester) else Modifier)
            .onFocusChanged { onFocusChanged(it.isFocused) }
            .focusable()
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
                    Key.DirectionCenter, Key.Enter -> {
                        onClick()
                        true
                    }
                    else -> false
                }
            },
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = null,
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = iconStart)
                .size(iconSize),
        )

        BasicText(
            text = label,
            style = TextStyle(
                fontSize = 15.sp,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                color = if (pill) onFocusedPill else primary,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = 45.dp)
                .alpha(expandFraction)
                .padding(end = 13.5.dp),
        )
    }
}
