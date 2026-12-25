package com.campsite1191.cove.playback.ui.actions

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import androidx.core.content.res.getDrawableOrThrow
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import com.campsite1191.cove.util.helpers.Helpers

open class TwoStateAction : PlaybackAction {
    companion object {
        /**
         * Action index for the outline thumb icon.
         */
        const val INDEX_OFF = 0

        /**
         * Action index for the solid thumb icon.
         */
        const val INDEX_ON = 1
    }

    private var boundAction: TwoStateAction? = null

    constructor(context: Context, actionId: Int, offIconResId: Int) : this(context, actionId, offIconResId, true)

    constructor(context: Context, actionId: Int, offIconResId: Int, enableLongPressMsg: Boolean) : this(
        context,
        actionId,
        offIconResId,
        ActionHelpers.getIconHighlightColor(context),
        enableLongPressMsg
    )

    /**
     * Constructor
     * @param context Context used for loading resources.
     */
    constructor(context: Context, actionId: Int, offIconResId: Int, highlightColor: Int) : this(
        context,
        actionId,
        offIconResId,
        highlightColor,
        true
    )

    constructor(context: Context, actionId: Int, offIconResId: Int, highlightColor: Int, enableLongPressMsg: Boolean) :
        super(actionId) {
        val drawables = arrayOfNulls<Drawable>(2)
        val offDrawable = ContextCompat.getDrawable(context, offIconResId) as BitmapDrawable?
        drawables[INDEX_OFF] = offDrawable
        drawables[INDEX_ON] = offDrawable?.let {
            ActionHelpers.createBitmap(it.bitmap, highlightColor).toDrawable(context.resources)
        }
        updateDrawables(drawables)

        val labels = arrayOfNulls<String>(drawables.size)
        // Note, labels denote the action taken when clicked
        val simpleName = Helpers.getSimpleClassName(javaClass.simpleName)
        labels[INDEX_OFF] = "$simpleName Off"
        labels[INDEX_ON] = "$simpleName On"
        updateLabels(labels)

        updateIndex(INDEX_OFF) // default state
    }

    override fun updateIndex(index: Int) {
        super.updateIndex(index)

        if (index == INDEX_ON && boundAction != null) {
            requireNotNull(boundAction).updateIndex(INDEX_OFF)
        }
    }

    val boundActionValue: TwoStateAction? get() = boundAction

    fun updateBoundAction(boundAction: TwoStateAction?) {
        this.boundAction = boundAction
    }
}
