@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class
)

package com.campsite1191.cove.ui.playback

import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.dimensionResource
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.unit.dp
import com.campsite1191.cove.R
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.VideoCard

/**
 * One suggestions row as the Compose host draws it: the row's title and its cards, with the size of
 * the cards (chapters are smaller, see ComposePlaybackController).
 */
@Immutable
data class SuggestionRowModel(
    val title: String,
    val videos: ImmutableList<Video>,
    val cardWidthPx: Int,
    val thumbHeightPx: Int,
    val textAreaPx: Int
)

/** A focus to give a card on the next frame: its row and index, and which request it is. */
@Immutable
data class SuggestionFocusRequest(val row: Int, val item: Int, val generation: Long)

/**
 * The suggestions shown over the Cove player, read by Compose and written by ComposePlaybackController
 * as the player's VideoGroupObjectAdapters change.
 */
@Stable
class PlaybackSuggestionsState {
    var rows by mutableStateOf<ImmutableList<SuggestionRowModel>>(persistentListOf())

    /** Bumped whenever a row's cards change in place (a continuation, a sync). */
    var revision by mutableLongStateOf(0L)

    var focusRequest by mutableStateOf(SuggestionFocusRequest(-1, -1, 0L))

    fun requestFocus(row: Int, item: Int) {
        focusRequest = SuggestionFocusRequest(row, item, focusRequest.generation + 1)
    }
}

/** What the Compose suggestions ask of the player. */
interface PlaybackSuggestionsCallbacks {
    fun onItemClicked(video: Video)
    fun onItemLongClicked(video: Video)

    /** A card took the focus: its row and index, for the background and the row continuation. */
    fun onItemFocused(row: Int, item: Int, video: Video)

    /** The focus came into, or left, the suggestions as a whole. */
    fun onSuggestionsFocusChanged(focused: Boolean)
}

/** Sets the suggestions content. For the fragment, which owns the player. */
fun ComposeView.setPlaybackSuggestionsContent(
    state: PlaybackSuggestionsState,
    callbacks: PlaybackSuggestionsCallbacks
) {
    setContent {
        CoveTheme {
            PlaybackSuggestions(state, callbacks)
        }
    }
}

/**
 * The suggestions rows in Compose: a column of titled rows, each a horizontal list of the existing
 * [VideoCard]s. Same rows, titles and card sizes as the Leanback rows it replaces.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlaybackSuggestions(state: PlaybackSuggestionsState, callbacks: PlaybackSuggestionsCallbacks) {
    val colorScheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val rows = state.rows
    val revision = state.revision
    val focusRequest = state.focusRequest
    val listState = rememberLazyListState()
    val defaultBringIntoViewSpec = LocalBringIntoViewSpec.current
    val noOpBringIntoViewSpec = remember {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
        }
    }

    LaunchedEffect(focusRequest.row, rows.size) {
        if (focusRequest.row in rows.indices) {
            listState.scrollToItem(focusRequest.row)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .onFocusChanged { callbacks.onSuggestionsFocusChanged(it.hasFocus) }
    ) {
        CompositionLocalProvider(LocalBringIntoViewSpec provides noOpBringIntoViewSpec) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    top = dimensionResource(R.dimen.tile_top_margin),
                    bottom = dimensionResource(R.dimen.player_margin)
                ),
                verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.shelf_spacing)),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(rows) { rowIndex, row ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = row.title,
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            color = colorScheme.onSurface,
                            modifier = Modifier.padding(
                                start = dimensionResource(R.dimen.player_margin),
                                end = dimensionResource(R.dimen.player_margin),
                                bottom = dimensionResource(R.dimen.tile_top_margin)
                            )
                        )
                        CompositionLocalProvider(LocalBringIntoViewSpec provides defaultBringIntoViewSpec) {
                            LazyRow(
                        contentPadding = PaddingValues(
                            horizontal = dimensionResource(R.dimen.player_margin),
                            vertical = 12.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.tile_gap))
                    ) {
                        itemsIndexed(row.videos) { itemIndex, video ->
                            val requester = remember(rowIndex, itemIndex) { FocusRequester() }
                            val isTarget = focusRequest.row == rowIndex && focusRequest.item == itemIndex

                            LaunchedEffect(isTarget, focusRequest.generation, revision) {
                                if (!isTarget) {
                                    return@LaunchedEffect
                                }

                                // The card may not be composed yet (the row just scrolled in): try the next frames
                                repeat(15) {
                                    try {
                                        requester.requestFocus()
                                        return@LaunchedEffect
                                    } catch (e: IllegalStateException) {
                                        withFrameNanos { }
                                    }
                                }
                            }

                            VideoCard(
                                video = video,
                                thumbWidth = with(density) { row.cardWidthPx.toDp() },
                                thumbHeight = with(density) { row.thumbHeightPx.toDp() },
                                textAreaHeight = with(density) { row.textAreaPx.toDp() },
                                revision = revision,
                                onClick = { callbacks.onItemClicked(video) },
                                onLongClick = { callbacks.onItemLongClicked(video) },
                                onFocusChanged = { focused ->
                                    if (focused) {
                                        callbacks.onItemFocused(rowIndex, itemIndex, video)
                                    }
                                },
                                focusRequester = requester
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
