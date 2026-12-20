package com.campsite1191.cove.ui.playback.actions

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import androidx.leanback.widget.PlaybackControlsRow.MultiAction
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.manager.PlayerConstants

/**
 * An action for displaying two repeat states: none and all.
 */
class PlaybackModeAction @JvmOverloads constructor(
    context: Context,
    selectionColor: Int = ActionHelpers.getIconHighlightColor(context)
) : MultiAction(com.campsite1191.cove.smartyoutubetv2.common.R.id.action_repeat) {
    companion object {
        private const val INDEX_NONE = PlayerConstants.PLAYBACK_MODE_CLOSE
        private const val INDEX_ONE = PlayerConstants.PLAYBACK_MODE_ONE
        private const val INDEX_ALL = PlayerConstants.PLAYBACK_MODE_ALL
        private const val INDEX_PAUSE = PlayerConstants.PLAYBACK_MODE_PAUSE
        private const val INDEX_LIST = PlayerConstants.PLAYBACK_MODE_LIST
        private const val INDEX_SHUFFLE = PlayerConstants.PLAYBACK_MODE_SHUFFLE
        private const val INDEX_REVERSE_LIST = PlayerConstants.PLAYBACK_MODE_REVERSE_LIST
    }

    init {
        val drawables = arrayOfNulls<Drawable>(7)
        val repeatNoneDrawable = ContextCompat.getDrawable(context, com.campsite1191.cove.smartyoutubetv2.common.R.drawable.action_mode_none)
        val repeatOneDrawable = ContextCompat.getDrawable(context, com.campsite1191.cove.smartyoutubetv2.common.R.drawable.action_mode_one)
        val repeatAllDrawable = ContextCompat.getDrawable(context, com.campsite1191.cove.smartyoutubetv2.common.R.drawable.action_mode_all)
        val repeatPauseDrawable = ContextCompat.getDrawable(context, com.campsite1191.cove.smartyoutubetv2.common.R.drawable.action_mode_pause)
        val repeatListDrawable = ContextCompat.getDrawable(context, com.campsite1191.cove.smartyoutubetv2.common.R.drawable.action_mode_list)
        val repeatShuffleDrawable = ContextCompat.getDrawable(context, com.campsite1191.cove.smartyoutubetv2.common.R.drawable.action_mode_shuffle)
        val reverseListDrawable = ContextCompat.getDrawable(context, com.campsite1191.cove.smartyoutubetv2.common.R.drawable.action_mode_reverse_list)
        drawables[INDEX_NONE] = ActionHelpers.createDrawable(context, repeatNoneDrawable as BitmapDrawable?, selectionColor)
        drawables[INDEX_ONE] = ActionHelpers.createDrawable(context, repeatOneDrawable as BitmapDrawable?, selectionColor)
        drawables[INDEX_ALL] = ActionHelpers.createDrawable(context, repeatAllDrawable as BitmapDrawable?, selectionColor)
        drawables[INDEX_PAUSE] = ActionHelpers.createDrawable(context, repeatPauseDrawable as BitmapDrawable?, selectionColor)
        drawables[INDEX_LIST] = ActionHelpers.createDrawable(context, repeatListDrawable as BitmapDrawable?, selectionColor)
        drawables[INDEX_SHUFFLE] = ActionHelpers.createDrawable(context, repeatShuffleDrawable as BitmapDrawable?, selectionColor)
        drawables[INDEX_REVERSE_LIST] = ActionHelpers.createDrawable(context, reverseListDrawable as BitmapDrawable?, selectionColor)
        setDrawables(drawables)

        val labels = arrayOfNulls<String>(drawables.size)
        // Note, labels denote the action taken when clicked
        labels[INDEX_NONE] = context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.repeat_mode_none)
        labels[INDEX_ONE] = context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.repeat_mode_one)
        labels[INDEX_ALL] = context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.repeat_mode_all)
        labels[INDEX_PAUSE] = context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.repeat_mode_pause)
        labels[INDEX_LIST] = context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.repeat_mode_pause_alt)
        labels[INDEX_SHUFFLE] = context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.repeat_mode_shuffle)
        labels[INDEX_REVERSE_LIST] = context.getString(com.campsite1191.cove.smartyoutubetv2.common.R.string.repeat_mode_reverse_list)
        setLabels(labels)
    }
}
