package com.campsite1191.cove.ui.playback

import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import com.campsite1191.cove.R
import com.campsite1191.cove.playback.ui.playerglue.tweaks.PlaybackTransportRowView
import com.campsite1191.cove.ui.mod.leanback.misc.SeekBar

/** Builds the transport row view tree in code (formerly playback_transport_row.xml). */
object TransportRowFactory {
    fun create(context: Context): TransportRowLayout {
        val res = context.resources
        fun px(id: Int) = res.getDimensionPixelSize(id)

        val root = TransportRowLayout(context).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, px(R.dimen.player_row_height))
            clipChildren = false
            clipToPadding = false
        }

        val card = LinearLayout(context).apply {
            id = R.id.controls_card
            orientation = LinearLayout.HORIZONTAL
            clipToPadding = false
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
                marginStart = px(R.dimen.player_margin)
                topMargin = px(R.dimen.player_margin)
            }
        }
        card.addView(ImageView(context).apply {
            id = R.id.image
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(0, 0)
        })
        card.addView(FrameLayout(context).apply {
            id = R.id.description_dock
            clipToPadding = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        })
        root.addView(card)

        root.addView(ComposeView(context).apply {
            id = R.id.transport_compose
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, px(R.dimen.player_transport_height), Gravity.BOTTOM)
        })

        val row = PlaybackTransportRowView(context, null).apply {
            id = R.id.transport_row
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            val margin = px(R.dimen.player_margin)
            setPadding(margin, 0, margin, px(R.dimen.player_controls_bottom))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
        }

        row.addView(LinearLayout(context).apply {
            id = R.id.top_edge
            orientation = LinearLayout.HORIZONTAL
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1)
        })

        val timeInfo = RelativeLayout(context).apply {
            id = R.id.time_info
            clipChildren = false
            isFocusable = false
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px(R.dimen.player_time_height))
        }

        val currentTime = text(context, R.style.Modern_Player_Time).apply {
            id = R.id.current_time
            layoutParams = RelativeLayout.LayoutParams(RelativeLayout.LayoutParams.WRAP_CONTENT, RelativeLayout.LayoutParams.WRAP_CONTENT).apply {
                addRule(RelativeLayout.ALIGN_PARENT_LEFT)
                addRule(RelativeLayout.CENTER_VERTICAL)
            }
        }
        timeInfo.addView(currentTime)

        val timeSeparator = text(context, R.style.Modern_Player_Separator).apply {
            id = R.id.time_separator
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            text = context.getString(R.string.player_separator)
            visibility = View.GONE
            layoutParams = RelativeLayout.LayoutParams(RelativeLayout.LayoutParams.WRAP_CONTENT, RelativeLayout.LayoutParams.WRAP_CONTENT).apply {
                addRule(RelativeLayout.CENTER_VERTICAL)
                addRule(RelativeLayout.RIGHT_OF, R.id.current_time)
                marginStart = px(R.dimen.player_time_gap)
                marginEnd = px(R.dimen.player_time_gap)
            }
        }
        timeInfo.addView(timeSeparator)

        val endingTime = text(context, R.style.Modern_Player_Time).apply {
            id = R.id.ending_time
            isSingleLine = true
            layoutParams = RelativeLayout.LayoutParams(RelativeLayout.LayoutParams.WRAP_CONTENT, RelativeLayout.LayoutParams.WRAP_CONTENT).apply {
                addRule(RelativeLayout.CENTER_VERTICAL)
                addRule(RelativeLayout.RIGHT_OF, R.id.time_separator)
            }
        }
        timeInfo.addView(endingTime)

        val endInfo = LinearLayout(context).apply {
            id = R.id.end_time_info
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            layoutParams = RelativeLayout.LayoutParams(RelativeLayout.LayoutParams.WRAP_CONTENT, RelativeLayout.LayoutParams.WRAP_CONTENT).apply {
                addRule(RelativeLayout.ALIGN_PARENT_RIGHT)
                addRule(RelativeLayout.CENTER_VERTICAL)
                addRule(RelativeLayout.RIGHT_OF, R.id.current_time)
            }
        }
        endInfo.addView(text(context, R.style.Modern_Player_Time).apply {
            id = R.id.quality_info
            ellipsize = TextUtils.TruncateAt.END
            isSingleLine = true
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        })
        endInfo.addView(text(context, R.style.Modern_Player_Separator).apply {
            id = R.id.quality_separator
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            text = context.getString(R.string.player_separator)
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginStart = px(R.dimen.player_separator_gap)
                marginEnd = px(R.dimen.player_separator_gap)
            }
        })
        endInfo.addView(text(context, R.style.Modern_Player_Time).apply {
            id = R.id.total_time
            setBackgroundResource(R.drawable.player_live_focus)
            setTextColor(ContextCompat.getColorStateList(context, R.color.player_live_text))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        })
        timeInfo.addView(endInfo)
        row.addView(timeInfo)

        row.addView(SeekBar(context, null).apply {
            id = R.id.playback_progress
            isFocusable = true
            isFocusableInTouchMode = true
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px(R.dimen.player_seek_height)).apply {
                topMargin = px(R.dimen.player_seek_top)
            }
        })
        root.addView(row)
        return root
    }

    private fun text(context: Context, styleRes: Int): TextView =
        TextView(context, null, 0, styleRes).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
}
