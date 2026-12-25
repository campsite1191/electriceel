package com.campsite1191.cove.playback.ui.host

import android.animation.Animator
import android.app.Activity
import android.animation.AnimatorInflater
import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.util.TypedValue
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.util.Log
import android.view.Gravity
import android.view.InputEvent
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toDrawable
import com.campsite1191.cove.R
import com.campsite1191.cove.playback.ui.glue.Action
import com.campsite1191.cove.playback.ui.glue.OnActionClickedListener
import com.campsite1191.cove.playback.ui.glue.PlaybackControlsRow
import com.campsite1191.cove.playback.ui.glue.PlaybackGlueHost
import com.campsite1191.cove.playback.ui.glue.PlaybackRowPresenter
import com.campsite1191.cove.playback.ui.glue.PlaybackSeekDataProvider
import com.campsite1191.cove.playback.ui.glue.PlaybackSeekUi
import com.campsite1191.cove.ui.mod.leanback.misc.ProgressBarManager
import com.campsite1191.cove.ui.widgets.NonOverlappingFrameLayout
import com.campsite1191.cove.ui.widgets.chat.LiveChatView
import com.campsite1191.cove.ui.widgets.endscreen.EndScreenView
import com.campsite1191.cove.ui.widgets.infocard.InfoCardView
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.view.HostActivityView
import androidx.compose.ui.platform.ComposeView
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.SubtitleView

/**
 * Fragment hosting the player's controls: the video surface, the controls row and their
 * overlay. An app-owned replacement for the Leanback playback fragment.
 */
open class PlaybackHost(protected val hostContext: Context) : HostActivityView {
    protected val context: Context get() = hostContext
    protected val view: View? get() = rootView
    protected val resources: android.content.res.Resources get() = hostContext.resources
    protected var isResumed: Boolean = false
        private set
    protected var isDestroyed: Boolean = false
        private set

    protected fun requireContext(): Context = hostContext
    protected val activity: Activity? get() = hostActivity
    protected fun getString(resId: Int): String = hostContext.getString(resId)
    override val hostActivity: Activity? get() = Utils.findActivity(hostContext)

    companion object {
        /** No background. */
        const val BG_NONE = 0

        /** A dark translucent background. */
        const val BG_DARK = 1

        /** A light translucent background. */
        const val BG_LIGHT = 2

        private const val TAG = "PlaybackHost"
        private const val DEBUG = false
        private const val START_FADE_OUT = 1

        private const val AUTOHIDE_TIMEOUT_MS = 3_000
        private const val TICKLE_TIMEOUT_MS = 0
        private const val MAJOR_FADE_TRANSLATE_Y_DP = 200
    }

    private var rootView: View? = null
    private var controlsDock: ViewGroup? = null

    protected var backgroundView: View? = null
    private var backgroundType = BG_DARK
    private var backgroundResId = 0
    private var backgroundAlpha = 255

    private var controlVisible = true
    private var controlVisibleBeforeOnCreateView = true
    private var fadingEnabled = true
    private var inSeek = false

    private var hostCallback: PlaybackGlueHost.HostCallback? = null
    private var inputEventHandler: View.OnKeyListener? = null
    private var actionClickedListener: OnActionClickedListener? = null
    private var seekUiClient: PlaybackSeekUi.Client? = null

    private var row: PlaybackControlsRow? = null
    private var presenter: PlaybackRowPresenter? = null
    private var rowViewHolder: PlaybackRowPresenter.ViewHolder? = null
    private var boundPresenter: PlaybackRowPresenter? = null

    private var bgFadeInAnimator: ValueAnimator? = null
    private var bgFadeOutAnimator: ValueAnimator? = null
    private var controlRowFadeInAnimator: ValueAnimator? = null
    private var controlRowFadeOutAnimator: ValueAnimator? = null
    private var animationTranslateY = 0

    private val progressBarManager = ProgressBarManager()

    private val logDecelerateInterpolator: TimeInterpolator = LogDecelerateInterpolator(100, 0)
    private val logAccelerateInterpolator: TimeInterpolator = LogAccelerateInterpolator(100, 0)

    private val fadeListener = object : Animator.AnimatorListener {
        override fun onAnimationStart(animation: Animator) {
        }

        override fun onAnimationEnd(animation: Animator) {
            if (DEBUG) Log.v(TAG, "onAnimationEnd $backgroundAlpha")
            if (backgroundAlpha <= 0) {
                val holder = rowViewHolder
                if (holder != null) {
                    boundPresenter?.onReappear(holder)
                }
            }
        }

        override fun onAnimationCancel(animation: Animator) {
        }

        override fun onAnimationRepeat(animation: Animator) {
        }
    }

    private val handler = Handler.createAsync(
        Looper.getMainLooper(),
        object : Handler.Callback {
            override fun handleMessage(msg: Message): Boolean {
                if (msg.what == START_FADE_OUT && fadingEnabled) {
                    hideControlsOverlay(true)
                }
                return true
            }
        }
    )

    private val chainedSeekClient = object : PlaybackSeekUi.Client() {
        override fun isSeekEnabled(): Boolean = seekUiClient?.isSeekEnabled() ?: false

        override fun onSeekStarted() {
            seekUiClient?.onSeekStarted()
            updateSeekMode(true)
        }

        override val playbackSeekDataProvider: PlaybackSeekDataProvider? get() = seekUiClient?.playbackSeekDataProvider

        override fun onSeekPositionChanged(pos: Long) {
            seekUiClient?.onSeekPositionChanged(pos)
            this@PlaybackHost.onSeekPositionChanged(pos)
        }

        override fun onSeekFinished(cancelled: Boolean) {
            seekUiClient?.onSeekFinished(cancelled)
            updateSeekMode(false)
        }
    }

    private val playerCallback = object : PlaybackGlueHost.PlayerCallback() {
        override fun onVideoSizeChanged(videoWidth: Int, videoHeight: Int) {
            this@PlaybackHost.onVideoSizeChanged(videoWidth, videoHeight)
        }

        override fun onBufferingStateChanged(start: Boolean) {
            this@PlaybackHost.onBufferingStateChanged(start)
        }

        override fun onError(errorCode: Int, errorMessage: CharSequence?) {
            this@PlaybackHost.onError(errorCode, errorMessage)
        }
    }

    val playerGlueHostPlayerCallback: PlaybackGlueHost.PlayerCallback
        get() = playerCallback

    private val attachListener = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) {
            val holder = rowViewHolder
            if (holder != null && holder.view === v) {
                boundPresenter?.onRowViewAttachedToWindow(holder)
            }
        }

        override fun onViewDetachedFromWindow(v: View) {
            val holder = rowViewHolder
            if (holder != null && holder.view === v) {
                boundPresenter?.onRowViewDetachedFromWindow(holder)
            }
        }
    }

    open fun onCreate(savedInstanceState: Bundle?) {
        loadAnimators()
    }

    open fun onActivityCreated(savedInstanceState: Bundle?) {}

    open fun onSaveInstanceState(outState: Bundle) {}

    open fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val root = createRootView()
        rootView = root
        backgroundView = root.findViewById(R.id.playback_fragment_background)
        controlsDock = root.findViewById(R.id.playback_controls_dock)
        (root as? PlayerHostLayout)?.keyInterceptor = { event -> isFocusInControls() && onInterceptInputEvent(event) }

        backgroundAlpha = 255
        updateBackground()
        progressBarManager.updateRootView(root as? ViewGroup)
        bindRowIfPossible()
        return root
    }

    private fun createRootView(): View {
        val root = PlayerHostLayout(hostContext, null)
        val match = ViewGroup.LayoutParams.MATCH_PARENT

        val surfaceRoot = AspectRatioFrameLayout(hostContext).apply {
            id = R.id.surface_root
            layoutParams = ViewGroup.LayoutParams(match, match)
        }
        surfaceRoot.addView(View(hostContext).apply {
            id = R.id.video_surface_cover
            visibility = View.GONE
            layoutParams = ViewGroup.LayoutParams(match, match)
        })
        root.addView(surfaceRoot)

        val subtitles = SubtitleView(hostContext).apply {
            id = R.id.leanback_subtitles
            layoutParams = ViewGroup.LayoutParams(match, match)
            val pad = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 150f, resources.displayMetrics).toInt()
            setPadding(pad, 0, pad, 0)
        }
        root.addView(subtitles)

        root.addView(EndScreenView(hostContext, null).apply {
            id = R.id.end_screen
            layoutParams = ViewGroup.LayoutParams(match, match)
            visibility = View.INVISIBLE
        })

        root.addView(InfoCardView(hostContext, null).apply {
            id = R.id.info_card
            layoutParams = ViewGroup.LayoutParams(match, match)
            visibility = View.INVISIBLE
        })

        val liveChatWrapper = LinearLayout(hostContext).apply {
            id = R.id.live_chat_wrapper
            val width = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 300f, resources.displayMetrics).toInt()
            layoutParams = android.widget.FrameLayout.LayoutParams(width, match, Gravity.END)
            addView(LiveChatView(hostContext, null).apply {
                id = R.id.live_chat
                layoutParams = LinearLayout.LayoutParams(match, match)
                visibility = View.GONE
            })
        }
        root.addView(liveChatWrapper)

        root.addView(NonOverlappingFrameLayout(hostContext).apply {
            id = R.id.playback_fragment_background
            layoutParams = ViewGroup.LayoutParams(match, match)
        })

        val cornerPadEnd = resources.getDimensionPixelSize(R.dimen.player_top)
        val overlay = LinearLayout(hostContext).apply {
            id = R.id.player_overlay_wrapper
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
            setPadding(0, cornerPadEnd, resources.getDimensionPixelSize(R.dimen.player_margin), 0)
            layoutParams = android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END
            )
            addView(ComposeView(hostContext).apply {
                id = R.id.player_corner_clocks
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
        }
        root.addView(overlay)

        root.addView(NonOverlappingFrameLayout(hostContext).apply {
            id = R.id.playback_controls_dock
            layoutParams = ViewGroup.LayoutParams(match, match)
        })
        return root
    }

    open fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        controlVisible = true
        if (!controlVisibleBeforeOnCreateView) {
            showControlsOverlay(false, false)
            controlVisibleBeforeOnCreateView = true
        }
    }

    open fun onStart() {
        hostCallback?.onHostStart()
    }

    open fun onStop() {
        hostCallback?.onHostStop()
    }

    open fun onResume() {
        isResumed = true
        if (controlVisible && fadingEnabled) {
            startFadeTimer(AUTOHIDE_TIMEOUT_MS)
        }
        hostCallback?.onHostResume()
    }

    open fun onPause() {
        isResumed = false
        hostCallback?.onHostPause()
        stopFadeTimer()
    }

    open fun onDestroy() {
        isDestroyed = true
        hostCallback?.onHostDestroy()
    }

    open fun onDestroyView() {
        unbindRow()
        controlsDock = null
        rootView = null
        backgroundView = null
    }

    // Row binding

    fun updatePlaybackRow(row: PlaybackControlsRow?) {
        this.row = row
        if (row == null) {
            unbindRow()
            return
        }
        val holder = rowViewHolder
        val presenter = boundPresenter
        if (holder != null && presenter != null) {
            presenter.onBindRowViewHolder(holder, row)
            presenter.onRowViewSelected(holder, true)
        } else {
            bindRowIfPossible()
        }
    }

    fun updatePlaybackRowPresenter(presenter: PlaybackRowPresenter?) {
        if (this.presenter === presenter) {
            return
        }
        unbindRow()
        this.presenter = presenter
        bindRowIfPossible()
    }

    fun notifyPlaybackRowChanged() {
        val holder = rowViewHolder
        val presenter = boundPresenter
        val row = row
        if (holder != null && presenter != null && row != null) {
            presenter.onBindRowViewHolder(holder, row)
        }
    }

    private fun bindRowIfPossible() {
        val presenter = presenter
        val row = row
        val dock = controlsDock
        if (presenter == null || row == null || dock == null) {
            return
        }
        if (rowViewHolder != null && boundPresenter === presenter) {
            return
        }
        unbindRow()
        val holder = presenter.createRowViewHolder(dock)
        boundPresenter = presenter
        rowViewHolder = holder
        if (holder is PlaybackSeekUi) {
            holder.updatePlaybackSeekUiClient(chainedSeekClient)
        }
        holder.onItemClicked = { action: Action ->
            actionClickedListener?.onActionClicked(action)
        }
        if (!controlVisible) {
            holder.view.alpha = 0f
        }
        holder.view.addOnAttachStateChangeListener(attachListener)
        dock.addView(holder.view)
        presenter.onBindRowViewHolder(holder, row)
        presenter.onRowViewSelected(holder, true)
    }

    private fun unbindRow() {
        val holder = rowViewHolder ?: return
        val presenter = boundPresenter
        rowViewHolder = null
        boundPresenter = null
        holder.view.removeOnAttachStateChangeListener(attachListener)
        if (holder is PlaybackSeekUi) {
            holder.updatePlaybackSeekUiClient(null)
        }
        if (presenter != null) {
            presenter.onUnbindRowViewHolder(holder)
        }
        (holder.view.parent as? ViewGroup)?.removeView(holder.view)
    }

    // Host API

    fun updateOnActionClickedListener(listener: OnActionClickedListener?) {
        actionClickedListener = listener
    }

    fun updateOnKeyInterceptListener(handler: View.OnKeyListener?) {
        inputEventHandler = handler
    }

    fun updateHostCallback(hostCallback: PlaybackGlueHost.HostCallback?) {
        this.hostCallback = hostCallback
    }

    fun updatePlaybackSeekUiClient(client: PlaybackSeekUi.Client?) {
        seekUiClient = client
    }

    fun updateBackgroundType(type: Int) {
        when (type) {
            BG_LIGHT, BG_DARK, BG_NONE -> {
                if (type != backgroundType) {
                    backgroundType = type
                    updateBackground()
                }
            }

            else -> throw IllegalArgumentException("Invalid background type")
        }
    }

    val backgroundTypeValue: Int get() = backgroundType

    private fun updateBackground() {
        val view = backgroundView ?: return
        val color = when (backgroundType) {
            BG_LIGHT -> ContextCompat.getColor(requireContext(), R.color.player_controls_background_light)
            BG_DARK -> ContextCompat.getColor(requireContext(), R.color.player_controls_background_dark)
            else -> Color.TRANSPARENT
        }
        view.background = color.toDrawable()
        backgroundResId = 0
        updateBgAlpha(backgroundAlpha)
    }

    /**
     * Replaces the overlay background with a drawable resource, e.g. the player's controls
     * and suggestions scrims.
     */
    protected open fun updateOverlayBackgroundResource(resId: Int) {
        if (resId <= 0 || backgroundResId == resId) {
            return
        }
        val view = backgroundView ?: return
        view.setBackgroundResource(resId)
        backgroundResId = resId
    }

    private fun updateBgAlpha(alpha: Int) {
        backgroundAlpha = alpha
        backgroundView?.background?.alpha = alpha
    }

    fun updateControlsOverlayAutoHideEnabled(enabled: Boolean) {
        if (enabled == fadingEnabled) {
            return
        }
        fadingEnabled = enabled
        val view = view
        if (isResumed && view != null && view.hasFocus()) {
            showControlsOverlay(true)
            if (enabled) {
                startFadeTimer(AUTOHIDE_TIMEOUT_MS)
            } else {
                stopFadeTimer()
            }
        }
    }

    fun isControlsOverlayAutoHideEnabled(): Boolean = fadingEnabled

    fun tickle() {
        stopFadeTimer()
        showControlsOverlay(true)
        if (TICKLE_TIMEOUT_MS > 0 && fadingEnabled) {
            startFadeTimer(TICKLE_TIMEOUT_MS)
        }
    }

    protected fun stopFadeTimer() {
        handler.removeMessages(START_FADE_OUT)
    }

    private fun startFadeTimer(fadeOutTimeout: Int) {
        handler.removeMessages(START_FADE_OUT)
        handler.sendEmptyMessageDelayed(START_FADE_OUT, fadeOutTimeout.toLong())
    }

    fun fadeOut() {
        showControlsOverlay(false, false)
    }

    open fun showControlsOverlay(runAnimation: Boolean) {
        showControlsOverlay(true, runAnimation)
    }

    open fun isControlsOverlayVisible(): Boolean = controlVisible

    open fun hideControlsOverlay(runAnimation: Boolean) {
        showControlsOverlay(false, runAnimation)
    }

    private fun showControlsOverlay(show: Boolean, animation: Boolean) {
        if (DEBUG) Log.v(TAG, "showControlsOverlay $show")
        if (view == null) {
            controlVisibleBeforeOnCreateView = show
            return
        }
        var animation = animation
        if (!isResumed) {
            animation = false
        }
        if (show == controlVisible) {
            if (!animation) {
                endAll(bgFadeInAnimator, bgFadeOutAnimator)
                endAll(controlRowFadeInAnimator, controlRowFadeOutAnimator)
            }
            return
        }
        controlVisible = show
        if (!controlVisible) {
            stopFadeTimer()
        }

        // The controls row is the only row, always the selected one: the major fade distance.
        animationTranslateY = (MAJOR_FADE_TRANSLATE_Y_DP * resources.displayMetrics.density).toInt()

        val bgIn = bgFadeInAnimator
        val bgOut = bgFadeOutAnimator
        val rowIn = controlRowFadeInAnimator
        val rowOut = controlRowFadeOutAnimator
        if (bgIn != null && bgOut != null && rowIn != null && rowOut != null) {
            if (show) {
                reverseFirstOrStartSecond(bgOut, bgIn, animation)
                reverseFirstOrStartSecond(rowOut, rowIn, animation)
            } else {
                reverseFirstOrStartSecond(bgIn, bgOut, animation)
                reverseFirstOrStartSecond(rowIn, rowOut, animation)
            }
        }
        if (animation) {
            view?.announceForAccessibility(
                getString(if (show) R.string.player_controls_shown else R.string.player_controls_hidden)
            )
        }
    }

    private fun loadAnimators() {
        val context = requireContext()
        bgFadeInAnimator = loadAnimator(context, R.animator.player_bg_fade_in).also {
            it.addUpdateListener { animation -> updateBgAlpha(animation.animatedValue as Int) }
            it.addListener(fadeListener)
        }
        bgFadeOutAnimator = loadAnimator(context, R.animator.player_bg_fade_out).also {
            it.addUpdateListener { animation -> updateBgAlpha(animation.animatedValue as Int) }
            it.addListener(fadeListener)
        }

        val rowUpdateListener = ValueAnimator.AnimatorUpdateListener { animation ->
            val rowView = rowViewHolder?.view ?: return@AnimatorUpdateListener
            val fraction = animation.animatedValue as Float
            rowView.alpha = fraction
            rowView.translationY = animationTranslateY * (1f - fraction)
        }
        controlRowFadeInAnimator = loadAnimator(context, R.animator.player_controls_fade_in).also {
            it.addUpdateListener(rowUpdateListener)
            it.interpolator = logDecelerateInterpolator
        }
        controlRowFadeOutAnimator = loadAnimator(context, R.animator.player_controls_fade_out).also {
            it.addUpdateListener(rowUpdateListener)
            it.interpolator = logAccelerateInterpolator
        }
        // The rows' first fade is the major one, as the controls row starts at the top.
        animationTranslateY = (MAJOR_FADE_TRANSLATE_Y_DP * resources.displayMetrics.density).toInt()
    }

    private fun loadAnimator(context: Context, resId: Int): ValueAnimator = AnimatorInflater.loadAnimator(context, resId) as ValueAnimator

    private fun endAll(first: ValueAnimator?, second: ValueAnimator?) {
        if (first != null && first.isStarted) {
            first.end()
        } else if (second != null && second.isStarted) {
            second.end()
        }
    }

    private fun reverseFirstOrStartSecond(first: ValueAnimator, second: ValueAnimator, runAnimation: Boolean) {
        if (first.isStarted) {
            first.reverse()
            if (!runAnimation) {
                first.end()
            }
        } else {
            second.start()
            if (!runAnimation) {
                second.end()
            }
        }
    }

    // Input

    /**
     * The key interception sees the events sent to the controls row and its descendants, as the
     * grid that hosted the row before did: the suggestions' Compose host handles its own keys.
     */
    private fun isFocusInControls(): Boolean {
        val dock = controlsDock ?: return false
        var focused = rootView?.findFocus() ?: return false
        while (true) {
            if (focused === dock) {
                return true
            }
            focused = focused.parent as? View ?: return false
        }
    }

    protected open fun onInterceptInputEvent(event: InputEvent): Boolean {
        val controlsHidden = !isControlsOverlayVisible()
        var consumeEvent = false
        var keyCode = KeyEvent.KEYCODE_UNKNOWN
        var keyAction = 0

        if (event is KeyEvent) {
            keyCode = event.keyCode
            keyAction = event.action
            val handler = inputEventHandler
            if (handler != null) {
                consumeEvent = handler.onKey(view, keyCode, event)
            }
        }

        if (consumeEvent) {
            return true
        }

        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_SPACE,
            KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (keyAction == KeyEvent.ACTION_DOWN) {
                    tickle()
                }
            }

            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_ESCAPE -> {
                if (isInSeek()) {
                    return false
                }
                if (!controlsHidden) {
                    consumeEvent = true
                    if ((event as KeyEvent).action == KeyEvent.ACTION_UP) {
                        hideControlsOverlay(true)
                    }
                }
            }

            else -> {
                if (consumeEvent && keyAction == KeyEvent.ACTION_DOWN) {
                    tickle()
                }
            }
        }
        return consumeEvent
    }

    protected open fun isInSeek(): Boolean = inSeek

    // Glue callbacks and seek mode

    protected open fun updateSeekMode(inSeek: Boolean) {
        if (this.inSeek == inSeek) {
            return
        }
        this.inSeek = inSeek
        if (this.inSeek) {
            stopFadeTimer()
            showControlsOverlay(true)
        }
    }

    /**
     * The seek moved to a position: notified to the player. The storyboard preview is the
     * Compose transport's.
     */
    protected open fun onSeekPositionChanged(positionMs: Long) {
    }

    protected open fun onVideoSizeChanged(videoWidth: Int, videoHeight: Int) {
    }

    protected open fun onBufferingStateChanged(start: Boolean) {
        if (start) {
            progressBarManager.show()
        } else {
            progressBarManager.hide()
        }
    }

    protected open fun onError(errorCode: Int, errorMessage: CharSequence?) {
    }

    val progressBarManagerValue: ProgressBarManager get() = progressBarManager

    /**
     * The opacity animation of the controls: a logarithmic ease, as the Leanback playback
     * controls had.
     */
    private class LogAccelerateInterpolator(private val base: Int, private val drift: Int) : TimeInterpolator {
        private val logScale: Float = 1f / computeLog(1f)

        private fun computeLog(t: Float): Float = (-Math.pow(base.toDouble(), -t.toDouble()) + 1 + drift * t).toFloat()

        override fun getInterpolation(t: Float): Float = 1f - computeLog(1f - t) * logScale
    }

    private class LogDecelerateInterpolator(private val base: Int, private val drift: Int) : TimeInterpolator {
        private val logScale: Float = 1f / computeLog(1f)

        private fun computeLog(t: Float): Float = (-Math.pow(base.toDouble(), -t.toDouble()) + 1 + drift * t).toFloat()

        override fun getInterpolation(t: Float): Float = computeLog(t) * logScale
    }
}
