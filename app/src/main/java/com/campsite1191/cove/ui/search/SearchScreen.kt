@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.ui.ExperimentalComposeUiApi::class
)

package com.campsite1191.cove.ui.search

import android.view.ViewTreeObserver
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.browse.ComposeRowsSection
import com.campsite1191.cove.ui.browse.RowsContent
import com.campsite1191.cove.ui.components.BrowseShell
import com.campsite1191.cove.ui.components.CoveIconButton
import com.campsite1191.cove.ui.components.CovePillButton
import com.campsite1191.cove.ui.components.ShellController
import com.campsite1191.cove.ui.components.ShellHost
import com.campsite1191.cove.ui.components.ShellState
import com.campsite1191.cove.ui.components.Tokens
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.flow.distinctUntilChanged

// Wide enough for a full query at 10-foot size, while leaving room for the end-aligned clock when the
// rail expands (255dp) on a 960dp-wide TV screen.
private val SearchFieldWidth = 423.dp
private val FilterSummaryTop = 4.dp
private val ListeningWaveWidth = 132.dp
private val ListeningWaveHeight = 48.dp
private val ListeningWaveCount = 9
private val FocusedControlScale = 1.06f

/**
 * The Search destination rendered in the shared TV shell with the Material 3 Expressive system:
 * expressive color roles, shapes, motion and loading indicator, while keeping TV D-pad focus behavior.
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
    val fieldRequester = remember { FocusRequester() }
    val micRequester = remember { FocusRequester() }
    val filterRequester = remember { FocusRequester() }
    val suggestionRequester = remember { FocusRequester() }
    val filterSummaryRequester = remember { FocusRequester() }
    val retryRequester = remember { FocusRequester() }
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
        controller.updateWindowFocused(view.hasWindowFocus())
        val listener = ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
            controller.updateWindowFocused(hasFocus)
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

    var filterDialogWasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(state.showFilterDialog) {
        if (filterDialogWasOpen && !state.showFilterDialog) {
            var waitFrames = 0
            while (waitFrames < 30 && !view.hasWindowFocus()) {
                withFrameNanos { }
                waitFrames++
            }
            controller.focusFilter()
        }
        filterDialogWasOpen = state.showFilterDialog
    }

    Box(Modifier.fillMaxSize()) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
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
                        results = results,
                        suggestionRequester = suggestionRequester,
                        filterSummaryRequester = filterSummaryRequester,
                        retryRequester = retryRequester
                    )
                },
                leadingTopBar = {
                    SearchTopBar(
                        state = state,
                        controller = controller,
                        callbacks = callbacks,
                        fieldRequester = fieldRequester,
                        micRequester = micRequester,
                        filterRequester = filterRequester,
                        suggestionRequester = suggestionRequester,
                        filterSummaryRequester = filterSummaryRequester,
                        retryRequester = retryRequester
                    )
                },
                requestContentFocus = false
            )
        }

        if (state.showFilterDialog) {
            SearchFilterDialog(
                selection = state.filterSelection,
                onSelectionChanged = callbacks::onFilterSelectionChanged,
                onDismiss = callbacks::onFilterDialogDismissed
            )
        }

        state.historyDialogQuery?.let { query ->
            SearchHistoryDialog(
                query = query,
                onEdit = callbacks::onSearchHistoryEdit,
                onRemove = { callbacks.onSearchHistoryRemoved(query) },
                onClear = callbacks::onSearchHistoryCleared,
                onDismiss = callbacks::onHistoryDialogDismissed
            )
        }
    }
}

@Composable
private fun SearchTopBar(
    state: SearchUiState,
    controller: SearchScreenController,
    callbacks: SearchScreenCallbacks,
    fieldRequester: FocusRequester,
    micRequester: FocusRequester,
    filterRequester: FocusRequester,
    suggestionRequester: FocusRequester,
    filterSummaryRequester: FocusRequester,
    retryRequester: FocusRequester
) {
    val focusManager = LocalFocusManager.current
    val showResults = !state.isListening && !state.showSuggestions && state.hasResults
    val showFilterSummary = state.filterActive && state.hasSearched &&
        !state.showSuggestions && !state.isListening && !state.filterSummary.isNullOrEmpty()
    val moveDown: () -> Unit = {
        if (showResults) {
            callbacks.onFocusResultsRequested()
        } else if (state.showSuggestions && !state.isListening && state.suggestions.isNotEmpty()) {
            try {
                suggestionRequester.requestFocus()
            } catch (e: IllegalStateException) {
                focusManager.moveFocus(FocusDirection.Down)
            }
        } else if (state.searchFailed) {
            retryRequester.tryRequestFocus()
        }
    }
    val moveDownFromFilter: () -> Unit = {
        if (showFilterSummary) {
            filterSummaryRequester.tryRequestFocus()
        } else {
            moveDown()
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
        if (state.query.isNotEmpty()) {
            ClearQueryButton(
                onClick = callbacks::onClearQueryClicked,
                onDown = moveDown
            )
        }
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
            onDown = moveDownFromFilter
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
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val startKey = if (rtl) Key.DirectionRight else Key.DirectionLeft
    val micKey = if (rtl) Key.DirectionLeft else Key.DirectionRight
    var focused by remember { mutableStateOf(false) }
    val fieldState = rememberTextFieldState(state.query, initialSelection = TextRange(state.query.length))
    val currentQuery by rememberUpdatedState(state.query)

    LaunchedEffect(state.query) {
        if (fieldState.text.toString() != state.query) {
            fieldState.setTextAndPlaceCursorAtEnd(state.query)
        }
    }

    LaunchedEffect(fieldState) {
        snapshotFlow { fieldState.text.toString() }.distinctUntilChanged().collect { text ->
            if (text != currentQuery) {
                callbacks.onQueryChanged(text)
            }
        }
    }

    val background by animateColorAsState(
        targetValue = if (focused) colorScheme.inverseSurface else colorScheme.surfaceContainerHigh,
        animationSpec = motionScheme.defaultEffectsSpec(),
        label = "searchFieldBackground"
    )
    val textColor by animateColorAsState(
        targetValue = if (focused) colorScheme.inverseOnSurface else colorScheme.onSurface,
        animationSpec = motionScheme.defaultEffectsSpec(),
        label = "searchFieldText"
    )
    val hintColor by animateColorAsState(
        targetValue = if (focused) colorScheme.inverseOnSurface.copy(alpha = 0.55f) else colorScheme.onSurfaceVariant,
        animationSpec = motionScheme.defaultEffectsSpec(),
        label = "searchFieldHint"
    )
    val focusManager = LocalFocusManager.current
    val view = LocalView.current
    val placeholder = if (state.isListening) {
        stringResource(R.string.search_speak_now)
    } else {
        stringResource(R.string.settings_search)
    }

    TextField(
        state = fieldState,
        modifier = Modifier
            .width(SearchFieldWidth)
            .height(Tokens.Control.height)
            .focusRequester(requester)
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) {
                    return@onPreviewKeyEvent false
                }

                when (event.key) {
                    startKey -> {
                        val selection = fieldState.selection
                        val moved = if (selection.collapsed) {
                            TextRange((selection.start - 1).coerceAtLeast(0))
                        } else {
                            TextRange(selection.min)
                        }
                        if (moved != selection) {
                            fieldState.edit { this.selection = moved }
                        }
                        true
                    }

                    micKey -> {
                        controller.focusMic()
                        true
                    }

                    Key.DirectionDown -> {
                        onDown()
                        true
                    }

                    Key.DirectionUp -> true

                    // While the keyboard is hidden, the field's focus-exit handling swallows Back
                    Key.Back -> {
                        focusManager.clearFocus(force = true)
                        view.postDelayed({ callbacks.onFocusRailRequested() }, 50)
                        true
                    }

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
        textStyle = MaterialTheme.typography.titleLargeEmphasized.copy(color = textColor),
        placeholder = if (state.query.isEmpty()) {
            {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.titleLarge,
                    color = hintColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(
            imeAction = ImeAction.Search,
            autoCorrectEnabled = if (state.typingCorrectionsDisabled) false else null
        ),
        onKeyboardAction = { callbacks.onSearchSubmitted() },
        lineLimits = TextFieldLineLimits.SingleLine,
        shape = MaterialTheme.shapes.extraLargeIncreased,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = background,
            unfocusedContainerColor = background,
            focusedTextColor = textColor,
            unfocusedTextColor = textColor,
            focusedPlaceholderColor = hintColor,
            unfocusedPlaceholderColor = hintColor,
            cursorColor = colorScheme.primary,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent
        ),
        contentPadding = PaddingValues(horizontal = Tokens.Control.padding)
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
    val colorScheme = MaterialTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val fieldKey = if (rtl) Key.DirectionRight else Key.DirectionLeft
    val filterKey = if (rtl) Key.DirectionLeft else Key.DirectionRight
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
    val pulseScale = if (state.isListening) VoiceMic.scaleAt(phase) else 1f
    val container = if (state.isListening) colorScheme.primary else colorScheme.surfaceContainerHigh
    val content = if (state.isListening) colorScheme.onPrimary else colorScheme.onSurfaceVariant
    val focusedContainer = if (state.isListening) colorScheme.primary else colorScheme.inverseSurface
    val focusedContent = if (state.isListening) colorScheme.onPrimary else colorScheme.inverseOnSurface

    CoveIconButton(
        onClick = callbacks::onVoiceClicked,
        modifier = Modifier
            .size(Tokens.Control.height)
            .graphicsLayer {
                scaleX = pulseScale
                scaleY = pulseScale
            }
            .focusRequester(requester)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) {
                    return@onPreviewKeyEvent false
                }

                when (event.key) {
                    fieldKey -> {
                        controller.focusField()
                        true
                    }

                    filterKey -> {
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
            },
        shape = MaterialShapes.Circle.toShape(),
        containerColor = container,
        contentColor = content,
        focusedContainerColor = focusedContainer,
        focusedContentColor = focusedContent,
        focusedScale = FocusedControlScale
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_mic),
            contentDescription = stringResource(R.string.search_by_voice),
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
    val colorScheme = MaterialTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val micKey = if (rtl) Key.DirectionRight else Key.DirectionLeft
    val edgeKey = if (rtl) Key.DirectionLeft else Key.DirectionRight
    val container = if (state.filterActive) colorScheme.primary else colorScheme.surfaceContainerHigh
    val content = if (state.filterActive) colorScheme.onPrimary else colorScheme.onSurfaceVariant

    CoveIconButton(
        onClick = callbacks::onFiltersClicked,
        modifier = Modifier
            .size(Tokens.Control.height)
            .focusRequester(requester)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) {
                    return@onPreviewKeyEvent false
                }

                when (event.key) {
                    micKey -> {
                        controller.focusMic()
                        true
                    }

                    edgeKey -> true

                    Key.DirectionDown -> {
                        onDown()
                        true
                    }

                    Key.DirectionUp -> true

                    else -> false
                }
            },
        shape = MaterialShapes.Circle.toShape(),
        containerColor = container,
        contentColor = content,
        focusedContainerColor = colorScheme.inverseSurface,
        focusedContentColor = colorScheme.inverseOnSurface,
        focusedScale = FocusedControlScale
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_tune),
            contentDescription = stringResource(R.string.search_filters),
            modifier = Modifier.size(Tokens.Icon.inline)
        )
    }
}

@Composable
private fun SearchContent(
    state: SearchUiState,
    controller: SearchScreenController,
    callbacks: SearchScreenCallbacks,
    results: ComposeRowsSection,
    suggestionRequester: FocusRequester,
    filterSummaryRequester: FocusRequester,
    retryRequester: FocusRequester
) {
    val colorScheme = MaterialTheme.colorScheme
    val contentLeft = dimensionResource(R.dimen.content_left)
    val endMargin = dimensionResource(R.dimen.grid_end_margin)

    val showListening = state.isListening
    val showSuggestions = !showListening && state.showSuggestions
    val showResults = !showListening && !showSuggestions && state.hasResults
    val showLoading = !showListening && !showSuggestions && state.isLoading && !state.hasResults
    val showEmpty = !showListening && !showSuggestions && !state.hasResults && state.hasSearched && !state.isLoading

    Box(Modifier.fillMaxSize()) {
        if (showResults) {
            RowsContent(results)

            if (state.isLoading) {
                com.campsite1191.cove.ui.components.ExpressiveLoadingIndicator(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 12.dp, end = endMargin),
                    contained = true
                )
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = colorScheme.background
            ) {
                Box(Modifier.fillMaxSize()) {
                    when {
                        showListening -> ListeningContent(state)

                        state.voiceError != null -> VoiceErrorContent(
                            error = state.voiceError,
                            callbacks = callbacks,
                            retryRequester = retryRequester
                        )

                        showSuggestions -> SuggestionsList(
                            state = state,
                            callbacks = callbacks,
                            contentLeft = contentLeft,
                            endMargin = endMargin,
                            firstRequester = suggestionRequester
                        )

                        showLoading -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = contentLeft, end = endMargin),
                            contentAlignment = Alignment.Center
                        ) {
                            com.campsite1191.cove.ui.components.ExpressiveLoadingIndicator(contained = false)
                        }

                        showEmpty -> EmptyContent(
                            failed = state.searchFailed,
                            retryRequester = retryRequester,
                            onRetry = callbacks::onSearchSubmitted,
                            onFocusField = callbacks::onFocusFieldRequested
                        )
                    }
                }
            }
        }

        val showFilterSummary = state.filterActive && state.hasSearched &&
            !state.showSuggestions && !state.isListening && !state.filterSummary.isNullOrEmpty()
        if (showFilterSummary) {
            FilterSummaryActions(
                summary = state.filterSummary.orEmpty(),
                requester = filterSummaryRequester,
                retryRequester = retryRequester,
                hasResults = state.hasResults,
                canRetry = state.searchFailed,
                onClear = callbacks::onClearFiltersClicked,
                onFocusField = callbacks::onFocusFieldRequested,
                onFocusResults = callbacks::onFocusResultsRequested,
                onRetry = callbacks::onSearchSubmitted,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = FilterSummaryTop, end = endMargin)
            )
        }
    }
}

@Composable
private fun FilterSummaryText(summary: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_tune),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.labelLargeEmphasized,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FilterSummaryActions(
    summary: String,
    requester: FocusRequester,
    retryRequester: FocusRequester,
    hasResults: Boolean,
    canRetry: Boolean,
    onClear: () -> Unit,
    onFocusField: () -> Unit,
    onFocusResults: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterSummaryText(summary)

        val colorScheme = MaterialTheme.colorScheme
        val motionScheme = MaterialTheme.motionScheme
        var focused by remember { mutableStateOf(false) }
        val background by animateColorAsState(
            targetValue = if (focused) colorScheme.inverseSurface else colorScheme.surfaceContainerHigh,
            animationSpec = motionScheme.defaultEffectsSpec(),
            label = "clearFiltersBackground"
        )
        val foreground by animateColorAsState(
            targetValue = if (focused) colorScheme.inverseOnSurface else colorScheme.onSurface,
            animationSpec = motionScheme.defaultEffectsSpec(),
            label = "clearFiltersForeground"
        )

        Surface(
            modifier = Modifier
                .heightIn(min = 32.dp)
                .focusRequester(requester)
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                        when {
                            canRetry -> retryRequester.tryRequestFocus()
                            hasResults -> onFocusResults()
                            else -> onFocusField()
                        }
                        true
                    } else {
                        false
                    }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onClear
                ),
            shape = MaterialTheme.shapes.extraLarge,
            color = background,
            contentColor = foreground
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.search_clear_filters),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = foreground,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SuggestionsList(
    state: SearchUiState,
    callbacks: SearchScreenCallbacks,
    contentLeft: Dp,
    endMargin: Dp,
    firstRequester: FocusRequester
) {
    val suggestionHeight = dimensionResource(R.dimen.search_suggestion_height)
    val requesters = remember(state.suggestions, firstRequester) {
        List(state.suggestions.size) { index ->
            if (index == 0) firstRequester else FocusRequester()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = contentLeft, end = endMargin)
    ) {
        if (state.suggestions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = FilterSummaryTop),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(
                        if (state.query.isEmpty()) R.string.search_recent_searches else R.string.search_suggestions
                    ),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (state.query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.search_history_hint),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        maxLines = 1
                    )
                }
            }
        } else if (state.query.isEmpty() && !state.isLoading && !state.hasSearched) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.search_empty_prompt),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            itemsIndexed(
                items = state.suggestions,
                key = { _, suggestion -> suggestion }
            ) { index, suggestion ->
                SuggestionRow(
                    suggestion = suggestion,
                    query = state.query,
                    height = suggestionHeight,
                    isFirst = index == 0,
                    isLast = index == state.suggestions.lastIndex,
                    callbacks = callbacks,
                    requester = requesters.getOrNull(index),
                    previousRequester = requesters.getOrNull(index - 1),
                    nextRequester = requesters.getOrNull(index + 1)
                )
            }
        }
    }
}

@Composable
private fun SuggestionRow(
    suggestion: String,
    query: String,
    height: Dp,
    isFirst: Boolean,
    isLast: Boolean,
    callbacks: SearchScreenCallbacks,
    requester: FocusRequester? = null,
    previousRequester: FocusRequester? = null,
    nextRequester: FocusRequester? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val startKey = if (rtl) Key.DirectionRight else Key.DirectionLeft
    val endKey = if (rtl) Key.DirectionLeft else Key.DirectionRight
    var focused by remember { mutableStateOf(false) }
    var longClicked by remember { mutableStateOf(false) }
    val background by animateColorAsState(
        targetValue = if (focused) colorScheme.inverseSurface else Color.Transparent,
        animationSpec = motionScheme.defaultEffectsSpec(),
        label = "suggestionBackground"
    )
    val foreground by animateColorAsState(
        targetValue = if (focused) colorScheme.inverseOnSurface else colorScheme.onSurface,
        animationSpec = motionScheme.defaultEffectsSpec(),
        label = "suggestionForeground"
    )
    val highlightedSuggestion = remember(suggestion, query, focused, foreground, colorScheme.primary) {
        buildAnnotatedString {
            val matchStart = if (query.isBlank()) -1 else suggestion.indexOf(query, ignoreCase = true)
            if (matchStart < 0) {
                append(suggestion)
            } else {
                val matchEnd = matchStart + query.length
                append(suggestion.substring(0, matchStart))
                withStyle(
                    SpanStyle(
                        color = if (focused) foreground else colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                ) {
                    append(suggestion.substring(matchStart, matchEnd))
                }
                append(suggestion.substring(matchEnd))
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .then(if (requester != null) Modifier.focusRequester(requester) else Modifier)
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
                        if (isFirst) {
                            callbacks.onFocusFieldRequested()
                            true
                        } else {
                            previousRequester.tryRequestFocus()
                        }
                    }

                    event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown -> {
                        longClicked = false
                        if (isLast) {
                            true
                        } else {
                            nextRequester.tryRequestFocus()
                        }
                    }

                    event.type == KeyEventType.KeyDown && event.key == startKey -> {
                        longClicked = false
                        callbacks.onFocusRailRequested()
                        true
                    }

                    event.type == KeyEventType.KeyDown && event.key == endKey -> {
                        longClicked = false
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
            ),
        shape = MaterialTheme.shapes.large,
        color = background,
        contentColor = foreground
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = dimensionResource(R.dimen.search_suggestion_icon_start)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(if (query.isEmpty()) R.drawable.ic_history else R.drawable.ic_search),
                contentDescription = null,
                tint = foreground,
                modifier = Modifier.size(Tokens.Icon.inline)
            )
            Spacer(Modifier.width(Tokens.Control.gap))
            Text(
                text = highlightedSuggestion,
                style = MaterialTheme.typography.labelLargeEmphasized,
                color = foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun FocusRequester?.tryRequestFocus(): Boolean {
    if (this == null) {
        return false
    }
    return try {
        requestFocus()
        true
    } catch (e: IllegalStateException) {
        false
    }
}

@Composable
private fun ClearQueryButton(
    onClick: () -> Unit,
    onDown: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    CoveIconButton(
        onClick = onClick,
        modifier = Modifier
            .size(Tokens.Control.height)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                    onDown()
                    true
                } else {
                    false
                }
            },
        shape = MaterialShapes.Circle.toShape(),
        containerColor = colorScheme.surfaceContainerHigh,
        contentColor = colorScheme.onSurfaceVariant,
        focusedContainerColor = colorScheme.inverseSurface,
        focusedContentColor = colorScheme.inverseOnSurface,
        focusedScale = 1.06f
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_close),
            contentDescription = stringResource(R.string.search_clear_query),
            modifier = Modifier.size(Tokens.Icon.inline)
        )
    }
}

@Composable
private fun ListeningContent(state: SearchUiState) {
    val colorScheme = MaterialTheme.colorScheme
    val heading = when (state.voiceState) {
        VoiceState.Speaking -> stringResource(R.string.search_hearing_you)
        VoiceState.Processing -> stringResource(R.string.search_processing_voice)
        else -> stringResource(R.string.search_listening)
    }
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        ListeningWave(
            color = colorScheme.primary,
            voiceState = state.voiceState,
            rmsLevel = state.voiceRmsLevel
        )
        Spacer(Modifier.height(Tokens.Control.gap))
        Text(
            text = heading,
            style = MaterialTheme.typography.titleLargeEmphasized,
            color = colorScheme.onSurface
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (state.query.isNotBlank()) state.query else stringResource(R.string.search_listening_hint),
            style = if (state.query.isNotBlank()) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.bodyMedium,
            color = if (state.query.isNotBlank()) colorScheme.primary else colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.search_voice_cancel_hint),
            style = MaterialTheme.typography.labelMedium,
            color = colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
        )
    }
}

@Composable
private fun VoiceErrorContent(
    error: VoiceError,
    callbacks: SearchScreenCallbacks,
    retryRequester: FocusRequester
) {
    val colorScheme = MaterialTheme.colorScheme
    val message = when (error) {
        VoiceError.NO_MATCH -> stringResource(R.string.search_voice_error_no_match)
        VoiceError.TIMEOUT -> stringResource(R.string.search_voice_error_timeout)
        VoiceError.NETWORK -> stringResource(R.string.search_voice_error_network)
        VoiceError.AUDIO -> stringResource(R.string.search_voice_error_audio)
        VoiceError.PERMISSION, VoiceError.UNAVAILABLE, VoiceError.BUSY -> stringResource(R.string.search_voice_error_unavailable)
    }
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.titleLargeEmphasized,
            color = colorScheme.onSurface
        )
        Spacer(Modifier.height(Tokens.Control.gap))
        Row(horizontalArrangement = Arrangement.spacedBy(Tokens.Control.gap)) {
            CovePillButton(
                onClick = callbacks::onVoiceClicked,
                modifier = Modifier.focusRequester(retryRequester)
            ) {
                Text(stringResource(R.string.search_voice_try_again))
            }
            CovePillButton(
                onClick = callbacks::onKeyboardRequested
            ) {
                Text(stringResource(R.string.search_voice_type_instead))
            }
        }
    }
}

@Composable
private fun ListeningWave(
    color: Color,
    voiceState: VoiceState,
    rmsLevel: Float
) {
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
    val targetBoost = when (voiceState) {
        VoiceState.Speaking -> 0.35f + 0.65f * rmsLevel.coerceIn(0f, 1f)
        VoiceState.Processing -> 0.28f
        else -> 0.42f
    }
    val amplitudeBoost by animateFloatAsState(
        targetValue = targetBoost,
        animationSpec = tween(durationMillis = 90),
        label = "listeningWaveRms"
    )

    Canvas(Modifier.width(ListeningWaveWidth).height(ListeningWaveHeight)) {
        val count = ListeningWaveCount
        val barWidth = size.width / (count * 2 - 1)
        val gap = barWidth
        for (i in 0 until count) {
            val wave = (sin(2.0 * PI * (phase + i * 0.11)) + 1.0) / 2.0
            val barHeight = size.height * (0.2f + 0.8f * wave.toFloat() * amplitudeBoost)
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
private fun EmptyContent(
    failed: Boolean,
    retryRequester: FocusRequester,
    onRetry: () -> Unit,
    onFocusField: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(if (failed) R.string.search_error else R.string.search_no_results),
            style = MaterialTheme.typography.titleLargeEmphasized,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        if (failed) {
            Spacer(Modifier.height(Tokens.Control.gap))
            RetryButton(
                requester = retryRequester,
                onRetry = onRetry,
                onFocusField = onFocusField
            )
        }
    }
}

@Composable
private fun RetryButton(
    requester: FocusRequester,
    onRetry: () -> Unit,
    onFocusField: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    CovePillButton(
        onClick = onRetry,
        modifier = Modifier
            .heightIn(min = Tokens.Control.height)
            .focusRequester(requester)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp) {
                    onFocusField()
                    true
                } else {
                    false
                }
            },
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = colorScheme.primary,
        contentColor = colorScheme.onPrimary,
        focusedContainerColor = colorScheme.inverseSurface,
        focusedContentColor = colorScheme.inverseOnSurface,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
    ) {
        Text(
            text = stringResource(R.string.try_again),
            style = MaterialTheme.typography.labelLargeEmphasized,
            maxLines = 1
        )
    }
}
