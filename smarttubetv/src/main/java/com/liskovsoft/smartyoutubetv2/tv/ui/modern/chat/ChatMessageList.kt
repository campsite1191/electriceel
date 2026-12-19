package com.liskovsoft.smartyoutubetv2.tv.ui.modern.chat

import android.graphics.Typeface
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose.ModernMaterialTheme
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.compose.rememberModernPalette
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.chat.ChatItemMessage

/**
 * A chat or comments list, as the View layer kept it: the messages shown, the focused one and the
 * line shown while they load (or when there are none).
 */
class ChatListState {
    val messages: SnapshotStateList<ChatItemMessage> = mutableStateListOf()
    var focusedId by mutableStateOf<String?>(null)
    var loadingMessage by mutableStateOf<String?>(null)

    /** Newest first: live chat. */
    fun addToStart(message: ChatItemMessage) {
        messages.add(0, message)
    }

    /** In the order they come: comments. */
    fun addToEnd(newMessages: List<ChatItemMessage>?) {
        if (newMessages != null) {
            messages.addAll(newMessages)
        }
    }

    fun update(message: ChatItemMessage) {
        val index = messages.indexOfFirst { it.id == message.id }
        if (index >= 0) messages[index] = message else messages.add(0, message)
    }

    fun indexOf(id: String?): Int = messages.indexOfFirst { it.id == id }

    fun clear() {
        messages.clear()
        focusedId = null
    }
}

/** The list's scroll state, kept by the fragment so it can scroll to a message. */
fun createChatListState(): LazyListState = LazyListState()

/**
 * Sets the list's content. For the Java side (the preference dialog fragments), which owns the
 * receivers.
 */
fun ComposeView.setChatListContent(
    chatState: ChatListState,
    listState: LazyListState,
    onMessageClicked: (ChatItemMessage) -> Unit,
    onMessageLongClicked: (ChatItemMessage) -> Unit,
    onLoadMore: () -> Unit,
) {
    setContent {
        ModernMaterialTheme {
            ChatMessageList(
                chatState = chatState,
                listState = listState,
                onMessageClicked = onMessageClicked,
                onMessageLongClicked = onMessageLongClicked,
                onLoadMore = onLoadMore,
            )
        }
    }
}

/**
 * Messages as focusable rows: avatar, then the text (its header already bold, see ChatItemMessage).
 * More are loaded when the end is reached, as the chatkit adapter did.
 */
@Composable
fun ChatMessageList(
    chatState: ChatListState,
    listState: LazyListState = rememberLazyListState(),
    onMessageClicked: (ChatItemMessage) -> Unit = {},
    onMessageLongClicked: (ChatItemMessage) -> Unit = {},
    onLoadMore: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val messages = chatState.messages
    val atEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            messages.isNotEmpty() && last >= messages.lastIndex - LOAD_MORE_DISTANCE
        }
    }
    // Once per count: the receiver loads one page at a time
    var loadedAtCount by remember { mutableStateOf(-1) }

    LaunchedEffect(atEnd, messages.size) {
        if (atEnd && loadedAtCount != messages.size) {
            loadedAtCount = messages.size
            onLoadMore()
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        items(
            items = messages,
            key = { message -> message.id ?: message.hashCode() },
        ) { message ->
            ChatMessageRow(
                message = message,
                focused = chatState.focusedId == message.id,
                onClicked = { onMessageClicked(message) },
                onLongClicked = { onMessageLongClicked(message) },
                onFocusChanged = { focused ->
                    if (focused) {
                        chatState.focusedId = message.id
                    } else if (chatState.focusedId == message.id) {
                        chatState.focusedId = null
                    }
                },
            )
        }

        val loading = chatState.loadingMessage
        if (!loading.isNullOrEmpty()) {
            item(key = "loading") {
                Text(
                    text = loading,
                    style = MaterialTheme.typography.bodyMedium,
                    color = rememberModernPalette().secondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun ChatMessageRow(
    message: ChatItemMessage,
    focused: Boolean,
    onClicked: () -> Unit,
    onLongClicked: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
) {
    val palette = rememberModernPalette()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { onFocusChanged(it.isFocused) }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClicked,
                onLongClick = onLongClicked,
            )
            .background(
                color = if (focused) palette.surface20 else Color.Transparent,
                shape = RoundedCornerShape(12.dp),
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        val avatar = message.user?.avatar
        if (!avatar.isNullOrEmpty()) {
            AsyncImage(
                model = avatar,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape),
            )
            Spacer(Modifier.width(12.dp))
        }

        Text(
            text = message.text?.toAnnotated() ?: AnnotatedString(""),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.primary,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

private const val LOAD_MORE_DISTANCE = 5

/**
 * The text with the spans ChatItemMessage builds: bold headers, colors and the small line break.
 */
@Composable
private fun CharSequence.toAnnotated(): AnnotatedString {
    if (this !is Spanned) {
        return AnnotatedString(toString())
    }

    val density = LocalDensity.current
    val source = toString()

    return buildAnnotatedString {
        append(source)

        for (span in getSpans(0, length, Any::class.java)) {
            val start = getSpanStart(span).coerceAtLeast(0)
            val end = getSpanEnd(span).coerceAtMost(length)

            if (start >= end) {
                continue
            }

            when (span) {
                is StyleSpan -> addStyle(
                    SpanStyle(
                        fontWeight = when (span.style) {
                            Typeface.BOLD -> FontWeight.Bold
                            else -> FontWeight.Normal
                        },
                        fontStyle = when (span.style) {
                            Typeface.ITALIC -> FontStyle.Italic
                            else -> FontStyle.Normal
                        },
                    ),
                    start,
                    end,
                )
                is ForegroundColorSpan -> addStyle(SpanStyle(color = Color(span.foregroundColor)), start, end)
                is AbsoluteSizeSpan -> addStyle(
                    SpanStyle(fontSize = with(density) { if (span.dip) span.size.dp.toSp() else span.size.toSp() }),
                    start,
                    end,
                )
            }
        }
    }
}
