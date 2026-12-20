package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import kotlin.math.max

/**
 * The background of the live indicator, a button to the live position (#135): the layout's own background of the label (a pill shown
 * while it's focused, see player_live_focus), drawn past the right edge of the label and above and below it. The label itself stays
 * where it is, its text still at the end of the seek bar: the pill takes no room of the layout. Its parents don't clip it
 * (clipChildren in the layouts).<br></br>
 * The space before the text is the label's own (its padding, see PlaybackTransportRowPresenter.ViewHolder#setLiveState), so the
 * pill is as wide on both sides of the text.
 */
internal class LiveFocusDrawable(
    @NonNull private val pill: Drawable,
    private val overhangEnd: Int,
    private val minHeight: Int
) : Drawable(), Drawable.Callback {
    private val pillBounds = Rect()

    init {
        pill.setCallback(this)
    }

    override fun draw(@NonNull canvas: Canvas) {
        val bounds = bounds
        val height = max(bounds.height(), minHeight)
        val top = bounds.centerY() - height / 2

        pillBounds.set(bounds.left, top, bounds.right + overhangEnd, top + height)
        pill.bounds = pillBounds
        pill.draw(canvas)
    }

    override fun isStateful(): Boolean {
        return pill.isStateful
    }

    /**
     * The pill is the focused state (player_live_focus, modern_player_live_focus): the platform's default focus highlight isn't drawn
     * over it (View#isDefaultFocusHighlightNeeded)
     */
    override fun hasFocusStateSpecified(): Boolean {
        return true
    }

    override fun onStateChange(@NonNull state: IntArray): Boolean {
        return pill.setState(state)
    }

    override fun jumpToCurrentState() {
        pill.jumpToCurrentState()
    }

    override fun setVisible(visible: Boolean, restart: Boolean): Boolean {
        val changed = super.setVisible(visible, restart)
        pill.setVisible(visible, restart)
        return changed
    }

    override fun setAlpha(alpha: Int) {
        pill.alpha = alpha
    }

    override fun setColorFilter(@Nullable colorFilter: ColorFilter?) {
        pill.colorFilter = colorFilter
    }

    override fun getOpacity(): Int {
        return PixelFormat.TRANSLUCENT
    }

    override fun invalidateDrawable(@NonNull who: Drawable) {
        invalidateSelf()
    }

    override fun scheduleDrawable(@NonNull who: Drawable, @NonNull what: Runnable, whenMs: Long) {
        scheduleSelf(what, whenMs)
    }

    override fun unscheduleDrawable(@NonNull who: Drawable, @NonNull what: Runnable) {
        unscheduleSelf(what)
    }
}
