@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.campsite1191.cove.ui.modern.search

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.campsite1191.cove.R
import com.campsite1191.cove.media.mediaserviceinterfaces.data.SearchOptions
import com.campsite1191.cove.model.search.SearchFilterSelection

private data class FilterOption(@StringRes val label: Int, val value: Int)

private val UploadDateOptions = listOf(
    FilterOption(R.string.upload_date_any, 0),
    FilterOption(R.string.upload_date_last_hour, SearchOptions.UPLOAD_DATE_LAST_HOUR),
    FilterOption(R.string.upload_date_today, SearchOptions.UPLOAD_DATE_TODAY),
    FilterOption(R.string.upload_date_this_week, SearchOptions.UPLOAD_DATE_THIS_WEEK),
    FilterOption(R.string.upload_date_this_month, SearchOptions.UPLOAD_DATE_THIS_MONTH),
    FilterOption(R.string.upload_date_this_year, SearchOptions.UPLOAD_DATE_THIS_YEAR)
)

private val DurationOptions = listOf(
    FilterOption(R.string.video_duration_any, 0),
    FilterOption(R.string.video_duration_under_4, SearchOptions.DURATION_UNDER_4),
    FilterOption(R.string.video_duration_between_4_20, SearchOptions.DURATION_BETWEEN_4_20),
    FilterOption(R.string.video_duration_over_20, SearchOptions.DURATION_OVER_20)
)

private val TypeOptions = listOf(
    FilterOption(R.string.content_type_any, 0),
    FilterOption(R.string.content_type_video, SearchOptions.TYPE_VIDEO),
    FilterOption(R.string.content_type_channel, SearchOptions.TYPE_CHANNEL),
    FilterOption(R.string.content_type_playlist, SearchOptions.TYPE_PLAYLIST),
    FilterOption(R.string.content_type_movie, SearchOptions.TYPE_MOVIE)
)

private val FeatureOptions = listOf(
    FilterOption(R.string.video_feature_live, SearchOptions.FEATURE_LIVE),
    FilterOption(R.string.video_feature_4k, SearchOptions.FEATURE_4K),
    FilterOption(R.string.video_feature_hdr, SearchOptions.FEATURE_HDR)
)

// No upload date or rating: YouTube ignores both since its January 2026 filter change (the results come in the
// relevance order), and the results don't carry what a local sort would need (no rating; only an "N days ago"
// in the UI language, for the first page loaded)
private val SortOptions = listOf(
    FilterOption(R.string.sort_by_relevance, 0),
    FilterOption(R.string.sort_by_views, SearchOptions.SORT_BY_VIEW_COUNT)
)

/**
 * The Search filter and sort dialog in Material 3 Expressive: a centered surface over the dimmed screen,
 * with one chip group per category and D-pad focus moving between chips. A choice applies as it is picked,
 * so the search behind the dialog reloads right away; Back or Done closes it.
 */
@Composable
internal fun SearchFilterDialog(
    selection: SearchFilterSelection,
    onSelectionChanged: (SearchFilterSelection) -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    val initialRequester = remember { FocusRequester() }
    var initialFocused by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(false) }

    val dialogScale by animateFloatAsState(
        targetValue = if (shown) 1f else 0.92f,
        animationSpec = motionScheme.defaultSpatialSpec(),
        label = "filterDialogScale"
    )
    val dialogAlpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = motionScheme.defaultEffectsSpec(),
        label = "filterDialogAlpha"
    )
    val scrimAlpha by animateFloatAsState(
        targetValue = if (shown) 0.72f else 0f,
        animationSpec = motionScheme.defaultEffectsSpec(),
        label = "filterDialogScrim"
    )

    LaunchedEffect(Unit) {
        shown = true
        repeat(30) {
            withFrameNanos { }
            if (initialFocused) {
                return@LaunchedEffect
            }
            try {
                initialRequester.requestFocus()
            } catch (e: IllegalStateException) {
                // Not attached yet
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(colorScheme.scrim.copy(alpha = scrimAlpha)),
            contentAlignment = Alignment.Center
        ) {
            val dialogWidth = minOf(maxWidth * 0.84f, 820.dp)
            val dialogMaxHeight = maxHeight * 0.9f
            val scrollMaxHeight = (dialogMaxHeight - 112.dp).coerceAtLeast(120.dp)

            Surface(
                modifier = Modifier
                    .width(dialogWidth)
                    .heightIn(max = dialogMaxHeight)
                    .graphicsLayer {
                        scaleX = dialogScale
                        scaleY = dialogScale
                        alpha = dialogAlpha
                    },
                shape = MaterialTheme.shapes.extraLarge,
                color = colorScheme.surfaceContainerHigh.compositeOver(colorScheme.background),
                contentColor = colorScheme.onSurface,
                tonalElevation = 3.dp,
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.search_filters),
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(Modifier.height(8.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = scrollMaxHeight)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilterRadioCategory(
                            titleRes = R.string.upload_date,
                            options = UploadDateOptions,
                            selectedValue = selection.uploadDate,
                            initialRequester = initialRequester,
                            onInitialFocused = { initialFocused = true },
                            onSelected = { onSelectionChanged(selection.copy(uploadDate = it)) }
                        )
                        FilterRadioCategory(
                            titleRes = R.string.video_duration,
                            options = DurationOptions,
                            selectedValue = selection.duration,
                            onSelected = { onSelectionChanged(selection.copy(duration = it)) }
                        )
                        FilterRadioCategory(
                            titleRes = R.string.content_type,
                            options = TypeOptions,
                            selectedValue = selection.type,
                            onSelected = { onSelectionChanged(selection.copy(type = it)) }
                        )
                        FilterFeatureCategory(
                            selectedMask = selection.features,
                            onToggled = { value, selected ->
                                val features = if (selected) {
                                    selection.features or value
                                } else {
                                    selection.features and value.inv()
                                }
                                onSelectionChanged(selection.copy(features = features))
                            }
                        )
                        FilterRadioCategory(
                            titleRes = R.string.search_sorting,
                            options = SortOptions,
                            selectedValue = selection.sort,
                            onSelected = { onSelectionChanged(selection.copy(sort = it)) }
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        DialogActionButton(
                            labelRes = R.string.msg_done,
                            onClick = onDismiss
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterRadioCategory(
    @StringRes titleRes: Int,
    options: List<FilterOption>,
    selectedValue: Int,
    onSelected: (Int) -> Unit,
    initialRequester: FocusRequester? = null,
    onInitialFocused: (() -> Unit)? = null
) {
    FilterCategory(titleRes = titleRes) {
        options.forEach { option ->
            val selected = option.value == selectedValue
            val requester = initialRequester?.takeIf { selected }
            FilterChip(
                label = stringResource(option.label),
                selected = selected,
                onClick = { onSelected(option.value) },
                requester = requester,
                onFocused = if (requester != null) {
                    { focused -> if (focused) onInitialFocused?.invoke() }
                } else {
                    null
                }
            )
        }
    }
}

@Composable
private fun FilterFeatureCategory(
    selectedMask: Int,
    onToggled: (value: Int, selected: Boolean) -> Unit
) {
    FilterCategory(titleRes = R.string.video_features) {
        FeatureOptions.forEach { option ->
            val selected = (selectedMask and option.value) == option.value
            FilterChip(
                label = stringResource(option.label),
                selected = selected,
                onClick = { onToggled(option.value, !selected) }
            )
        }
    }
}

@Composable
private fun FilterCategory(
    @StringRes titleRes: Int,
    content: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun FilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    requester: FocusRequester? = null,
    onFocused: ((Boolean) -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    var focused by remember { mutableStateOf(false) }

    val container by animateColorAsState(
        targetValue = when {
            focused -> colorScheme.inverseSurface
            selected -> colorScheme.primaryContainer
            else -> colorScheme.surfaceContainerHigh
        },
        animationSpec = motionScheme.defaultEffectsSpec(),
        label = "filterChipContainer"
    )
    val content by animateColorAsState(
        targetValue = when {
            focused -> colorScheme.inverseOnSurface
            selected -> colorScheme.onPrimaryContainer
            else -> colorScheme.onSurfaceVariant
        },
        animationSpec = motionScheme.defaultEffectsSpec(),
        label = "filterChipContent"
    )
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.04f else 1f,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "filterChipScale"
    )

    Surface(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(if (requester != null) Modifier.focusRequester(requester) else Modifier)
            .onFocusChanged {
                focused = it.isFocused
                onFocused?.invoke(it.isFocused)
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        shape = MaterialTheme.shapes.extraLarge,
        color = container,
        contentColor = content
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 34.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLargeEmphasized,
                color = content,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DialogActionButton(
    @StringRes labelRes: Int,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }

    val container by animateColorAsState(
        targetValue = if (focused) colorScheme.inverseSurface else colorScheme.primary,
        animationSpec = motionScheme.defaultEffectsSpec(),
        label = "filterDoneContainer"
    )
    val content by animateColorAsState(
        targetValue = if (focused) colorScheme.inverseOnSurface else colorScheme.onPrimary,
        animationSpec = motionScheme.defaultEffectsSpec(),
        label = "filterDoneContent"
    )
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.05f else 1f,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "filterDoneScale"
    )

    Surface(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                    focusManager.moveFocus(FocusDirection.Up)
                    true
                } else {
                    false
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        shape = MaterialTheme.shapes.extraLarge,
        color = container,
        contentColor = content
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = 38.dp)
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.labelLargeEmphasized,
                color = content,
                maxLines = 1
            )
        }
    }
}
