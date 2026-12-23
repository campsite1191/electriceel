package com.campsite1191.cove.ui.modern.widgets

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.leanback.widget.Presenter
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.findViewTreeSavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.campsite1191.cove.R
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.presenter.CardHold
import com.campsite1191.cove.presenter.base.LongClickHelper
import com.campsite1191.cove.presenter.base.LongClickable
import com.campsite1191.cove.presenter.base.OnItemLongPressedListener
import com.campsite1191.cove.ui.modern.common.Tiles
import com.campsite1191.cove.ui.modern.compose.CoveTheme
import com.campsite1191.cove.ui.modern.compose.VideoCard
import com.campsite1191.cove.ui.modern.widgets.VideoCardView as LegacyCard
import com.campsite1191.cove.util.Utils
import java.util.WeakHashMap

/**
 * Binds [Video] items to the Compose [VideoCard].<br></br>
 * Clicks are handled by the host, long press by [LongClickHelper].
 */
class CardPresenter constructor(
    private val widthResId: Int = 0,
    private val thumbHeightResId: Int = 0
) : Presenter(),
    LongClickable {
    private val longClicks = LongClickHelper()
    private var hold: CardHold? = null
    private val states = WeakHashMap<View, CardState>()

    override fun setOnItemViewLongPressedListener(listener: OnItemLongPressedListener?) {
        longClicks.setOnItemViewLongPressedListener(listener)
    }

    /**
     * As the classic cards (see VideoCardView): a new card shows when its image is in, together with the others bound with it
     */
    fun enableImageHold(hold: CardHold) {
        this.hold = hold
    }

    override fun onCreateViewHolder(parent: ViewGroup): ViewHolder {
        val context = parent.context
        // The Compose content is added only once this is attached to a window: Leanback measures scrap children off-window,
        // where a ComposeView cannot find its recomposer
        val host = FrameLayout(context).apply {
            clipChildren = false
            clipToPadding = false
            isFocusable = true
            isFocusableInTouchMode = true
        }
        val state = CardState()
        states[host] = state
        setCardSize(host, state, baseWidth(context), baseHeight(context), textArea(context))

        host.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) {
                attachCard(view as FrameLayout, state)
            }

            override fun onViewDetachedFromWindow(view: View) {
                detachCard(view as FrameLayout, state)
            }
        })

        return ViewHolder(host)
    }

    override fun onBindViewHolder(viewHolder: ViewHolder, item: Any?) {
        val host = viewHolder.view as FrameLayout
        val state = states[host] ?: return
        val video = item as Video
        val kind = LegacyCard.kindOf(video)

        // A card recycled for another video waits for its image again; one bound again in place keeps the one it shows
        if (state.video?.videoId != video.videoId) {
            state.imageReady = false
        }

        state.item = item
        state.video = video
        state.revision++
        setCardSize(
            host,
            state,
            if (kind == LegacyCard.KIND_CHANNEL) {
                Tiles.size(host.context, R.dimen.channel_tile_size)
            } else if (kind == LegacyCard.KIND_TAB) {
                Tiles.size(host.context, R.dimen.tab_tile_width)
            } else {
                baseWidth(host.context)
            },
            if (kind == LegacyCard.KIND_CHANNEL) {
                Tiles.size(host.context, R.dimen.channel_tile_size)
            } else if (kind == LegacyCard.KIND_TAB) {
                Tiles.size(host.context, R.dimen.tab_tile_height)
            } else {
                baseHeight(host.context)
            },
            if (kind == LegacyCard.KIND_TAB) 0 else textArea(host.context)
        )

        state.compose?.let { longClicks.bindLongClicks(it, item) }

        // A tab of a channel's page has its icon, no image (none comes with it): it shows at once
        if (kind == LegacyCard.KIND_TAB) {
            hold?.drop(host)
        } else if (!state.imageReady) {
            hold?.hold(host)
        }
    }

    private fun attachCard(host: FrameLayout, state: CardState) {
        if (state.compose != null) {
            return
        }

        val context = host.context
        val view = ComposeView(context).apply {
            isFocusable = true
            isFocusableInTouchMode = true
            clipChildren = false
            clipToPadding = false
            // Rows recycle their cards: the composition goes with the view, and comes back on the next bind
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool)
        }
        state.compose = view

        // The host's owners, so the composition finds its recomposer through this view's tree
        val activity = Utils.findActivity(context)
        val lifecycleOwner = host.findViewTreeLifecycleOwner() ?: activity as? LifecycleOwner
        val savedStateOwner = host.findViewTreeSavedStateRegistryOwner() ?: activity as? SavedStateRegistryOwner
        val viewModelOwner = host.findViewTreeViewModelStoreOwner() ?: activity as? ViewModelStoreOwner
        if (lifecycleOwner != null) {
            view.setViewTreeLifecycleOwner(lifecycleOwner)
        }
        if (savedStateOwner != null) {
            view.setViewTreeSavedStateRegistryOwner(savedStateOwner)
        }
        if (viewModelOwner != null) {
            view.setViewTreeViewModelStoreOwner(viewModelOwner)
        }

        host.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        longClicks.bindLongClicks(view, state.item)

        view.setContent {
            CoveTheme {
                val video = state.video

                if (video != null) {
                    VideoCard(
                        video = video,
                        thumbWidth = state.cardWidthDp(host),
                        thumbHeight = state.cardHeightDp(host),
                        textAreaHeight = state.cardTextAreaDp(host),
                        revision = state.revision,
                        onClick = { host.performClick() },
                        onLongClick = { view.performLongClick() },
                        onFocusChanged = {},
                        onImageReady = { onImageReady(host) }
                    )
                }
            }
        }
    }

    private fun detachCard(host: FrameLayout, state: CardState) {
        val view = state.compose ?: return

        longClicks.unbindLongClicks(view)
        host.removeView(view)
        state.compose = null
    }

    private fun onImageReady(host: View) {
        val state = states[host] ?: return

        state.imageReady = true
        hold?.ready(host)
    }

    override fun onUnbindViewHolder(viewHolder: ViewHolder) {
        val host = viewHolder.view
        val state = states[host] ?: return

        state.compose?.let { longClicks.unbindLongClicks(it) }
        hold?.drop(host)
        state.item = null
        state.video = null
        state.imageReady = false
    }

    private fun baseWidth(context: Context): Int = if (widthResId != 0) {
        context.resources.getDimensionPixelSize(widthResId)
    } else {
        context.resources.getDimensionPixelSize(R.dimen.tile_width_row)
    }

    private fun baseHeight(context: Context): Int = if (thumbHeightResId != 0) {
        context.resources.getDimensionPixelSize(thumbHeightResId)
    } else {
        context.resources.getDimensionPixelSize(R.dimen.tile_thumb_height_row)
    }

    private fun textArea(context: Context): Int = context.resources.getDimensionPixelSize(R.dimen.tile_text_area)

    private fun setCardSize(host: FrameLayout, state: CardState, width: Int, height: Int, textArea: Int) {
        state.cardWidth = width
        state.cardHeight = height
        state.cardTextArea = textArea
        host.layoutParams = ViewGroup.LayoutParams(width, height + textArea)
    }

    private class CardState {
        var item: Any? = null
        var video: Video? by mutableStateOf(null)
        var revision: Long by mutableLongStateOf(0L)
        var imageReady: Boolean by mutableStateOf(false)
        var compose: ComposeView? = null
        var cardWidth = 0
        var cardHeight = 0
        var cardTextArea = 0

        fun cardWidthDp(host: View): Dp = (cardWidth / host.resources.displayMetrics.density).dp

        fun cardHeightDp(host: View): Dp = (cardHeight / host.resources.displayMetrics.density).dp

        fun cardTextAreaDp(host: View): Dp = (cardTextArea / host.resources.displayMetrics.density).dp
    }
}
