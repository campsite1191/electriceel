package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import androidx.leanback.widget.PlaybackControlsRow.MultiAction
import com.liskovsoft.sharedutils.helpers.Helpers

open class TwoStateAction : MultiAction {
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
        context, actionId, offIconResId, ActionHelpers.getIconHighlightColor(context), enableLongPressMsg
    )

    /**
     * Constructor
     * @param context Context used for loading resources.
     */
    constructor(context: Context, actionId: Int, offIconResId: Int, highlightColor: Int) : this(
        context, actionId, offIconResId, highlightColor, true
    )

    constructor(context: Context, actionId: Int, offIconResId: Int, highlightColor: Int, enableLongPressMsg: Boolean) :
        super(actionId) {
        val drawables = arrayOfNulls<Drawable>(2)
        val offDrawable = ContextCompat.getDrawable(context, offIconResId) as BitmapDrawable?
        drawables[INDEX_OFF] = offDrawable
        drawables[INDEX_ON] = offDrawable?.let {
            BitmapDrawable(context.resources, ActionHelpers.createBitmap(it.bitmap, highlightColor))
        }
        setDrawables(drawables)

        val labels = arrayOfNulls<String>(drawables.size)
        // Note, labels denote the action taken when clicked
        val simpleName = Helpers.getSimpleClassName(javaClass.simpleName)
        labels[INDEX_OFF] = "$simpleName Off"
        labels[INDEX_ON] = "$simpleName On"
        setLabels(labels)

        setIndex(INDEX_OFF) // default state
    }

    override fun setIndex(index: Int) {
        super.setIndex(index)

        if (index == INDEX_ON && boundAction != null) {
            boundAction!!.setIndex(INDEX_OFF)
        }
    }

    fun getBoundAction(): TwoStateAction? {
        return boundAction
    }

    fun setBoundAction(boundAction: TwoStateAction?) {
        this.boundAction = boundAction
    }
}
