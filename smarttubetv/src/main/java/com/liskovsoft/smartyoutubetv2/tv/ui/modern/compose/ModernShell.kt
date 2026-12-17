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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernIcons
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernText
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTheme

data class ShellSection(val id: Int, val title: String)

/**
 * Imperative hooks of the shell for the View layer (focus moves it drives, section focus it started).
 */
class ModernShellController {
    internal val sectionRequesters = mutableMapOf<String, FocusRequester>()
    internal var searchRequester: FocusRequester? = null
    internal var contentFocusRequester: FocusRequester? = null
    internal var leaveRail: (() -> Unit)? = null
    internal var leaveSearch: (() -> Unit)? = null

    /**
     * Called by the host when the start key was pressed at the content edge.
     */
    fun focusSelected(sectionId: Int) {
        (sectionRequesters["s:$sectionId"] ?: sectionRequesters.values.firstOrNull())?.requestFocus()
    }

    fun focusSearch() {
        searchRequester?.requestFocus()
    }

    fun focusContent() {
        contentFocusRequester?.requestFocus()
    }
}

@Composable
fun rememberModernShellController(): ModernShellController = remember { ModernShellController() }

/**
 * The modern browse shell: the navigation rail at the start (the end in RTL), the top bar, and the
 * content under them. Sizes, colors and motion follow the modern skin's XML views (see
 * ModernNavRail, modern_top_bar, modern_browse).
 */
@Composable
fun ModernBrowseShell(
    controller: ModernShellController,
    sections: List<ShellSection>,
    selectedId: Int,
    accountName: String,
    accountVisible: Boolean = true,
    searchVisible: Boolean = true,
    searchText: String,
    clock: @Composable () -> Unit = {},
    logoResId: Int = 0,
    onSectionFocused: (Int) -> Unit = {},
    onSectionClicked: (Int) -> Unit = {},
    onSectionLongPressed: (Int) -> Unit = {},
    onAccountClicked: () -> Unit = {},
    onAccountLongClicked: () -> Unit = {},
    onSearchClick: () -> Unit = {},
    onMicClick: () -> Unit = {},
    onExpandChanged: (Float) -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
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

    LaunchedEffect(expandFraction) {
        onExpandChanged(expandFraction)
    }

    // Debounced section change of the rail: 300 ms after focus lands on a section (see ModernNavRail)
    LaunchedEffect(focusedRailKey) {
        val key = focusedRailKey ?: return@LaunchedEffect
        if (!key.startsWith("s:")) {
            return@LaunchedEffect
        }

        kotlinx.coroutines.delay(300)
        val sectionId = key.substringAfter("s:").toIntOrNull() ?: return@LaunchedEffect

        if (sectionId != selectedId) {
            onSectionFocused(sectionId)
        }
    }

    controller.leaveRail = { controller.focusContent() }

    Box(Modifier.fillMaxSize()) {
        // Content under the top bar, shifted as the rail expands (see onExpandChanged)
        val shift = (189 * density) * expandFraction

        val contentRequester = remember { FocusRequester() }

        LaunchedEffect(Unit) {
            controller.contentFocusRequester = contentRequester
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
                            controller.focusSelected(selectedId)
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

        TopBar(
            context = context,
            controller = controller,
            searchVisible = searchVisible,
            searchText = searchText,
            clock = clock,
            logoResId = logoResId,
            shift = shift,
            secondary = secondary,
            inactive = inactive,
            focusedPill = focusedPill,
            onFocusedPill = onFocusedPill,
            surface10 = surface10,
            onSearchClick = onSearchClick,
            onMicClick = onMicClick,
        )

        Rail(
            context = context,
            controller = controller,
            sections = sections,
            selectedId = selectedId,
            accountName = accountName,
            accountVisible = accountVisible,
            expandFraction = expandFraction,
            primary = primary,
            inactive = inactive,
            focusedPill = focusedPill,
            onFocusedPill = onFocusedPill,
            onFocusedKey = { focusedRailKey = it },
            onSectionClicked = onSectionClicked,
            onSectionLongPressed = onSectionLongPressed,
            onAccountClicked = onAccountClicked,
            onAccountLongClicked = onAccountLongClicked,
            onLeaveRail = { controller.focusContent() },
        )
    }
}

@Composable
private fun TopBar(
    context: Context,
    controller: ModernShellController,
    searchVisible: Boolean,
    searchText: String,
    clock: @Composable () -> Unit,
    logoResId: Int,
    shift: Float,
    secondary: Color,
    inactive: Color,
    focusedPill: Color,
    onFocusedPill: Color,
    surface10: Color,
    onSearchClick: () -> Unit,
    onMicClick: () -> Unit,
) {
    var micFocused by remember { mutableStateOf(false) }
    var searchFocused by remember { mutableStateOf(false) }
    val searchRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        controller.searchRequester = searchRequester
    }

    Box(Modifier.fillMaxWidth().padding(top = 33.dp)) {
        if (searchVisible) {
            Row(
                modifier = Modifier
                    .offset { androidx.compose.ui.unit.IntOffset(shift.toInt(), 0) }
                    .padding(start = 78.dp)
                    .height(36.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Mic: 36dp circle, 9dp padding (18dp glyph), surface10 / focused pill
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (micFocused) focusedPill else surface10)
                        .onFocusChanged { micFocused = it.isFocused }
                        .focusable()
                        .onKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) {
                                return@onKeyEvent false
                            }

                            when (event.key) {
                                Key.DirectionCenter, Key.Enter -> {
                                    onMicClick()
                                    true
                                }
                                Key.DirectionDown -> {
                                    controller.focusContent()
                                    true
                                }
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

                Spacer(Modifier.width(9.dp))

                // Search pill: 315x36dp, 18sp bold, surface10 / focused pill
                Box(
                    modifier = Modifier
                        .width(315.dp)
                        .height(36.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (searchFocused) focusedPill else surface10)
                        .onFocusChanged { searchFocused = it.isFocused }
                        .focusRequester(searchRequester)
                        .focusable()
                        .onKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) {
                                return@onKeyEvent false
                            }

                            when (event.key) {
                                Key.DirectionCenter, Key.Enter -> {
                                    onSearchClick()
                                    true
                                }
                                Key.DirectionDown -> {
                                    controller.focusContent()
                                    true
                                }
                                else -> false
                            }
                        },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    BasicText(
                        text = searchText,
                        style = TextStyle(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (searchFocused) onFocusedPill else secondary,
                        ),
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp),
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 42.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            clock()

            if (logoResId != 0) {
                Image(
                    painter = painterResource(logoResId),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.height(43.dp),
                )
            } else {
                Image(
                    painter = painterResource(R.mipmap.app_logo_semi_red),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.height(43.dp),
                )
            }
        }
    }
}

@Composable
private fun Rail(
    context: Context,
    controller: ModernShellController,
    sections: List<ShellSection>,
    selectedId: Int,
    accountName: String,
    accountVisible: Boolean,
    expandFraction: Float,
    primary: Color,
    inactive: Color,
    focusedPill: Color,
    onFocusedPill: Color,
    onFocusedKey: (String?) -> Unit,
    onSectionClicked: (Int) -> Unit,
    onSectionLongPressed: (Int) -> Unit,
    onAccountClicked: () -> Unit,
    onAccountLongClicked: () -> Unit,
    onLeaveRail: () -> Unit,
) {
    var focusedKey by remember { mutableStateOf<String?>(null) }
    var isLayer by remember { mutableStateOf(false) }
    val density = LocalDensity.current.density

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
        if (accountVisible) {
            RailItem(
                key = "account",
                iconRes = R.drawable.modern_ic_account_circle,
                iconSize = 36.dp,
                iconStart = 4.5.dp,
                label = accountName,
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
                    focusedKey = if (it) "account" else null
                    onFocusedKey(focusedKey)
                },
                onClick = onAccountClicked,
                onLongClick = onAccountLongClicked,
                first = true,
                last = !hasSections(sections),
                onLeaveRail = onLeaveRail,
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
            sections.forEachIndexed { index, section ->
                val filled = focusedKey == "s:${section.id}" && expandFraction > 0f || section.id == selectedId
                val pill = focusedKey == "s:${section.id}" && expandFraction > 0f
                val requester = remember(section.id) { FocusRequester() }
                LaunchedEffect(section.id) {
                    controller.sectionRequesters["s:${section.id}"] = requester
                }

                RailItem(
                    key = "s:${section.id}",
                    iconRes = ModernIcons.forSection(section.id, filled),
                    iconSize = 18.dp,
                    iconStart = 13.5.dp,
                    label = ModernText.sentenceCase(section.title),
                    expanded = expandFraction > 0f,
                    focused = focusedKey == "s:${section.id}",
                    pill = pill,
                    filled = filled,
                    primary = primary,
                    inactive = inactive,
                    focusedPill = focusedPill,
                    onFocusedPill = onFocusedPill,
                    expandFraction = expandFraction,
                    onFocusChanged = {
                        focusedKey = if (it) "s:${section.id}" else null
                        onFocusedKey(focusedKey)
                    },
                    onClick = { onSectionClicked(section.id) },
                    onLongClick = { onSectionLongPressed(section.id) },
                    first = !accountVisible && index == 0,
                    last = index == sections.lastIndex,
                    onLeaveRail = onLeaveRail,
                    requester = requester,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(39.dp),
                )
            }
        }
    }
}

private fun hasSections(sections: List<ShellSection>): Boolean = sections.isNotEmpty()

@Composable
private fun RailItem(
    key: String,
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
    onLongClick: () -> Unit,
    first: Boolean,
    last: Boolean,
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
                    Key.DirectionLeft -> true // the start edge: dead end above/below handled by the list
                    Key.DirectionRight -> {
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
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = 45.dp)
                .alpha(expandFraction)
                .padding(end = 13.5.dp),
        )
    }
}
