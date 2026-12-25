@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.campsite1191.cove.ui.widgets.endscreen

import android.content.Context
import android.graphics.Rect
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.isVisible
import coil3.compose.AsyncImage
import com.campsite1191.cove.media.mediaserviceinterfaces.data.EndScreenItem
import com.campsite1191.cove.playback.models.ui.EndScreenPlacement
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.LocalIsOledScheme

/**
 * The end screen cards over the video (see EndScreenController), where the creator placed them on the video's frame.
 * They take no focus until [enter] (D-pad up while they show): then the arrows move between them, OK opens one and
 * back (or down from the lowest one) leaves them, while the video plays on.
 */
class EndScreenView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    fun interface Listener {
        fun onCardClicked(item: EndScreenItem)
    }

    private val itemsState = mutableStateOf<List<EndScreenItem>>(emptyList())
    private val activeState = mutableStateOf(false)
    private val focusedItemState = mutableStateOf<EndScreenItem?>(null)
    private val frameState = mutableStateOf(Rect())

    private val frameChanged = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
        post { refreshFrame() }
    }

    private var frameView: View? = null
    private var cardListener: Listener? = null
    private var focusBefore: View? = null

    init {
        descendantFocusability = FOCUS_BLOCK_DESCENDANTS
        clipChildren = false
        isFocusable = false

        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            layoutParams = LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setContent {
                CoveTheme {
                    EndScreenCanvas(
                        items = itemsState.value,
                        frame = frameState.value,
                        active = activeState.value,
                        focusedItem = focusedItemState.value,
                        onCardClick = { item ->
                            exit()
                            cardListener?.onCardClicked(item)
                        }
                    )
                }
            }
        }
        addView(composeView)
    }

    /**
     * The view the video is drawn in: the cards are placed on it.
     */
    fun updateFrameView(frameView: View?) {
        this.frameView?.removeOnLayoutChangeListener(frameChanged)
        this.frameView = frameView
        frameView?.addOnLayoutChangeListener(frameChanged)
        refreshFrame()
    }

    fun updateListener(listener: Listener?) {
        cardListener = listener
    }

    /**
     * The cards to show now. Null or empty: none.
     */
    fun updateItems(items: List<EndScreenItem>?) {
        val newItems = items ?: emptyList()
        itemsState.value = newItems

        val focused = focusedItemState.value
        if (isActive() && (focused == null || !newItems.contains(focused))) {
            val first = findFirstItem()
            if (first != null) {
                focusedItemState.value = first
            } else {
                exit()
            }
        }
    }

    fun hasCards(): Boolean = itemsState.value.isNotEmpty() && isVisible

    /**
     * The cards have the focus (see [enter]).
     */
    fun isActive(): Boolean = activeState.value

    /**
     * The focus moves to the first card: the one at the top left.
     *
     * @return whether a card got it
     */
    fun enter(): Boolean {
        val first = findFirstItem() ?: return false
        focusBefore = rootView?.findFocus()
        activeState.value = true
        focusedItemState.value = first
        isFocusable = true
        requestFocus()
        return true
    }

    /**
     * The focus goes back to where it was before [enter].
     */
    fun exit() {
        if (!isActive()) {
            return
        }
        val before = focusBefore
        focusBefore = null
        val hadFocus = hasFocus()

        activeState.value = false
        focusedItemState.value = null
        isFocusable = false

        val restored = hadFocus && before != null && before.isAttachedToWindow && before.requestFocus()
        if (hadFocus && !restored) {
            rootView?.requestFocus()
        }
    }

    /**
     * A key pressed while the cards have the focus: the arrows move between them, OK opens one,
     * back (or down from the lowest one) leaves them.
     *
     * @return true if handled, false for a key the player handles (e.g. a media key)
     */
    fun onActiveKeyDown(event: KeyEvent): Boolean {
        val direction = toFocusDirection(event.keyCode)
        if (direction != 0) {
            val current = focusedItemState.value
            val next = if (current != null) findNextItem(current, direction) else findFirstItem()
            if (next != null) {
                focusedItemState.value = next
            } else if (direction == FOCUS_DOWN) {
                exit()
            }
            return true
        }

        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_BUTTON_A -> {
                if (event.repeatCount == 0) {
                    val item = focusedItemState.value
                    exit()
                    if (item != null) {
                        cardListener?.onCardClicked(item)
                    }
                }
                return true
            }

            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_ESCAPE -> {
                exit()
                return true
            }

            else -> return false
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        refreshFrame()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        refreshFrame()
    }

    private fun refreshFrame() {
        val fv = frameView
        val rect = Rect()
        if (fv != null && fv.width > 0 && fv.height > 0 && fv.parent == parent) {
            fv.getHitRect(rect)
            rect.offset(-left, -top)
        } else {
            rect.set(0, 0, width, height)
        }
        if (rect != frameState.value) {
            frameState.value = rect
        }
    }

    private fun toFocusDirection(keyCode: Int): Int = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_UP -> FOCUS_UP
        KeyEvent.KEYCODE_DPAD_DOWN -> FOCUS_DOWN
        KeyEvent.KEYCODE_DPAD_LEFT -> FOCUS_LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> FOCUS_RIGHT
        else -> 0
    }

    private fun findFirstItem(): EndScreenItem? {
        val frame = frameState.value
        var result: EndScreenItem? = null
        var best: IntArray? = null
        for (item in itemsState.value) {
            val place = EndScreenPlacement.place(item, frame.left, frame.top, frame.width(), frame.height())
            if (best == null || place[1] < best[1] || (place[1] == best[1] && place[0] < best[0])) {
                best = place
                result = item
            }
        }
        return result
    }

    private fun findNextItem(current: EndScreenItem, direction: Int): EndScreenItem? {
        val frame = frameState.value
        val cur = EndScreenPlacement.place(current, frame.left, frame.top, frame.width(), frame.height())
        val curCx = (cur[0] + cur[2]) / 2.0
        val curCy = (cur[1] + cur[3]) / 2.0

        var bestItem: EndScreenItem? = null
        var bestScore = Double.MAX_VALUE

        for (candidate in itemsState.value) {
            if (candidate == current) continue
            val cand = EndScreenPlacement.place(candidate, frame.left, frame.top, frame.width(), frame.height())
            val candCx = (cand[0] + cand[2]) / 2.0
            val candCy = (cand[1] + cand[3]) / 2.0
            val dx = candCx - curCx
            val dy = candCy - curCy

            val inDirection = when (direction) {
                FOCUS_LEFT -> dx < -1.0
                FOCUS_RIGHT -> dx > 1.0
                FOCUS_UP -> dy < -1.0
                FOCUS_DOWN -> dy > 1.0
                else -> false
            }
            if (!inDirection) continue

            val (major, minor) = when (direction) {
                FOCUS_LEFT, FOCUS_RIGHT -> kotlin.math.abs(dx) to kotlin.math.abs(dy)
                else -> kotlin.math.abs(dy) to kotlin.math.abs(dx)
            }
            val score = major * major + 13.0 * minor * minor
            if (score < bestScore) {
                bestScore = score
                bestItem = candidate
            }
        }
        return bestItem
    }
}

@Composable
private fun EndScreenCanvas(
    items: List<EndScreenItem>,
    frame: Rect,
    active: Boolean,
    focusedItem: EndScreenItem?,
    onCardClick: (EndScreenItem) -> Unit
) {
    if (items.isEmpty() || frame.width() <= 0 || frame.height() <= 0) return
    val density = LocalDensity.current

    Box(modifier = Modifier.fillMaxSize()) {
        items.forEach { item ->
            val place = EndScreenPlacement.place(item, frame.left, frame.top, frame.width(), frame.height())
            val widthPx = place[2] - place[0]
            val heightPx = place[3] - place[1]
            if (widthPx > 0 && heightPx > 0) {
                val isFocused = active && item == focusedItem
                val isRound = item.type == EndScreenItem.TYPE_CHANNEL
                val widthDp = with(density) { widthPx.toDp() }
                val heightDp = with(density) { heightPx.toDp() }
                val scale by animateFloatAsState(
                    targetValue = if (isFocused) 1.04f else 1f,
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "endScreenCardScale"
                )
                val shape = if (isRound) CircleShape else RoundedCornerShape(14.dp)
                val colorScheme = MaterialTheme.colorScheme
                val isOled = LocalIsOledScheme.current

                Box(
                    modifier = Modifier
                        .offset { IntOffset(place[0], place[1]) }
                        .size(widthDp, heightDp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .then(
                            if (isFocused && !isOled) {
                                Modifier.border(1.dp, colorScheme.primary.copy(alpha = 0.35f), shape)
                            } else {
                                Modifier
                            }
                        )
                        .clip(shape)
                        .background(colorScheme.scrim.copy(alpha = 0.50f))
                        .then(
                            if (isFocused) {
                                Modifier.border(3.dp, colorScheme.inverseSurface, shape)
                            } else {
                                Modifier
                            }
                        )
                        .semantics { contentDescription = item.title.orEmpty() }
                        .clickable { onCardClick(item) }
                ) {
                    AsyncImage(
                        model = item.imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    if (!isRound) {
                        val titleText = item.title.orEmpty()
                        if (titleText.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.55f to Color.Transparent,
                                            1f to colorScheme.scrim.copy(alpha = 0.82f)
                                        )
                                    )
                            )
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                            )
                        }

                        val badgeText = if (item.type == EndScreenItem.TYPE_LINK) item.metadata else item.badge
                        if (!badgeText.isNullOrEmpty()) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .clip(CircleShape)
                                    .background(colorScheme.scrim.copy(alpha = 0.80f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                if (isRound && !item.title.isNullOrEmpty()) {
                    val labelWidthPx = widthPx + widthPx / 2
                    val labelX = place[0] + (widthPx - labelWidthPx) / 2
                    val labelY = place[3] + with(density) { 4.dp.roundToPx() }
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(labelX, labelY) }
                            .width(with(density) { labelWidthPx.toDp() }),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = item.title.orEmpty(),
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colorScheme.scrim.copy(alpha = 0.60f))
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}
