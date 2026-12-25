@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.campsite1191.cove.ui.widgets.infocard

import android.content.Context
import android.graphics.Rect
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.isVisible
import coil3.compose.AsyncImage
import com.campsite1191.cove.media.mediaserviceinterfaces.data.InfoCardItem
import com.campsite1191.cove.ui.components.CoveTheme
import com.campsite1191.cove.ui.components.LocalIsOledScheme
import com.campsite1191.cove.util.helpers.Helpers

/**
 * The teaser of an info card over the video (see InfoCardController), at the top end of the video's frame,
 * below the corner clock when it shows.
 * It takes no focus until [enter] (D-pad up while it shows): then OK opens its card and back (or down) leaves it,
 * while the video plays on. Picked, it stays till it's left, past the time of its teaser.
 */
class InfoCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    fun interface Listener {
        fun onCardClicked(item: InfoCardItem)
    }

    private data class Placement(val topPx: Int, val endInsetPx: Int)

    private val shownItemState = mutableStateOf<InfoCardItem?>(null)
    private val activeState = mutableStateOf(false)
    private val placementState = mutableStateOf(Placement(0, 0))

    private val relayout = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
        post { refreshPlacement() }
    }

    private var frameView: View? = null
    private var cornerView: ViewGroup? = null
    private var cardListener: Listener? = null
    private var focusBefore: View? = null
    private var requestedItem: InfoCardItem? = null

    init {
        descendantFocusability = FOCUS_BLOCK_DESCENDANTS
        isFocusable = false

        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            layoutParams = LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setContent {
                CoveTheme {
                    val item = shownItemState.value
                    if (item != null) {
                        InfoCardOverlay(
                            item = item,
                            active = activeState.value,
                            placement = placementState.value,
                            onCardClick = {
                                exit()
                                cardListener?.onCardClicked(item)
                            }
                        )
                    }
                }
            }
        }
        addView(composeView)
    }

    /**
     * The view the video is drawn in: the teaser goes at its top end.
     */
    fun updateFrameView(frameView: View?) {
        this.frameView?.removeOnLayoutChangeListener(relayout)
        this.frameView = frameView
        frameView?.addOnLayoutChangeListener(relayout)
        refreshPlacement()
    }

    /**
     * The corner clock (global clock and ending time) at the top end of the screen: the teaser goes below it when it shows.
     */
    fun updateCornerView(cornerView: ViewGroup?) {
        this.cornerView?.removeOnLayoutChangeListener(relayout)
        this.cornerView = cornerView
        cornerView?.addOnLayoutChangeListener(relayout)
        refreshPlacement()
    }

    fun updateListener(listener: Listener?) {
        cardListener = listener
    }

    /**
     * The card whose teaser shows now, null for none. One that has the focus stays till it's left (see [exit]):
     * then this one shows.
     */
    fun updateItem(item: InfoCardItem?) {
        requestedItem = item
        if (!isActive()) {
            shownItemState.value = item
        }
    }

    fun hasCard(): Boolean = shownItemState.value != null && isVisible

    /**
     * The teaser has the focus (see [enter]).
     */
    fun isActive(): Boolean = activeState.value

    /**
     * The focus moves to the teaser.
     *
     * @return whether it got it
     */
    fun enter(): Boolean {
        if (shownItemState.value == null) return false
        focusBefore = rootView?.findFocus()
        activeState.value = true
        isFocusable = true
        requestFocus()
        return true
    }

    /**
     * The focus goes back to where it was before [enter], and the teaser asked for meanwhile shows.
     */
    fun exit() {
        if (!isActive()) {
            return
        }
        val before = focusBefore
        focusBefore = null
        val hadFocus = hasFocus()

        activeState.value = false
        isFocusable = false

        val restored = hadFocus && before != null && before.isAttachedToWindow && before.requestFocus()
        if (hadFocus && !restored) {
            rootView?.requestFocus()
        }

        shownItemState.value = requestedItem
    }

    /**
     * A key pressed while the teaser has the focus: OK opens its card, back or down leaves it,
     * the other arrows go nowhere.
     *
     * @return true if handled, false for a key the player handles (e.g. a media key)
     */
    fun onActiveKeyDown(event: KeyEvent): Boolean {
        return when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_BUTTON_A -> {
                if (event.repeatCount == 0) {
                    val item = shownItemState.value
                    exit()
                    if (item != null) {
                        cardListener?.onCardClicked(item)
                    }
                }
                true
            }

            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_ESCAPE -> {
                exit()
                true
            }

            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT -> true

            else -> false
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        refreshPlacement()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        refreshPlacement()
    }

    private fun refreshPlacement() {
        val videoFrame = Rect()
        val fv = frameView
        if (fv != null && fv.width > 0 && fv.height > 0 && fv.parent == parent) {
            fv.getHitRect(videoFrame)
            videoFrame.offset(-left, -top)
        } else {
            videoFrame.set(0, 0, width, height)
        }

        var cornerBottom = 0
        val cv = cornerView
        if (cv != null && cv.isVisible && cv.parent == parent) {
            for (i in 0 until cv.childCount) {
                if (cv.getChildAt(i).isVisible) {
                    cornerBottom = cv.bottom - top
                    break
                }
            }
        }

        val cardMarginPx = (24f * resources.displayMetrics.density).toInt()
        val topPx = maxOf(videoFrame.top + cardMarginPx, cornerBottom)
        val endInsetPx = (width - (videoFrame.right - cardMarginPx)).coerceAtLeast(0)
        val next = Placement(topPx, endInsetPx)
        if (next != placementState.value) {
            placementState.value = next
        }
    }

    @Composable
    private fun InfoCardOverlay(
        item: InfoCardItem,
        active: Boolean,
        placement: Placement,
        onCardClick: () -> Unit
    ) {
        val density = LocalDensity.current
        val topDp = with(density) { placement.topPx.toDp() }
        val endInsetDp = with(density) { placement.endInsetPx.toDp() }
        val scale by animateFloatAsState(
            targetValue = if (active) 1.04f else 1f,
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "infoCardScale"
        )
        val colorScheme = MaterialTheme.colorScheme
        val isOled = LocalIsOledScheme.current
        val shape = RoundedCornerShape(14.dp)

        Box(modifier = Modifier.fillMaxSize()) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = topDp, end = endInsetDp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .then(
                        if (active && !isOled) {
                            Modifier.border(1.dp, colorScheme.primary.copy(alpha = 0.35f), shape)
                        } else {
                            Modifier
                        }
                    )
                    .clip(shape)
                    .semantics { contentDescription = item.teaser.orEmpty() }
                    .clickable(onClick = onCardClick),
                shape = shape,
                color = colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                tonalElevation = if (active) 8.dp else 4.dp,
                border = if (active) {
                    BorderStroke(3.dp, colorScheme.inverseSurface)
                } else {
                    BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.6f))
                }
            ) {
                Row(
                    modifier = Modifier.padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isRound = item.type == InfoCardItem.TYPE_CHANNEL
                    val imageShape = if (isRound) CircleShape else RoundedCornerShape(10.dp)
                    val imageWidth = if (isRound) 63.dp else 112.dp

                    Box(
                        modifier = Modifier
                            .size(width = imageWidth, height = 63.dp)
                            .clip(imageShape)
                            .background(colorScheme.scrim.copy(alpha = 0.50f))
                    ) {
                        AsyncImage(
                            model = item.imageUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        val badge = item.badge
                        if (!badge.isNullOrEmpty()) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp)
                                    .clip(CircleShape)
                                    .background(colorScheme.scrim.copy(alpha = 0.80f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.widthIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = item.teaser.orEmpty(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitleText = if (Helpers.equals(item.teaser, item.title)) item.metadata else item.title
                        if (!subtitleText.isNullOrEmpty()) {
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
