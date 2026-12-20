package com.liskovsoft.smartyoutubetv2.tv.ui.modern.playback

import com.liskovsoft.smartyoutubetv2.common.R as CommonR

import android.content.res.ColorStateList
import android.content.res.Resources
import android.view.View
import android.widget.ImageView
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import androidx.leanback.widget.Action
import androidx.leanback.widget.PlaybackControlsRow
import androidx.leanback.widget.Presenter
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tooltips.ControlButtonPresenterSelector

/** The channel avatar of an unfocused button: dimmed with its pill, still recognizable. */
private const val AVATAR_UNFOCUSED_ALPHA = 0.65f

/**
 * Round icon buttons, text pills and channel avatar of the modern player controls.
 */
class ModernControlButtonPresenterSelector(tooltipsEnabled: Boolean) :
    ControlButtonPresenterSelector(tooltipsEnabled, R.layout.modern_control_button, R.layout.modern_control_button) {
    private val presenter = ModernControlButtonPresenter()

    override fun getPrimaryPresenter(): Presenter = presenter

    override fun getSecondaryPresenter(): Presenter = presenter

    override fun getPresenter(item: Any?): Presenter = presenter

    override fun getPresenters(): Array<Presenter> = arrayOf<Presenter>(presenter)

    private class ModernControlButtonPresenter : ControlButtonPresenter(R.layout.modern_control_button) {
        override fun onBindViewHolder(viewHolder: ViewHolder, item: Any?) {
            super.onBindViewHolder(viewHolder, item)

            val action = item as Action
            val root = viewHolder.view
            val button = root.findViewById<View>(R.id.button)
            val icon = root.findViewById<ImageView>(R.id.icon)
            val context = root.context
            val res = context.resources

            val actionId = action.id.toInt()
            val transport = isTransport(action)
            val group = ModernActionStyle.groupOf(actionId, transport)
            val shape = ModernActionStyle.shapeOf(actionId)
            val label = if (!android.text.TextUtils.isEmpty(action.label1)) action.label1 else action.label2

            root.setTag(R.id.modern_action_id, actionId)
            root.setTag(R.id.modern_action_group, group)
            root.setTag(R.id.modern_action_label, label)
            root.setTag(R.id.modern_transport_order, transportOrder(action))
            root.setTag(R.id.modern_play_pause, action is PlaybackControlsRow.PlayPauseAction)

            val size = res.getDimensionPixelSize(
                if (action is PlaybackControlsRow.PlayPauseAction) R.dimen.modern_player_play_button
                else R.dimen.modern_player_button,
            )
            val params = button.layoutParams
            params.height = size
            params.width = size
            button.layoutParams = params

            val grouped = group != ModernActionStyle.GROUP_TRANSPORT
            button.setBackgroundResource(
                when {
                    // The play/pause is the primary control: it keeps its larger circle but sits on the pill surface
                    action is PlaybackControlsRow.PlayPauseAction -> R.drawable.modern_player_play_bg
                    grouped -> R.drawable.modern_player_button_bg_grouped
                    else -> R.drawable.modern_player_button_bg
                },
            )
            applyIcon(icon, action, actionId, shape, res)

            applyFocus(root, button.isFocused)
            button.setOnFocusChangeListener { _, hasFocus ->
                applyFocus(root, hasFocus)
                (root.parent as? View)?.invalidate()
            }
        }

        override fun onUnbindViewHolder(viewHolder: ViewHolder) {
            super.onUnbindViewHolder(viewHolder)
            viewHolder.view.findViewById<View>(R.id.button).setOnFocusChangeListener(null)
        }

        private fun applyIcon(icon: ImageView, action: Action, actionId: Int, shape: Int, res: Resources) {
            val iconSize = res.getDimensionPixelSize(
                if (isTransport(action)) R.dimen.modern_player_transport_icon else R.dimen.modern_player_button_icon
            )
            val params = icon.layoutParams
            params.width = iconSize
            params.height = iconSize
            icon.layoutParams = params
            icon.setPadding(0, 0, 0, 0)

            val iconRes = when {
                action is PlaybackControlsRow.PlayPauseAction ->
                    if (action.index == PlaybackControlsRow.PlayPauseAction.INDEX_PLAY) {
                        R.drawable.modern_ic_play_arrow_filled
                    } else {
                        R.drawable.modern_ic_pause_filled
                    }
                action is PlaybackControlsRow.SkipNextAction -> R.drawable.modern_ic_skip_next_filled
                action is PlaybackControlsRow.SkipPreviousAction -> R.drawable.modern_ic_skip_previous_filled
                actionId == CommonR.id.action_repeat && action is PlaybackControlsRow.MultiAction ->
                    ModernActionStyle.playbackModeIconOf(action.index)
                else -> ModernActionStyle.iconOf(actionId, isActive(action))
            }

            if (iconRes != 0) {
                icon.setImageResource(iconRes)
                icon.tag = true
            } else {
                icon.setImageDrawable(action.icon)
                icon.tag = if (shape == ModernActionStyle.SHAPE_AVATAR) false else true
            }
        }

        private fun applyFocus(root: View, focused: Boolean) {
            val context = root.context
            val color = ContextCompat.getColor(
                context,
                if (focused) R.color.modern_on_light else R.color.modern_text_primary,
            )
            val icon = root.findViewById<ImageView>(R.id.icon)
            val tinted = icon.tag == true
            ImageViewCompat.setImageTintList(
                icon,
                if (tinted) ColorStateList.valueOf(color) else null,
            )
            // The channel avatar is artwork, not a glyph: it follows the pill's state by dimming, not by tinting
            icon.alpha = if (tinted || focused) 1f else AVATAR_UNFOCUSED_ALPHA
        }
    }

    companion object {
        @JvmStatic
        fun isTransport(action: Action): Boolean {
            return action is PlaybackControlsRow.PlayPauseAction ||
                action is PlaybackControlsRow.SkipNextAction ||
                action is PlaybackControlsRow.SkipPreviousAction
        }

        @JvmStatic
        fun transportOrder(action: Action): Int {
            return when (action) {
                is PlaybackControlsRow.SkipPreviousAction -> 0
                is PlaybackControlsRow.PlayPauseAction -> 1
                is PlaybackControlsRow.SkipNextAction -> 2
                else -> 3
            }
        }

        @JvmStatic
        fun isActive(action: Action): Boolean {
            if (action is PlaybackControlsRow.PlayPauseAction) {
                return false
            }

            return action is PlaybackControlsRow.MultiAction && action.index > 0
        }
    }
}
