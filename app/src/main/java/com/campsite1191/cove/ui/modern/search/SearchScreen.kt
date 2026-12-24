@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.campsite1191.cove.ui.modern.search

import android.view.View
import android.view.ViewTreeObserver
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image as FoundationImage
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.modern.browse.ComposeRowsSection
import com.campsite1191.cove.ui.modern.compose.BrowseShell
import com.campsite1191.cove.ui.modern.compose.ShellController
import com.campsite1191.cove.ui.modern.compose.ShellHost
import com.campsite1191.cove.ui.modern.compose.ShellState
import com.campsite1191.cove.ui.modern.compose.Tokens
import com.campsite1191.cove.ui.modern.compose.rememberPalette
import kotlin.math.PI
import kotlin.math.sin

// Wide enough for a full query at 10-foot size, while leaving room for the end-aligned clock when the
// rail expands (255dp) on a 960dp-wide TV screen.
private val SearchFieldWidth = 423.dp
private val FilterSummaryTop = 6.dp
private val FilterSummaryEndInset = 4.dp
private val ListeningWaveWidth = 132.dp
private val ListeningWaveHeight = 48.dp
private val ListeningWaveCount = 9

/**
 * The Search destination rendered in the shared TV shell: the search controls in the top bar and
 * suggestions, voice/listening states or the existing Compose shelves as the content.
 */
@Composable
fun SearchScreen(
    state: SearchUiState,
    controller: SearchScreenController,
    callbacks: SearchScreenCallbacks,
    results: ComposeRowsSection,
    shellState: ShellState,
    shellController: ShellController,
    shellHost: ShellHost,
    clock: @Composable () -> Unit
) {
    val palette = rememberPalette()
    val fieldRequester = remember { FocusRequester() }
    val micRequester = remember { FocusRequester() }
    val filterRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val view = LocalView.current

    LaunchedEffect(Unit) {
        controller.attach(fieldRequester, micRequester, filterRequester, keyboard)
        repeat(3) {
            withFrameNanos { }
            controller.flush()
            if (!controller.hasPending()) {
                return@LaunchedEffect
            }
        }
    }

    DisposableEffect(view) {
        controller.setWindowFocused(view.hasWindowFocus())
        val listener = ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
            controller.setWindowFocused(hasFocus)
            if (hasFocus) {
                view.post { controller.flush() }
            }
        }
        view.viewTreeObserver.addOnWindowFocusChangeListener(listener)

        onDispose {
            view.viewTreeObserver.removeOnWindowFocusChangeListener(listener)
            controller.detach()
        }
    }

    LaunchedEffect(state.focusResultsRequest) {
        if (state.focusResultsRequest > 0L && state.hasResults) {
            withFrameNanos { }
            callbacks.onFocusResultsRequested()
        }
    }

    Box(Modifier.fillMaxSize().background(palette.background)) {
        BrowseShell(
            controller = shellController,
            state = shellState,
            host = shellHost,
            clock = clock,
            content = {
                SearchContent(
                    state = state,
                    controller = controller,
                    callbacks = callbacks,
                    results = results
                )
            },
            leadingTopBar = {
                SearchTopBar(
                    state = state,
                    controller = controller,
                    callbacks = callbacks,
                    fieldRequester = fieldRequester,
                    micRequester = micRequester,
                    filterRequester = filterRequester
                )
            },
            requestContentFocus = false
        )
    }
}

@Composable
private fun SearchTopBar(
    state: SearchUiState,
    controller: SearchScreenController,
    callbacks: SearchScreenCallbacks,
    fieldRequester: FocusRequester,
    micRequester: FocusRequester,
    filterRequester: FocusRequester
) {
    val focusManager = LocalFocusManager.current
    val showResults = !state.isListening && !state.showSuggestions && state.hasResults
    val moveDown = {
        if (showResults) {
            callbacks.onFocusResultsRequested()
        } else if (state.showSuggestions && !state.isListening && state.suggestions.isNotEmpty()) {
            focusManager.moveFocus(FocusDirection.Down)
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Tokens.Control.gap)
    ) {
        SearchField(
            state = state,
            controller = controller,
            callbacks = callbacks,
            requester = fieldRequester,
            onDown = moveDown
        )
        MicButton(
            state = state,
            controller = controller,
            callbacks = callbacks,
            requester = micRequester,
            onDown = moveDown
        )
        FilterButton(
            state = state,
            controller = controller,
            callbacks = callbacks,
            requester = filterRequester,
            onDown = moveDown
        )
    }
}

@Composable
private fun SearchField(
    state: SearchUiState,
    controller: SearchScreenController,
    callbacks: SearchScreenCallbacks,
    requester: FocusRequester,
    onDown: () -> Unit
) {
    val palette = rememberPalette()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val startKey = if (rtl) Key.DirectionRight else Key.DirectionLeft
    val endKey = if (rtl) Key.DirectionLeft else Key.DirectionRight
    var focused by remember { mutableStateOf(false) }
    val background = if (focused) palette.focusedPill else palette.surface10
    val textColor = if (focused) palette.onFocusedPill else palette.primary
    val hintColor = if (focused) palette.onFocusedPill.copy(alpha = 0.55f) else palette.secondary
    val placeholder = if (state.isListening) {
        stringResource(R.string.search_speak_now)
    } else {
        stringResource(R.string.settings_search)
    }

    BasicTextField(
        value = state.query,
        onValueChange = callbacks::onQueryChanged,
        modifier = Modifier
            .width(SearchFieldWidth)
            .height(Tokens.Control.height)
            .clip(RoundedCornerShape(Tokens.Control.radius))
            .background(background)
            .focusRequester(requester)
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) {
                    return@onPreviewKeyEvent false
                }

                when (event.key) {
                    startKey -> {
                        callbacks.onFocusRailRequested()
                        true
                    }

                    endKey -> {
                        controller.focusMic()
                        true
                    }

                    Key.DirectionDown -> {
                        onDown()
                        true
                    }

                    Key.DirectionUp -> true

                    Key.DirectionCenter -> {
                        callbacks.onKeyboardRequested()
                        true
                    }

                    Key.Enter, Key.NumPadEnter -> {
                        if (state.keyboardFixEnabled) {
                            callbacks.onKeyboardRequested()
                        } else {
                            callbacks.onSearchSubmitted()
                        }
                        true
                    }

                    else -> false
                }
            },
        singleLine = true,
        textStyle = MaterialTheme.typography.titleLarge.copy(color = textColor),
        cursorBrush = SolidColor(palette.accent),
        keyboardOptions = KeyboardOptions(
            imeAction = ImeAction.Search,
            autoCorrectEnabled = if (state.typingCorrectionsDisabled) false else null
        ),
        keyboardActions = KeyboardActions(onSearch = { callbacks.onSearchSubmitted() }),
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier.fillMaxSize().padding(horizontal = Tokens.Control.padding),
                contentAlignment = Alignment.CenterStart
            ) {
                if (state.query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.titleLarge,
                        color = hintColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                innerTextField()
            }
        }
    )
}

@Composable
private fun MicButton(
    state: SearchUiState,
    controller: SearchScreenController,
    callbacks: SearchScreenCallbacks,
    requester: FocusRequester,
    onDown: () -> Unit
) {
    val palette = rememberPalette()
    val context = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    val background = when {
        state.isListening -> palette.accent
        focused -> palette.focusedPill
        else -> palette.surface10
    }
    val tint = when {
        state.isListening -> palette.onAccent
        focused -> palette.onFocusedPill
        else -> palette.inactive
    }
    val transition = rememberInfiniteTransition(label = "voicePulse")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = VoiceMic.THROB_MS.toInt(), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "voicePulsePhase"
    )
    val scale = if (state.isListening) VoiceMic.scaleAt(phase) else 1f

    Box(
        modifier = Modifier
            .size(Tokens.Control.height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(background)
            .focusRequester(requester)
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) {
                    return@onPreviewKeyEvent false
                }

                when (event.key) {
                    Key.DirectionLeft -> {
                        controller.focusField()
                        true
                    }

                    Key.DirectionRight -> {
                        controller.focusFilter()
                        true
                    }

                    Key.DirectionDown -> {
                        onDown()
                        true
                    }

                    Key.DirectionUp -> true

                    else -> false
                }
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = callbacks::onVoiceClicked
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_mic),
            contentDescription = context.getString(R.string.search_by_voice),
            tint = tint,
            modifier = Modifier.size(Tokens.Icon.inline)
        )
    }
}

@Composable
private fun FilterButton(
    state: SearchUiState,
    controller: SearchScreenController,
    callbacks: SearchScreenCallbacks,
    requester: FocusRequester,
    onDown: () -> Unit
) {
    val palette = rememberPalette()
    val context = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    val background = when {
        focused -> palette.focusedPill
        state.filterActive -> palette.accent
        else -> palette.surface10
    }
    val tint = when {
        focused -> palette.onFocusedPill
        state.filterActive -> palette.onAccent
        else -> palette.inactive
    }

    Box(
        modifier = Modifier
            .size(Tokens.Control.height)
            .clip(CircleShape)
            .background(background)
            .focusRequester(requester)
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) {
                    return@onPreviewKeyEvent false
                }

                when (event.key) {
                    Key.DirectionLeft -> {
                        controller.focusMic()
                        true
                    }

                    Key.DirectionDown -> {
                        onDown()
                        true
                    }

                    Key.DirectionUp -> true

                    else -> false
                }
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = callbacks::onFiltersClicked
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_tune),
            contentDescription = context.getString(R.string.search_filters),
            tint = tint,
            modifier = Modifier.size(Tokens.Icon.inline)
        )
    }
}

@Composable
private fun SearchContent(
    state: SearchUiState,
    controller: SearchScreenController,
    callbacks: SearchScreenCallbacks,
    results: ComposeRowsSection
) {
    val palette = rememberPalette()
    val contentLeft = dimensionResource(R.dimen.content_left)
    val endMargin = dimensionResource(R.dimen.grid_end_margin)

    val showListening = state.isListening
    val showSuggestions = !showListening && state.showSuggestions
    val showResults = !showListening && !showSuggestions && state.hasResults
    val showLoading = !showListening && !showSuggestions && state.isLoading && !state.hasResults
    val showEmpty = !showListening && !showSuggestions && !state.hasResults && state.hasSearched && !state.isLoading

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { results },
            update = { view ->
                view.visibility = if (showResults) View.VISIBLE else View.INVISIBLE
            },
            modifier = Modifier.fillMaxSize()
        )

        if (showResults) {
            if (!state.filterSummary.isNullOrEmpty()) {
                FilterSummaryText(
                    summary = state.filterSummary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = FilterSummaryTop, end = endMargin + FilterSummaryEndInset)
                )
            }

            if (state.isLoading) {
                SearchSpinner(
                    size = 20.dp,
                    strokeWidth = 2.dp,
                    color = palette.accent,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = Tokens.Control.gap)
                )
            }
        } else {
            Box(Modifier.fillMaxSize().background(palette.background)) {
                when {
                    showListening -> ListeningContent()

                    showSuggestions -> SuggestionsList(
                        state = state,
                        callbacks = callbacks,
                        contentLeft = contentLeft,
                        endMargin = endMargin
                    )

                    showLoading -> SearchSpinner(
                        size = 36.dp,
                        strokeWidth = 3.dp,
                        color = palette.accent,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = contentLeft)
                    )

                    showEmpty -> EmptyContent(failed = state.searchFailed)
                }
            }
        }
    }
}

@Composable
private fun FilterSummaryText(summary: String, modifier: Modifier = Modifier) {
    val palette = rememberPalette()
    Text(
        text = summary,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = palette.accent,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
private fun SuggestionsList(
    state: SearchUiState,
    callbacks: SearchScreenCallbacks,
    contentLeft: Dp,
    endMargin: Dp
) {
    val palette = rememberPalette()
    val suggestionHeight = dimensionResource(R.dimen.search_suggestion_height)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = contentLeft, end = endMargin)
    ) {
        if (state.query.isEmpty() && state.suggestions.isNotEmpty()) {
            Text(
                text = stringResource(R.string.search_recent_searches),
                style = MaterialTheme.typography.labelLarge,
                color = palette.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = FilterSummaryTop)
            )
        }

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            itemsIndexed(
                items = state.suggestions,
                key = { _, suggestion -> suggestion }
            ) { _, suggestion ->
                SuggestionRow(
                    suggestion = suggestion,
                    height = suggestionHeight,
                    callbacks = callbacks
                )
            }
        }
    }
}

@Composable
private fun SuggestionRow(
    suggestion: String,
    height: Dp,
    callbacks: SearchScreenCallbacks
) {
    val palette = rememberPalette()
    var focused by remember { mutableStateOf(false) }
    var longClicked by remember { mutableStateOf(false) }
    val foreground = if (focused) palette.onFocusedPill else palette.primary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(Tokens.Rail.itemRadius))
            .background(if (focused) palette.focusedPill else Color.Transparent)
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                val center = event.key == Key.DirectionCenter || event.key == Key.Enter
                when {
                    center && event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount > 0 -> {
                        if (!longClicked) {
                            longClicked = true
                            callbacks.onSuggestionLongClicked(suggestion)
                        }
                        true
                    }

                    center && event.type == KeyEventType.KeyUp && longClicked -> {
                        longClicked = false
                        true
                    }

                    event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp -> {
                        longClicked = false
                        callbacks.onFocusFieldRequested()
                        true
                    }

                    event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft -> {
                        longClicked = false
                        callbacks.onFocusRailRequested()
                        true
                    }

                    else -> false
                }
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { callbacks.onSuggestionClicked(suggestion) },
                onLongClick = { callbacks.onSuggestionLongClicked(suggestion) }
            )
            .padding(start = dimensionResource(R.dimen.search_suggestion_icon_start)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            tint = foreground,
            modifier = Modifier.size(Tokens.Icon.inline)
        )
        Spacer(Modifier.width(Tokens.Control.gap))
        Text(
            text = suggestion,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ListeningContent() {
    val palette = rememberPalette()
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        ListeningWave(color = palette.accent)
        Spacer(Modifier.height(Tokens.Control.gap))
        Text(
            text = stringResource(R.string.search_listening),
            style = MaterialTheme.typography.titleLarge,
            color = palette.primary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.search_listening_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.secondary
        )
    }
}

@Composable
private fun ListeningWave(color: Color) {
    val transition = rememberInfiniteTransition(label = "listeningWave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "listeningWavePhase"
    )

    Canvas(Modifier.width(ListeningWaveWidth).height(ListeningWaveHeight)) {
        val count = ListeningWaveCount
        val barWidth = size.width / (count * 2 - 1)
        val gap = barWidth
        for (i in 0 until count) {
            val wave = (sin(2.0 * PI * (phase + i * 0.11)) + 1.0) / 2.0
            val barHeight = size.height * (0.2 + 0.8 * wave).toFloat()
            val left = i * (barWidth + gap)
            val top = (size.height - barHeight) / 2f
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
private fun EmptyContent(failed: Boolean) {
    val palette = rememberPalette()
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(if (failed) R.string.search_error else R.string.search_no_results),
            style = MaterialTheme.typography.titleLarge,
            color = palette.secondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SearchSpinner(
    size: Dp,
    strokeWidth: Dp,
    color: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "searchSpinner")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "searchSpinnerAngle"
    )

    Canvas(modifier.size(size)) {
        val stroke = strokeWidth.toPx()
        val inset = stroke / 2f
        drawArc(
            color = color,
            startAngle = angle,
            sweepAngle = 270f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(this.size.width - stroke, this.size.height - stroke),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
    }
}
